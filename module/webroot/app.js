// app.js: tampilan WebUI (Beranda & Sistem) yang meniru app Paradise Driver Loader. Data & aksi ada di core.js.
const IC = {
  chip: '<svg viewBox="0 0 24 24"><path d="M9 2.5V5M15 2.5V5M9 19v2.5M15 19v2.5M2.5 9H5M2.5 15H5M19 9h2.5M19 15h2.5"/><rect x="5" y="5" width="14" height="14" rx="2.5"/><path d="M13 7.8l-3.8 4.8h2.4l-.8 3.6 4-5h-2.4z" fill="currentColor" stroke="none"/></svg>',
  term: '<svg viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="16" rx="2"/><path d="M7 9.5l3 2.5-3 2.5M12 15h4.5"/></svg>',
  play: '<svg viewBox="0 0 24 24"><path d="M8 5v14l11-7z"/></svg>',
  stop: '<svg viewBox="0 0 24 24"><rect x="6" y="6" width="12" height="12" rx="1"/></svg>',
  refresh: '<svg viewBox="0 0 24 24"><path d="M20 11a8 8 0 1 0-2.3 5.7M20 4v7h-7"/></svg>',
  open: '<svg viewBox="0 0 24 24"><path d="M14 4h6v6M20 4l-9 9M18 14v5a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7a1 1 0 0 1 1-1h5"/></svg>',
};
const C = { ok: "#4ade80", bad: "#f87171", warn: "#fbbf24", cmd: "#60a5fa", muted: "#9ca3af", bolt: "#facc15" };
const esc = (s) => String(s ?? "").replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
const STATUS = { NEW: ["BARU", "NEW", C.cmd], CHANGED: ["DIGANTI", "CHANGED", C.warn], SAME: ["TIDAK BERUBAH", "UNCHANGED", C.muted] };
const FILTERS = [["all", "Semua", "All", () => true], ["active", "Berjalan", "Running", (f) => f.running],
  ["ko", "Driver .ko", ".ko drivers", (f) => f.type === "ko"], ["sh", "Skrip .sh", ".sh scripts", (f) => f.type === "sh"]];

function header(title = "Paradise Driver Loader") {
  return `<div class="top"><h1>${title}</h1>
    <button class="icon-btn ${S.busy ? "spin" : ""}" onclick="loadAll()">${IC.refresh}</button>
    <div class="lang ${S.lang === "en" ? "en" : ""}" id="lang"><div class="thumb"></div><span>🇮🇩</span><span>🇬🇧</span></div></div>`;
}

const rootLabel = () => ({ kernelsu_next: "KernelSU Next", kernelsu: "KernelSU", magisk: "Magisk", apatch: "APatch" }[S.sys.root?.[0]] || t("Root generik", "Generic root"));

function hero() {
  const ok = !!S.sys.root, active = S.files.filter((f) => f.running).length, col = ok ? C.ok : C.bad;
  const rootName = rootLabel();
  return `<section class="hero"><div class="head"><div class="badge" style="background:${col}2e;color:${col}">${IC.chip}</div>
      <div><h2>${ok ? t("Siap dipakai", "Ready") : t("Memeriksa root…", "Checking root…")}</h2>
      <p>${t("Root aktif. Pasang driver, lalu tekan Mulai.", "Root active. Install a driver, then tap Run.")}</p></div></div>
    <div class="pills"><span class="pill" style="background:${col}29;color:${col}">● ${t("Root Aktif", "Root Active")}</span>
      <span class="pill" style="background:${active ? C.ok : "#ffffff"}29;color:${active ? C.ok : "#ffffffb3"}">${t("Driver Aktif", "Running drivers")}: ${active}</span></div>
    <div class="dev">${esc(S.sys.device)} · Android ${esc(S.sys.android)}</div>
    <div class="sub">${esc(rootName)} ${esc(S.sys.root?.[1] || "")} · Kernel ${esc((S.sys.kernel || "").split("-")[0])}</div>
    <div class="sub" style="color:${C.ok}">${t("Modul KernelSU", "KernelSU module")}: ${esc(S.module[0] || "-")} · APK ${S.appVer ? "v" + esc(S.appVer) : "-"}</div></section>`;
}

