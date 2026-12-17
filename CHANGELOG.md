# Changelog

## v1.3
- Pemberitahuan pembaruan: app mengecek rilis terbaru di GitHub, lalu **Unduh & Pasang** langsung dari app (lewat root) atau buka halaman rilis.
- Modul KernelSU/Magisk memakai `updateJson`: manager menampilkan pembaruan modul dan bisa memasangnya dari GitHub.
- WebUI modul (tombol **Buka**) dengan tampilan & fungsi sama seperti app: status, log, Mulai/Berhenti driver, tab Sistem, dua bahasa.
- Banner kartu modul & ikon WebUI baru; tombol **Aksi** menampilkan status lalu membuka app.
- "Driver Aktif" ikut menghitung driver yang berjalan tapi tersembunyi dari `/proc/modules`; tombol **Restart** (dengan konfirmasi) untuk menghentikannya.

## v1.2
- Modul KernelSU "Paradise Driver Root" yang sinkron dengan APK (versi sama, memasang/memperbarui APK, izin root otomatis, deskripsi diperbarui app).
- Status modul di tab Sistem.

## v1.1
- Dua bahasa (sakelar bendera 🇮🇩/🇬🇧), tombol hijau/merah, geser untuk refresh, tampilan & posisi gulir diingat.
- Terminal interaktif (jawab y/n), foreground service saat skrip jalan, status modul paradise.

## v1.0
- Rilis pertama: Pasang → Mulai → Berhenti driver `.ko`/`.sh`, auto-inspector, state.json, log terminal, tab Sistem.
