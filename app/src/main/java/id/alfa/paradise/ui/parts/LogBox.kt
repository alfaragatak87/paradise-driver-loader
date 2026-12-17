// Kotak log gaya terminal (monospace) tanpa judul: output live, baris prompt, kolom jawaban (y/n/Enter/Stop) saat skrip jalan, Perbesar/Clear/Copy.
package id.alfa.paradise.ui.parts

import id.alfa.paradise.ui.t
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.alfa.paradise.log.Level
import id.alfa.paradise.log.LogLine
import id.alfa.paradise.ui.theme.Bad
import id.alfa.paradise.ui.theme.Cmd
import id.alfa.paradise.ui.theme.Muted
import id.alfa.paradise.ui.theme.Ok
import id.alfa.paradise.ui.theme.TerminalBg
import id.alfa.paradise.ui.theme.Warn

private val LOG_SMALL = 190.dp
private val LOG_BIG = 420.dp
private val PLAIN = Color(0xFFD1D5DB)

/** Aksi kotak log. [onSend]/[onStop] hanya dipakai saat ada skrip yang jalan. */
class LogActions(
    val onClear: () -> Unit,
    val onCopy: () -> Unit,
    val onSend: (String) -> Unit,
    val onStop: () -> Unit,
)

@Composable
fun LogBox(lines: List<LogLine>, partial: String, running: String?, actions: LogActions) {
    val list = rememberLazyListState()
    var big by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(lines.size, partial) {
        val last = lines.size + (if (partial.isNotEmpty()) 1 else 0) - 1
        if (last >= 0) list.scrollToItem(last)
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TerminalBg)) {
        Box(Modifier.fillMaxWidth().height(if (big) LOG_BIG else LOG_SMALL).padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (lines.isEmpty() && partial.isEmpty()) {
                Text(t("$ log hasil Mulai/Berhenti muncul di sini", "$ Run/Stop results appear here"), color = Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            LazyColumn(Modifier.fillMaxSize(), state = list) {
                items(lines) { LogRow(it) }
                if (partial.isNotEmpty()) item { Mono("$partial▌", Warn) }
            }
        }
        if (running != null) InputBar(running, actions)
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                t("${lines.size} baris", "${lines.size} lines"),
                color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
            TextButton(onClick = { big = !big }) { Text(if (big) t("Perkecil", "Shrink") else t("Perbesar", "Expand")) }
            TextButton(onClick = actions.onClear) { Text("Clear") }
            TextButton(onClick = actions.onCopy) { Text("Copy") }
        }
    }
}

/** Kolom jawaban untuk skrip yang bertanya (mis. "Lanjut? [y/n]"), plus tombol cepat. */
@Composable
private fun InputBar(running: String, actions: LogActions) {
    var text by rememberSaveable { mutableStateOf("") }
    val send = { actions.onSend(text); text = "" }
    Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
        Text(t("▶ $running sedang jalan. Ketik jawaban bila diminta:", "▶ $running is running. Type an answer when asked:"), color = Ok, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                placeholder = { Text(t("jawaban…", "answer…"), fontFamily = FontFamily.Monospace) },
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, color = PLAIN),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = send) { Icon(Icons.Filled.Send, contentDescription = t("Kirim", "Send"), tint = Ok) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { actions.onSend("y") }, label = { Text("y") })
            AssistChip(onClick = { actions.onSend("n") }, label = { Text("n") })
            AssistChip(onClick = { actions.onSend("") }, label = { Text("Enter") })
            AssistChip(onClick = actions.onStop, label = { Text("Stop", color = Bad) })
        }
    }
}

@Composable
private fun LogRow(l: LogLine) {
    val color = when (l.level) {
        Level.SUCCESS -> Ok
        Level.FAILED -> Bad
        Level.WARN -> Warn
        Level.CMD -> Cmd
        Level.INFO -> PLAIN
    }
    Mono(l.render(), color)
}

@Composable
private fun Mono(text: String, color: Color) =
    Text(text, color = color, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 16.sp)
