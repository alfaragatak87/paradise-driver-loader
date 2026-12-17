// Banner konflik upload (hanya tampil saat ada konflik): Ganti/Timpa, Hapus File Lama, Batal Pasang.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.t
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
                Text(t("  Berkas nabrak", "  File conflict"), fontWeight = FontWeight.Bold)
            }
            val detail = when (c.kind) {
                ConflictKind.NAME_EXISTS -> t("${c.newName} sudah ada di /data/local/tmp", "${c.newName} already exists in /data/local/tmp") +
                    (c.activeModule?.let { t(" dan modul '$it' sedang aktif", " and module '$it' is running") } ?: "")
                ConflictKind.MODULE_ACTIVE -> t("Modul '${c.activeModule}' sudah aktif", "Module '${c.activeModule}' is already running") +
                    (c.oldFile?.let { t(" (dari $it)", " (from $it)") } ?: t(" (modul sistem/vendor)", " (system/vendor module)"))
            }
            Text(detail, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 6.dp))
            Text(
                t("Ganti/Timpa: hentikan yang lama, timpa dengan yang baru (jalan lagi bila tadinya aktif). Hapus File Lama: hapus yang lama, simpan yang baru tanpa dijalankan.", "Replace: stop the old one and overwrite it with the new one (restarted if it was running). Delete Old File: delete the old one, save the new one without running it."),
                style = MaterialTheme.typography.bodySmall,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Button(
                    onClick = { onAction(ConflictAction.REPLACE) }, enabled = enabled,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(t("Ganti / Timpa", "Replace")) }
                OutlinedButton(onClick = { onAction(ConflictAction.DELETE_OLD) }, enabled = enabled) { Text(t("Hapus File Lama", "Delete Old File")) }
                TextButton(onClick = { onAction(ConflictAction.CANCEL) }, enabled = enabled) {
                    Text(t("Batal Pasang", "Cancel Install"), color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }
    }
}
