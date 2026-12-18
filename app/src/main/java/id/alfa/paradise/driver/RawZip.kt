// Pembaca ZIP sederhana untuk zip berpassword (ZipCrypto/PKWARE tradisional) yang ditolak java.util.zip.
// Membaca central directory sendiri, mendekripsi, lalu inflate + cek CRC32 (CRC salah = password salah).
package id.alfa.paradise.driver

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import java.util.zip.Inflater

class ZipPasswordException(msg: String) : Exception(msg)

object RawZip {
    private const val EOCD = 0x06054b50
    private const val CEN = 0x02014b50
    private const val LOC = 0x04034b50
    private const val AES_METHOD = 99
    private const val MAX_BYTES = 128L * 1024 * 1024

    /** Satu entri di central directory. */
    data class Entry(val name: String, val flags: Int, val method: Int, val crc: Long, val compSize: Long, val size: Long, val localOffset: Long, val modTime: Int) {
        val encrypted get() = flags and 1 != 0
    }

    /** Daftar entri (tanpa dekripsi). Output: entri berkas (bukan folder). */
    fun entries(zip: File): List<Entry> {
        require(zip.length() <= MAX_BYTES) { "zip terlalu besar" }
        val b = ByteBuffer.wrap(zip.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        var e = b.limit() - 22
        while (e >= 0 && b.getInt(e) != EOCD) e--
        require(e >= 0) { "bukan berkas zip" }
        val count = b.getShort(e + 10).toInt() and 0xffff
        var p = b.getInt(e + 16)
        val out = ArrayList<Entry>(count)
        repeat(count) {
            require(b.getInt(p) == CEN) { "central directory rusak" }
            val n = b.getShort(p + 28).toInt() and 0xffff
            val x = b.getShort(p + 30).toInt() and 0xffff
            val c = b.getShort(p + 32).toInt() and 0xffff
            val name = String(ByteArray(n).also { arr -> b.position(p + 46); b.get(arr) }, Charsets.UTF_8)
            out += Entry(
                name, b.getShort(p + 8).toInt() and 0xffff, b.getShort(p + 10).toInt() and 0xffff,
                b.getInt(p + 16).toLong() and 0xffffffffL, b.getInt(p + 20).toLong() and 0xffffffffL,
                b.getInt(p + 24).toLong() and 0xffffffffL, b.getInt(p + 42).toLong() and 0xffffffffL,
                b.getShort(p + 12).toInt() and 0xffff,
            )
            p += 46 + n + x + c
        }
        return out.filter { !it.name.endsWith("/") }
    }

    /** Ambil isi [entry] (didekripsi dengan [password] bila terenkripsi). Lempar [ZipPasswordException] bila password salah. */
    fun read(zip: File, entry: Entry, password: String): ByteArray {
        if (entry.method == AES_METHOD) throw ZipPasswordException("enkripsi AES belum didukung, ekstrak dengan app arsip")
        val b = ByteBuffer.wrap(zip.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val off = entry.localOffset.toInt()
        require(b.getInt(off) == LOC) { "header lokal rusak" }
        val start = off + 30 + (b.getShort(off + 26).toInt() and 0xffff) + (b.getShort(off + 28).toInt() and 0xffff)
        var data = b.array().copyOfRange(start, start + entry.compSize.toInt())
        if (entry.encrypted) data = decrypt(data, password, entry)
        val raw = when (entry.method) {
            0 -> data
            8 -> Inflater(true).run { setInput(data); val o = ByteArray(entry.size.toInt()); inflate(o); end(); o }
            else -> throw ZipPasswordException("metode kompresi ${entry.method} tidak didukung")
        }
        val crc = CRC32().apply { update(raw) }.value
        if (crc != entry.crc) throw ZipPasswordException("password salah")
        return raw
    }

    /** Dekripsi ZipCrypto: 12 byte header lalu data. Byte terakhir header dicek supaya password salah cepat ketahuan. */
    private fun decrypt(data: ByteArray, password: String, e: Entry): ByteArray {
        val k = intArrayOf(0x12345678, 0x23456789, 0x34567890)
        password.toByteArray(Charsets.UTF_8).forEach { update(k, it.toInt() and 0xff) }
        val out = ByteArray(data.size)
        for (i in data.indices) {
            val t = (k[2] or 2) and 0xffff
            val p = (data[i].toInt() and 0xff) xor (((t * (t xor 1)) ushr 8) and 0xff)
            update(k, p)
            out[i] = p.toByte()
        }
        val check = out[11].toInt() and 0xff
        val expect = if (e.flags and 8 != 0) (e.modTime ushr 8) and 0xff else ((e.crc ushr 24) and 0xff).toInt()
        if (check != expect) throw ZipPasswordException("password salah")
        return out.copyOfRange(12, out.size)
    }

    private fun update(k: IntArray, c: Int) {
        k[0] = crc(k[0], c)
        k[1] = (k[1] + (k[0] and 0xff)) * 134775813 + 1
        k[2] = crc(k[2], (k[1] ushr 24) and 0xff)
    }

    private val TABLE = IntArray(256) { n ->
        var c = n
        repeat(8) { c = if (c and 1 != 0) (c ushr 1) xor 0xEDB88320.toInt() else c ushr 1 }
        c
    }

    private fun crc(crc: Int, b: Int) = TABLE[(crc xor b) and 0xff] xor (crc ushr 8)
}
