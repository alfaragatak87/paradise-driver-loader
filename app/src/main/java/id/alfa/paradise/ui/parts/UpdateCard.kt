// Kartu "Versi baru tersedia" di Beranda: catatan rilis singkat, tombol Unduh & Pasang (dengan progres) dan Lihat di GitHub.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.alfa.paradise.ui.t
import id.alfa.paradise.ui.theme.RunGreen
import id.alfa.paradise.update.UpdateInfo

/**
 * Input: info rilis baru, progres unduh (null = belum mengunduh), aksi pasang & buka halaman GitHub.
 */
@Composable
fun UpdateCard(u: UpdateInfo, current: String, progress: Int?, onInstall: () -> Unit, onOpenPage: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(t("Versi baru v${u.version} tersedia", "New version v${u.version} available"), fontWeight = FontWeight.Bold)
            Text(
                t("Terpasang: v$current", "Installed: v$current"),
                style = MaterialTheme.typography.bodySmall,
            )
            if (u.notes.isNotBlank()) {
                Text(
                    u.notes.replace(Regex("[#*`]"), "").trim(),
                    style = MaterialTheme.typography.bodySmall, maxLines = 4, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
            if (progress != null) {
                Text(t("Mengunduh… $progress%", "Downloading… $progress%"), modifier = Modifier.padding(top = 10.dp))
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                Button(
                    onClick = onInstall,
                    colors = ButtonDefaults.buttonColors(containerColor = RunGreen, contentColor = Color.Black),
                ) { Text(if (u.apkUrl != null) t("Unduh & Pasang", "Download & Install") else t("Buka Rilis", "Open Release")) }
                OutlinedButton(
                    onClick = onOpenPage,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onTertiaryContainer),
                ) { Text(t("Lihat di GitHub", "View on GitHub")) }
            }
        }
    }
}
