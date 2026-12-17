// Tab Sistem: jenis root, info kernel, versi Android, sakelar tampilkan semua berkas, dan daftar /proc/modules (bisa dicari).
package id.alfa.paradise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.alfa.paradise.R
import id.alfa.paradise.driver.KMod
import id.alfa.paradise.ui.parts.TypeBadge
import id.alfa.paradise.ui.theme.Bolt
import id.alfa.paradise.ui.theme.Cmd
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Muted

@Composable
fun SystemScreen(vm: MainViewModel, contentPadding: PaddingValues) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui.sys
    var query by rememberSaveable { mutableStateOf("") }
    val mods = ui.modules.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(contentPadding),
    ) {
        item { Text("Sistem", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            InfoCard("Root", R.drawable.ic_bolt, Ok, listOf(
                "Status su" to ui.root.label,
                "Jenis root" to s.rootType,
                "Versi" to s.rootVersion,
                "SELinux" to s.selinux,
            ))
        }
        item {
            InfoCard("Kernel", R.drawable.ic_chip, Bolt, listOf(
                "uname -r" to s.kernel,
                "Paradise Kernel" to if (s.paradise) "Terdeteksi" else "Tidak terdeteksi (GKI stok)",
                "/proc/version" to s.procVersion,
            ))
        }
        item { InfoCard("Android", R.drawable.ic_terminal, Cmd, listOf("Versi" to "${s.android} (SDK ${s.sdk})", "Perangkat" to s.device, "Build" to s.rom)) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tampilkan semua berkas", fontWeight = FontWeight.SemiBold)
                        Text("Bawaan: hanya .ko dan .sh di /data/local/tmp", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = ui.showAll, onCheckedChange = vm::setShowAll, enabled = !ui.busy)
                }
            }
        }
        item {
            Text("/proc/modules (${ui.modules.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item {
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                label = { Text("Cari modul") }, modifier = Modifier.fillMaxWidth(),
            )
        }
        items(mods, key = { it.name }) { ModuleRow(it) }
    }
}

@Composable
private fun InfoCard(title: String, icon: Int, tint: Color, rows: List<Pair<String, String>>) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                TypeBadge(icon, tint, size = 36)
                Text(title, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
            }
            rows.filter { it.second.isNotBlank() }.forEach { (k, v) ->
                Text(k, color = Muted, fontSize = 12.sp)
                Text(v, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
            }
        }
    }
}

@Composable
private fun ModuleRow(m: KMod) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.name, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (m.usedBy.isNotEmpty()) {
                Text("  dipakai ${m.usedBy.size}", color = Bolt, fontSize = 11.sp)
            }
        }
        val used = if (m.usedBy.isEmpty()) "-" else m.usedBy.joinToString()
        Text(
            "${m.size / 1024} KB · ref ${m.refcnt} · ${m.state} · dipakai: $used",
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Muted,
        )
    }
}
