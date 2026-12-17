// Header Beranda: judul + Sync, kartu status besar (Siap / Butuh izin root), badge Root Aktif & Driver Aktif, info perangkat.
package id.alfa.paradise.ui.parts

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
fun Header(root: RootStatus, sys: SysInfo, paradise: String, activeDrivers: Int, busy: Boolean, onSync: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Paradise Driver Loader",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            IconButton(onClick = onSync, enabled = !busy) { Icon(Icons.Filled.Refresh, contentDescription = "Sync") }
        }
        Spacer(Modifier.height(8.dp))
        StatusHero(root, sys, paradise, activeDrivers)
    }
}

@Composable
private fun StatusHero(root: RootStatus, sys: SysInfo, paradise: String, activeDrivers: Int) {
    val (title, hint, color) = when (root) {
        RootStatus.GRANTED -> Triple("Siap dipakai", "Root aktif. Pasang driver, lalu tekan Mulai.", Ok)
        RootStatus.CHECKING -> Triple("Memeriksa root…", "Tunggu sebentar.", Warn)
        RootStatus.DENIED -> Triple("Izin root ditolak", "Izinkan app ini di manager root, lalu Cek Ulang.", Bad)
        RootStatus.NO_ROOT -> Triple("Butuh izin root", "Buka manager KernelSU/Magisk, izinkan app ini.", Bad)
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
            Pill(if (root == RootStatus.GRANTED) "● Root Aktif" else "○ ${root.label}", color)
            Pill("Driver Aktif: $activeDrivers", if (activeDrivers > 0) Ok else Color.White.copy(alpha = 0.7f))
        }
        Spacer(Modifier.height(12.dp))
        Text("${sys.device} · Android ${sys.android}", style = MaterialTheme.typography.bodyMedium, color = Color.White)
        Text(
            "${sys.rootType} ${sys.rootVersion}".trim() + " · Kernel ${sys.kernel.substringBefore("-")}",
            style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.7f),
        )
        Text(
            "Modul paradise: $paradise",
            style = MaterialTheme.typography.bodySmall,
            color = if (paradise.startsWith("belum")) Muted else Ok,
        )
    }
}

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
