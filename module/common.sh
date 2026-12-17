# common.sh: fungsi bersama modul Paradise Driver Root (dipanggil customize.sh, service.sh).
PKG=id.alfa.paradise

# Versi APK terpasang (versionCode), kosong bila belum terpasang.
installed_code() {
  dumpsys package "$PKG" 2>/dev/null | grep -m1 'versionCode=' | sed 's/.*versionCode=\([0-9]*\).*/\1/'
}

# Pasang/perbarui APK dari modul bila belum ada atau versinya lebih lama. $1 = folder modul.
sync_apk() {
  apk="$1/paradise.apk"; want=$(cat "$1/apk.code" 2>/dev/null)
  [ -f "$apk" ] && [ -n "$want" ] || return 0
  have=$(installed_code)
  if [ -n "$have" ] && [ "$have" -ge "$want" ]; then return 0; fi
  # Dialirkan lewat stdin supaya system_server tidak perlu membaca /data/adb langsung.
  pm install -r -S "$(stat -c %s "$apk")" < "$apk" >/dev/null 2>&1
}

# Beri izin su ke app di KernelSU (profil sama seperti app root lain). Lewati bila sudah diizinkan.
grant_su() {
  KSUD=/data/adb/ksud
  [ -x "$KSUD" ] || return 0
  uid=$(dumpsys package "$PKG" 2>/dev/null | grep -m1 'appId=' | sed 's/.*appId=\([0-9]*\).*/\1/')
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
