// core.js: data & aksi WebUI (lewat pdr.sh dengan API ksu.exec), sinkron dengan state.json milik app.
const MOD = "/data/adb/modules/paradise_driver_root";
const PDR = `sh ${MOD}/pdr.sh`;
const APP_DIR = "/data/data/id.alfa.paradise";
const S = { sys: {}, files: [], mods: [], appState: { files: {} }, module: [], appVer: "", tab: "home",
            filter: "all", query: "", logs: [], busy: false, working: null, big: false,
            lang: localStorage.getItem("lang") || "id" };
let cbN = 0;

/** Pilih teks sesuai bahasa aktif (sama seperti app). */
const t = (id, en) => (S.lang === "en" ? en : id);

/** Jalankan perintah root lewat API WebUI KernelSU. Output: {errno, stdout, stderr}. */
function exec(cmd) {
  return new Promise((resolve) => {
    if (typeof ksu === "undefined") return resolve({ errno: 1, stdout: "", stderr: "ksu API unavailable" });
    const cb = `pdr_cb_${Date.now()}_${cbN++}`;
    window[cb] = (errno, stdout, stderr) => { delete window[cb]; resolve({ errno, stdout, stderr }); };
    ksu.exec(cmd, "{}", cb);
  });
}
const q = (s) => "'" + String(s).replace(/'/g, "'\\''") + "'";
const recs = (out, tag) => out.split("\n").filter((l) => l.startsWith(tag + "\t")).map((l) => l.split("\t").slice(1));
const rec = (out, tag) => recs(out, tag)[0] || [];

function log(level, text) {
  const d = new Date(), p = (n) => String(n).padStart(2, "0");
  S.logs.push({ level, text: `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())} [${level === "CMD" ? "$" : level}] ${text}` });
  S.logs = S.logs.slice(-300);
}

const RULES = [[["kgsl", "gpu", "adreno"], "GPU"], [["cpufreq", "sched", "/cpu", "cpu_"], "CPU"], [["thermal"], "Thermal"],
  [["input", "touch", "_ts", "tp_", "focaltech", "goodix"], "Touch"], [["zram", "/vm/", "lmk"], () => t("Memori", "Memory")],
  [["wlan", "wifi"], "Wi-Fi"], [["audio", "snd"], "Audio"], [["camera", "cam_"], () => t("Kamera", "Camera")]];
function guess(text) {
  const r = RULES.find(([keys]) => keys.some((k) => text.includes(k)));
  return r ? (typeof r[1] === "function" ? r[1]() : r[1]) : null;
}

/** Inspect satu berkas: nama modul, kegunaan, modul tertanam. */
async function inspect(name) {
  const out = (await exec(`${PDR} inspect ${q(name)}`)).stdout;
  const ko = rec(out, "KO"), sh = rec(out, "SH"), emb = rec(out, "EMBED");
  if (ko.length) return { module: ko[0], desc: ko[1], purpose: guess(`${name} ${ko[1]}`.toLowerCase()) || t("Modul kernel", "Kernel module") };
  const targets = (sh[2] || "").toLowerCase();
  const purpose = guess(`${targets} ${name}`) || (emb[0] ? t("Pemuat modul ", "Module loader: ") + emb[0] : sh[3] === "1" ? t("Pemuat modul (.ko)", "Module loader (.ko)") : t("Skrip umum", "General script"));
  return { module: null, desc: sh[0] || emb[2] || "", purpose, embedded: emb[0] };
}

/** Muat semua data: info sistem, /proc/modules, scan, state.json app, status modul. */
async function loadAll() {
  S.busy = true; render();
  const [info, mods, scan, state, mod, app] = await Promise.all([
    exec(`${PDR} info`), exec(`${PDR} modules`), exec(`${PDR} scan`),
    exec(`cat ${APP_DIR}/files/state.json`), exec(`${PDR} ksumod`),
    exec("dumpsys package id.alfa.paradise | grep -m1 versionName"),
  ]);
  const root = rec(info.stdout, "ROOT"), dev = rec(info.stdout, "DEVICE"), and = rec(info.stdout, "ANDROID");
  S.sys = { root: root[0] ? root : null, kernel: rec(info.stdout, "KERNEL")[0] || "-", procver: rec(info.stdout, "PROCVER")[0] || "-",
            device: dev.length ? `${dev[0]} ${dev[1]} (${dev[2]})` : "-", android: and[0] || "-", sdk: and[1] || "-",
            selinux: rec(info.stdout, "SELINUX")[0] || "-", rom: rec(info.stdout, "ROM")[0] || "-",
            bootAt: Math.floor(Date.now() / 1000) - (+rec(info.stdout, "UPTIME")[0] || 0) };
  S.mods = recs(mods.stdout, "MOD").map((m) => ({ name: m[0], size: +m[1], ref: m[2], usedBy: m[3] === "-" ? "" : m[3].replace(/,$/, ""), state: m[4] }));
  try { S.appState = JSON.parse(state.stdout); } catch (_) { S.appState = { files: {} }; }
  S.module = rec(mod.stdout, "KSUMOD");
  S.appVer = (app.stdout.match(/versionName=(\S+)/) || [])[1] || "";
  const live = new Set(S.mods.filter((m) => m.state === "Live").map((m) => m.name));
  const list = recs(scan.stdout, "FILE");
  S.files = await Promise.all(list.map(async (f) => {
    const [name, size, mtime, uid, sha] = f;
    const info2 = await inspect(name), e = S.appState.files?.[name];
    const scriptMods = e?.scriptModules || [];
    const active = info2.module ? live.has(info2.module) : scriptMods.some((m) => live.has(m));
    const status = !e ? "NEW" : e.sha256 !== sha ? "CHANGED" : "SAME";
    const ran = e && e.sha256 === sha && e.lastAction === "run" && e.lastResult === "SUCCESS";
    // Modul tertanam yang sukses dijalankan sejak boot tapi tidak terlihat di /proc/modules = berjalan tersembunyi.
    const hidden = !!(ran && info2.embedded && (e.lastRunAt || 0) > S.sys.bootAt && !live.has(info2.embedded.replace(/-/g, "_")));
    return { name, size: +size, sha, uid, type: name.endsWith(".ko") ? "ko" : "sh", active, hidden, running: active || hidden, status, ran, scriptMods, ...info2 };
  }));
  S.busy = false; render();
}

/** Tombol Mulai: insmod (.ko) atau jalankan skrip (.sh, non-interaktif). */
async function start(f) {
  S.working = f.name; render();
  if (f.type === "ko") {
    log("CMD", `insmod /data/local/tmp/${f.name}`);
    const out = (await exec(`${PDR} load ${q(f.name)}`)).stdout, ok = rec(out, "OK"), err = rec(out, "ERR");
    if (ok.length) log("SUCCESS", t(`${f.name} aktif sebagai '${ok[0]}'`, `${f.name} running as '${ok[0]}'`) + ` (${ok[1]})`);
    else { log("FAILED", `${err[0] || "KERNEL_MOD"}: ${err[1] || "insmod gagal"}`); recs(out, "DMESG").forEach((d) => log("INFO", "dmesg: " + d[0])); }
  } else {
    log("CMD", `sh /data/local/tmp/${f.name}`);
    const out = (await exec(`${PDR} run ${q(f.name)}`)).stdout;
    recs(out, "OUT").forEach((o) => log("INFO", "│ " + o[0]));
    const ok = rec(out, "OK"), err = rec(out, "ERR");
    if (ok.length) log("SUCCESS", t(`${f.name} selesai, exit code 0`, `${f.name} finished, exit code 0`));
    else log("FAILED", `${err[0] || "SCRIPT_EXEC"}: ${err[1] || ""}`);
  }
  S.working = null; toastResult(); await loadAll();
}

/** Tombol Berhenti: rmmod modul milik berkas ini (atau modul yang dimuat skripnya). */
async function stop(f) {
  S.working = f.name; render();
  const targets = f.module ? [f.module] : [...f.scriptMods].reverse();
  for (const m of targets) {
    log("CMD", `rmmod ${m}`);
    const out = (await exec(`${PDR} unload ${q(m)}`)).stdout, ok = rec(out, "OK"), err = rec(out, "ERR");
    if (ok.length) log("INFO", t(`✓ ${m} dihentikan`, `✓ ${m} stopped`) + ` (${ok[1]})`);
    else { log("FAILED", `${err[0] || "KERNEL_MOD"}: ${err[1] || ""}`); break; }
  }
  S.working = null; toastResult(); await loadAll();
}

function toastResult() {
  const last = [...S.logs].reverse().find((l) => l.level === "SUCCESS" || l.level === "FAILED");
  if (last) toast((last.level === "SUCCESS" ? t("✓ Berhasil", "✓ Success") : t("✗ Gagal", "✗ Failed")) + ": " + last.text.replace(/^\S+ \[\w+\] /, "").slice(0, 90));
}

function toast(m) {
  const el = document.getElementById("toast");
  el.textContent = m; el.style.display = "block";
  clearTimeout(toast.h); toast.h = setTimeout(() => (el.style.display = "none"), 3500);
}

/** Bahasa awal ikut app (shared_prefs ui.xml) bila belum pernah dipilih di WebUI. */
async function syncLangFromApp() {
  if (localStorage.getItem("lang")) return;
  const out = (await exec(`grep -o 'name="lang">[A-Z]*' ${APP_DIR}/shared_prefs/ui.xml`)).stdout;
  if (out.includes(">EN")) S.lang = "en";
}
