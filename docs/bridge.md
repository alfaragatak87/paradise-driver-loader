# Jembatan PDL (untuk pembuat app lain)

Mulai v2.0, Paradise Driver Loader (PDL) bisa memberi tahu app lain driver mana yang sedang berjalan dan jalur antarmuka yang dibuatnya (`/dev/...`, `/proc/...`).

Jembatan ini **hanya untuk membaca**:
- App lain tidak bisa menyuruh PDL memulai, menghentikan, atau menghapus driver.
- PDL tidak membuka `/dev` atas nama app lain. Kalau jalur driver hanya bisa dibuka root (biasanya begitu), app kamu tetap butuh akses sendiri, misalnya `su`.

## Cara kerja

1. Pengguna menekan **Mulai** di PDL.
2. PDL mencatat isi `/dev` dan `/proc` sebelum dan sesudah driver dimulai. Jalur yang baru muncul disimpan sebagai jalur milik driver itu, di kolom `nodes`.
3. Setiap kali app lain bertanya, PDL membaca ulang `/proc/modules` dan isi `/dev` serta `/proc` sebagai root. Hasilnya status saat itu, bukan catatan lama.
   - Pengecualian: kalau PDL sedang sibuk lebih dari 8 detik, misalnya skrip sedang menunggu jawaban y/n, dipakai hasil terakhir.
4. Kalau daftar driver yang berjalan atau jalurnya berubah, PDL:
   - memanggil `notifyChange` pada `content://id.alfa.paradise.bridge/drivers`;
   - mengirim broadcast `id.alfa.paradise.action.DRIVERS_CHANGED`, hanya ke app yang memegang izin.

## Izin

| Hal | Nilai |
|---|---|
| Izin | `id.alfa.paradise.permission.DRIVER_STATUS` (dangerous: pengguna harus menyetujui) |
| Authority | `id.alfa.paradise.bridge` |
| Broadcast | `id.alfa.paradise.action.DRIVERS_CHANGED` (extra `running`: String[] nama berkas, `nodes`: String[] jalur) |

Di `AndroidManifest.xml` app kamu:

```xml
<uses-permission android:name="id.alfa.paradise.permission.DRIVER_STATUS" />
<queries>
    <provider android:authorities="id.alfa.paradise.bridge" />
</queries>
```

PDL harus sudah terpasang sebelum app kamu meminta izin ini. Kalau PDL dipasang belakangan, izin baru bisa diminta setelah app kamu dipasang ulang.

## Tabel `drivers`

URI: `content://id.alfa.paradise.bridge/drivers`. Untuk satu berkas: `.../drivers/<nama berkas>`.

| Kolom | Isi |
|---|---|
| `name` | nama berkas di `/data/local/tmp`, mis. `driver.ko` |
| `type` | `ko`, `sh`, atau `other` |
| `module` | nama modul kernel (modul tertanam / dimuat skrip untuk `.sh`) |
| `running` | 1 = berjalan (terlihat di `/proc/modules` atau tersembunyi) |
| `hidden` | 1 = berjalan tapi tidak terlihat di `/proc/modules` |
| `status` | `new`, `changed`, `same`, `deleted` |
| `vermagic` | vermagic modul (dari `.ko` atau `.ko` yang tertanam di `.sh`) |
| `vermagic_match` | `EXACT`, `COMPATIBLE`, `MISMATCH`, `UNKNOWN` dibanding `uname -r` |
| `purpose` | tebakan kegunaan (teks, bahasa sesuai PDL) |
| `nodes` | jalur antarmuka yang masih ada, dipisah spasi |
| `last_run` | detik epoch skrip terakhir sukses dijalankan (0 = belum/tidak diketahui) |

## Tabel `system`

URI: `content://id.alfa.paradise.bridge/system` (satu baris).

Kolom: `kernel`, `root`, `root_version`, `android`, `pdl_version`, `running_count`, `updated_at` (detik epoch).

## Contoh (Kotlin)

```kotlin
const val PERM = "id.alfa.paradise.permission.DRIVER_STATUS"
val DRIVERS: Uri = Uri.parse("content://id.alfa.paradise.bridge/drivers")

// 1. Minta izin (di Activity).
requestPermissions(arrayOf(PERM), 1)

// 2. Baca jalur driver yang sedang berjalan. Jalankan di thread latar: PDL membaca ulang kernel dulu.
fun runningNodes(ctx: Context): Map<String, List<String>> =
    ctx.contentResolver.query(DRIVERS, null, null, null, null)?.use { c ->
        buildMap {
            while (c.moveToNext()) {
                if (c.getInt(c.getColumnIndexOrThrow("running")) != 1) continue
                val nodes = c.getString(c.getColumnIndexOrThrow("nodes")).split(' ').filter { it.isNotBlank() }
                put(c.getString(c.getColumnIndexOrThrow("name")), nodes)
            }
        }
    }.orEmpty()

// 3. Pantau perubahan selama app terbuka.
val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
    override fun onChange(selfChange: Boolean) { /* baca ulang runningNodes() */ }
}
contentResolver.registerContentObserver(DRIVERS, false, observer)

// atau lewat broadcast (receiver yang didaftarkan saat runtime):
registerReceiver(receiver, IntentFilter("id.alfa.paradise.action.DRIVERS_CHANGED"),
    "id.alfa.paradise.permission.DRIVER_STATUS", null, Context.RECEIVER_EXPORTED)
```

## Cek dari adb (root)

```sh
su -c "content query --uri content://id.alfa.paradise.bridge/drivers"
su -c "content query --uri content://id.alfa.paradise.bridge/system"
```

Tanpa `su` (uid shell), perintah ini ditolak karena shell tidak memegang izinnya. Ini memang disengaja.

## Batasan

- Jalur antarmuka hanya tercatat untuk driver yang dimulai lewat PDL v2.0 ke atas. Driver yang dimulai sebelum v2.0 perlu dimulai ulang sekali supaya jalurnya tercatat.
- Jalur yang dibuat proses lain tepat saat driver dimulai bisa ikut tercatat (jarang).
- Broadcast hanya dikirim selama proses PDL hidup, yaitu saat ada perubahan yang dilakukan atau dibaca PDL. Untuk status pasti, panggil `query`: PDL akan dinyalakan dan membaca kernel saat itu juga.
