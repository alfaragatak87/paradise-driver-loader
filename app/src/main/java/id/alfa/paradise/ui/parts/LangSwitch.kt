// Sakelar bahasa di kanan atas: bendera Indonesia (kiri) dan Inggris (kanan), bisa diketuk atau digeser.
package id.alfa.paradise.ui.parts

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.alfa.paradise.ui.Lang

private val TRACK_W = 68.dp
private val THUMB_W = 32.dp
private const val DRAG_MIN = 6f

/**
 * Input: bahasa aktif dan callback ganti bahasa.
 * Ketuk = ganti bahasa; geser ke kanan = Inggris, geser ke kiri = Indonesia.
 */
@Composable
fun LangSwitch(lang: Lang, onChange: (Lang) -> Unit) {
    val en = lang == Lang.EN
    val x by animateDpAsState(if (en) TRACK_W - THUMB_W - 2.dp else 2.dp, label = "lang-thumb")
    Box(
        Modifier.size(TRACK_W, 34.dp).clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(lang) {
                detectHorizontalDragGestures { _, drag ->
                    if (drag > DRAG_MIN && !en) onChange(Lang.EN)
                    if (drag < -DRAG_MIN && en) onChange(Lang.ID)
                }
            }
            .clickable { onChange(if (en) Lang.ID else Lang.EN) }
            .semantics { contentDescription = if (en) "Language: English" else "Bahasa: Indonesia" },
    ) {
        Box(
            Modifier.offset(x = x, y = 2.dp).size(THUMB_W, 30.dp).clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary),
        )
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🇮🇩", fontSize = 16.sp)
            Text("🇬🇧", fontSize = 16.sp)
        }
    }
}
