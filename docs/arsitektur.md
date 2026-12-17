# Arsitektur

```
UI (Compose)  HomeScreen / SystemScreen / parts
   │  StateFlow<UiState>
MainViewModel ── antrean tugas (Mutex) ── LogBus
   │
   ├─ RootDetector  (su -c "id -u", timeout 5 dtk)
   ├─ DriverRepo    (scan + modules + status dari StateStore)
   ├─ Inspector     (parse inspect, tebak kegunaan, vermagic, asal)
   ├─ Installer     (load/run/unload/rm + berurutan, Deps)
   └─ Uploader      (SAF → cache → cek tabrakan → put)
          │
       Backend ── su -c sh <filesDir>/pdr.sh <perintah>   (Paradise Driver Root)
```

## Keputusan
- **su manual + satu skrip** (bukan libsu): tanpa dependensi pihak ketiga, skrip bisa diuji langsung dari adb/Termux.
- **state.json di folder privat app**: tidak ikut ter-scan, tidak terhapus lewat MT Manager. Sinkron lewat SHA-256.
- **Status BARU/DIGANTI** bertahan sampai berkas "dikenal": dibuka di Bottom Sheet atau dipasang/dilepas.
- **Vermagic**: kernel memakai `CONFIG_MODVERSIONS=y`, jadi kernel hanya membandingkan flag vermagic (bukan versi);
  versi beda + flag sama = "COMPATIBLE" (CRC simbol yang menentukan). Contoh: modul vendor ber-vermagic `5.15.41` tetap dimuat di kernel `5.15.178`.
- **Paradise Kernel**: terdeteksi bila `/proc/version` atau `uname -r` mengandung "paradise". HP saat ini memakai GKI stok.
- **Pasang ≠ Mulai** (permintaan pengguna 17 Des): upload hanya menyimpan berkas; driver jalan setelah tombol Mulai. Pengecualian: Ganti/Timpa driver yang tadinya aktif dijalankan lagi.
- **Hentikan sukses** dicatat `[INFO] ✓` (bukan `[SUCCESS]`), karena `[SUCCESS]` khusus untuk driver yang terverifikasi aktif.
- **Proses per kartu**: aksi tetap dijalankan satu per satu (Mutex), tapi UI hanya menandai kartu yang sedang diproses (`working`) dan yang antre (`queued`), bukan menonaktifkan semua tombol.
