#!/system/bin/sh
# Description: Skrip uji Paradise Driver Loader, bertanya y/n lalu nama (uji input terminal)
# Author: Paradise Driver Loader (uji)
printf "Lanjutkan pemasangan? [y/n] "
read jawab
case "$jawab" in
  y|Y) echo "Oke, lanjut." ;;
  *) echo "Dibatalkan pengguna."; exit 2 ;;
esac
printf "Ketik nama profil: "
read nama
echo "Profil '$nama' dipakai. Selesai."
exit 0
