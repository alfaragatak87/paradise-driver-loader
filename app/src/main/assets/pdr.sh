#!/system/bin/sh
# Paradise Driver Root (pdr.sh): backend root untuk Paradise Driver Loader.
# Dipanggil app lewat: su -c sh <filesDir>/pdr.sh <perintah> [arg...]
# Keluaran: satu record per baris, kolom dipisah TAB. Protokol lengkap: docs/backend.md
# Tidak pernah membuat subfolder atau berkas sementara di /data/local/tmp.

DIR=/data/local/tmp
T=$(printf '\t')
ESC=$(printf '\033')
WORK=${0%/*}                       # folder privat app (tempat pdr.sh berada)
[ -d "$WORK" ] || WORK=/dev
OUTF="$WORK/.pdr_out"
KO_TIMEOUT=30
SH_TIMEOUT=${PDR_SH_TIMEOUT:-60}
KSUMOD=/data/adb/modules/paradise_driver_root   # modul pendamping (opsional)
MARK=@@PDR@@                       # awalan record kontrol pada mode exec (beda dari output skrip)
HASH_MAX=16777216                  # berkas > 16 MB tidak di-hash pada scan "all"

out() { _r=$1; shift; for c in "$@"; do _r="$_r$T$c"; done; echo "$_r"; }
die() { out ERR "$1" "$2"; exit "${3:-1}"; }

safe_name() {
  case "$1" in
    ""|.|..|*/*) die FILE_IO "nama berkas tidak valid: '$1'" ;;
  esac
}

# Satu baris, tanpa TAB/CR, supaya aman dalam satu kolom.
flat() { tr '\t\r\n' '   ' | sed 's/  */ /g; s/ $//'; }

# Ambil satu field .modinfo dari .ko (modinfo toybox, fallback strings).
ko_field() {
  _v=$(modinfo -F "$1" "$2" 2>/dev/null | flat)
  [ -z "$_v" ] && _v=$(strings "$2" 2>/dev/null | grep "^$1=" | cut -d= -f2- | flat)
  echo "$_v"
}

modname_of() {
  _n=$(ko_field name "$1" | cut -d' ' -f1)
  [ -z "$_n" ] && { _n=${1##*/}; _n=${_n%.ko}; }
  echo "$_n" | tr '-' '_'
}

mod_line() { grep "^$1 " /proc/modules; }
mod_live() { mod_line "$1" | grep -q ' Live '; }

root_type() {
  if [ -x /data/adb/ksud ]; then
    _v=$(/data/adb/ksud -V 2>/dev/null | cut -d' ' -f2)
    if /data/adb/ksud --help 2>/dev/null | head -n1 | grep -qi next; then
      out ROOT kernelsu_next "$_v"
    else
      out ROOT kernelsu "$_v"
    fi
  elif [ -d /data/adb/apd ] || [ -x /data/adb/apd ]; then
    out ROOT apatch "$(cat /data/adb/ap/version 2>/dev/null)"
  elif [ -d /data/adb/magisk ] || command -v magisk >/dev/null 2>&1; then
    out ROOT magisk "$(magisk -v 2>/dev/null)"
  else
    out ROOT generic "$(su -v 2>/dev/null)"
  fi
}

cmd_info() {
  root_type
  out KERNEL "$(uname -r)"
  out PROCVER "$(cat /proc/version | flat)"
  out ANDROID "$(getprop ro.build.version.release)" "$(getprop ro.build.version.sdk)"
  out DEVICE "$(getprop ro.product.manufacturer)" "$(getprop ro.product.model)" "$(getprop ro.product.device)"
  out ROM "$(getprop ro.build.display.id)"
  out SELINUX "$(getenforce 2>/dev/null)"
  out UPTIME "$(cut -d' ' -f1 /proc/uptime | cut -d. -f1)"
}

cmd_modules() {
  while read -r n s r u st rest; do
    out MOD "$n" "$s" "$r" "$u" "$st"
  done < /proc/modules
}

# Jalur antarmuka yang ada sekarang: isi /dev (1 tingkat) dan /proc (tanpa folder proses). Dipakai app untuk
# melihat jalur baru yang dibuat driver (dibandingkan sebelum & sesudah Mulai). Output: NODE <jalur> per baris.
cmd_nodes() {
  for p in /dev/* /proc/*; do
    case "${p#/proc/}" in [0-9]*) continue ;; esac
    out NODE "$p"
  done
}

cmd_scan() {
  for f in "$DIR"/* "$DIR"/.[!.]*; do
    [ -f "$f" ] || continue
    n=${f##*/}
    case "$n" in
      *.ko|*.sh) ;;
      *) [ "$1" = all ] || continue ;;
    esac
    set -- "$1" $(stat -c '%s %Y %u' "$f")
    if [ "$2" -gt "$HASH_MAX" ]; then h=-; else h=$(sha256sum "$f" | cut -d' ' -f1); fi
    out FILE "$n" "$2" "$3" "$4" "$h"
  done
}

