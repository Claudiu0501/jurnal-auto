package dk.jurnalauto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import dk.jurnalauto.data.prefs.ThemeMode

private val Teal = Color(0xFF0F6E6B)
private val TealDark = Color(0xFF7ED0CB)
private val Sand = Color(0xFFF6F3EE)
private val Ink = Color(0xFF1C2423)
private val CardLight = Color(0xFFFFFFFF)
private val Night = Color(0xFF101716)
private val NightCard = Color(0xFF1A2422)

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5F0EE),
    onPrimaryContainer = Color(0xFF073E3C),
    secondary = Color(0xFFC47B2B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF8E6CF),
    background = Sand,
    onBackground = Ink,
    surface = CardLight,
    onSurface = Ink,
    surfaceVariant = Color(0xFFE7EEEC),
    onSurfaceVariant = Color(0xFF4A5856),
    outline = Color(0xFFB7C4C2),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = TealDark,
    onPrimary = Color(0xFF003735),
    primaryContainer = Color(0xFF0C4F4C),
    onPrimaryContainer = Color(0xFFD5F0EE),
    secondary = Color(0xFFE2B06A),
    onSecondary = Color(0xFF3D2508),
    secondaryContainer = Color(0xFF5A3B12),
    background = Night,
    onBackground = Color(0xFFE6EEEC),
    surface = NightCard,
    onSurface = Color(0xFFE6EEEC),
    surfaceVariant = Color(0xFF24302E),
    onSurfaceVariant = Color(0xFFB7C4C2),
    outline = Color(0xFF5C6B69),
    error = Color(0xFFFFB4AB),
)

@Composable
fun JurnalAutoTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content,
    )
}
