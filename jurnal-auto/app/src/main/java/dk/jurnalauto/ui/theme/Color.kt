package dk.jurnalauto.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val Alabaster = Color(0xFFF6F8FB)
val PureWhite = Color(0xFFFFFFFF)
val HairlineLight = Color(0xFFE8EEF5)
val InkDeep = Color(0xFF0F172A)
val SlateText = Color(0xFF64748B)
val MicroLabel = Color(0xFF94A3B8)
val Cobalt = Color(0xFF2563EB)
val CobaltSky = Color(0xFF0EA5E9)
val CobaltSoft = Color(0xFFEFF6FF)
val Emerald = Color(0xFF10B981)
val EmeraldTint = Color(0xFFECFDF5)
val AmberWarm = Color(0xFFD97706)
val AmberTint = Color(0xFFFFFBEB)
val MistTint = Color(0xFFF1F5F9)
val Coral = Color(0xFFEF4444)
val SkyGlow = Color(0xFFDBEAFE)
val MintGlow = Color(0xFFD1FAE5)
val ShadowSpot = Color(0x160F172A)
val ShadowAmbient = Color(0x0D0F172A)

val Obsidian = Color(0xFF0B1018)
val NavSurface = Color(0xFF0F1623)
val SlateCard = Color(0xFF141C2A)
val SlateElevated = Color(0xFF1B2538)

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
    val emeraldTint: Color,
    val heroStart: Color,
    val sky: Color,
    val cobalt: Color,
    val cobaltEnd: Color,
    val cobaltSoft: Color,
    val chipSelected: Color,
    val onChipSelected: Color,
    val slate: Color,
    val amber: Color,
    val amberTint: Color,
    val mistTint: Color,
    val coral: Color,
    val ink: Color,
    val muted: Color,
    val micro: Color,
    val navInactive: Color,
    val onEmerald: Color,
    val onCobalt: Color,
    val shadowSpot: Color,
    val shadowAmbient: Color,
    val isDark: Boolean,
)

val DarkJurnalPalette = JurnalPalette(
    background = Obsidian,
    nav = NavSurface,
    surface = SlateCard,
    surfaceElevated = SlateElevated,
    hairline = Color(0x14FFFFFF),
    hairlineStrong = Color(0xFF25324A),
    emerald = Emerald,
    emeraldPressed = Color(0xFF059669),
    emeraldHighlight = Color(0xFF34D399),
    emeraldSoft = Color(0x1F10B981),
    emeraldBorder = Color(0x3310B981),
    emeraldTint = Color(0x2210B981),
    heroStart = Color(0xFF162033),
    sky = CobaltSky,
    cobalt = Color(0xFF60A5FA),
    cobaltEnd = CobaltSky,
    cobaltSoft = Color(0x222563EB),
    chipSelected = Color(0xFF3B82F6),
    onChipSelected = Color.White,
    slate = Color(0xFF94A3B8),
    amber = Color(0xFFF59E0B),
    amberTint = Color(0x22D97706),
    mistTint = Color(0x2294A3B8),
    coral = Coral,
    ink = Color(0xFFF8FAFC),
    muted = Color(0xFF8B9BB4),
    micro = Color(0xFF8B9BB4),
    navInactive = Color(0xFF8B9BB4),
    onEmerald = Color(0xFF04140E),
    onCobalt = Color.White,
    shadowSpot = Color(0x66000000),
    shadowAmbient = Color(0x33000000),
    isDark = true,
)

val LightJurnalPalette = JurnalPalette(
    background = Alabaster,
    nav = PureWhite,
    surface = PureWhite,
    surfaceElevated = MistTint,
    hairline = HairlineLight,
    hairlineStrong = Color(0xFFD7E0EA),
    emerald = Emerald,
    emeraldPressed = Color(0xFF059669),
    emeraldHighlight = Color(0xFF34D399),
    emeraldSoft = EmeraldTint,
    emeraldBorder = Color(0x3310B981),
    emeraldTint = EmeraldTint,
    heroStart = PureWhite,
    sky = CobaltSky,
    cobalt = Cobalt,
    cobaltEnd = CobaltSky,
    cobaltSoft = CobaltSoft,
    chipSelected = Cobalt,
    onChipSelected = Color.White,
    slate = SlateText,
    amber = AmberWarm,
    amberTint = AmberTint,
    mistTint = MistTint,
    coral = Coral,
    ink = InkDeep,
    muted = SlateText,
    micro = MicroLabel,
    navInactive = SlateText,
    onEmerald = Color.White,
    onCobalt = Color.White,
    shadowSpot = ShadowSpot,
    shadowAmbient = ShadowAmbient,
    isDark = false,
)

val LocalJurnalPalette = staticCompositionLocalOf { LightJurnalPalette }
