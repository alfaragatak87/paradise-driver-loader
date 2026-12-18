// Tab Sistem: satu kartu ringkasan (root, kernel, Android, driver berjalan, app & modul KSU), detail kernel
// dan daftar /proc/modules yang bisa dibuka-tutup (beranimasi), plus sakelar tampilkan semua berkas.
package id.alfa.paradise.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.alfa.paradise.R
import id.alfa.paradise.driver.KMod
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.ui.parts.TypeBadge
import id.alfa.paradise.ui.theme.Bolt
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemScreen(vm: Engine, contentPadding: PaddingValues) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showKernel by rememberSaveable { mutableStateOf(false) }
    var showMods by rememberSaveable { mutableStateOf(false) }
    val mods = ui.modules.filter { ui.moduleQuery.isBlank() || it.name.contains(ui.moduleQuery.trim(), ignoreCase = true) }
    PullToRefreshBox(ui.refreshing, vm::pullRefresh, Modifier.padding(contentPadding)) {
        LazyColumn(
            state = vm.systemList,
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { Text(t("Sistem", "System"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold) }
            item { Summary(ui, vm) }
            item {
                Section(t("Detail kernel", "Kernel details"), showKernel, { showKernel = !showKernel }) {
                    Mono("uname -r", ui.sys.kernel)
                    Mono("/proc/version", ui.sys.procVersion)
                    Mono("Build", ui.sys.rom)
                }
            }
            item { BackgroundCard(ui, vm) }
            item { ShowAllRow(ui, vm) }
            item {
                Section(t("Modul kernel aktif (${ui.modules.size})", "Loaded kernel modules (${ui.modules.size})"), showMods, { showMods = !showMods }) {
                    OutlinedTextField(
                        value = ui.moduleQuery, onValueChange = vm::setModuleQuery, singleLine = true,
                        label = { Text(t("Cari modul", "Search modules")) }, modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            if (showMods) items(mods, key = { it.name }) { ModuleRow(it, Modifier.animateItem()) }
        }
    }
}

/** Kartu ringkasan: semua info penting dalam baris label → nilai. */
@Composable
private fun Summary(ui: UiState, vm: Engine) {
    val s = ui.sys
    val module = when {
        ui.ksuModule == null -> t("belum terpasang", "not installed")
        !ui.ksuModuleOn -> t("${ui.ksuModule} · nonaktif", "${ui.ksuModule} · disabled")
        ui.ksuModule.removePrefix("v") == ui.appVersion -> t("${ui.ksuModule} · ✓ sinkron", "${ui.ksuModule} · ✓ in sync")
        else -> t("${ui.ksuModule} · ⚠ beda versi", "${ui.ksuModule} · ⚠ version differs")
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(R.drawable.ic_chip, if (ui.root == RootStatus.GRANTED) Ok else Warn, size = 40)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(s.device, fontWeight = FontWeight.Bold)
                    Text("Android ${s.android} · SDK ${s.sdk}", color = Muted, fontSize = 12.sp)
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Kv("Root", "${s.rootType} ${s.rootVersion}".trim(), if (ui.root == RootStatus.GRANTED) Ok else Warn)
            Kv("SELinux", s.selinux)
            Kv("Kernel", s.kernel.substringBefore("-"))
            Kv(t("Driver berjalan", "Running"), ui.running, if (ui.runningOn) Ok else null)
            Kv(t("Modul KSU", "KSU module"), module, if (ui.ksuModuleOn) Ok else null)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Kv(
                    t("Aplikasi", "App"),
                    ui.update?.let { t("v${ui.appVersion} → v${it.version} tersedia", "v${ui.appVersion} → v${it.version} available") } ?: "v${ui.appVersion}",
                    if (ui.update != null) Bolt else null, Modifier.weight(1f),
                )
                TextButton(onClick = { if (ui.update != null) vm.installUpdate() else vm.checkUpdate(force = true) }) {
                    Text(if (ui.update != null) t("Perbarui", "Update") else t("Cek", "Check"))
                }
            }
        }
    }
}

@Composable
private fun Kv(key: String, value: String, color: Color? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(key, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(0.38f))
        Text(
            value.ifBlank { "-" }, fontSize = 13.sp, textAlign = TextAlign.End,
            color = color ?: MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(0.62f),
        )
    }
}

/** Bagian yang bisa dibuka-tutup dengan panah berputar dan animasi buka/tutup. */
@Composable
private fun Section(title: String, open: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
    val angle by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    Card(Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.rotate(angle))
            }
            AnimatedVisibility(open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) { content() }
            }
        }
    }
}

@Composable
private fun Mono(key: String, value: String) {
    Text(key, color = Muted, fontSize = 12.sp)
    Text(value, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
}

/** Berjalan di latar: sakelar KeepService + izin optimasi baterai (membuka dialog pengaturan sistem). */
@Composable
private fun BackgroundCard(ui: UiState, vm: Engine) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(t("Berjalan di latar belakang", "Background running"), fontWeight = FontWeight.Bold)
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Tetap aktif di latar", "Keep running in background"), fontWeight = FontWeight.SemiBold)
                    Text(
                        t("Notifikasi kecil; status driver disinkronkan tiap 30 detik, jembatan selalu siap. Nyala lagi setelah HP restart.",
                            "Small notification; driver status synced every 30 s, bridge always ready. Starts again after reboot."),
                        color = Muted, fontSize = 12.sp,
                    )
                }
                Switch(checked = ui.keepAlive, onCheckedChange = vm::setKeepAlive)
            }
            HorizontalDivider(Modifier.padding(vertical = 10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(t("Optimasi baterai", "Battery optimization"), fontWeight = FontWeight.SemiBold)
                    Text(
                        if (ui.batteryFree) t("Diizinkan: Android tidak membatasi PDL di latar", "Allowed: Android does not restrict PDL in background")
                        else t("Masih dibatasi: Android bisa menutup PDL saat di latar", "Restricted: Android may close PDL in background"),
                        color = if (ui.batteryFree) Ok else Warn, fontSize = 12.sp,
                    )
                }
                if (!ui.batteryFree) {
                    val ctx = LocalContext.current
                    TextButton(onClick = {
                        runCatching { ctx.startActivity(vm.batteryIntent()) }
                            .recoverCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                    }) { Text(t("Izinkan", "Allow"), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun ShowAllRow(ui: UiState, vm: Engine) {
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

@Composable
private fun ModuleRow(m: KMod, modifier: Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(m.name, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            if (m.usedBy.isNotEmpty()) Text(t("  dipakai ${m.usedBy.size}", "  used by ${m.usedBy.size}"), color = Bolt, fontSize = 11.sp)
        }
        val used = if (m.usedBy.isEmpty()) "-" else m.usedBy.joinToString()
        Text(
            "${m.size / 1024} KB · ref ${m.refcnt} · ${m.state} · ${t("dipakai", "used by")}: $used",
            fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Muted,
        )
    }
}
