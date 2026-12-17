# Protokol Paradise Driver Root (pdr.sh)

Pemanggilan: `su -c sh <filesDir>/pdr.sh <perintah> [arg]`. Satu record per baris, kolom dipisah TAB.
Kegagalan selalu berupa `ERR<TAB><LOKASI><TAB><pesan>` dengan exit code ≠ 0.

| Perintah | Record |
|---|---|
| `info` | `ROOT jenis versi`, `KERNEL`, `PROCVER`, `ANDROID rilis sdk`, `DEVICE merk model kode`, `ROM`, `SELINUX`, `PARADISE 0/1` |
| `modules` | `MOD nama size refcnt usedby state` |
| `scan [all]` | `FILE nama size mtime uid sha256` (tanpa `all`: hanya .ko/.sh; sha `-` bila > 16 MB) |
| `inspect nama [pkgfile]` | `KO modname desc author depends vermagic license`, `EXPORTS sim…`, atau `SH desc author targets embedsKo baris`; `PKGHINT paket…` |
| `put src nama` | `OK nama sha256` / `ERR FILE_IO` |
| `load nama` | `OK modul ket` / `USYM sim`, `DMESG baris`, `ERR KERNEL_MOD/KERNEL_COMPAT/COLLISION` |
| `unload modul` | `OK modul ket` / `USEDBY a b`, `ERR KERNEL_MOD` |
| `run nama` | `OUT baris`…, `NEWMOD`, `GONEMOD`, `RC kode`, lalu `OK` / `ERR SCRIPT_EXEC` (timeout 60 dtk, stdin /dev/null, ANSI dibersihkan) |
| `exec nama` | Mode interaktif: stdin tetap tersambung (jawab y/n), output skrip dialirkan langsung. Record kontrol diawali `@@PDR@@<TAB>`: `PID`, `NEWMOD`, `GONEMOD`, `RC`, lalu `OK` / `ERR SCRIPT_EXEC`. Dipakai app untuk semua `.sh` (batas 10 menit). |
| `stop pid` | Hentikan skrip mode exec + anak prosesnya (TERM, lalu KILL setelah 1 dtk) |
| `ksumod` | `KSUMOD versi versionCode aktif(1/0)` atau `KSUMOD none` (modul `paradise_driver_root`) |
| `modsync teks` | Tulis teks ke `description=` di module.prop modul pendamping (bila ada), lalu keluarkan `KSUMOD` |
| `rm nama` | `OK nama` / `ERR FILE_IO` (nama dengan `/` atau `..` ditolak) |
