// Panduan singkat 3 langkah (bisa ditutup) dan baris filter chip untuk daftar driver.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.t
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileType

private val STEPS get() = listOf(
    t(
        "Pasang: tekan Upload & Pasang Driver untuk menyimpan .ko/.sh ke HP (atau taruh di /data/local/tmp). Driver belum jalan.",
        "Install: tap Upload & Install Driver to save a .ko/.sh to the phone (or put it in /data/local/tmp). The driver is not running yet.",
    ),
    t(
        "Mulai: tekan Mulai di kartunya untuk menjalankan. Berhenti untuk mematikan, berkas tetap ada. Ketuk kartu untuk info lengkap.",
        "Run: tap Run on its card to start it. Stop turns it off, the file stays. Tap a card for full info.",
    ),
    t(
        "Cek hasil di log: hijau [SUCCESS] = benar-benar aktif, merah [FAILED] = gagal + lokasi errornya.",
        "Check the log: green [SUCCESS] = really running, red [FAILED] = failed + where it failed.",
    ),
)

@Composable
fun GuideCard(onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Cara pakai", "How to use"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text(t("Mengerti", "Got it")) }
            }
            STEPS.forEachIndexed { i, s ->
                Row(Modifier.padding(top = 6.dp)) {
                    Text("${i + 1}.", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                    Text(s, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

enum class DriverFilter(private val id: String, private val en: String, val keep: (DriverFile) -> Boolean) {
    ALL("Semua", "All", { true }),
    ACTIVE("Berjalan", "Running", { it.running }),
    KO("Driver .ko", ".ko drivers", { it.type == FileType.KO }),
    SH("Skrip .sh", ".sh scripts", { it.type == FileType.SH }),
    ;

    val label: String get() = t(id, en)
}

@Composable
fun FilterRow(files: List<DriverFile>, selected: DriverFilter, onSelect: (DriverFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DriverFilter.entries.forEach { f ->
            FilterChip(
                selected = f == selected,
                onClick = { onSelect(f) },
                label = { Text("${f.label} (${files.count(f.keep)})") },
            )
        }
    }
}
