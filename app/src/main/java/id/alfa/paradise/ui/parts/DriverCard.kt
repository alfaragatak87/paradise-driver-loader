// Kartu driver: nama, satu baris ringkasan, badge status, dan satu tombol Pasang/Lepas. Ketuk kartu untuk detail.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.FileType
import id.alfa.paradise.driver.VermagicMatch
import id.alfa.paradise.ui.theme.Bad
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

@Composable
fun DriverCard(f: DriverFile, busy: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(8.dp))
                    Pill(f.status.label, statusColor(f.status))
                }
                Text(
                    summaryLine(f), style = MaterialTheme.typography.bodySmall, color = Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            ActionButton(f, busy, onToggle)
        }
    }
}

private fun summaryLine(f: DriverFile): String {
    val warn = if (f.info.vermagicMatch == VermagicMatch.MISMATCH) "⚠ vermagic beda · " else ""
    val active = if (f.active) "● aktif · " else ""
    return active + warn + f.summary
}

@Composable
private fun ActionButton(f: DriverFile, busy: Boolean, onToggle: () -> Unit) {
    if (f.status == FileStatus.DELETED && !f.active) return
    if (f.type == FileType.OTHER) return
    if (f.active) {
        FilledTonalButton(onClick = onToggle, enabled = !busy) { Text("Lepas") }
    } else {
        Button(onClick = onToggle, enabled = !busy && f.status != FileStatus.DELETED) {
            Text("Pasang", color = MaterialTheme.colorScheme.onPrimary)
        }
    }
}

@Composable
fun ActiveDot(active: Boolean) = Text(if (active) "● aktif" else "○ tidak aktif", color = if (active) Ok else Muted)
