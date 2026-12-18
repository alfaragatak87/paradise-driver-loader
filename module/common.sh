# common.sh: fungsi bersama modul Paradise Driver Root (dipanggil customize.sh, service.sh).
PKG=id.alfa.paradise

# Versi APK terpasang (versionCode), kosong bila belum terpasang.
installed_code() {
  dumpsys package "$PKG" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/'
}

# uid (appId) app, kosong bila belum terpasang.
app_uid() {
  dumpsys package "$PKG" 2>/dev/null | grep -m1 'appId=' | sed 's/.*appId=\([0-9]*\).*/\1/'
}

# Pasang APK. APK dan log ditaruh sementara di /data/local/tmp: system_server tidak boleh membaca/menulis
# /data/adb, dan berkas di sana membuat pm gagal ("Failed transaction"). $1 = apk, $2 = salinan log.
pm_stream() {
  tmp=/data/local/tmp/.paradise-install.apk; out=/data/local/tmp/.paradise-install.log
  cp "$1" "$tmp" && chmod 644 "$tmp" && chcon u:object_r:shell_data_file:s0 "$tmp" 2>/dev/null
  pm install -r "$tmp" > "$out" 2>&1; rc=$?
  cp "$out" "$2" 2>/dev/null; rm -f "$tmp" "$out"
  return $rc
}

# Pasang/perbarui APK dari modul bila belum ada atau versinya lebih lama. $1 = folder modul.
# Bila tanda tangan beda (v1.8 ke bawah ditandatangani kunci debug), state.json disimpan, app dipasang ulang,
# lalu state dikembalikan. Driver di /data/local/tmp tidak tersentuh.
sync_apk() {
  apk="$1/paradise.apk"; want=$(cat "$1/apk.code" 2>/dev/null); log="$1/.install.log"
  [ -f "$apk" ] && [ -n "$want" ] || return 0
  have=$(installed_code)
  if [ -n "$have" ] && [ "$have" -ge "$want" ]; then return 0; fi
  pm_stream "$apk" "$log" && return 0
  grep -q INSTALL_FAILED_UPDATE_INCOMPATIBLE "$log" || return 1
  d="/data/data/$PKG/files"; bak="$1/.state.bak"
  cp "$d/state.json" "$bak" 2>/dev/null
  pm uninstall "$PKG" >/dev/null 2>&1
  pm_stream "$apk" "$log" || return 1
  [ -f "$bak" ] || return 0
  uid=$(app_uid)
  mkdir -p "$d" && cp "$bak" "$d/state.json" && chown -R "$uid:$uid" "$d" && restorecon -R "$d"
  rm -f "$bak"
}

# Beri izin su ke app di KernelSU (profil sama seperti app root lain). Lewati bila sudah diizinkan.
grant_su() {
  KSUD=/data/adb/ksud
  [ -x "$KSUD" ] || return 0
  uid=$(app_uid)
  [ -n "$uid" ] || return 0
  "$KSUD" profile get "$PKG" 2>/dev/null | grep -q '"allow_su": true' && return 0
  tmp="$1/.profile.json"
  cat > "$tmp" <<JSON
{"key":"$PKG","uid":$uid,"stored":true,"allow_su":true,"root":{"use_default":true,"uid":0,"gid":0,"groups":[],"capabilities":[],"selinux_domain":"u:r:ksu:s0","namespace":"inherited","flags":["NO_NEW_PRIVS"]}}
JSON
  "$KSUD" profile set "$tmp" >/dev/null 2>&1
  rm -f "$tmp"
}

# Tulis ulang baris description di module.prop. $1 = folder modul, $2 = teks.
set_desc() {
  sed -i "s|^description=.*|description=$2|" "$1/module.prop"
}