# Kemampuan biner .ko dari simbol/string yang dipakainya. Output: CAPS <kode...> (dipetakan ke teks oleh app).
ko_caps() {
  s=$(strings -n 4 "$1" 2>/dev/null)
  c=""
  echo "$s" | grep -qE 'access_process_vm|get_task_mm|find_get_pid|pid_task|find_vpid|mm_access' && c="$c mem"
  echo "$s" | grep -qE 'hw_breakpoint|register_user_hw_breakpoint|perf_event_create_kernel' && c="$c hwbp"
  echo "$s" | grep -qE 'register_kprobe|register_kretprobe|ftrace_set_filter|inline hook|_hook' && c="$c hook"
  echo "$s" | grep -qE 'kallsyms_lookup_name' && c="$c ksym"
  echo "$s" | grep -qE 'hide_|hidden|filldir' && c="$c hide"
  echo "$s" | grep -qE 'input_register_device|input_event|input_allocate_device|/dev/input' && c="$c input"
  echo "$s" | grep -qE 'misc_register|proc_create|anon_inode|unlocked_ioctl|_ioctl' && c="$c ioctl"
  echo "$s" | grep -qE 'cfi_bypass|__cfi_check' && c="$c cfi"
  echo "$s" | grep -qE 'cpufreq|cpu_freq' && c="$c cpu"
  echo "$s" | grep -qE 'kgsl|adreno|devfreq' && c="$c gpu"
  echo "$s" | grep -qE 'thermal' && c="$c thermal"
  echo "$s" | grep -qE 'nf_register|netfilter' && c="$c net"
  out CAPS "$(echo $c)"
}

# Kemampuan skrip .sh dari perintah yang dipakainya. Output: SHCAPS <kode...>.
sh_caps() {
  c=""
  grep -aqE 'insmod|EMBEDDED_KO|\.ko' "$1" && c="$c loadko"
  grep -aqE '(echo|printf)[^|]*>[[:space:]]*/(sys|proc)/' "$1" && c="$c sysfs"
  grep -aqE 'setprop|resetprop' "$1" && c="$c prop"
  grep -aqE '(^|[[:space:];])(pm|am|cmd package) ' "$1" && c="$c apps"
  grep -aqE 'iptables|ip6tables' "$1" && c="$c fw"
  grep -aqE 'rm -rf|dd if=' "$1" && c="$c destroy"
  grep -aqE 'curl |wget ' "$1" && c="$c netdl"
  out SHCAPS "$(echo $c)"
}

inspect_ko() {
  out KO "$(modname_of "$1")" "$(ko_field description "$1")" "$(ko_field author "$1")" \
    "$(ko_field depends "$1")" "$(ko_field vermagic "$1")" "$(ko_field license "$1")"
  out EXPORTS "$(strings "$1" 2>/dev/null | sed -n 's/^__ksymtab_//p' | sort -u | head -n 300 | tr '\n' ' ')"
  ko_caps "$1"
}

inspect_sh() {
  d=$(head -n 40 "$1" | grep -m1 -iE '^#[[:space:]]*desc(ription)?[[:space:]]*[:=]' | sed 's/^#[^:=]*[:=][[:space:]]*//' | flat)
  a=$(head -n 40 "$1" | grep -m1 -iE '^#[[:space:]]*author[[:space:]]*[:=]' | sed 's/^#[^:=]*[:=][[:space:]]*//' | flat)
  tg=$(grep -aoE '/(sys|proc|dev)/[A-Za-z0-9_./-]+' "$1" 2>/dev/null | grep -v '^/dev/null$' | sort -u | head -n 25 | tr '\n' ' ')
  emb=0; grep -aqE 'insmod|EMBEDDED_KO|\.ko' "$1" && emb=1
  out SH "$d" "$a" "$tg" "$emb" "$(wc -l < "$1")"
}

