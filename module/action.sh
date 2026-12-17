#!/system/bin/sh
# action.sh: tombol "Aksi" di manager KernelSU: tampilkan status singkat lalu buka Paradise Driver Loader.
MODDIR=${0%/*}
echo "== Paradise Driver Root =="
sh "$MODDIR/pdr.sh" info | grep -E '^(ROOT|KERNEL|ANDROID)' | tr '\t' ' '
echo "Modul: $(grep '^version=' "$MODDIR/module.prop" | cut -d= -f2)"
ver=$(dumpsys package id.alfa.paradise 2>/dev/null | grep -m1 versionName | cut -d= -f2)
echo "APK  : ${ver:-belum terpasang}"
echo ""
if am start -n id.alfa.paradise/.MainActivity >/dev/null 2>&1; then
  echo "Membuka Paradise Driver Loader…"
else
  echo "App belum terpasang. Pasang ulang modul ini."
fi
