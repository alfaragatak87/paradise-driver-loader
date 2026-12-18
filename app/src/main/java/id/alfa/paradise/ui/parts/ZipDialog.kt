// Dialog isi zip: daftar .ko/.sh (yang cocok dengan kernel di atas + badge DISARANKAN), password bila terkunci,
// atau pasang zip sebagai modul root bila berisi module.prop.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.alfa.paradise.driver.ZipChoice
import id.alfa.paradise.driver.VermagicMatch
import id.alfa.paradise.driver.ZipItem
import id.alfa.paradise.ui.t
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.Warn

/** Input: isi zip; aksi pasang item terpilih (+password bila terkunci), pasang sebagai modul root (null bila bukan modul), batal. */
@Composable
fun ZipDialog(c: ZipChoice, onInstall: (List<ZipItem>, String?) -> Unit, onModule: (() -> Unit)?, onCancel: () -> Unit) {
    // Yang cocok dengan kernel di atas & otomatis dicentang; bila tidak ada yang cocok, semua dicentang.
    val items = remember(c) { c.items.sortedByDescending { it.match == true } }
    val initial = items.filter { it.match == true }.ifEmpty { items }
    val picked = remember(c) { mutableStateListOf<String>().apply { addAll(initial.map { it.name }) } }
    var password by remember(c) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(c.zipName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                Text(
                    if (items.isEmpty()) t("Tidak ada .ko / .sh di dalam zip ini.", "No .ko / .sh inside this zip.")
                    else t("${items.size} driver/skrip · pilih yang mau dipasang", "${items.size} drivers/scripts · choose what to install"),
                    style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(bottom = 6.dp),
                )
                items.forEachIndexed { i, item ->
                    if (i > 0) HorizontalDivider()
                    ItemRow(item, item.name in picked) { on -> if (on) picked.add(item.name) else picked.remove(item.name) }
                }
                if (c.encrypted) {
                    OutlinedTextField(
                        value = password, onValueChange = { password = it }, singleLine = true,
                        label = { Text(t("Password zip", "Zip password")) },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    )
                    Text(
                        t("Zip terkunci. Isi password lalu tekan Pasang.", "Locked zip. Enter the password, then tap Install."),
                        style = MaterialTheme.typography.bodySmall, color = Muted,
                    )
                }
                if (onModule != null) {
                    TextButton(onClick = onModule, modifier = Modifier.padding(top = 6.dp)) {
                        Text(t("Pasang sebagai modul root", "Install as root module"))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onInstall(items.filter { it.name in picked }, password.takeIf { c.encrypted }) },
                enabled = picked.isNotEmpty() && (!c.encrypted || password.isNotEmpty()),
            ) { Text(t("Pasang (${picked.size})", "Install (${picked.size})"), fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(t("Batal", "Cancel")) } },
    )
}

/** Satu baris: centang, nama + badge DISARANKAN, dan satu baris keterangan (ukuran · kernel · ditimpa). */
@Composable
private fun ItemRow(item: ZipItem, on: Boolean, onChange: (Boolean) -> Unit) {
    val size = if (item.size < 1024) "${item.size} B" else "${item.size / 1024} KB"
    val kernel = when (item.vmatch) {
        VermagicMatch.EXACT -> t("kernel cocok", "kernel match")
        VermagicMatch.COMPATIBLE -> t("kernel mirip (versi beda)", "similar kernel (other version)")
        VermagicMatch.MISMATCH -> t("kernel tidak cocok: ${item.vermagic?.substringBefore(' ')}", "kernel mismatch: ${item.vermagic?.substringBefore(' ')}")
        else -> item.kernelVer?.let { t("kernel $it (dari nama)", "kernel $it (from name)") }
    }
    val info = listOfNotNull(size, kernel, if (item.exists) t("akan ditimpa", "will replace") else null)
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!on) }.padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = on, onCheckedChange = onChange)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (item.match == true) {
                    Spacer(Modifier.width(6.dp))
                    Surface(shape = RoundedCornerShape(50), color = Ok.copy(alpha = 0.18f), contentColor = Ok) {
                        Text(
                            t("DISARANKAN", "RECOMMENDED"), fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Text(
                info.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = when {
                    item.exists -> Warn
                    item.match == false -> Muted.copy(alpha = 0.7f)
                    else -> Muted
                },
            )
        }
    }
}
