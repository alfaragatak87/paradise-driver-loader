# Paradise Driver Loader

Pemuat driver kernel (`.ko`) dan skrip (`.sh`) dari `/data/local/tmp` untuk HP root.
Backend root: **Paradise Driver Root** (`pdr.sh`).

## Fitur
- Cek izin `su` dengan timeout + tombol "Cek Ulang / Minta Izin Root"; deteksi KernelSU / KernelSU Next / Magisk / APatch / generik.
- Scan dinamis `/data/local/tmp` (otomatis saat app dibuka kembali, atau ikon Sync) dengan status BARU / DIGANTI / TIDAK BERUBAH / DIHAPUS dari `state.json` (SHA-256).
- Auto-inspector: modinfo `.ko` (description, author, depends, vermagic, ekspor simbol), header & path target `.sh`, asal berkas (UID → paket), jejak nama paket.
- Pasang/Lepas terverifikasi, Pasang/Lepas Berurutan (depends, Unknown symbol, Used by), banner konflik saat upload.
- Kotak log terminal dengan Clear & Copy; tab Sistem berisi info root, kernel, Android, dan `/proc/modules`.

## Menjalankan
1. Build: lihat `AGENTS.md` bagian Perintah. APK: `app/build/outputs/apk/debug/app-debug.apk` (salinan di `releases/android/`).
2. Pasang ke HP, buka manager KernelSU Next → Superuser → izinkan **Paradise Driver Loader**.
3. Buka app → tekan "Cek Ulang / Minta Izin Root" bila status belum hijau.

Panduan uji: `uji/cara-uji.md`. Arsitektur: `docs/arsitektur.md`.
