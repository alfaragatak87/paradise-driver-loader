// Bottom Sheet detail driver: ringkasan mudah dibaca, detail teknis hasil auto-inspector, tombol Mulai/Hentikan, Hapus (dengan konfirmasi), Lupakan.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverSheet(
    f: DriverFile,
    work: Work,
    onDismiss: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onForget: () -> Unit,
    onStop: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(typeIcon(f.type), typeTint(f), size = 52)
                Column(Modifier.padding(start = 14.dp)) {
                    Text(f.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(f.info.purpose, color = Muted)
                }
            }
            Summary(f)
            Actions(f, work, onToggle, { confirm = true }, onForget, onStop)
            Text(toggleHint(f), style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
            Text("Detail teknis", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            SelectionContainer { Column { Details(f) } }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Hapus ${f.name}?") },
            text = {
                Text(
                    "Berkas dihapus permanen dari /data/local/tmp" +
                        (if (f.active) " dan drivernya dihentikan dulu." else ".") + " Tidak bisa dibatalkan.",
                )
            },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text("Hapus", color = Bad) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Batal") } },
        )
    }
}

/** Kartu ringkasan: status aktif, arti badge status, dan kecocokan kernel dalam bahasa sehari-hari. */
@Composable
private fun Summary(f: DriverFile) {
    Card(
        Modifier.fillMaxWidth().padding(vertical = 14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(14.dp)) {
            Line(if (f.active) "● Sedang aktif" else "○ Tidak aktif", if (f.active) Ok else Muted)
            Line("${f.status.label}: ${statusHint(f.status)}", statusColor(f.status))
            if ((f.type == FileType.KO || f.info.embeddedModule != null) && f.status != FileStatus.DELETED) {
                val (t, c) = when (f.info.vermagicMatch) {
                    VermagicMatch.EXACT -> "✓ Dibuat untuk kernel ini" to Ok
                    VermagicMatch.COMPATIBLE -> "✓ Kemungkinan cocok (versi beda, flag sama)" to Ok
                    VermagicMatch.MISMATCH -> "✗ Dibuat untuk kernel lain, kemungkinan ditolak" to Bad
                    VermagicMatch.UNKNOWN -> "? Tidak ada info kernel di berkas" to Warn
                }
                Line(t, c)
            }
            if (f.info.embedsKo) Line("Skrip ini memuat modul kernel (.ko) saat dijalankan", Warn)
            if (f.lastRun != 0L && !f.active) {
                Line("✓ Sudah dijalankan (exit code 0). Skrip tidak punya status 'aktif' sendiri.", Ok)
                if (f.info.embedsKo && f.scriptModules.isEmpty()) {
                    Line(
                        "Modul yang dimuat skrip ini tidak terlihat di /proc/modules (bisa jadi disembunyikan), " +
                            "jadi app tidak bisa memastikan masih jalan atau menghentikannya. Restart HP untuk mematikannya.",
                        Warn,
                    )
                }
            }
            Line("Asal: ${f.origin}", Muted)
        }
    }
}

@Composable
private fun Line(text: String, color: androidx.compose.ui.graphics.Color) =
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))

@Composable
private fun Details(f: DriverFile) {
    val i = f.info
    Field("Deskripsi", i.description)
    Field("Author", i.author)
    if (f.type == FileType.KO) {
        Field("Nama modul", i.moduleName.orEmpty())
        Field("Depends", i.depends.joinToString())
        Field("Vermagic", i.vermagic)
        Field("Lisensi", i.license)
        Field("Ekspor simbol", i.exports.take(EXPORT_PREVIEW).joinToString() + more(i.exports.size))
    }
    if (f.type == FileType.SH) {
        Field("Modul tertanam", i.embeddedModule?.let { "$it · vermagic ${i.embeddedVermagic}" }.orEmpty())
        Field("Path target", i.targets.joinToString("\n"))
        Field("Jumlah baris", i.lines.takeIf { it > 0 }?.toString().orEmpty())
        Field("Modul dari skrip", f.scriptModules.joinToString())
    }
    Field("Pemilik (uid)", if (f.uid >= 0) "${f.owner} (${f.uid})" else "-")
    Field("Jejak paket", i.pkgHints.joinToString())
    Field("Ukuran", "${f.size} byte")
    Field("Diubah", if (f.mtime > 0) DATE.format(Date(f.mtime * 1000)) else "-")
    Field("SHA-256", f.sha256, mono = true)
}

@Composable
private fun Actions(f: DriverFile, work: Work, onToggle: () -> Unit, onDelete: () -> Unit, onForget: () -> Unit, onStop: () -> Unit) {
    val idle = work == Work.IDLE
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ActionButton(f, work, onToggle, onStop, Modifier.weight(1f))
        if (f.status == FileStatus.DELETED) {
            OutlinedButton(onClick = onForget, enabled = idle, modifier = Modifier.weight(1f)) { Text("Lupakan") }
        } else {
            OutlinedButton(onClick = onDelete, enabled = idle, modifier = Modifier.weight(1f)) { Text("Hapus", color = Bad) }
        }
    }
}

@Composable
private fun Field(label: String, value: String, mono: Boolean = false) {
    if (value.isBlank()) return
    Column(Modifier.padding(vertical = 4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = Muted)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = if (mono) FontFamily.Monospace else null)
    }
}

/** Menjelaskan beda Pasang (berkas siap), Mulai/Hentikan (jalan/mati), dan Hapus (buang berkas). */
private fun toggleHint(f: DriverFile): String = when {
    f.status == FileStatus.DELETED -> "Berkas sudah tidak ada di HP. Lupakan = hapus dari daftar ini."
    f.type == FileType.KO -> "Berkas sudah terpasang. Mulai = jalankan driver (insmod). Hentikan = matikan (rmmod), berkas tetap ada. Hapus = buang berkas."
    f.type == FileType.SH && (f.info.embedsKo || f.scriptModules.isNotEmpty()) ->
        "Berkas sudah terpasang. Mulai = jalankan skrip (memuat modul). Hentikan = matikan modul yang dimuatnya. Hapus = buang berkas."
    f.type == FileType.SH -> "Berkas sudah terpasang. Mulai = jalankan skrip sekali. Skrip biasa tidak bisa dihentikan. Hapus = buang berkas."
    else -> "Berkas ini tidak bisa dijalankan."
}

private fun more(n: Int) = if (n > EXPORT_PREVIEW) " … (+${n - EXPORT_PREVIEW})" else ""

private const val EXPORT_PREVIEW = 20
private val DATE = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.forLanguageTag("id"))
