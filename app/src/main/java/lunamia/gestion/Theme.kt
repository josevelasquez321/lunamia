package lunamia.gestion

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Brand = Color(0xFF8A4B2A)
val Cream = Color(0xFFFBF7F2)
val Sand = Color(0xFFF3E9DF)
val Ink = Color(0xFF3B2A22)
val Muted = Color(0xFF8A7B72)

private val colors = lightColorScheme(
    primary = Brand,
    onPrimary = Color.White,
    primaryContainer = Sand,
    onPrimaryContainer = Ink,
    secondary = Color(0xFFC9783F),
    onSecondary = Color.White,
    secondaryContainer = Sand,
    onSecondaryContainer = Ink,
    background = Cream,
    onBackground = Ink,
    surface = Cream,
    onSurface = Ink,
    surfaceVariant = Sand,
    onSurfaceVariant = Muted,
    surfaceContainer = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Sand,
    outline = Color(0xFFD9CABD),
    outlineVariant = Color(0xFFE6DBD0),
)

@Composable
fun LunamiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, content = content)
}

fun statusColor(status: String): Color = when (status) {
    "pagado" -> Color(0xFF2E7D32)
    "preparando" -> Color(0xFFC9783F)
    "despachado" -> Color(0xFF1565C0)
    "entregado" -> Color(0xFF5D4037)
    "cancelado" -> Color(0xFFB4442F)
    else -> Muted
}