function logBox() {
  const lines = S.logs.map((l) => `<span class="l-${l.level}">${esc(l.text)}</span>`).join("\n");
  return `<div class="log"><pre id="logpre" class="${S.big ? "big" : ""}">${lines || `<span style="color:${C.muted}">$ ${t("log hasil Mulai/Berhenti muncul di sini", "Run/Stop results appear here")}</span>`}</pre>
    <div class="bar"><span>${S.logs.length} ${t("baris", "lines")}</span>
      <button onclick="S.big=!S.big;render()">${S.big ? t("Perkecil", "Shrink") : t("Perbesar", "Expand")}</button>
      <button onclick="S.logs=[];render()">Clear</button><button onclick="copyLog()">Copy</button></div></div>`;
}

function card(f) {
  const tint = f.running ? C.ok : f.type === "ko" ? C.bolt : C.cmd;
  const [bid, ben, bcol] = f.running ? ["BERJALAN", "RUNNING", C.ok] : f.ran ? ["DIJALANKAN", "RAN", C.ok] : STATUS[f.status];
  const ready = f.hidden ? t("tersembunyi · berhenti = restart HP · ", "hidden · stop = restart phone · ") : f.active ? "" : f.ran ? t("sudah dijalankan · ", "already run · ") : t("siap dimulai · ", "ready to run · ");
  let btn;
  if (S.working === f.name) btn = `<button class="act wait" disabled>${t("Proses…", "Working…")}</button>`;
  else if (f.hidden) btn = `<button class="act stop" data-reboot="1">${IC.stop}${t("Restart", "Restart")}</button>`;
  else if (f.active) btn = `<button class="act stop" data-stop="${esc(f.name)}">${IC.stop}${t("Berhenti", "Stop")}</button>`;
  else btn = `<button class="act run" data-run="${esc(f.name)}">${IC.play}${f.ran ? t("Lagi", "Rerun") : t("Mulai", "Run")}</button>`;
  return `<div class="drv ${f.running ? "active" : ""}"><div class="tbadge" style="background:${tint}29;color:${tint}">${f.type === "ko" ? IC.chip : IC.term}</div>
    <div class="mid"><div class="name">${esc(f.name)}</div><div class="sum"><b style="color:${bcol}">${t(bid, ben)}</b>${ready}${esc(f.purpose)}${f.desc ? " · " + esc(f.desc) : ""}</div></div>${btn}</div>`;
}

function home() {
  const flt = FILTERS.find((x) => x[0] === S.filter);
  const list = S.files.filter(flt[3]).sort((a, b) => b.running - a.running);
  const chips = FILTERS.map(([k, id, en, fn]) => `<button class="chip ${S.filter === k ? "on" : ""}" data-filter="${k}">${t(id, en)} (${S.files.filter(fn).length})</button>`).join("");
  return header() + hero() +
    `<button class="primary" onclick="openApp()">${IC.open}${t("Buka Aplikasi (Upload & terminal)", "Open App (Upload & terminal)")}</button>` +
    logBox() + `<h3>${t("Driver Terpasang", "Installed Drivers")}</h3><div class="chips">${chips}</div>` +
    (list.length ? list.map(card).join("") : `<div class="empty">${t("Belum ada berkas di sini.", "No files here yet.")}</div>`) +
    `<div class="empty" style="font-size:12.5px">${t("Skrip yang bertanya y/n jalankan dari app (terminal interaktif).", "Run scripts that ask y/n from the app (interactive terminal).")}</div>`;
}

function infoCard(title, icon, tint, rows) {
  return `<div class="info"><div class="ttl"><span class="tbadge" style="width:36px;height:36px;background:${tint}29;color:${tint}">${icon}</span>${title}</div>` +
    rows.filter((r) => r[1]).map(([k, v]) => `<div class="k">${k}</div><div class="v">${esc(v)}</div>`).join("") + "</div>";
}

