// Panduan singkat 3 langkah (bisa ditutup) dan baris filter chip untuk daftar driver.
package id.alfa.paradise.ui.parts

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

private val STEPS = listOf(
    "Pasang: tekan Upload & Pasang Driver untuk menyimpan .ko/.sh ke HP (atau taruh di /data/local/tmp). Driver belum jalan.",
    "Mulai: tekan Mulai di kartunya untuk menjalankan. Hentikan untuk mematikan, berkas tetap ada. Ketuk kartu untuk info lengkap.",
    "Cek hasil di log: hijau [SUCCESS] = benar-benar aktif, merah [FAILED] = gagal + lokasi errornya.",
)

@Composable
fun GuideCard(onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Cara pakai", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) { Text("Mengerti") }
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

enum class DriverFilter(val label: String, val keep: (DriverFile) -> Boolean) {
    ALL("Semua", { true }),
    ACTIVE("Aktif", { it.active }),
    KO("Driver .ko", { it.type == FileType.KO }),
    SH("Skrip .sh", { it.type == FileType.SH }),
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
