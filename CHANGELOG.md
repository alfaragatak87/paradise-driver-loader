# Changelog

## v2.1
- **Berjalan di latar belakang** (tab Sistem):
  - Sakelar **Tetap aktif di latar**: foreground service dengan notifikasi kecil yang menjaga PDL hidup saat di-minimize atau app lain dibuka. Status driver disinkronkan dengan kernel tiap 30 detik, jadi jembatan dan broadcast tetap segar. Kalau Android menutupnya, PDL hidup lagi sendiri, dan menyala lagi setelah HP restart.
  - Tombol **Izinkan** untuk optimasi baterai: membuka dialog sistem "Izinkan aplikasi selalu berjalan di latar belakang?", lalu kembali ke PDL.

## v2.0
- **Cek kernel lebih akurat di dialog zip.** Cocok-tidaknya kini dibaca dari `vermagic` di dalam isi `.ko` (juga `.ko` yang tertanam base64 di `.sh`), bukan dari nama berkas. Contoh: `driver-6.1.ko` yang isinya untuk 5.15 tetap **DISARANKAN** di kernel 5.15. Nama berkas hanya dipakai bila isinya tidak terbaca (zip terkunci / tanpa vermagic).
- **Jalur antarmuka driver tercatat.** Saat driver dimulai, PDL membandingkan isi `/dev` dan `/proc` sebelum dan sesudahnya. Jalur baru tampil di detail driver ("Jalur antarmuka") dan di kartu ("· 1 jalur"), dan hanya yang masih ada yang ditampilkan.
- **Jembatan untuk app lain** (`content://id.alfa.paradise.bridge`). App yang diberi izin `DRIVER_STATUS` oleh pengguna bisa membaca driver yang berjalan, vermagic, dan jalurnya, dibaca langsung dari kernel saat ditanya. Ada juga kabar perubahan lewat ContentObserver dan broadcast `DRIVERS_CHANGED`. Hanya baca: app lain tidak bisa menjalankan atau menghentikan driver. Panduan: `docs/bridge.md`.

## v1.9
- **APK rilis bertanda tangan tetap.** Sebelumnya APK ditandatangani kunci debug. Mulai v1.9 memakai kunci rilis, jadi pembaruan berikutnya aman walau dibangun di komputer lain.
- **Pindah dari v1.8 ke bawah:** Android menolak memperbarui karena tanda tangannya beda. Cara termudah: perbarui **modul Paradise Driver Root** ke v1.9 (KernelSU/Magisk → Modul → Perbarui, atau pasang zip-nya). Modul otomatis memasang ulang app, mengembalikan daftar driver (state.json), dan memberi izin root lagi. Cara manual: uninstall app lama lalu pasang APK v1.9. Berkas driver di `/data/local/tmp` tidak terhapus.
- Kartu driver lebih rapi: nama + label **⚠ RISIKO**, baris status (BERJALAN/DIJALANKAN + jam), dan baris kegunaan.

## v1.8
- Dialog zip lebih rapi: driver yang cocok di urutan teratas dengan badge **DISARANKAN**, keterangan satu baris (ukuran · kernel · akan ditimpa), garis pemisah antar item.

## v1.7
- **Rekomendasi driver cocok**: di dialog zip, berkas yang versinya sama dengan kernel HP (mis. `5.15.ko.sh` di kernel 5.15) ditandai **✓ Disarankan / Recommended** dan otomatis dicentang; versi lain diberi keterangan "kernel lain".

## v1.6
- **Zip berpassword**: zip terkunci (ZipCrypto, mis. dari WinRAR/7-Zip/ZArchiver) kini bisa dibuka. Isinya tetap ditampilkan, isi password, lalu Pasang. Password salah ditolak (cek CRC) dan dialog tetap terbuka untuk mencoba lagi. Enkripsi AES belum didukung.

## v1.5
- **Upload .zip**: app membaca isi zip lalu menampilkan daftar `.ko` / `.sh` untuk dicentang (yang sudah ada diberi tanda "akan ditimpa"). Zip yang berisi `module.prop` bisa langsung **dipasang sebagai modul root**. Zip berpassword ditolak dengan pesan jelas.
- **Jalankan ulang** driver yang masih berjalan tersembunyi: tombol ▶ hijau di samping **Restart**, dengan peringatan bisa termuat dobel.
- Upload selain `.ko` / `.sh` / `.zip` ditolak (mencegah salah pilih berkas).

## v1.4
- **Kegunaan driver**: analisis isi `.ko` / `.sh` (simbol & perintah) → daftar "Yang bisa dilakukan" + tingkat risiko di detail driver; label "⚠ risiko tinggi" di kartu.
- **Driver berjalan** umum (bukan khusus satu modul): semua driver aktif, termasuk yang tersembunyi.
- **Pasang modul root otomatis** dari app (KernelSU / Magisk / APatch) + tawaran restart.
- **Panduan izin superuser**: deteksi manager root tanpa su ("Terdeteksi KernelSU · belum diizinkan" / "HP belum di-root") + tombol buka manager.
- Tab **Sistem** baru: satu kartu ringkasan + detail kernel & daftar modul yang bisa dibuka-tutup.
- Dasbor lebih rapi: versi di samping judul, titik status berdenyut, animasi kartu/daftar/tombol.
- Pembaruan tetap jalan walau jaringan app diblokir ROM (unduh lewat root).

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
