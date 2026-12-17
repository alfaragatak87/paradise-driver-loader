# Arsitektur

```
UI (Compose)  HomeScreen / SystemScreen / parts
   │  StateFlow<UiState>
Engine (satu per proses, di ParadiseApp) ── antrean tugas (Mutex) ── LogBus (disimpan ke log.txt)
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
- **Engine bukan ViewModel**: dibuat sekali di `ParadiseApp`, jadi state, log, dan skrip yang jalan tidak hilang saat layar ditutup/dibuka lagi.
- **ScriptService** (foreground service, tipe `specialUse`) hanya aktif selama skrip `.sh` jalan, supaya proses app tidak dimatikan saat di-swipe dari Recent. BACK hanya memindah app ke latar belakang.
- **Dua bahasa** lewat `t("indo", "english")` (`ui/Lang.kt`), bukan resource Android: ganti bahasa langsung tanpa restart. Pesan dari `pdr.sh` tetap bahasa Indonesia.
- **Status modul paradise**: dari `/proc/modules`, log kernel (`[paradise]`), atau catatan app bahwa skrip yang menanam modul `paradise` sukses dijalankan sejak boot terakhir (modul ini menyembunyikan diri dari `/proc/modules`).
- **su manual + satu skrip** (bukan libsu): tanpa dependensi pihak ketiga, skrip bisa diuji langsung dari adb/Termux.
- **state.json di folder privat app**: tidak ikut ter-scan, tidak terhapus lewat MT Manager. Sinkron lewat SHA-256.
- **Status BARU/DIGANTI** bertahan sampai berkas "dikenal": dibuka di Bottom Sheet atau dipasang/dilepas.
- **Vermagic**: kernel memakai `CONFIG_MODVERSIONS=y`, jadi kernel hanya membandingkan flag vermagic (bukan versi);
  versi beda + flag sama = "COMPATIBLE" (CRC simbol yang menentukan). Contoh: modul vendor ber-vermagic `5.15.41` tetap dimuat di kernel `5.15.178`.
- **Paradise Kernel**: terdeteksi bila `/proc/version` atau `uname -r` mengandung "paradise". HP saat ini memakai GKI stok.
- **Pasang ≠ Mulai** (permintaan pengguna 17 Des): upload hanya menyimpan berkas; driver jalan setelah tombol Mulai. Pengecualian: Ganti/Timpa driver yang tadinya aktif dijalankan lagi.
- **Hentikan sukses** dicatat `[INFO] ✓` (bukan `[SUCCESS]`), karena `[SUCCESS]` khusus untuk driver yang terverifikasi aktif.
- **Proses per kartu**: aksi tetap dijalankan satu per satu (Mutex), tapi UI hanya menandai kartu yang sedang diproses (`working`) dan yang antre (`queued`), bukan menonaktifkan semua tombol.
