# Paradise Driver Loader

Pemuat driver kernel (`.ko`) dan skrip (`.sh`) dari `/data/local/tmp` untuk HP root.
Backend root: **Paradise Driver Root** (`pdr.sh`).

## Fitur
- Cek izin `su` dengan timeout + tombol "Cek Ulang / Minta Izin Root"; deteksi KernelSU / KernelSU Next / Magisk / APatch / generik.
- Scan dinamis `/data/local/tmp` (otomatis saat app dibuka kembali, atau ikon Sync) dengan status BARU / DIGANTI / TIDAK BERUBAH / DIHAPUS dari `state.json` (SHA-256).
- Auto-inspector: modinfo `.ko` (description, author, depends, vermagic, ekspor simbol), header & path target `.sh`, asal berkas (UID → paket), jejak nama paket.
- Alur 3 kata: **Pasang** = simpan berkas ke HP (belum jalan), **Mulai** = jalankan (insmod / skrip), **Hentikan** = matikan (rmmod), berkas tetap ada.
- Mulai/Hentikan terverifikasi, Mulai/Hentikan Berurutan (depends, Unknown symbol, Used by), banner konflik saat upload.
- Saat satu driver diproses, hanya kartunya yang menampilkan "Proses…"; tombol lain yang ditekan masuk "Antre…".
- Kotak log terminal dengan Perbesar, Clear & Copy; notifikasi singkat ✓/✗ untuk tiap hasil Mulai/Hentikan.
- Membuang berkas hanya lewat Hapus di detail (dengan konfirmasi). Ketuk kartu untuk info lengkap.
- Tampilan: kartu status besar, panduan 3 langkah (bisa ditutup), filter Semua/Aktif/.ko/.sh, ikon jenis berkas, penjelasan status dalam bahasa sehari-hari.
- Tab Sistem: info root, kernel, Android, dan `/proc/modules` yang bisa dicari.
- Ikon app: chip putih + petir kuning di latar ungu (adaptive + ikon bertema Android 13+).

## Menjalankan
1. Build (JDK 17+, Android SDK 36): `./gradlew assembleDebug`. APK: `app/build/outputs/apk/debug/app-debug.apk`.
   Atau unduh APK jadi di halaman [Releases](https://github.com/alfaragatak87/paradise-driver-loader/releases).
2. Pasang ke HP (`adb install -r app-debug.apk`), buka manager KernelSU Next → Superuser → izinkan **Paradise Driver Loader**.
3. Buka app → tekan "Cek Ulang / Minta Izin Root" bila status belum hijau.

Panduan uji: `uji/cara-uji.md`. Arsitektur: `docs/arsitektur.md`.
