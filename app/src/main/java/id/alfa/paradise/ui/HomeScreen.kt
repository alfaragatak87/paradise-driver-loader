// Tab Beranda: header status, tombol Upload & Pasang, panduan, banner konflik, kotak log, filter + daftar Driver Terpasang.
package id.alfa.paradise.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.alfa.paradise.driver.ChainOffer
import id.alfa.paradise.driver.DriverFile
import id.alfa.paradise.driver.FileStatus
import id.alfa.paradise.driver.RootStatus
import id.alfa.paradise.ui.parts.ConflictBanner
import id.alfa.paradise.ui.parts.DriverCard
import id.alfa.paradise.ui.parts.DriverFilter
import id.alfa.paradise.ui.parts.DriverSheet
import id.alfa.paradise.ui.parts.FilterRow
import id.alfa.paradise.ui.parts.GuideCard
import id.alfa.paradise.ui.parts.Header
import id.alfa.paradise.ui.parts.LogActions
import id.alfa.paradise.ui.parts.ZipDialog
import id.alfa.paradise.ui.parts.RootHelpCard
import id.alfa.paradise.ui.parts.ModuleCard
import id.alfa.paradise.ui.parts.UpdateCard
import id.alfa.paradise.ui.parts.LogBox
import id.alfa.paradise.ui.parts.Work
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.StopRed

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: Engine, contentPadding: PaddingValues) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val logs by vm.log.lines.collectAsStateWithLifecycle()
    val partial by vm.log.partial.collectAsStateWithLifecycle()
    val running by vm.runner.active.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val filter = ui.filter
    val shown = ui.files.filter(filter.keep)
        .sortedWith(compareByDescending<DriverFile> { it.running }.thenBy { it.status == FileStatus.DELETED })
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::upload)
    }

    PullToRefreshBox(ui.refreshing, vm::pullRefresh, Modifier.padding(contentPadding)) {
    LazyColumn(
        state = vm.homeList,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().imePadding(),
    ) {
        item { Header(ui.root, ui.sys, ui.running, ui.runningOn, ui.activeDrivers, ui.busy, vm::sync, vm::setLang, ui.appVersion, ui.rootManager) }
        item {
            if (ui.root == RootStatus.GRANTED) {
                Button(
                    onClick = { picker.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text(t("  Upload & Pasang Driver", "  Upload & Install Driver"))
                }
            } else {
                Button(onClick = vm::checkRoot, enabled = !ui.busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(t("Cek Ulang / Minta Izin Root", "Check Again / Request Root"))
                }
            }
        }
        if (ui.root == RootStatus.DENIED || ui.root == RootStatus.NO_ROOT) {
            item(key = "roothelp") {
                val canOpen = remember { vm.rootManagerIntent() != null }
                Box(Modifier.animateItem()) { RootHelpCard(ui.rootManager, if (canOpen) vm::openRootManager else null, vm::checkRoot) }
            }
        }
        ui.update?.let { u -> item(key = "update") { Box(Modifier.animateItem()) { UpdateCard(u, ui.appVersion, ui.updatePct, vm::installUpdate) { vm.openUrl(u.pageUrl) } } } }
        if (ui.root == RootStatus.GRANTED && (ui.ksuModule == null || ui.moduleInstall == 101) && !ui.moduleHintHidden) {
            item(key = "module") {
                Box(Modifier.animateItem()) { ModuleCard(ui.moduleInstall, vm::installModule, vm::rebootForModule, vm::hideModuleHint) }
            }
        }
        if (ui.showGuide) item(key = "guide") { Box(Modifier.animateItem()) { GuideCard(vm::dismissGuide) } }
        ui.conflict?.let { c -> item(key = "conflict") { Box(Modifier.animateItem()) { ConflictBanner(c, !ui.busy, vm::resolve) } } }
        item {
            val actions = LogActions(vm.log::clear, { copy(ctx, vm.log.text()) }, vm::sendInput, vm::stopScript)
            LogBox(logs, partial, running, actions)
        }
        item {
            Text(t("Driver Terpasang", "Installed Drivers"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item { FilterRow(ui.files, filter, vm::setFilter) }
        if (shown.isEmpty()) {
            item { EmptyHint(filter) }
        }
        items(shown, key = { it.name + it.status }) { f ->
            Box(Modifier.animateItem()) { DriverCard(f, workOf(ui, f.name), onOpen = { vm.openSheet(f.name) }, onToggle = { vm.toggle(f.name) }, onStop = vm::stopScript, onRerun = { vm.askRerun(f.name) }) }
        }
    }
    }
    ui.sheet?.let { name -> ui.files.firstOrNull { it.name == name } }?.let { f ->
        DriverSheet(
            f, workOf(ui, f.name),
            onDismiss = { vm.openSheet(null) },
            onToggle = { vm.toggle(f.name) },
            onDelete = { vm.delete(f.name) },
            onForget = { vm.forget(f.name) },
            onStop = vm::stopScript,
        )
    }
    ui.chain?.let { ChainDialog(it, vm::acceptChain, vm::dismissChain) }
    if (ui.confirmReboot) RebootDialog(vm::rebootPhone, vm::dismissReboot)
    ui.zipChoice?.let { z -> ZipDialog(z, vm::installFromZip, if (z.isModule) ({ vm.installZipAsModule(); Unit }) else null, vm::cancelZip) }
    ui.confirmRerun?.let { RerunDialog(it, vm::rerunConfirmed, vm::dismissRerun) }
}

/** Konfirmasi restart HP untuk menghentikan driver yang tersembunyi dari /proc/modules. */
/** Konfirmasi menjalankan ulang driver yang masih berjalan tersembunyi. */
@Composable
private fun RerunDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Jalankan ulang $name?", "Run $name again?")) },
        text = {
            Text(
                t(
                    "Driver ini masih berjalan (tersembunyi). Menjalankan ulang akan memuat salinan baru di atasnya, jadi bisa termuat dobel. " +
                        "Untuk mulai bersih, restart HP dulu lalu tekan Mulai.",
                    "This driver is still running (hidden). Running it again loads a new copy on top, so it may be loaded twice. " +
                        "For a clean start, restart the phone first and then tap Run.",
                ),
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(t("Jalankan ulang", "Run again")) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Batal", "Cancel")) } },
    )
}

@Composable
private fun RebootDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Restart HP untuk menghentikan?", "Restart phone to stop it?")) },
        text = {
            Text(
                t(
                    "Driver ini menyembunyikan diri dari /proc/modules sehingga tidak bisa dihentikan dengan rmmod. " +
                        "Satu-satunya cara menghentikannya adalah restart HP. Simpan pekerjaanmu dulu.",
                    "This driver hides itself from /proc/modules, so it cannot be stopped with rmmod. " +
                        "The only way to stop it is to restart the phone. Save your work first.",
                ),
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(t("Restart sekarang", "Restart now"), color = StopRed) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Batal", "Cancel")) } },
    )
}

@Composable
private fun ChainDialog(offer: ChainOffer, onAccept: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(offer.title) },
        text = { Text(offer.message + "\n\n" + offer.steps.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")) },
        confirmButton = {
            TextButton(onClick = onAccept) { Text(if (offer.unload) t("Berhenti Berurutan", "Stop in Order") else t("Mulai Berurutan", "Run in Order")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Batal", "Cancel")) } },
    )
}

private fun workOf(ui: UiState, name: String) = when (name) {
    ui.working -> Work.RUNNING
    in ui.queued -> Work.QUEUED
    else -> Work.IDLE
}

@Composable
private fun EmptyHint(filter: DriverFilter) {
    val text = when (filter) {
        DriverFilter.ACTIVE -> t("Belum ada driver yang jalan. Tekan Mulai di salah satu kartu.", "No driver is running yet. Tap Run on one of the cards.")
        else -> t("Belum ada berkas di sini. Tekan Upload & Pasang Driver, atau taruh .ko/.sh di /data/local/tmp.", "No files here yet. Tap Upload & Install Driver, or put a .ko/.sh in /data/local/tmp.")
    }
    Text(text, color = Muted, style = MaterialTheme.typography.bodyMedium)
}

private fun copy(ctx: Context, text: String) {
    val cm = ctx.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Paradise log", text))
    Toast.makeText(ctx, t("Log disalin", "Log copied"), Toast.LENGTH_SHORT).show()
}
