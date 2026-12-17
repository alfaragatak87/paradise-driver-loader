// Kartu driver: ikon jenis, nama, badge status, satu baris ringkasan, satu tombol Pasang/Lepas. Ketuk kartu untuk detail.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.alfa.paradise.R
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.FileType
import id.alfa.paradise.driver.VermagicMatch
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.Bolt
import id.alfa.paradise.ui.theme.Cmd
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn

fun statusColor(s: FileStatus) = when (s) {
    FileStatus.NEW -> Cmd
    FileStatus.CHANGED -> Warn
    FileStatus.SAME -> Muted
    FileStatus.DELETED -> Bad
}

/** Penjelasan status dalam bahasa sehari-hari (dipakai di Bottom Sheet). */
fun statusHint(s: FileStatus) = when (s) {
    FileStatus.NEW -> "Berkas baru, belum pernah dibuka atau dipasang lewat app."
    FileStatus.CHANGED -> "Isi berkas berubah sejak terakhir dicek (mis. ditimpa lewat MT Manager)."
    FileStatus.SAME -> "Sama seperti terakhir dicek."
    FileStatus.DELETED -> "Berkas sudah dihapus dari /data/local/tmp. Tekan Lupakan untuk membersihkan."
}

fun typeIcon(t: FileType) = when (t) {
    FileType.KO -> R.drawable.ic_chip
    FileType.SH -> R.drawable.ic_terminal
    FileType.OTHER -> R.drawable.ic_file
}

fun typeTint(f: DriverFile): Color = when {
    f.active -> Ok
    f.status == FileStatus.DELETED -> Bad
    f.type == FileType.KO -> Bolt
    f.type == FileType.SH -> Cmd
    else -> Muted
}

@Composable
fun DriverCard(f: DriverFile, busy: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val border = if (f.active) BorderStroke(1.dp, Ok.copy(alpha = 0.6f)) else null
    Card(
        Modifier.fillMaxWidth().clickable(onClick = onOpen),
        border = border,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(typeIcon(f.type), typeTint(f))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                    SmallBadge(if (f.active) "AKTIF" else f.status.label, if (f.active) Ok else statusColor(f.status))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        summaryLine(f), style = MaterialTheme.typography.bodySmall, color = Muted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ActionButton(f, busy, onToggle)
        }
    }
}

private fun summaryLine(f: DriverFile): String {
    val warn = if (f.info.vermagicMatch == VermagicMatch.MISMATCH) "⚠ kernel beda · " else ""
    return warn + f.summary
}

@Composable
fun SmallBadge(text: String, color: Color) {
    Text(
        text,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(vertical = 1.dp),
    )
}

@Composable
private fun ActionButton(f: DriverFile, busy: Boolean, onToggle: () -> Unit) {
    if (f.type == FileType.OTHER) return
    if (f.status == FileStatus.DELETED && !f.active) return
    val pad = ButtonDefaults.ButtonWithIconContentPadding
    if (f.active) {
        FilledTonalButton(onClick = onToggle, enabled = !busy, contentPadding = pad) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Lepas")
        }
    } else {
        Button(onClick = onToggle, enabled = !busy, contentPadding = pad) {
            Icon(painterResource(R.drawable.ic_bolt), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" Pasang")
        }
    }
}
