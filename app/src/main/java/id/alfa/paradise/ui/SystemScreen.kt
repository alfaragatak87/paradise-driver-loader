// Tab Sistem: jenis root, info kernel, versi Android, sakelar tampilkan semua berkas, dan daftar /proc/modules (bisa dicari).
package id.alfa.paradise.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemScreen(vm: Engine, contentPadding: PaddingValues) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val s = ui.sys
    val query = ui.moduleQuery
    val mods = ui.modules.filter { query.isBlank() || it.name.contains(query.trim(), ignoreCase = true) }
    PullToRefreshBox(ui.refreshing, vm::pullRefresh, Modifier.padding(contentPadding)) {
    LazyColumn(
        state = vm.systemList,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item { Text(t("Sistem", "System"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
        item {
            InfoCard("Root", R.drawable.ic_bolt, Ok, listOf(
                t("Status su", "su status") to ui.root.label,
                t("Jenis root", "Root type") to s.rootType,
                t("Versi", "Version") to s.rootVersion,
                "SELinux" to s.selinux,
            ))
        }
        item {
            InfoCard("Kernel", R.drawable.ic_chip, Bolt, listOf(
                "uname -r" to s.kernel,
                t("Modul paradise", "paradise module") to ui.paradise,
                "/proc/version" to s.procVersion,
            ))
        }
        item { AppCard(ui, vm) }
        item { ModuleCard(ui) }
        item { InfoCard("Android", R.drawable.ic_terminal, Cmd, listOf(t("Versi", "Version") to "${s.android} (SDK ${s.sdk})", t("Perangkat", "Device") to s.device, "Build" to s.rom)) }
        item {
            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(t("Tampilkan semua berkas", "Show all files"), fontWeight = FontWeight.SemiBold)
                        Text(t("Bawaan: hanya .ko dan .sh di /data/local/tmp", "Default: only .ko and .sh in /data/local/tmp"), color = Muted, fontSize = 12.sp)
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
                value = query, onValueChange = vm::setModuleQuery, singleLine = true,
                label = { Text(t("Cari modul", "Search modules")) }, modifier = Modifier.fillMaxWidth(),
            )
        }
        items(mods, key = { it.name }) { ModuleRow(it) }
    }
    }
}

/** Versi app + tombol cek pembaruan dari GitHub Releases. */
@Composable
private fun AppCard(ui: UiState, vm: Engine) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            TypeBadge(R.drawable.ic_bolt, Ok, size = 36)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text("Paradise Driver Loader v${ui.appVersion}", fontWeight = FontWeight.Bold)
                Text(
                    ui.update?.let { t("Versi baru v${it.version} tersedia", "New version v${it.version} available") }
                        ?: t("Pembaruan dicek otomatis dari GitHub", "Updates are checked automatically from GitHub"),
                    color = if (ui.update != null) Ok else Muted, fontSize = 12.sp,
                )
            }
            androidx.compose.material3.TextButton(onClick = { if (ui.update != null) vm.installUpdate() else vm.checkUpdate(force = true) }) {
                Text(if (ui.update != null) t("Perbarui", "Update") else t("Cek", "Check"))
            }
        }
    }
}

/** Status modul KernelSU "Paradise Driver Root" dan kecocokan versinya dengan app. */
@Composable
private fun ModuleCard(ui: UiState) {
    val m = ui.ksuModule
    val status = when {
        m == null -> t("Belum terpasang (unduh zip modul di halaman Releases GitHub)", "Not installed (get the module zip from the GitHub Releases page)")
        !ui.ksuModuleOn -> t("Terpasang $m, tapi nonaktif / akan dihapus", "Installed $m, but disabled / pending removal")
        else -> t("Terpasang & aktif ($m)", "Installed & active ($m)")
    }
    val sync = when {
        m == null -> "-"
        m.removePrefix("v") == ui.appVersion -> t("✓ Versi sama dengan app (v${ui.appVersion})", "✓ Same version as the app (v${ui.appVersion})")
        else -> t("⚠ Beda versi: modul $m, app v${ui.appVersion}. Pasang modul terbaru.", "⚠ Version mismatch: module $m, app v${ui.appVersion}. Install the latest module.")
    }
    InfoCard(
        t("Modul KernelSU", "KernelSU module"), R.drawable.ic_chip, if (m != null && ui.ksuModuleOn) Ok else Muted,
        listOf(
            t("Paradise Driver Root", "Paradise Driver Root") to status,
            t("Sinkron", "Sync") to sync,
        ),
    )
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
                Text(t("  dipakai ${m.usedBy.size}", "  used by ${m.usedBy.size}"), color = Bolt, fontSize = 11.sp)
            }
        }
        val used = if (m.usedBy.isEmpty()) "-" else m.usedBy.joinToString()
        Text(
            t("${m.size / 1024} KB · ref ${m.refcnt} · ${m.state} · dipakai: $used", "${m.size / 1024} KB · ref ${m.refcnt} · ${m.state} · used by: $used"),
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Muted,
        )
    }
}
