// Kartu saran "Pasang modul root" (muncul bila modul Paradise Driver Root belum terpasang): pasang otomatis, progres, lalu restart.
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.R
import id.alfa.paradise.ui.t
import id.alfa.paradise.ui.theme.Bolt
import id.alfa.paradise.ui.theme.RunGreen

/**
 * Input: status pemasangan (null = belum, -1 = memasang, 0..100 = mengunduh, 101 = selesai), aksi pasang/restart/tutup.
 */
@Composable
fun ModuleCard(state: Int?, onInstall: () -> Unit, onReboot: () -> Unit, onHide: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(R.drawable.ic_chip, Bolt, size = 40)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        if (state == 101) t("Modul root terpasang", "Root module installed") else t("Pasang modul root", "Install the root module"),
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (state == 101) t("Restart HP agar modul aktif.", "Restart the phone to activate it.")
                        else t(
                            "Modul Paradise Driver Root membuat app tampil di tab Modul KernelSU/Magisk, memperbarui APK otomatis, dan punya WebUI.",
                            "The Paradise Driver Root module shows the app in the KernelSU/Magisk Modules tab, keeps the APK updated and adds a WebUI.",
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            when {
                state == -1 -> Progress(t("Memasang modul…", "Installing module…"), null)
                state != null && state in 0..100 -> Progress(t("Mengunduh modul… $state%", "Downloading module… $state%"), state)
                else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 10.dp)) {
                    Button(
                        onClick = if (state == 101) onReboot else onInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = RunGreen, contentColor = Color.Black),
                    ) { Text(if (state == 101) t("Restart sekarang", "Restart now") else t("Pasang modul", "Install module")) }
                    TextButton(onClick = onHide) { Text(t("Nanti", "Later")) }
                }
            }
        }
    }
}

@Composable
private fun Progress(label: String, pct: Int?) {
    Text(label, modifier = Modifier.padding(top = 10.dp))
    if (pct == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 4.dp))
    else LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
}
