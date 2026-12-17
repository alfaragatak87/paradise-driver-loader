#!/system/bin/sh
# Description: Skrip uji Paradise Driver Loader, selalu sukses
# Author: Paradise Driver Loader (uji)
# Membaca governor GPU (kgsl) tanpa mengubah apa pun.
echo "governor GPU: $(cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null)"
printf '\033[32mwarna ANSI harus dibersihkan\033[0m\n'
exit 0
