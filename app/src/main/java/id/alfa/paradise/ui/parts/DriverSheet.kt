// Bottom Sheet detail driver: ringkasan mudah dibaca, detail teknis hasil auto-inspector, tombol Mulai/Hentikan, Hapus (dengan konfirmasi), Lupakan.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.t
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
import id.alfa.paradise.driver.Risk
import id.alfa.paradise.driver.label
import id.alfa.paradise.driver.maxRisk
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
            CapsCard(f)
            Actions(f, work, onToggle, { confirm = true }, onForget, onStop)
            Text(toggleHint(f), style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
            Text(t("Detail teknis", "Technical details"), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            SelectionContainer { Column { Details(f) } }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(t("Hapus ${f.name}?", "Delete ${f.name}?")) },
            text = {
                Text(
                    t("Berkas dihapus permanen dari /data/local/tmp", "The file is permanently deleted from /data/local/tmp") +
                        (if (f.active) t(" dan drivernya dihentikan dulu.", " and the driver is stopped first.") else ".") +
                        t(" Tidak bisa dibatalkan.", " This cannot be undone."),
                )
            },
            confirmButton = { TextButton(onClick = { confirm = false; onDelete() }) { Text(t("Hapus", "Delete"), color = Bad) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(t("Batal", "Cancel")) } },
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
            Line(if (f.active) t("● Sedang aktif", "● Running") else t("○ Tidak aktif", "○ Not running"), if (f.active) Ok else Muted)
            Line("${f.status.label}: ${statusHint(f.status)}", statusColor(f.status))
            if ((f.type == FileType.KO || f.info.embeddedModule != null) && f.status != FileStatus.DELETED) {
                val (t, c) = when (f.info.vermagicMatch) {
                    VermagicMatch.EXACT -> t("✓ Dibuat untuk kernel ini", "✓ Built for this kernel") to Ok
                    VermagicMatch.COMPATIBLE -> t("✓ Kemungkinan cocok (versi beda, flag sama)", "✓ Probably compatible (different version, same flags)") to Ok
                    VermagicMatch.MISMATCH -> t("✗ Dibuat untuk kernel lain, kemungkinan ditolak", "✗ Built for another kernel, likely rejected") to Bad
                    VermagicMatch.UNKNOWN -> t("? Tidak ada info kernel di berkas", "? No kernel info in the file") to Warn
                }
                Line(t, c)
            }
            if (f.info.embedsKo) Line(t("Skrip ini memuat modul kernel (.ko) saat dijalankan", "This script loads a kernel module (.ko) when run"), Warn)
            if (f.lastRun != 0L && !f.active) {
                Line(t("✓ Sudah dijalankan (exit code 0). Skrip tidak punya status 'aktif' sendiri.", "✓ Already run (exit code 0). Scripts have no 'running' state of their own."), Ok)
                if (f.info.embedsKo && f.scriptModules.isEmpty()) {
                    Line(
                        t(
                            "Modul yang dimuat skrip ini tidak terlihat di /proc/modules (bisa jadi disembunyikan), " +
                                "jadi app tidak bisa memastikan masih jalan atau menghentikannya. Restart HP untuk mematikannya.",
                            "The module loaded by this script is not visible in /proc/modules (it may be hidden), " +
                                "so the app cannot confirm it is running or stop it. Restart the phone to turn it off.",
                        ),
                        Warn,
                    )
                }
            }
            Line(t("Asal: ${f.origin}", "Origin: ${f.origin}"), Muted)
        }
    }
}

