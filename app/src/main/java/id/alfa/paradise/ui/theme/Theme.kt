// Tema Material You gelap (dynamic color Android 12+) dan warna status yang dipakai badge/log.
package id.alfa.paradise.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val Ok = Color(0xFF4ADE80)
val Bad = Color(0xFFF87171)
val Warn = Color(0xFFFBBF24)
val Muted = Color(0xFF9CA3AF)
val Cmd = Color(0xFF60A5FA)
val TerminalBg = Color(0xFF0B0F0C)
val BrandViolet = Color(0xFF3A2580)
val BrandDeep = Color(0xFF15102E)
val Bolt = Color(0xFFFACC15)
val RunGreen = Color(0xFF22C55E)
val StopRed = Color(0xFFEF4444)

@Composable
fun ParadiseTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = dynamicDarkColorScheme(LocalContext.current), content = content)
}
