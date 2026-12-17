// Header Beranda: judul, ikon Sync, badge Root Aktif (kiri) & Driver Aktif (kanan), ringkasan perangkat + Paradise Kernel.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.driver.SysInfo
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn

@Composable
fun Header(root: RootStatus, sys: SysInfo, activeDrivers: Int, busy: Boolean, onSync: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Paradise Driver Loader",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            if (busy) CircularProgressIndicator(Modifier.padding(end = 8.dp).height(20.dp), strokeWidth = 2.dp)
            IconButton(onClick = onSync, enabled = !busy) { Icon(Icons.Filled.Refresh, contentDescription = "Sync") }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val rootColor = when (root) {
                RootStatus.GRANTED -> Ok
                RootStatus.CHECKING -> Warn
                else -> Bad
            }
            Pill(root.label, rootColor)
            Pill("Driver Aktif: $activeDrivers", if (activeDrivers > 0) Ok else Muted)
        }
        Spacer(Modifier.height(10.dp))
        Text("${sys.device} · Android ${sys.android} (SDK ${sys.sdk})", style = MaterialTheme.typography.bodyMedium)
        Text("Kernel ${sys.kernel}", style = MaterialTheme.typography.bodySmall, color = Muted)
        val paradise = if (sys.paradise) "Paradise Kernel: terdeteksi" else "Paradise Kernel: tidak terdeteksi (GKI stok)"
        Text(paradise, style = MaterialTheme.typography.bodySmall, color = if (sys.paradise) Ok else Muted)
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
