#!/system/bin/sh
# action.sh: tombol Action di manager KernelSU -> buka Paradise Driver Loader.
echo "Membuka Paradise Driver Loader…"
am start -n id.alfa.paradise/.MainActivity >/dev/null 2>&1 || echo "App belum terpasang."
