package dk.jurnalauto.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import dk.jurnalauto.data.prefs.ThemeMode

private fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

private val JurnalTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.8).sp).tabular(),
    displayMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.ExtraBold, fontSize = 44.sp, lineHeight = 48.sp, letterSpacing = (-0.6).sp).tabular(),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp).tabular(),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp).tabular(),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp).tabular(),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp).tabular(),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp).tabular(),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp).tabular(),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp).tabular(),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp).tabular(),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp).tabular(),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp).tabular(),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp).tabular(),
    labelSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 1.1.sp).tabular(),
)

private fun darkScheme(palette: JurnalPalette) = darkColorScheme(
    primary = palette.cobalt,
    onPrimary = palette.onCobalt,
    primaryContainer = palette.cobaltSoft,
    onPrimaryContainer = palette.cobalt,
    secondary = palette.sky,
    onSecondary = Color(0xFF041018),
    secondaryContainer = Color(0x2238BDF8),
    onSecondaryContainer = palette.sky,
    tertiary = palette.amber,
    background = palette.background,
    onBackground = palette.ink,
    surface = palette.surface,
    onSurface = palette.ink,
    surfaceVariant = palette.surfaceElevated,
    onSurfaceVariant = palette.muted,
    outline = palette.hairlineStrong,
    outlineVariant = palette.hairline,
    error = palette.coral,
    onError = Color.White,
)

private fun lightScheme(palette: JurnalPalette) = lightColorScheme(
    primary = palette.cobalt,
    onPrimary = palette.onCobalt,
    primaryContainer = palette.cobaltSoft,
    onPrimaryContainer = palette.cobalt,
    secondary = palette.sky,
    onSecondary = Color.White,
    secondaryContainer = Color(0x1A0284C7),
    onSecondaryContainer = palette.sky,
    tertiary = palette.amber,
    background = palette.background,
    onBackground = palette.ink,
    surface = palette.surface,
    onSurface = palette.ink,
    surfaceVariant = palette.surfaceElevated,
    onSurfaceVariant = palette.muted,
    outline = palette.hairlineStrong,
    outlineVariant = palette.hairline,
    error = palette.coral,
    onError = Color.White,
)

@Composable
fun JurnalAutoTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkJurnalPalette else LightJurnalPalette
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalJurnalPalette provides palette) {
        MaterialTheme(
            colorScheme = if (dark) darkScheme(palette) else lightScheme(palette),
            typography = JurnalTypography,
            content = content,
        )
    }
}
