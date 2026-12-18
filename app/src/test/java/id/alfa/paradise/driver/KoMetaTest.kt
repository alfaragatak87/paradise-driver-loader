// Tes pembacaan vermagic dari isi .ko / skrip .sh, dan rekomendasi zip yang memakai isi berkas (bukan nama).
package id.alfa.paradise.driver

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class KoMetaTest {
    private val kernel = "5.15.178-android13-8-gabc"
    private val vm515 = "$kernel SMP preempt mod_unload modversions aarch64"

    /** .ko palsu: sampah biner + section .modinfo berisi field NUL-terminated. */
    private fun fakeKo(vermagic: String): ByteArray =
        byteArrayOf(0x7f, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 1, 2, 3) +
            "xx vermagic=palsu-bukan-field\u0000license=GPL\u0000vermagic=$vermagic\u0000name=tes\u0000".toByteArray()

    @Test fun readsVermagicFieldNotRandomText() {
        assertEquals(vm515, KoMeta.vermagic(fakeKo(vm515)))
    }

    @Test fun noVermagicGivesNull() {
        assertNull(KoMeta.vermagic("license=GPL\u0000name=x\u0000".toByteArray()))
    }

    @Test fun readsEmbeddedKoInScript() {
        val b64 = Base64.getMimeEncoder().encodeToString(fakeKo(vm515))
        val script = "#!/system/bin/sh\r\nbase64 -d <<'EOF' > /dev/m.ko\r\n$b64\r\nEOF\r\ninsmod /dev/m.ko\r\n"
        assertEquals(vm515, KoMeta.vermagicOf("loader.sh", script.toByteArray()))
    }

    @Test fun zipRecommendTrustsContentOverName() = runBlocking {
        val zip = File.createTempFile("pdl", ".zip").apply { deleteOnExit() }
        ZipOutputStream(zip.outputStream()).use { z ->
            z.putNextEntry(ZipEntry("a/driver-6.1.ko")); z.write(fakeKo(vm515)); z.closeEntry()
            z.putNextEntry(ZipEntry("a/5.15.ko")); z.write(fakeKo("6.1.90-android14 SMP preempt mod_unload modversions aarch64")); z.closeEntry()
            z.putNextEntry(ZipEntry("a/5.15-tanpa.ko")); z.write("license=GPL\u0000".toByteArray()); z.closeEntry()
        }
        val c = ZipPicker.recommend(ZipPicker.read(zip, emptySet()), kernel)
        val by = c.items.associateBy { it.name }
        assertEquals(true, by["driver-6.1.ko"]!!.match)       // nama bilang 6.1, isi 5.15: cocok
        assertEquals(VermagicMatch.EXACT, by["driver-6.1.ko"]!!.vmatch)
        assertEquals(false, by["5.15.ko"]!!.match)            // nama bilang 5.15, isi 6.1: tidak cocok
        assertEquals(true, by["5.15-tanpa.ko"]!!.match)       // tanpa vermagic: cadangan dari nama
        assertNull(by["5.15-tanpa.ko"]!!.vmatch)
    }
}
