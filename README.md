# Paradise Driver Loader

**Aplikasi Android untuk memasang, menjalankan, dan mematikan driver kernel (`.ko`) dan skrip (`.sh`) di HP yang sudah di-root, tanpa perlu mengetik perintah di terminal.**

Biasanya untuk memuat driver kernel kamu harus membuka Termux/adb lalu mengetik `su`, `insmod`, `rmmod`, dan membaca `dmesg` sendiri.
Paradise Driver Loader menggantinya dengan tombol: **Pasang → Mulai → Berhenti**. App juga memeriksa apakah driver benar-benar aktif, lalu menjelaskan kalau gagal dan di tahap mana gagalnya.

<p align="center">
  <img src="docs/img/beranda.jpg" width="250" alt="Beranda">
  <img src="docs/img/detail.jpg" width="250" alt="Detail driver">
  <img src="docs/img/aktif.jpg" width="250" alt="Driver aktif">
</p>

> ⚠️ **Hanya untuk HP yang sudah di-root** (KernelSU, KernelSU Next, Magisk, atau APatch).
> Memuat driver kernel yang salah bisa membuat HP restart sendiri. Pakai hanya driver yang kamu percaya dan memang dibuat untuk kernel HP-mu. Risiko ditanggung sendiri.

---

## Fitur

- **Cek root otomatis**: tahu apakah izin `su` diberikan, ditolak, atau HP tidak di-root, dan mengenali jenis root-nya.
- **Pasang**: simpan driver `.ko` / skrip `.sh` ke HP lewat tombol Upload. Driver belum jalan.
- **Mulai / Berhenti**: jalankan atau matikan driver kapan saja. Tombol Mulai berwarna hijau, Berhenti merah. Berkasnya tetap tersimpan.
- **Hasil yang jujur**: `[SUCCESS]` hijau hanya muncul kalau driver benar-benar terlihat aktif di `/proc/modules` (untuk `.ko`) atau skrip selesai dengan exit code 0. Kalau gagal, muncul `[FAILED]` merah beserta lokasi errornya, misalnya `KERNEL_COMPAT` untuk driver yang tidak cocok dengan kernel.
- **Info driver**: ketuk kartu untuk melihat kegunaan, pembuat, dependensi, kecocokan dengan kernel, dan asal berkas.
- **Selalu sinkron**: berkas yang ditambah, ditimpa, atau dihapus dari luar (misalnya lewat MT Manager) langsung terdeteksi lewat SHA-256.
- **Driver yang saling bergantung**: bisa dijalankan atau dimatikan berurutan (dependency dulu).
- **Terminal interaktif**: output skrip tampil langsung. Kalau skrip bertanya (misalnya `Lanjut? [y/n]`), jawab lewat kolom di kotak log atau tombol cepat **y / n / Enter**. Skrip yang sedang jalan bisa dihentikan dengan tombol merah **■ Berhenti** di kartunya atau **Stop**.
- **Konflik berkas**: kalau nama berkas sudah ada, kamu bisa memilih Ganti/Timpa, Hapus File Lama, atau Batal.
- **Dua bahasa**: geser atau ketuk sakelar bendera 🇮🇩 / 🇬🇧 di kanan atas untuk ganti Indonesia ↔ English.
- **Geser ke bawah untuk refresh** di Beranda maupun Sistem.
- **Tampilan tetap**: log, tab, filter, dan posisi gulir tetap sama saat app ditutup lalu dibuka lagi. Selama skrip jalan, ada notifikasi dan skripnya tetap hidup walau app di-swipe dari Recent.
- **Tab Sistem**: info root, kernel, versi Android, dan daftar modul kernel yang sedang aktif (bisa dicari).

## Syarat

| | |
|---|---|
| Android | 12 atau lebih baru (minSdk 31) |
| Root | KernelSU / KernelSU Next / Magisk / APatch |
| Driver | `.ko` yang dibuat untuk kernel HP-mu, atau skrip `.sh` |

