// Bottom Sheet detail driver: hasil auto-inspector lengkap + tombol Pasang/Lepas, Hapus, dan Lupakan.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.FileType
import id.alfa.paradise.driver.VermagicMatch
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.Muted
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverSheet(
    f: DriverFile,
    busy: Boolean,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Text(f.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                Pill(f.status.label, statusColor(f.status))
                ActiveDot(f.active)
            }
            SelectionContainer { Column { Details(f) } }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Actions(f, busy, onToggle, onDelete, onForget)
        }
    }
}

@Composable
private fun Details(f: DriverFile) {
    val i = f.info
    Field("Kegunaan", i.purpose)
    Field("Deskripsi", i.description)
    Field("Author", i.author)
    if (f.type == FileType.KO) {
        Field("Nama modul", i.moduleName.orEmpty())
        Field("Depends", i.depends.joinToString())
        Field("Vermagic", i.vermagic)
        Field("Cocok kernel?", i.vermagicMatch.label, bad = i.vermagicMatch == VermagicMatch.MISMATCH)
        Field("Lisensi", i.license)
        Field("Ekspor simbol", i.exports.take(EXPORT_PREVIEW).joinToString() + more(i.exports.size))
    }
    if (f.type == FileType.SH) {
        Field("Path target", i.targets.joinToString("\n"))
        Field("Muat .ko?", if (i.embedsKo) "Ya (insmod / .ko tertanam)" else "Tidak")
        Field("Jumlah baris", i.lines.takeIf { it > 0 }?.toString().orEmpty())
        Field("Modul dari skrip", f.scriptModules.joinToString())
    }
    Field("Asal", f.origin)
    Field("Pemilik (uid)", if (f.uid >= 0) "${f.owner} (${f.uid})" else "-")
    Field("Jejak paket", i.pkgHints.joinToString())
    Field("Ukuran", "${f.size} byte")
    Field("Diubah", if (f.mtime > 0) DATE.format(Date(f.mtime * 1000)) else "-")
    Field("SHA-256", f.sha256, mono = true)
}

@Composable
private fun Actions(f: DriverFile, busy: Boolean, onToggle: () -> Unit, onDelete: () -> Unit, onForget: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (f.type != FileType.OTHER && (f.status != FileStatus.DELETED || f.active)) {
            Button(onClick = onToggle, enabled = !busy) { Text(if (f.active) "Lepas" else "Pasang") }
        }
        if (f.status == FileStatus.DELETED) {
            OutlinedButton(onClick = onForget, enabled = !busy) { Text("Lupakan") }
        } else {
            OutlinedButton(onClick = onDelete, enabled = !busy) { Text("Hapus", color = Bad) }
        }
    }
}

@Composable
private fun Field(label: String, value: String, bad: Boolean = false, mono: Boolean = false) {
    if (value.isBlank()) return
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = if (bad) Bad else MaterialTheme.colorScheme.onSurface,
            fontFamily = if (mono) FontFamily.Monospace else null,
        )
    }
}

private fun more(n: Int) = if (n > EXPORT_PREVIEW) " … (+${n - EXPORT_PREVIEW})" else ""

private const val EXPORT_PREVIEW = 20
private val DATE = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id"))
