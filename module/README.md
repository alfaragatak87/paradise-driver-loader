# module/ — modul KernelSU / Magisk "Paradise Driver Root"

Pendamping APK Paradise Driver Loader. Isi zip hasil build (`python module/build.py`):

| Berkas | Fungsi |
|---|---|
| `module.prop` | id `paradise_driver_root`, versi sama dengan APK (diisi otomatis saat build) |
| `customize.sh` | dijalankan saat modul dipasang: pasang/perbarui APK + beri izin root ke app |
| `service.sh` | tiap boot: sinkron APK (pasang bila versi di modul lebih baru) + perbarui deskripsi modul |
| `action.sh` | tombol **Aksi** di manager: status singkat + membuka app |
| `webroot/` | WebUI tombol **Buka**, tampilan sama dengan app: Beranda (status, log, Mulai/Berhenti driver) & Sistem; `index.html`, `style.css`, `core.js` (data/aksi via `pdr.sh`), `app.js` (tampilan) |
| `common.sh` | fungsi bersama (pasang APK, beri izin su, tulis deskripsi) |
| `pdr.sh` | backend Paradise Driver Root, disalin dari `app/src/main/assets/pdr.sh` (sumber tunggal) |
| `paradise.apk` | APK yang sama dengan rilis, disalin saat build |
| `banner.webp` | gambar kartu modul di manager; `banner.webp` + `webroot/icon.webp` dibuat ulang dengan `python module/banner.py` |
| `skip_mount` | modul tidak me-mount apa pun ke /system (aman untuk Play Integrity) |

Pakai backend dari Termux: `su -c sh /data/adb/modules/paradise_driver_root/pdr.sh info`
