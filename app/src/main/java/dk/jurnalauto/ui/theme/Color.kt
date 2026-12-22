package dk.jurnalauto.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val Obsidian = Color(0xFF0B1018)
val NavSurface = Color(0xFF0F1623)
val SlateCard = Color(0xFF141C2A)
val SlateElevated = Color(0xFF1B2538)
val HairlineDark = Color(0x14FFFFFF)
val HairlineStrongDark = Color(0xFF25324A)
val Emerald = Color(0xFF10B981)
val EmeraldPressed = Color(0xFF059669)
val EmeraldHighlight = Color(0xFF34D399)
val EmeraldSoft = Color(0x1F10B981)
val EmeraldBorder = Color(0x3310B981)
val HeroStart = Color(0xFF162624)
val Sky = Color(0xFF38BDF8)
val SkySoft = Color(0xFF60A5FA)
val SlateMuted = Color(0xFF94A3B8)
val NavInactive = Color(0xFF8B9BB4)
val Amber = Color(0xFFF59E0B)
val Coral = Color(0xFFEF4444)
val Ink = Color(0xFFF8FAFC)
val InkMuted = Color(0xFF8B9BB4)

val LightBackground = Color(0xFFF4F7FB)
val LightSurface = Color(0xFFFFFFFF)
val LightElevated = Color(0xFFEEF3F8)
val LightHairline = Color(0x1A0B1018)
val LightHairlineStrong = Color(0xFFD5DEE8)
val LightInk = Color(0xFF0B1018)
val LightMuted = Color(0xFF5B6B80)
val LightHeroStart = Color(0xFFE7F6F0)
val LightNav = Color(0xFFF8FAFC)

@Immutable
data class JurnalPalette(
    val background: Color,
    val nav: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val hairlineStrong: Color,
    val emerald: Color,
    val emeraldPressed: Color,
    val emeraldHighlight: Color,
    val emeraldSoft: Color,
    val emeraldBorder: Color,
    val heroStart: Color,
    val sky: Color,
    val slate: Color,
    val amber: Color,
    val coral: Color,
    val ink: Color,
    val muted: Color,
    val navInactive: Color,
    val onEmerald: Color,
    val isDark: Boolean,
)

val DarkJurnalPalette = JurnalPalette(
    background = Obsidian,
    nav = NavSurface,
    surface = SlateCard,
    surfaceElevated = SlateElevated,
    hairline = HairlineDark,
    hairlineStrong = HairlineStrongDark,
    emerald = Emerald,
    emeraldPressed = EmeraldPressed,
    emeraldHighlight = EmeraldHighlight,
    emeraldSoft = EmeraldSoft,
    emeraldBorder = EmeraldBorder,
    heroStart = HeroStart,
    sky = Sky,
    slate = SlateMuted,
    amber = Amber,
    coral = Coral,
    ink = Ink,
    muted = InkMuted,
    navInactive = NavInactive,
    onEmerald = Color(0xFF04140E),
    isDark = true,
)

val LightJurnalPalette = JurnalPalette(
    background = LightBackground,
    nav = LightNav,
    surface = LightSurface,
    surfaceElevated = LightElevated,
    hairline = LightHairline,
    hairlineStrong = LightHairlineStrong,
    emerald = EmeraldPressed,
    emeraldPressed = Color(0xFF047857),
    emeraldHighlight = Emerald,
    emeraldSoft = Color(0x1F059669),
    emeraldBorder = Color(0x33059669),
    heroStart = LightHeroStart,
    sky = Color(0xFF0284C7),
    slate = Color(0xFF64748B),
    amber = Color(0xFFD97706),
    coral = Color(0xFFDC2626),
    ink = LightInk,
    muted = LightMuted,
    navInactive = LightMuted,
    onEmerald = Color.White,
    isDark = false,
)

val LocalJurnalPalette = staticCompositionLocalOf { DarkJurnalPalette }
