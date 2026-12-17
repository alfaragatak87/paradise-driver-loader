// Activity tunggal: tema Material You gelap + 2 tab bawah (Beranda, Sistem) + snackbar hasil. State diambil dari Engine milik proses.
package id.alfa.paradise

import id.alfa.paradise.ui.t
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.alfa.paradise.log.Level
import id.alfa.paradise.ui.Engine
import id.alfa.paradise.ui.HomeScreen
import id.alfa.paradise.ui.SystemScreen
import id.alfa.paradise.ui.theme.ParadiseTheme
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    private val vm: Engine get() = (application as ParadiseApp).engine
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // BACK = pindah ke latar belakang (bukan menutup), supaya skrip yang jalan tetap hidup dan bisa dijawab lagi.
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        // Notifikasi dipakai saat skrip jalan di latar belakang (foreground service).
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent {
            ParadiseTheme {
                val ui by vm.ui.collectAsStateWithLifecycle()
                val snack = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    vm.log.results.collectLatest { r ->
                        val mark = if (r.level == Level.SUCCESS) t("✓ Berhasil", "✓ Success") else t("✗ Gagal", "✗ Failed")
                        snack.showSnackbar("$mark: ${r.text.take(SNACK_MAX)}")
                    }
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(snack) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = ui.tab == 0, onClick = { vm.setTab(0) },
                                icon = { Icon(Icons.Filled.Home, null) }, label = { Text(t("Beranda", "Home")) },
                            )
                            NavigationBarItem(
                                selected = ui.tab == 1, onClick = { vm.setTab(1) },
                                icon = { Icon(Icons.Filled.Build, null) }, label = { Text(t("Sistem", "System")) },
                            )
                        }
                    },
                ) { pad ->
                    if (ui.tab == 0) HomeScreen(vm, pad) else SystemScreen(vm, pad)
                }
            }
        }
    }

    /** Kembali dari MT Manager dll: scan ulang supaya berkas yang ditambah/ditimpa/dihapus langsung terlihat. */
    override fun onResume() {
        super.onResume()
        vm.sync()
    }

    private companion object {
        const val SNACK_MAX = 90
    }
}
