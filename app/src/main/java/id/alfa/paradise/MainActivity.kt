// Activity tunggal: tema Material You gelap + 2 tab bawah (Beranda, Sistem) + snackbar hasil. Scan ulang saat app kembali dibuka.
package id.alfa.paradise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import id.alfa.paradise.log.Level
import kotlinx.coroutines.flow.collectLatest
import id.alfa.paradise.ui.HomeScreen
import id.alfa.paradise.ui.MainViewModel
import id.alfa.paradise.ui.SystemScreen
import id.alfa.paradise.ui.theme.ParadiseTheme

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()
    private var firstResume = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // BACK = pindah ke latar belakang (bukan menutup), supaya skrip yang jalan tetap hidup dan bisa dijawab lagi.
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        setContent {
            ParadiseTheme {
                var tab by rememberSaveable { mutableIntStateOf(0) }
                val snack = remember { SnackbarHostState() }
                LaunchedEffect(Unit) {
                    vm.log.results.collectLatest { r ->
                        val mark = if (r.level == Level.SUCCESS) "✓ Berhasil" else "✗ Gagal"
                        snack.showSnackbar("$mark: ${r.text.take(SNACK_MAX)}")
                    }
                }
                Scaffold(
                    snackbarHost = { SnackbarHost(snack) },
                    bottomBar = {
                        NavigationBar {
                            NavigationBarItem(
                                selected = tab == 0, onClick = { tab = 0 },
                                icon = { Icon(Icons.Filled.Home, null) }, label = { Text("Beranda") },
                            )
                            NavigationBarItem(
                                selected = tab == 1, onClick = { tab = 1 },
                                icon = { Icon(Icons.Filled.Build, null) }, label = { Text("Sistem") },
                            )
                        }
                    },
                ) { pad ->
                    if (tab == 0) HomeScreen(vm, pad) else SystemScreen(vm, pad)
                }
            }
        }
    }

    /** Kembali dari MT Manager dll: scan ulang supaya berkas yang ditambah/ditimpa/dihapus langsung terlihat. */
    override fun onResume() {
        super.onResume()
        if (firstResume) firstResume = false else vm.sync()
    }

    private companion object {
        const val SNACK_MAX = 90
    }
}
