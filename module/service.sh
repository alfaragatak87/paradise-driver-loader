#!/system/bin/sh
# service.sh: tiap boot, setelah sistem siap: sinkron APK, izin root, dan deskripsi modul.
MODDIR=${0%/*}
. "$MODDIR/common.sh"
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 5; done
sleep 10
sync_apk "$MODDIR"
grant_su "$MODDIR"
ver=$(grep '^version=' "$MODDIR/module.prop" | cut -d= -f2)
if [ -n "$(installed_code)" ]; then
  set_desc "$MODDIR" "APK $ver terpasang · buka app untuk Mulai/Berhenti driver (status diperbarui oleh app)."
else
  set_desc "$MODDIR" "⚠ APK belum terpasang. Pasang ulang modul ini."
fi
