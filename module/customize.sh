# customize.sh: dijalankan manager (KernelSU/Magisk) saat modul dipasang.
SKIPUNZIP=0
. "$MODPATH/common.sh"
ui_print "- Paradise Driver Root"
set_perm_recursive "$MODPATH" 0 0 0755 0644
ui_print "- Sinkron APK Paradise Driver Loader"
sync_apk "$MODPATH"
if [ -n "$(installed_code)" ]; then
  ui_print "  APK terpasang (versionCode $(installed_code))"
  grant_su "$MODPATH" && ui_print "- Izin root untuk app: OK"
else
  ui_print "  ! APK belum terpasang, akan dicoba lagi saat boot"
fi
