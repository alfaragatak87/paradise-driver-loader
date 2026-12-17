// Kartu panduan saat izin superuser belum diberikan: langkah per manager root + tombol buka manager & cek ulang.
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.ui.t
import id.alfa.paradise.ui.theme.RunGreen

private val STEPS get() = listOf(
    t("KernelSU / KernelSU Next: buka manager → tab Superuser → aktifkan Paradise Driver Loader.",
        "KernelSU / KernelSU Next: open the manager → Superuser tab → enable Paradise Driver Loader."),
    t("Magisk / APatch: tekan Cek Ulang, lalu pilih Izinkan / Grant saat muncul permintaan root.",
        "Magisk / APatch: tap Check Again, then choose Allow / Grant when the root prompt appears."),
    t("Kembali ke app ini, tekan Cek Ulang. Kartu status akan berubah jadi Siap dipakai.",
        "Come back to this app and tap Check Again. The status card turns into Ready."),
)

/** Input: aksi buka manager root (null bila manager tidak ditemukan) dan cek ulang izin. */
@Composable
fun RootHelpCard(manager: String?, onOpenManager: (() -> Unit)?, onRecheck: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                if (manager != null) t("Izinkan akses superuser dulu", "Allow superuser access first") else t("HP belum di-root", "Phone is not rooted"),
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (manager != null) t("Terdeteksi $manager. App butuh izin root untuk memasang dan menjalankan driver.", "Detected $manager. The app needs root to install and run drivers.")
                else t("Tidak ditemukan su maupun app manager root. Root HP dulu dengan KernelSU, Magisk, atau APatch, lalu buka app ini lagi.",
                    "No su or root manager app found. Root the phone with KernelSU, Magisk or APatch first, then open this app again."),
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 6.dp),
            )
            if (manager != null) STEPS.forEachIndexed { i, s ->
                Row(Modifier.padding(top = 4.dp)) {
                    Text("${i + 1}.", fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp))
                    Text(s, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                if (onOpenManager != null) {
                    Button(
                        onClick = onOpenManager,
                        colors = ButtonDefaults.buttonColors(containerColor = RunGreen, contentColor = Color.Black),
                    ) { Text(t("Buka manager root", "Open root manager")) }
                }
                OutlinedButton(
                    onClick = onRecheck,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onErrorContainer),
                ) { Text(t("Cek Ulang", "Check Again")) }
            }
        }
    }
}
