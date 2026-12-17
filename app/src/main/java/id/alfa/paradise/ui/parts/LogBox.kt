// Kotak log gaya terminal (monospace) tanpa judul, dengan tombol Perbesar, Clear, dan Copy.
package id.alfa.paradise.ui.parts

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontFamily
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

@Composable
fun LogBox(lines: List<LogLine>, onClear: () -> Unit, onCopy: () -> Unit) {
    val list = rememberLazyListState()
    var big by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(lines.size) { if (lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(TerminalBg),
    ) {
        Box(Modifier.fillMaxWidth().height(if (big) LOG_BIG else LOG_SMALL).padding(horizontal = 10.dp, vertical = 8.dp)) {
            if (lines.isEmpty()) {
                Text("$ log hasil Mulai/Hentikan muncul di sini", color = Muted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
            LazyColumn(Modifier.fillMaxSize(), state = list) {
                items(lines) { LogRow(it) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${lines.size} baris",
                color = Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(start = 12.dp).weight(1f),
            )
            TextButton(onClick = { big = !big }) { Text(if (big) "Perkecil" else "Perbesar") }
            TextButton(onClick = onClear) { Text("Clear") }
            TextButton(onClick = onCopy) { Text("Copy") }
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
        Level.INFO -> androidx.compose.ui.graphics.Color(0xFFD1D5DB)
    }
    Text(
        l.render(),
        color = color,
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    )
}
