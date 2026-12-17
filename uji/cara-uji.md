# Cara uji di HP

Berkas uji di `/data/local/tmp`:
- `ok.sh` (exit 0, baca governor GPU) → harus `[SUCCESS]`.
- `gagal.sh` (exit 3) → harus `[FAILED] SCRIPT_EXEC`.
- `tanya.sh` → tanya `[y/n]` lalu nama: jawab lewat chip **y** dan kolom input → `[SUCCESS]`; tekan **Hentikan** di kartu saat menunggu → `■ dihentikan`, proses hilang.
- `lambat.sh` (sleep 4) → tekan Mulai lalu langsung Mulai di `ok.sh`: kartu lambat "Proses…", ok "Antre…", kartu lain tetap normal.
- `mmrm_test_module.ko`: salin dari `/vendor_dlkm/lib/modules/` (modul vendor bertanda tangan; device-tree tidak punya
  node `qcom,msm-mmrm-test`, jadi probe tidak jalan dan aman dimuat/dilepas) → Mulai `[SUCCESS]`, Hentikan `[INFO] ✓`, berkas tetap ada.
- `palsu.ko` (berkas teks) → `[FAILED] KERNEL_COMPAT` (Exec format error).

```
adb push uji/ok.sh uji/gagal.sh uji/lambat.sh uji/tanya.sh /data/local/tmp/
adb shell su -c "cp /vendor_dlkm/lib/modules/mmrm_test_module.ko /data/local/tmp/"
adb shell su -c "echo bukan-elf > /data/local/tmp/palsu.ko"
```
Jangan menjalankan `5.15.ko.sh` / `5.15.sh` (skrip pihak ketiga) saat uji.
