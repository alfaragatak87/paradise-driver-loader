// Uji RawZip: zip ZipCrypto (dibuat skrip Python) bisa dibuka dengan password benar dan ditolak bila salah.
package id.alfa.paradise.driver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RawZipTest {
    private val zip = File(javaClass.classLoader!!.getResource("terkunci.zip")!!.toURI())

    @Test
    fun daftarIsiTerbaca() {
        val names = RawZip.entries(zip).map { it.name }
        assertEquals(listOf("ok.sh", "sub/kecil.sh"), names)
        assertTrue(RawZip.entries(zip).all { it.encrypted })
    }

    @Test
    fun passwordBenarMengembalikanIsi() {
        val e = RawZip.entries(zip)
        assertTrue(String(RawZip.read(zip, e[0], "rahasia123")).contains("Skrip uji Paradise Driver Loader"))
        assertEquals("#!/system/bin/sh\necho kecil\n", String(RawZip.read(zip, e[1], "rahasia123")))
    }

    @Test(expected = ZipPasswordException::class)
    fun passwordSalahDitolak() {
        RawZip.read(zip, RawZip.entries(zip)[0], "salah")
    }
}