# .ko yang ditanam sebagai base64 di dalam skrip (heredoc "base64 -d <<'TANDA'"): baca nama & vermagic tanpa menjalankan skrip.
inspect_embedded() {
  tag=$(grep -a -m1 -oE "base64 -d <<-?'?[A-Za-z0-9_]+" "$1" | sed -E "s/.*<<-?'?//")
  [ -n "$tag" ] || return 0
  tmp="$WORK/.pdr_emb.ko"
  tr -d '\r' < "$1" | sed -n "/base64 -d <<.*$tag/,/^$tag\$/p" | sed '1d;$d' | base64 -d > "$tmp" 2>/dev/null
  if [ -s "$tmp" ]; then
    out EMBED "$(modname_of "$tmp")" "$(ko_field vermagic "$tmp")" "$(ko_field description "$tmp")"
    ko_caps "$tmp"
  fi
  rm -f "$tmp"
}

cmd_inspect() {
  safe_name "$1"; f="$DIR/$1"
  [ -f "$f" ] || die FILE_IO "berkas tidak ada: $f"
  case "$1" in
    *.ko) inspect_ko "$f" ;;
    *.sh) inspect_sh "$f"; inspect_embedded "$f"; sh_caps "$f" ;;
  esac
  if [ -n "$2" ] && [ -f "$2" ]; then
    out PKGHINT "$(grep -aoFf "$2" "$f" 2>/dev/null | sort -u | head -n 5 | tr '\n' ' ')"
  fi
}

cmd_put() {
  safe_name "$2"
  [ -f "$1" ] || die FILE_IO "sumber tidak ada: $1"
  cp "$1" "$DIR/$2.pdrnew" 2>"$OUTF" || die FILE_IO "cp gagal: $(flat < "$OUTF")"
  mv -f "$DIR/$2.pdrnew" "$DIR/$2" 2>"$OUTF" || die FILE_IO "mv gagal: $(flat < "$OUTF")"
  case "$2" in *.sh) chmod 755 "$DIR/$2" ;; *) chmod 644 "$DIR/$2" ;; esac
  out OK "$2" "$(sha256sum "$DIR/$2" | cut -d' ' -f1)"
}

# Klasifikasi kegagalan insmod -> lokasi error.
ko_fail() {
  _all="$1 $2"
  case "$_all" in
    *"Unknown symbol"*) _st=KERNEL_MOD ;;
    *disagrees*|*"version magic"*|*"Exec format"*|*"Invalid module format"*|*"module verification"*) _st=KERNEL_COMPAT ;;
    *"File exists"*) _st=COLLISION ;;
    *) _st=KERNEL_MOD ;;
  esac
  echo "$2" | grep -o 'Unknown symbol [A-Za-z0-9_.]*' | cut -d' ' -f3 | sort -u | while read -r s; do out USYM "$s"; done
  echo "$2" | while read -r l; do [ -n "$l" ] && out DMESG "$l"; done
  die "$_st" "insmod $3: ${1:-gagal tanpa pesan}"
}

cmd_load() {
  safe_name "$1"; f="$DIR/$1"
  [ -f "$f" ] || die FILE_IO "berkas tidak ada: $f"
  m=$(modname_of "$f")
  if mod_live "$m"; then out OK "$m" "sudah aktif"; exit 0; fi
  res=$(timeout "$KO_TIMEOUT" insmod "$f" 2>&1 | flat)
  if mod_live "$m"; then out OK "$m" "terverifikasi di /proc/modules"; exit 0; fi
  dm=$(dmesg 2>/dev/null | tail -n 60 | grep -iE "$m|Unknown symbol|disagrees|version magic|module verification|Invalid module" | tail -n 12)
  ko_fail "$res" "$dm" "$1"
}

cmd_unload() {
  m=$(echo "$1" | tr '-' '_')
  set -- $(mod_line "$m")
  [ -n "$1" ] || { out OK "$m" "sudah tidak aktif"; exit 0; }
  if [ "$4" != "-" ] && [ -n "$4" ]; then
    ub=$(echo "$4" | sed 's/,$//')
    out USEDBY "$(echo "$ub" | tr ',' ' ')"
    die KERNEL_MOD "$m masih dipakai oleh: $ub"
  fi
  res=$(timeout "$KO_TIMEOUT" rmmod "$m" 2>&1 | flat)
  if mod_line "$m" >/dev/null; then
    dmesg 2>/dev/null | tail -n 30 | grep -i "$m" | tail -n 6 | while read -r l; do out DMESG "$l"; done
    die KERNEL_MOD "rmmod $m: ${res:-modul masih ada di /proc/modules}"
  fi
  out OK "$m" "hilang dari /proc/modules"
}

