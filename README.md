<p align="center">
  <img src="docs/img/banner.webp" alt="Paradise Driver Root" width="100%">
</p>

<h1 align="center">Paradise Driver Loader</h1>

<p align="center">
  <b>Pasang, jalankan, dan hentikan driver kernel (<code>.ko</code>) & skrip (<code>.sh</code>) di HP Android root — cukup dengan tombol.</b><br>
  <sub>Install, run and stop kernel drivers & scripts on rooted Android with one tap.</sub>
</p>

<p align="center">
  <a href="https://github.com/alfaragatak87/paradise-driver-loader/releases/latest"><img src="https://img.shields.io/github/v/release/alfaragatak87/paradise-driver-loader?style=for-the-badge&color=8b5cf6&label=rilis" alt="Rilis terbaru"></a>
  <a href="https://github.com/alfaragatak87/paradise-driver-loader/releases"><img src="https://img.shields.io/github/downloads/alfaragatak87/paradise-driver-loader/total?style=for-the-badge&color=22c55e&label=unduhan" alt="Unduhan"></a>
  <img src="https://img.shields.io/badge/Android-12%2B-3ddc84?style=for-the-badge&logo=android&logoColor=white" alt="Android 12+">
  <img src="https://img.shields.io/badge/root-KernelSU%20%7C%20Magisk%20%7C%20APatch-facc15?style=for-the-badge" alt="Root">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin">
</p>

<p align="center">
  <a href="https://github.com/alfaragatak87/paradise-driver-loader/releases/latest"><b>⬇ Unduh APK & Modul</b></a> ·
  <a href="#-cara-install">Cara install</a> ·
  <a href="#%EF%B8%8F-cara-pakai">Cara pakai</a> ·
  <a href="CHANGELOG.md">Changelog</a>
</p>

---

Biasanya untuk memuat driver kernel kamu harus membuka terminal, mengetik `su`, `insmod`, `rmmod`, lalu membaca `dmesg` sendiri.
**Paradise Driver Loader** menggantinya dengan alur sederhana **Pasang → Mulai → Berhenti**, memeriksa apakah driver *benar-benar* aktif,
menjelaskan apa yang bisa dilakukan sebuah driver, dan memberi tahu di tahap mana sesuatu gagal.

<table align="center">
  <tr>
    <td align="center"><img src="docs/img/home.jpg" width="250" alt="Beranda"><br><sub><b>Beranda</b></sub></td>
    <td align="center"><img src="docs/img/system.jpg" width="250" alt="Sistem"><br><sub><b>Sistem</b></sub></td>
    <td align="center"><img src="docs/img/webui.jpg" width="250" alt="WebUI modul"><br><sub><b>WebUI modul</b></sub></td>
  </tr>
</table>

> [!WARNING]
> **Hanya untuk HP yang sudah di-root.** Memuat driver kernel yang salah bisa membuat HP restart sendiri.
> Pakai hanya driver yang kamu percaya dan memang dibuat untuk kernel HP-mu. Risiko ditanggung pengguna.

## ✨ Fitur

| | |
|---|---|
| ⚡ **Satu ketukan** | **Pasang** (simpan berkas) → **▶ Mulai** (hijau) → **■ Berhenti** (merah). Berkas tetap tersimpan saat dihentikan. |
| ✅ **Hasil jujur** | `[SUCCESS]` hanya muncul bila driver terlihat di `/proc/modules` atau skrip selesai dengan exit 0. Gagal? `[FAILED]` + lokasi error (`KERNEL_COMPAT`, `SCRIPT_EXEC`, …). |
| 🔍 **Tahu kegunaan driver** | Membaca isi `.ko` / `.sh` (simbol & perintah) lalu menjelaskan **apa yang bisa dilakukan** — mis. *akses memori aplikasi lain, menyadap fungsi kernel, mengatur GPU* — lengkap dengan tingkat **risiko**. |
| 🎯 **Cek kernel akurat** | Cocok-tidaknya driver dibaca dari `vermagic` di dalam berkas (juga `.ko` yang tertanam di `.sh` dan isi zip), bukan dari nama berkas. Jalur `/dev` / `/proc` yang dibuat driver ikut tercatat. |
| 🔗 **Jembatan untuk app lain** | App lain (dengan izin dari pengguna) bisa membaca driver yang berjalan + jalurnya lewat `content://id.alfa.paradise.bridge`. Hanya baca. Lihat [`docs/bridge.md`](docs/bridge.md). |
| 🌙 **Tetap aktif di latar** | Sakelar di tab Sistem: PDL tetap hidup saat di-minimize, status disinkronkan tiap 30 detik, nyala lagi setelah restart. Tombol izin optimasi baterai langsung membuka dialog sistem. |
| 🧠 **Driver berjalan** | Menampilkan semua driver yang aktif, termasuk yang **tersembunyi** dari `/proc/modules` (dengan tombol *Restart* untuk menghentikannya). |
| 📦 **Upload .zip** | Pilih zip → centang `.ko` / `.sh` yang mau dipasang. Zip modul root bisa langsung dipasang sebagai modul. Zip **berpassword** (ZipCrypto) didukung. |
| 💬 **Terminal interaktif** | Output skrip tampil langsung; jawab pertanyaan `y/n` atau ketik teks dari kotak log. |
| 🔔 **Pembaruan otomatis** | Cek rilis terbaru di GitHub → **Unduh & Pasang** langsung dari app (lewat root, app terbuka lagi sendiri). |
| 🧩 **Modul root** | Modul KernelSU/Magisk/APatch *Paradise Driver Root*: banner, **WebUI** (tampilan sama dengan app), tombol **Aksi**, `updateJson`. Bisa **dipasang otomatis dari app**. |
| 🛡️ **Panduan root** | Belum di-root? Belum diizinkan? App mendeteksi manager root yang terpasang (KernelSU / Magisk / APatch) dan menuntun langkahnya. |
| 🌐 **Dua bahasa** | Geser sakelar bendera 🇮🇩 / 🇬🇧 di kanan atas. |
| 🎛️ **Nyaman dipakai** | Material You gelap, animasi halus, geser ke bawah untuk refresh, tampilan & posisi gulir tetap saat app dibuka lagi. |

