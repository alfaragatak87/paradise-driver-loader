// Banner konflik upload (hanya tampil saat ada konflik): Ganti/Timpa, Hapus File Lama, Batal Pasang.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.Conflict
import id.alfa.paradise.driver.ConflictAction
import id.alfa.paradise.driver.ConflictKind

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConflictBanner(c: Conflict, enabled: Boolean, onAction: (ConflictAction) -> Unit) {
    val colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    )
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Warning, contentDescription = null)
                Text("  Berkas nabrak", fontWeight = FontWeight.Bold)
            }
            val detail = when (c.kind) {
                ConflictKind.NAME_EXISTS -> "${c.newName} sudah ada di /data/local/tmp" +
                    (c.activeModule?.let { " dan modul '$it' sedang aktif" } ?: "")
                ConflictKind.MODULE_ACTIVE -> "Modul '${c.activeModule}' sudah aktif" +
                    (c.oldFile?.let { " (dari $it)" } ?: " (modul sistem/vendor)")
            }
            Text(detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            Text(
                "Ganti/Timpa: hentikan yang lama, timpa dengan yang baru (jalan lagi bila tadinya aktif). Hapus File Lama: hapus yang lama, simpan yang baru tanpa dijalankan.",
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Button(
                    onClick = { onAction(ConflictAction.REPLACE) }, enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text("Ganti / Timpa") }
                OutlinedButton(onClick = { onAction(ConflictAction.DELETE_OLD) }, enabled = enabled) { Text("Hapus File Lama") }
                TextButton(onClick = { onAction(ConflictAction.CANCEL) }, enabled = enabled) {
                    Text("Batal Pasang", color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}
