// Kartu driver: ikon jenis, nama, badge status, satu baris ringkasan, satu tombol Mulai/Hentikan. Ketuk kartu untuk detail.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.t
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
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
import id.alfa.paradise.driver.Risk
import id.alfa.paradise.driver.maxRisk
import id.alfa.paradise.driver.VermagicMatch
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.Bolt
import id.alfa.paradise.ui.theme.Cmd
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.RunGreen
import id.alfa.paradise.ui.theme.StopRed
import id.alfa.paradise.ui.theme.Warn

fun statusColor(s: FileStatus) = when (s) {
    FileStatus.NEW -> Cmd
    FileStatus.CHANGED -> Warn
    FileStatus.SAME -> Muted
    FileStatus.DELETED -> Bad
}

/** Penjelasan status dalam bahasa sehari-hari (dipakai di Bottom Sheet). */
fun statusHint(s: FileStatus) = when (s) {
    FileStatus.NEW -> t("Berkas baru, belum pernah dibuka atau dipasang lewat app.", "New file, never opened or run in the app.")
    FileStatus.CHANGED -> t("Isi berkas berubah sejak terakhir dicek (mis. ditimpa lewat MT Manager).", "File content changed since last check (e.g. overwritten via MT Manager).")
    FileStatus.SAME -> t("Sama seperti terakhir dicek.", "Same as last check.")
    FileStatus.DELETED -> t("Berkas sudah dihapus dari /data/local/tmp. Tekan Lupakan untuk membersihkan.", "File was deleted from /data/local/tmp. Tap Forget to clean up.")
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
fun DriverCard(f: DriverFile, work: Work, onOpen: () -> Unit, onToggle: () -> Unit, onStop: () -> Unit, onRerun: () -> Unit = {}) {
    val border = if (f.running) BorderStroke(1.dp, Ok.copy(alpha = 0.6f)) else null
    Card(
        Modifier.fillMaxWidth().animateContentSize().clickable(onClick = onOpen),
        border = border,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(typeIcon(f.type), typeTint(f))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                // Baris 1: nama + label risiko tinggi.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(f.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (f.info.caps.maxRisk() == Risk.HIGH) {
                        Spacer(Modifier.width(6.dp))
                        SmallBadge(t("⚠ RISIKO", "⚠ RISK"), Bad)
                    }
                }
                // Baris 2: status + keadaan (jalan jam berapa / siap dimulai / tersembunyi).
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                    val (badge, color) = when {
                        f.active || f.hidden -> t("BERJALAN", "RUNNING") to Ok
                        f.lastRun != 0L -> t("DIJALANKAN", "RAN") to Ok
                        else -> f.status.label to statusColor(f.status)
                    }
                    SmallBadge(badge, color)
                    Spacer(Modifier.width(6.dp))
                    Text(stateLine(f), style = MaterialTheme.typography.bodySmall, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                // Baris 3: kegunaan · deskripsi.
                Text(
                    detailLine(f), style = MaterialTheme.typography.bodySmall, color = Muted.copy(alpha = 0.8f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 1.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            // Tombol berganti (Mulai → Proses… → Berhenti) dengan transisi halus.
            // Driver tersembunyi: tombol jalankan ulang kecil (hijau) di samping Restart.
            if (f.hidden && work == Work.IDLE) {
                FilledIconButton(onClick = onRerun, colors = IconButtonDefaults.filledIconButtonColors(containerColor = RunGreen, contentColor = Color.Black)) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = t("Jalankan ulang", "Run again"))
                }
                Spacer(Modifier.width(6.dp))
            }
            AnimatedContent(Triple(f.active, f.hidden, work), label = "action") { ActionButton(f, work, onToggle, onStop) }
        }
    }
}

/** Keadaan singkat untuk baris kedua kartu. */
private fun stateLine(f: DriverFile): String = baseState(f) +
    if (f.nodes.isEmpty()) "" else t(" · ${f.nodes.size} jalur", " · ${f.nodes.size} interface" + if (f.nodes.size > 1) "s" else "")

private fun baseState(f: DriverFile): String = when {
    f.hidden -> t("tersembunyi · berhenti = restart HP", "hidden · stop = restart phone")
    f.active -> t("aktif di kernel", "loaded in kernel")
    f.status == FileStatus.DELETED -> t("berkas sudah dihapus", "file was deleted")
    f.lastRun > 0 -> t("jalan ${HOUR.format(java.util.Date(f.lastRun * 1000))}", "ran ${HOUR.format(java.util.Date(f.lastRun * 1000))}")
    f.lastRun == -1L -> t("sudah dijalankan", "already run")
    f.type == FileType.OTHER -> t("bukan driver", "not a driver")
    else -> t("siap dimulai", "ready to run")
}

/** Kegunaan + deskripsi (+ peringatan kernel beda) untuk baris ketiga kartu. */
private fun detailLine(f: DriverFile): String {
    val warn = if (f.info.vermagicMatch == VermagicMatch.MISMATCH) t("⚠ kernel beda · ", "⚠ different kernel · ") else ""
    return warn + listOf(f.info.purpose, f.info.description).filter { it.isNotBlank() }.joinToString(" · ")
}

private val HOUR = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US)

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
fun ActionButton(f: DriverFile, work: Work, onToggle: () -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    if (f.type == FileType.OTHER) return
    if (f.status == FileStatus.DELETED && !f.active) return
    val pad = ButtonDefaults.ButtonWithIconContentPadding
    when {
        // Skrip yang sedang jalan bisa langsung dihentikan dari kartunya.
        work == Work.RUNNING && f.type == FileType.SH -> Button(onClick = onStop, colors = STOP_COLORS(), contentPadding = pad, modifier = modifier) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(t(" Berhenti", " Stop"))
        }
        work == Work.RUNNING -> OutlinedButton(onClick = {}, enabled = false, contentPadding = pad, modifier = modifier) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(t(" Proses…", " Working…"))
        }
        // Driver tersembunyi tidak bisa di-rmmod: hentikan dengan restart HP (ada konfirmasi).
        f.hidden -> Button(onClick = onToggle, colors = STOP_COLORS(), contentPadding = pad, modifier = modifier) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(t(" Restart", " Restart"))
        }
        work == Work.QUEUED -> OutlinedButton(onClick = {}, enabled = false, contentPadding = pad, modifier = modifier) {
            Text(t("Antre…", "Queued…"))
        }
        f.active -> Button(onClick = onToggle, colors = STOP_COLORS(), contentPadding = pad, modifier = modifier) {
            Icon(painterResource(R.drawable.ic_stop), contentDescription = null, modifier = Modifier.size(16.dp))
            Text(t(" Berhenti", " Stop"))
        }
        else -> Button(onClick = onToggle, colors = RUN_COLORS(), contentPadding = pad, modifier = modifier) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(if (f.lastRun != 0L) t(" Lagi", " Rerun") else t(" Mulai", " Run"))
        }
    }
}

/** Warna tombol: Mulai/Run hijau, Berhenti/Stop merah. */
@Composable
private fun RUN_COLORS() = ButtonDefaults.buttonColors(containerColor = RunGreen, contentColor = Color.Black)

@Composable
private fun STOP_COLORS() = ButtonDefaults.buttonColors(containerColor = StopRed, contentColor = Color.White)

/** Keadaan proses satu kartu: tidak sedang apa-apa, antre, atau sedang dikerjakan. */
enum class Work { IDLE, QUEUED, RUNNING }
