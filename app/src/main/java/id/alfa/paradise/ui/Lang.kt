// Dua bahasa (Indonesia / Inggris): t("teks indo", "english text") memilih sesuai bahasa aktif; Compose ikut berubah saat bahasa diganti.
package id.alfa.paradise.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Lang { ID, EN }

object I18n {
    /** Bahasa aktif. Disimpan/dibaca oleh Engine (SharedPreferences). */
    var lang by mutableStateOf(Lang.ID)
}

/** Pilih teks sesuai bahasa aktif. Dipakai di UI maupun pesan log. */
fun t(id: String, en: String): String = if (I18n.lang == Lang.EN) en else id
