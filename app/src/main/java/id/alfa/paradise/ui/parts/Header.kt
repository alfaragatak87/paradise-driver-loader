// Header Beranda: judul + Sync, kartu status besar (Siap / Butuh izin root), badge Root Aktif & Driver Aktif, info perangkat.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.I18n
import id.alfa.paradise.ui.Lang
import id.alfa.paradise.ui.t
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.R
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.SysInfo
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.BrandDeep
import id.alfa.paradise.ui.theme.BrandViolet
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn

@Composable
fun Header(
    root: RootStatus, sys: SysInfo, paradise: String, paradiseOn: Boolean, activeDrivers: Int, busy: Boolean,
    onSync: () -> Unit, onLang: (Lang) -> Unit, version: String = "", manager: String? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Paradise Driver Loader", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (version.isNotBlank()) {
                Text(
                    "v$version", style = MaterialTheme.typography.labelMedium, color = Muted,
                    modifier = Modifier.padding(start = 6.dp, top = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            IconButton(onClick = onSync, enabled = !busy) { Icon(Icons.Filled.Refresh, contentDescription = "Sync") }
            LangSwitch(I18n.lang, onLang)
        }
        Spacer(Modifier.height(8.dp))
        StatusHero(root, sys, paradise, paradiseOn, activeDrivers, manager)
    }
}

@Composable
private fun StatusHero(root: RootStatus, sys: SysInfo, paradise: String, paradiseOn: Boolean, activeDrivers: Int, manager: String?) {
    val (title, hint, color) = when (root) {
        RootStatus.GRANTED -> Triple(t("Siap dipakai", "Ready"), t("Root aktif. Pasang driver, lalu tekan Mulai.", "Root active. Install a driver, then tap Run."), Ok)
        RootStatus.CHECKING -> Triple(t("Memeriksa root…", "Checking root…"), t("Tunggu sebentar.", "Please wait."), Warn)
        RootStatus.DENIED -> Triple(t("Izin root ditolak", "Root permission denied"), t("Izinkan app ini di manager root, lalu Cek Ulang.", "Allow this app in your root manager, then Check Again."), Bad)
        RootStatus.NO_ROOT -> if (manager != null) Triple(
            t("Izin root belum diberikan", "Root not granted yet"),
            t("Terdeteksi $manager. Izinkan app ini di menu Superuser.", "Detected $manager. Allow this app in the Superuser menu."), Warn,
        ) else Triple(
            t("HP belum di-root", "Phone is not rooted"),
            t("App ini butuh HP yang sudah di-root (KernelSU / Magisk / APatch).", "This app needs a rooted phone (KernelSU / Magisk / APatch)."), Bad,
        )
        RootStatus.DENIED -> Triple(t("Butuh izin root", "Root permission needed"), t("Buka manager KernelSU/Magisk, izinkan app ini.", "Open KernelSU/Magisk manager and allow this app."), Bad)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(BrandViolet, BrandDeep)))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_chip), contentDescription = null, tint = color)
            }
            Column(Modifier.padding(start = 14.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            LivePill(if (root == RootStatus.GRANTED) t("Root Aktif", "Root Active") else if (manager != null) t("$manager · belum diizinkan", "$manager · not granted") else root.label, color, root == RootStatus.GRANTED)
            LivePill(t("Driver Aktif: $activeDrivers", "Running drivers: $activeDrivers"), if (activeDrivers > 0) Ok else Color.White.copy(alpha = 0.7f), activeDrivers > 0)
        }
        Spacer(Modifier.height(12.dp))
        Text("${sys.device} · Android ${sys.android}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Text(
            listOf(sys.rootType.takeIf { it != "-" }, sys.rootVersion.ifBlank { null }, "Kernel ${sys.kernel.substringBefore("-")}").filterNotNull().joinToString(" · "),
            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f),
        )
        Text(
            t("Driver berjalan: $paradise", "Running: $paradise"),
            style = MaterialTheme.typography.bodySmall,
            color = if (paradiseOn) Ok else Muted,
        )
    }
}

/** Pil status dengan titik yang berdenyut halus saat [live] (root aktif / ada driver berjalan). */
@Composable
private fun LivePill(text: String, color: Color, live: Boolean) {
    val pulse = rememberInfiniteTransition(label = "pulse")
    val alpha by pulse.animateFloat(1f, 0.25f, infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse), label = "alpha")
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f), contentColor = color) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color.copy(alpha = if (live) alpha else 0.6f)))
            Text(text, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 6.dp))
        }
    }
}

private const val PULSE_MS = 900

@Composable
fun Pill(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f), contentColor = color) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Lingkaran ikon jenis berkas (.ko chip, .sh terminal, lainnya berkas). */
@Composable
fun TypeBadge(icon: Int, tint: Color, size: Int = 44) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size((size / 2).dp))
    }
}