cmd_run() {
  safe_name "$1"; f="$DIR/$1"
  [ -f "$f" ] || die FILE_IO "berkas tidak ada: $f"
  cut -d' ' -f1 /proc/modules | sort > "$WORK/.pdr_before"
  timeout "$SH_TIMEOUT" sh "$f" </dev/null >"$OUTF" 2>&1
  rc=$?
  sed "s/$ESC\[[0-9;?]*[A-Za-z]//g; s/$ESC//g" "$OUTF" | tr -d '\r' | tail -n 200 | while read -r l; do
    [ -n "$l" ] && out OUT "$l"
  done
  rm -f "$OUTF"
  cut -d' ' -f1 /proc/modules | sort > "$WORK/.pdr_after"
  # Satu grep per arah (dulu satu grep per modul: ~500 proses, 15+ detik).
  grep -vxFf "$WORK/.pdr_before" "$WORK/.pdr_after" | while read -r n; do out NEWMOD "$n"; done
  grep -vxFf "$WORK/.pdr_after" "$WORK/.pdr_before" | while read -r n; do out GONEMOD "$n"; done
  rm -f "$WORK/.pdr_before" "$WORK/.pdr_after"
  out RC "$rc"
  [ "$rc" = 124 ] && die SCRIPT_EXEC "timeout ${SH_TIMEOUT} detik: sh $1" "$rc"
  [ "$rc" = 0 ] || die SCRIPT_EXEC "sh $1 keluar dengan kode $rc" "$rc"
  out OK "$1" "exit code 0"
}

# Mode interaktif: stdin tetap tersambung ke app (untuk jawab y/n dll), output dialirkan langsung.
# Record kontrol diawali "@@PDR@@<TAB>" supaya tidak tercampur output skrip.
mout() { out "$MARK" "$@"; }