## 📲 Cara install

**Syarat:** Android 12+ dan HP sudah di-root (KernelSU / KernelSU Next / Magisk / APatch).

### Opsi A — APK
1. Unduh **`paradise-driver-loader.apk`** dari [Releases](https://github.com/alfaragatak87/paradise-driver-loader/releases/latest) lalu pasang.
2. Izinkan root: **KernelSU** → tab *Superuser* → aktifkan *Paradise Driver Loader*; **Magisk/APatch** → tekan *Izinkan* saat diminta.
3. Buka app. Saat kartu status hijau **Siap dipakai**, app siap. Di Beranda akan muncul saran **Pasang modul root** — satu ketukan untuk memasangnya.

### Opsi B — Modul root
1. Unduh **`paradise-driver-root-v<versi>.zip`** dari [Releases](https://github.com/alfaragatak87/paradise-driver-loader/releases/latest).
2. Manager root → tab **Modul** → *Install from storage* → pilih zip. APK ikut terpasang dan langsung diberi izin root.
3. Restart HP.

> Lewat komputer: `adb install -r paradise-driver-loader.apk`

## 🕹️ Cara pakai

1. **Pasang** — tekan **Upload & Pasang Driver** dan pilih `.ko` / `.sh` (atau taruh di `/data/local/tmp`).
2. **Mulai** — tekan **▶ Mulai**; tunggu `[SUCCESS]` hijau di log.
3. **Berhenti** — tekan **■ Berhenti** (berkas tetap ada). Driver tersembunyi → **Restart**.
4. **Info** — ketuk kartu untuk melihat kegunaan, kemampuan & risiko, kecocokan kernel, dan detail teknis.

| Badge | Arti |
|---|---|
| **BERJALAN** | Driver sedang jalan (terlihat atau tersembunyi) |
| **DIJALANKAN** | Skrip sudah sukses dijalankan (tombol jadi **Lagi**) |
| **BARU** / **DIGANTI** | Berkas baru / isinya berubah sejak terakhir dicek |
| **TIDAK BERUBAH** / **DIHAPUS** | Sama seperti terakhir dicek / berkas sudah tidak ada |

## 🔄 Pembaruan

- **App**: dicek otomatis saat dibuka (atau *Sistem → Cek*). Ada versi baru → kartu **Versi baru tersedia** → **Unduh & Pasang**.
  Bila jaringan app diblokir ROM (mis. *restricted networking* crDroid), unduhan otomatis lewat root.
- **Modul**: manager KernelSU/Magisk membaca [`module/update.json`](module/update.json) dan menawarkan pembaruan langsung dari GitHub.

## 🧱 Untuk developer

Kotlin + Jetpack Compose (Material You). Semua perintah root lewat satu skrip backend **Paradise Driver Root** ([`pdr.sh`](app/src/main/assets/pdr.sh)) yang dipanggil dengan `su -c`.

```bash
./gradlew assembleDebug      # APK (JDK 17+, Android SDK 36)
python module/build.py       # zip modul + module/update.json (sinkron versi dengan APK)
python module/banner.py      # banner & ikon WebUI modul
```

| Dokumen | Isi |
|---|---|
| [`docs/arsitektur.md`](docs/arsitektur.md) | Arsitektur & keputusan desain |
| [`docs/backend.md`](docs/backend.md) | Protokol `pdr.sh` |
| [`docs/state-json.md`](docs/state-json.md) | Format `state.json` |
| [`docs/bridge.md`](docs/bridge.md) | Jembatan untuk app lain (ContentProvider + broadcast) |
| [`module/README.md`](module/README.md) | Isi modul root & WebUI |
| [`uji/cara-uji.md`](uji/cara-uji.md) | Cara uji di HP |

<p align="center"><sub>Dibuat oleh <a href="https://github.com/alfaragatak87">@alfaragatak87</a> · Paradise Driver Root</sub></p>