function system() {
  const m = S.module, synced = m[0] && m[0] === "v" + S.appVer;
  const mods = S.mods.filter((x) => !S.query || x.name.includes(S.query.toLowerCase()));
  return header(t("Sistem", "System")) +
    infoCard("Root", IC.play, C.ok, [[t("Status su", "su status"), S.sys.root ? t("Root Aktif", "Root Active") : "-"], [t("Jenis root", "Root type"), rootLabel()], [t("Versi", "Version"), S.sys.root?.[1]], ["SELinux", S.sys.selinux]]) +
    infoCard("Kernel", IC.chip, C.bolt, [["uname -r", S.sys.kernel], ["/proc/version", S.sys.procver]]) +
    infoCard(t("Modul KernelSU", "KernelSU module"), IC.chip, m[0] && m[0] !== "none" ? C.ok : C.muted, [["Paradise Driver Root", m[0] && m[0] !== "none" ? `${m[0]} (${m[2] === "1" ? t("aktif", "active") : t("nonaktif", "disabled")})` : t("belum terpasang", "not installed")],
      [t("Sinkron", "Sync"), synced ? t(`✓ Versi sama dengan app (v${S.appVer})`, `✓ Same version as the app (v${S.appVer})`) : t("⚠ Beda versi dengan app", "⚠ Version differs from the app")]]) +
    infoCard("Android", IC.term, C.cmd, [[t("Versi", "Version"), `${S.sys.android} (SDK ${S.sys.sdk})`], [t("Perangkat", "Device"), S.sys.device], ["Build", S.sys.rom]]) +
    `<h3>/proc/modules (${S.mods.length})</h3><input class="search" id="search" placeholder="${t("Cari modul", "Search modules")}" value="${esc(S.query)}">` +
    mods.map((x) => `<div class="mod"><div class="n">${esc(x.name)}</div><div class="d">${Math.round(x.size / 1024)} KB · ref ${x.ref} · ${x.state} · ${t("dipakai", "used by")}: ${esc(x.usedBy || "-")}</div></div>`).join("");
}

function render() {
  const app = document.getElementById("app"), keep = document.activeElement?.id === "search";
  app.innerHTML = S.tab === "home" ? home() : system();
  document.querySelectorAll("[data-t]").forEach((el) => { const [id, en] = el.dataset.t.split("|"); el.textContent = t(id, en); });
  document.getElementById("nav-home").classList.toggle("on", S.tab === "home");
  document.getElementById("nav-sys").classList.toggle("on", S.tab === "sys");
  const pre = document.getElementById("logpre"); if (pre) pre.scrollTop = pre.scrollHeight;
  const s = document.getElementById("search");
  if (s) { s.oninput = () => { S.query = s.value; render(); }; if (keep) { s.focus(); s.setSelectionRange(s.value.length, s.value.length); } }
}

async function openApp() {
  const r = await exec("am start -n id.alfa.paradise/.MainActivity");
  toast(r.errno === 0 ? t("Membuka Paradise Driver Loader", "Opening Paradise Driver Loader") : t("App belum terpasang", "App not installed"));
}

function copyLog() {
  const text = S.logs.map((l) => l.text).join("\n");
  navigator.clipboard?.writeText(text).then(() => toast(t("Log disalin", "Log copied")), () => toast("Copy gagal"));
}

document.addEventListener("click", (e) => {
  const el = e.target.closest("[data-run],[data-stop],[data-filter],[data-reboot],#lang");
  if (!el) return;
  if (el.id === "lang") { S.lang = S.lang === "en" ? "id" : "en"; localStorage.setItem("lang", S.lang); return loadAll(); }
  if (el.dataset.filter) { S.filter = el.dataset.filter; return render(); }
  if (el.dataset.reboot) {
    const msg = t("Driver ini tersembunyi dari /proc/modules dan tidak bisa dihentikan dengan rmmod. Restart HP sekarang?",
                  "This driver is hidden from /proc/modules and cannot be stopped with rmmod. Restart the phone now?");
    if (confirm(msg)) exec("svc power reboot || reboot");
    return;
  }
  if (S.working) return;
  const f = S.files.find((x) => x.name === (el.dataset.run || el.dataset.stop));
  if (f) (el.dataset.run ? start : stop)(f);
});
document.getElementById("nav-home").onclick = () => { S.tab = "home"; render(); };
document.getElementById("nav-sys").onclick = () => { S.tab = "sys"; render(); };
log("INFO", "WebUI Paradise Driver Root");
syncLangFromApp().then(loadAll);