cmd_exec() {
  case "$1" in ""|.|..|*/*) mout ERR FILE_IO "nama berkas tidak valid: '$1'"; exit 1 ;; esac
  f="$DIR/$1"
  [ -f "$f" ] || { mout ERR FILE_IO "berkas tidak ada: $f"; exit 1; }
  cut -d' ' -f1 /proc/modules | sort > "$WORK/.pdr_before"
  exec 3<&0                        # mksh memutus stdin job "&" kecuali lewat fd lain
  sh "$f" <&3 2>&1 &
  cpid=$!
  mout PID "$cpid"
  wait "$cpid"
  rc=$?
  cut -d' ' -f1 /proc/modules | sort > "$WORK/.pdr_after"
  grep -vxFf "$WORK/.pdr_before" "$WORK/.pdr_after" | while read -r n; do mout NEWMOD "$n"; done
  grep -vxFf "$WORK/.pdr_after" "$WORK/.pdr_before" | while read -r n; do mout GONEMOD "$n"; done
  rm -f "$WORK/.pdr_before" "$WORK/.pdr_after"
  mout RC "$rc"
  if [ "$rc" = 0 ]; then mout OK "$1" "exit code 0"; else mout ERR SCRIPT_EXEC "sh $1 keluar dengan kode $rc"; fi
}

# Hentikan skrip mode exec beserta anak prosesnya.
cmd_stop() {
  case "$1" in ""|*[!0-9]*) die SCRIPT_EXEC "pid tidak valid: $1" ;; esac
  pkill -TERM -P "$1" 2>/dev/null; kill -TERM "$1" 2>/dev/null
  sleep 1
  pkill -KILL -P "$1" 2>/dev/null; kill -KILL "$1" 2>/dev/null
  out OK "$1" "dihentikan"
}

# Status modul KernelSU/Magisk pendamping: KSUMOD <versi> <versionCode> <aktif 1/0>, atau KSUMOD none.
cmd_ksumod() {
  if [ -f "$KSUMOD/module.prop" ]; then
    v=$(grep '^version=' "$KSUMOD/module.prop" | cut -d= -f2)
    c=$(grep '^versionCode=' "$KSUMOD/module.prop" | cut -d= -f2)
    on=1; [ -f "$KSUMOD/disable" ] && on=0
    [ -f "$KSUMOD/remove" ] && on=0
    out KSUMOD "$v" "$c" "$on"
  else
    out KSUMOD none
  fi
}

# Tulis status app ke deskripsi modul (tampil di tab Modul manager). $1 = teks.
cmd_modsync() {
  if [ -f "$KSUMOD/module.prop" ]; then
    d=$(echo "$1" | tr -d '|&\\\n' | cut -c1-200)
    grep -qxF "description=$d" "$KSUMOD/module.prop" || sed -i "s|^description=.*|description=$d|" "$KSUMOD/module.prop"
  fi
  cmd_ksumod
}

# Pasang APK pembaruan app (dari cache app) lewat pm, lalu buka app lagi. Jalan di latar belakang
# karena proses app ikut ditutup saat dirinya sendiri diperbarui. $1 = path APK.
cmd_apkinstall() {
  [ -f "$1" ] || die FILE_IO "apk tidak ada: $1"
  out OK "$1" "memasang"
  (
    pm install -r -S "$(stat -c %s "$1")" < "$1" > "$WORK/.pdr_install.log" 2>&1
    rm -f "$1"
    am start -n id.alfa.paradise/.MainActivity >/dev/null 2>&1
  ) </dev/null >/dev/null 2>&1 &
}

# Unduh URL ke berkas lewat curl sebagai root (cadangan bila jaringan app diblokir ROM). $1 = url, $2 = tujuan.
cmd_fetch() {
  command -v curl >/dev/null 2>&1 || die FILE_IO "curl tidak ada"
  curl -sSL --max-time 300 -A ParadiseDriverLoader -o "$2.part" "$1" 2>"$OUTF" || die FILE_IO "curl: $(flat < "$OUTF")"
  mv -f "$2.part" "$2" && chmod 644 "$2"
  rm -f "$OUTF"
  out OK "$2" "$(stat -c %s "$2")"
}

# Pasang zip modul lewat manager root yang ada (KernelSU/KernelSU Next, Magisk, APatch). $1 = path zip.
cmd_modinstall() {
  [ -f "$1" ] || die FILE_IO "zip modul tidak ada: $1"
  if [ -x /data/adb/ksud ]; then
    /data/adb/ksud module install "$1" > "$OUTF" 2>&1; rc=$?
  elif command -v magisk >/dev/null 2>&1; then
    magisk --install-module "$1" > "$OUTF" 2>&1; rc=$?
  elif [ -x /data/adb/apd ]; then
    /data/adb/apd module install "$1" > "$OUTF" 2>&1; rc=$?
  else
    die ROOT_SU "manager root tidak dikenali (butuh KernelSU, Magisk, atau APatch)"
  fi
  grep -vE 'inflating:|^Archive:' "$OUTF" | tail -n 12 | while read -r l; do [ -n "$l" ] && out OUT "$l"; done
  rm -f "$OUTF" "$1"
  [ "$rc" = 0 ] || die FILE_IO "pasang modul gagal (kode $rc)"
  out OK modul "terpasang, restart untuk mengaktifkan"
}

cmd_rm() {
  safe_name "$1"; f="$DIR/$1"
  [ -e "$f" ] || { out OK "$1" "sudah tidak ada"; exit 0; }
  rm -f "$f" 2>"$OUTF"
  [ -e "$f" ] && die FILE_IO "rm gagal: $(flat < "$OUTF")"
  rm -f "$OUTF"
  out OK "$1" "dihapus"
}

case "$1" in
  info) cmd_info ;;
  modules) cmd_modules ;;
  nodes) cmd_nodes ;;
  scan) cmd_scan "$2" ;;
  inspect) cmd_inspect "$2" "$3" ;;
  put) cmd_put "$2" "$3" ;;
  load) cmd_load "$2" ;;
  unload) cmd_unload "$2" ;;
  run) cmd_run "$2" ;;
  exec) cmd_exec "$2" ;;
  stop) cmd_stop "$2" ;;
  ksumod) cmd_ksumod ;;
  apkinstall) cmd_apkinstall "$2" ;;
  fetch) cmd_fetch "$2" "$3" ;;
  modinstall) cmd_modinstall "$2" ;;
  modsync) cmd_modsync "$2" ;;
  rm) cmd_rm "$2" ;;
  *) die ROOT_SU "perintah tidak dikenal: $1" 2 ;;
esac