/** "Apa yang bisa dilakukan driver ini": kemampuan hasil analisis isi berkas, diwarnai sesuai risiko. */
@Composable
private fun CapsCard(f: DriverFile) {
    val caps = f.info.caps
    if (caps.isEmpty()) return
    val risk = caps.maxRisk()!!
    val color = when (risk) { Risk.HIGH -> Bad; Risk.MEDIUM -> Warn; Risk.LOW -> Ok }
    Card(
        Modifier.fillMaxWidth().padding(bottom = 14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Yang bisa dilakukan", "What it can do"), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Pill(risk.label(), color)
            }
            caps.forEach { c ->
                val dot = when (c.risk) { Risk.HIGH -> Bad; Risk.MEDIUM -> Warn; Risk.LOW -> Ok }
                Text("● ${c.label}", color = dot, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
            }
            Text(
                t("Dibaca otomatis dari isi berkas (simbol & perintah), bukan dari klaim pembuatnya.",
                    "Detected automatically from the file contents (symbols & commands), not from the author's claims."),
                style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
private fun Line(text: String, color: androidx.compose.ui.graphics.Color) =
    Text(text, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 2.dp))

@Composable
private fun Details(f: DriverFile) {
    val i = f.info
    Field(t("Deskripsi", "Description"), i.description)
    Field("Author", i.author)
    if (f.type == FileType.KO) {
        Field(t("Nama modul", "Module name"), i.moduleName.orEmpty())
        Field("Depends", i.depends.joinToString())
        Field("Vermagic", i.vermagic)
        Field(t("Lisensi", "License"), i.license)
        Field(t("Ekspor simbol", "Exported symbols"), i.exports.take(EXPORT_PREVIEW).joinToString() + more(i.exports.size))
    }
    if (f.type == FileType.SH) {
        Field(t("Modul tertanam", "Embedded module"), i.embeddedModule?.let { "$it · vermagic ${i.embeddedVermagic}" }.orEmpty())
        Field("Path target", i.targets.joinToString("\n"))
        Field(t("Jumlah baris", "Line count"), i.lines.takeIf { it > 0 }?.toString().orEmpty())
        Field(t("Modul dari skrip", "Modules from script"), f.scriptModules.joinToString())
    }
    Field(t("Jalur antarmuka (aktif)", "Interfaces (live)"), f.nodes.joinToString("\n"), mono = true)
    Field(t("Pemilik (uid)", "Owner (uid)"), if (f.uid >= 0) "${f.owner} (${f.uid})" else "-")
    Field(t("Jejak paket", "Package traces"), i.pkgHints.joinToString())
    Field(t("Ukuran", "Size"), "${f.size} byte")
    Field(t("Diubah", "Modified"), if (f.mtime > 0) DATE.format(Date(f.mtime * 1000)) else "-")
    Field("SHA-256", f.sha256, mono = true)
}

@Composable
private fun Actions(f: DriverFile, work: Work, onToggle: () -> Unit, onDelete: () -> Unit, onForget: () -> Unit, onStop: () -> Unit) {
    val idle = work == Work.IDLE
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        ActionButton(f, work, onToggle, onStop, Modifier.weight(1f))
        if (f.status == FileStatus.DELETED) {
            OutlinedButton(onClick = onForget, enabled = idle, modifier = Modifier.weight(1f)) { Text(t("Lupakan", "Forget")) }
        } else {
            OutlinedButton(onClick = onDelete, enabled = idle, modifier = Modifier.weight(1f)) { Text(t("Hapus", "Delete"), color = Bad) }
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
    f.status == FileStatus.DELETED -> t("Berkas sudah tidak ada di HP. Lupakan = hapus dari daftar ini.", "The file is no longer on the phone. Forget = remove it from this list.")
    f.type == FileType.KO -> t("Berkas sudah terpasang. Mulai = jalankan driver (insmod). Berhenti = matikan (rmmod), berkas tetap ada. Hapus = buang berkas.", "File is installed. Run = start the driver (insmod). Stop = turn it off (rmmod), the file stays. Delete = remove the file.")
    f.type == FileType.SH && (f.info.embedsKo || f.scriptModules.isNotEmpty()) ->
        t("Berkas sudah terpasang. Mulai = jalankan skrip (memuat modul). Berhenti = matikan modul yang dimuatnya. Hapus = buang berkas.", "File is installed. Run = start the script (loads modules). Stop = turn off the modules it loaded. Delete = remove the file.")
    f.type == FileType.SH -> t("Berkas sudah terpasang. Mulai = jalankan skrip sekali. Skrip biasa tidak bisa dihentikan. Hapus = buang berkas.", "File is installed. Run = start the script once. Plain scripts cannot be stopped. Delete = remove the file.")
    else -> t("Berkas ini tidak bisa dijalankan.", "This file cannot be run.")
}

private fun more(n: Int) = if (n > EXPORT_PREVIEW) " … (+${n - EXPORT_PREVIEW})" else ""

private const val EXPORT_PREVIEW = 20
private val DATE = SimpleDateFormat("dd MMM yyyy HH:mm", Locale.US)