## Cara install

1. Buka halaman **[Releases](https://github.com/alfaragatak87/paradise-driver-loader/releases/latest)** lalu unduh `paradise-driver-loader-debug.apk`.
2. Buka berkas APK di HP. Kalau diminta, izinkan *Instal aplikasi tidak dikenal* untuk browser atau file manager-mu.
3. Beri izin root:
   - **KernelSU / KernelSU Next**: buka manager → tab **Superuser** → aktifkan **Paradise Driver Loader**.
   - **Magisk / APatch**: buka app, lalu tekan **Izinkan** saat muncul permintaan root.
4. Buka app. Kalau kartu status sudah hijau bertuliskan **Siap dipakai**, app siap dipakai. Kalau belum, tekan **Cek Ulang / Minta Izin Root**.

Lewat komputer (adb): `adb install -r paradise-driver-loader-debug.apk`

### Atau lewat modul KernelSU / Magisk (opsional)
Unduh `paradise-driver-root-v<versi>.zip` dari Releases, lalu pasang di manager (tab **Modul** → **Install from storage**). Modul ini:
- muncul di tab Modul dengan versi yang sama dengan APK, dan deskripsinya diperbarui oleh app (jumlah driver aktif, dll.);
- memasang/memperbarui APK otomatis (saat dipasang dan tiap boot) dan langsung memberi izin root ke app di KernelSU;
- punya tombol **Action** untuk membuka app;
- tidak me-mount apa pun ke `/system` (`skip_mount`).

Status modul terlihat di tab **Sistem** app (terpasang/aktif dan apakah versinya sama dengan app).

## Cara pakai

1. **Pasang**: tekan **Upload & Pasang Driver** dan pilih berkas `.ko` / `.sh`. Bisa juga menaruh berkasnya langsung di `/data/local/tmp`.
2. **Mulai**: tekan **▶ Mulai** di kartu driver. Tunggu sampai log hijau `[SUCCESS]` muncul.
3. **Berhenti**: tekan **■ Berhenti** (merah) untuk mematikan driver. Berkasnya tetap ada dan bisa dimulai lagi.
4. **Hapus**: ketuk kartu → **Hapus**. Ini membuang berkas dari HP dan meminta konfirmasi dulu.

Arti badge di kartu:

| Badge | Arti |
|---|---|
| BERJALAN | Driver sedang jalan |
| DIJALANKAN | Skrip sudah sukses dijalankan (tombol jadi **Lagi** untuk menjalankan ulang). Skrip yang sudah selesai tidak perlu dihentikan; tombol **Berhenti** muncul selama skrip masih jalan atau bila modul yang dimuatnya terlihat aktif. |
| BARU | Berkas baru, belum pernah dibuka atau dijalankan |
| DIGANTI | Isi berkas berubah sejak terakhir dicek |
| TIDAK BERUBAH | Sama seperti terakhir dicek |
| DIHAPUS | Berkas sudah tidak ada di HP (tekan Lupakan untuk membersihkan) |

## Untuk developer

Kotlin + Jetpack Compose (Material You gelap). Semua perintah root dijalankan oleh satu skrip backend, **Paradise Driver Root** (`app/src/main/assets/pdr.sh`), lewat `su -c`.

```
./gradlew assembleDebug        # butuh JDK 17+ dan Android SDK 36
```

- Arsitektur & keputusan: [`docs/arsitektur.md`](docs/arsitektur.md)
- Protokol backend `pdr.sh`: [`docs/backend.md`](docs/backend.md)
- Format `state.json`: [`docs/state-json.md`](docs/state-json.md)
- Cara uji di HP: [`uji/cara-uji.md`](uji/cara-uji.md)
- Modul KernelSU: [`module/README.md`](module/README.md), build zip: `python module/build.py` (setelah `assembleDebug`)
