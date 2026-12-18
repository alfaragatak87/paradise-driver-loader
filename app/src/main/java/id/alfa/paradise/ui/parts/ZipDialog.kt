// Dialog isi zip: centang .ko/.sh yang mau dipasang, atau pasang zip sebagai modul root bila berisi module.prop.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.alfa.paradise.driver.ZipChoice
import id.alfa.paradise.driver.ZipItem
import id.alfa.paradise.ui.t
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Warn

/**
 * Input: isi zip; aksi pasang item terpilih, pasang sebagai modul root (null bila bukan modul), dan batal.
 */
@Composable
fun ZipDialog(c: ZipChoice, onInstall: (List<ZipItem>) -> Unit, onModule: (() -> Unit)?, onCancel: () -> Unit) {
    val picked = remember(c) { mutableStateListOf<String>().apply { addAll(c.items.map { it.name }) } }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(c.zipName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                Text(
                    if (c.items.isEmpty()) t("Tidak ada .ko / .sh di dalam zip ini.", "No .ko / .sh inside this zip.")
                    else t("Pilih yang mau dipasang ke /data/local/tmp:", "Choose what to install to /data/local/tmp:"),
                    style = MaterialTheme.typography.bodyMedium,
                )
                c.items.forEach { item ->
                    val on = item.name in picked
                    Row(
                        Modifier.fillMaxWidth().clickable { if (on) picked.remove(item.name) else picked.add(item.name) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = on, onCheckedChange = { if (it) picked.add(item.name) else picked.remove(item.name) })
                        Column(Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (item.size < 1024) "${item.size} B" else "${item.size / 1024} KB") + if (item.exists) t(" · sudah ada, akan ditimpa", " · exists, will be replaced") else "",
                                style = MaterialTheme.typography.bodySmall, color = if (item.exists) Warn else Muted,
                            )
                        }
                    }
                }
                if (onModule != null) {
                    Text(
                        t("Zip ini juga modul root (berisi module.prop).", "This zip is also a root module (contains module.prop)."),
                        style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(top = 10.dp),
                    )
                    TextButton(onClick = onModule) { Text(t("Pasang sebagai modul root", "Install as root module")) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onInstall(c.items.filter { it.name in picked }) }, enabled = picked.isNotEmpty()) {
                Text(t("Pasang (${picked.size})", "Install (${picked.size})"))
            }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(t("Batal", "Cancel")) } },
    )
}
