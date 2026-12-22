package dk.jurnalauto.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import dk.jurnalauto.domain.TripClassification
import dk.jurnalauto.ui.theme.LocalJurnalPalette

val HeroCardShape = RoundedCornerShape(28.dp)
val ListCardShape = RoundedCornerShape(20.dp)
val ButtonShape = RoundedCornerShape(16.dp)
val PillShape = RoundedCornerShape(50)
val DockShape = RoundedCornerShape(28.dp)

@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f,
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "pressScale",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

@Composable
fun rememberPressInteraction(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
fun hapticClick(type: HapticFeedbackType = HapticFeedbackType.LongPress, onClick: () -> Unit): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        haptics.performHapticFeedback(type)
        onClick()
    }
}

@Composable
fun animationsAllowed(): Boolean {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    return lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    hero: Boolean = false,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val shape = if (hero) HeroCardShape else ListCardShape
    Card(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = palette.shadowAmbient,
                spotColor = palette.shadowSpot,
            ),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, palette.hairline),
    ) {
        Column(Modifier.padding(contentPadding)) { content() }
    }
}

@Composable
fun HeroSummaryCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    SoftCard(modifier = modifier, hero = true, contentPadding = 22.dp, content = content)
}

@Composable
fun ClassificationSplitBar(
    classification: TripClassification,
    businessLabel: String,
    privateLabel: String,
    onClassify: (TripClassification) -> Unit,
) {
    val palette = LocalJurnalPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surface)
            .border(1.dp, palette.hairline, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SplitChoice(
            selected = classification == TripClassification.BUSINESS,
            label = businessLabel,
            icon = Icons.Outlined.Work,
            selectedBackground = palette.emeraldTint,
            selectedContent = if (palette.isDark) palette.emeraldHighlight else palette.emeraldPressed,
            onClick = { onClassify(TripClassification.BUSINESS) },
            modifier = Modifier.weight(1f),
        )
        SplitChoice(
            selected = classification == TripClassification.PRIVATE,
            label = privateLabel,
            icon = Icons.Outlined.Home,
            selectedBackground = if (palette.isDark) palette.surfaceElevated else palette.mistTint,
            selectedContent = if (palette.isDark) palette.ink else Color(0xFF334155),
            onClick = { onClassify(TripClassification.PRIVATE) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SplitChoice(
    selected: Boolean,
    label: String,
    icon: ImageVector,
    selectedBackground: Color,
    selectedContent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val background by animateColorAsState(
        targetValue = if (selected) selectedBackground else Color.Transparent,
        animationSpec = tween(220),
        label = "splitBg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) selectedContent else palette.muted,
        animationSpec = tween(220),
        label = "splitFg",
    )
    val click = hapticClick(onClick = onClick)
    Row(
        modifier = modifier
            .pressScale(interaction)
            .clip(RoundedCornerShape(12.dp))
            .background(background)
            .clickable(interactionSource = interaction, indication = null, onClick = click)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = LocalJurnalPalette.current.micro,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier.padding(top = 6.dp, bottom = 2.dp),
    )
}

@Composable
fun IconBadge(
    icon: ImageVector,
    tint: Color = LocalJurnalPalette.current.emerald,
    background: Color = tint.copy(alpha = 0.14f),
    size: Dp = 40.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(background),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(size * 0.48f))
    }
}

@Composable
fun PulsingRadar(
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp,
) {
    val animate = active && animationsAllowed()
    Box(modifier.size(22.dp), contentAlignment = Alignment.Center) {
        if (animate) {
            val transition = rememberInfiniteTransition(label = "radar")
            val progress by transition.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
                label = "radarProgress",
            )
            Box(
                Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        val halo = 0.45f + progress * 0.55f
                        scaleX = halo * 1.7f
                        scaleY = halo * 1.7f
                        alpha = (1f - progress) * 0.45f
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
        Box(
            Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(color),
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color,
    pulsing: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val interaction = rememberPressInteraction()
    val click = if (onClick != null) hapticClick(HapticFeedbackType.TextHandleMove, onClick) else null
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .pressScale(interaction)
            .clip(PillShape)
            .background(color.copy(alpha = 0.14f))
            .then(
                if (click != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = click)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        PulsingRadar(active = pulsing, color = color, dotSize = 7.dp)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = color, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ScrollableChipRow(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun ChipLabel(text: String) {
    Text(text = text, maxLines = 1, softWrap = false)
}

@Composable
fun JurnalFilterChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val background by animateColorAsState(
        targetValue = if (selected) palette.chipSelected else palette.surface,
        animationSpec = tween(220),
        label = "chipBg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) palette.onChipSelected else palette.ink,
        animationSpec = tween(220),
        label = "chipFg",
    )
    val border by animateColorAsState(
        targetValue = if (selected) palette.chipSelected else palette.hairline,
        animationSpec = tween(220),
        label = "chipBorder",
    )
    val selectedScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.98f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "chipSelect",
    )
    val click = hapticClick(HapticFeedbackType.TextHandleMove, onClick)
    Box(
        modifier = Modifier
            .pressScale(interaction)
            .graphicsLayer {
                scaleX *= selectedScale
                scaleY *= selectedScale
            }
            .clip(PillShape)
            .background(background)
            .border(1.dp, border, PillShape)
            .clickable(interactionSource = interaction, indication = null, onClick = click)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun ClassificationChip(
    classification: TripClassification,
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    CategoryBadge(
        classification = classification,
        label = label,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
fun CategoryBadge(
    classification: TripClassification,
    label: String,
    selected: Boolean = true,
    onClick: (() -> Unit)? = null,
) {
    val palette = LocalJurnalPalette.current
    val accent = when (classification) {
        TripClassification.BUSINESS -> palette.emerald
        TripClassification.PRIVATE -> palette.slate
        TripClassification.UNCLASSIFIED -> palette.amber
    }
    val tint = when (classification) {
        TripClassification.BUSINESS -> palette.emeraldTint
        TripClassification.PRIVATE -> palette.mistTint
        TripClassification.UNCLASSIFIED -> palette.amberTint
    }
    val interaction = rememberPressInteraction()
    val background by animateColorAsState(
        targetValue = if (selected) tint else palette.surfaceElevated,
        animationSpec = tween(220),
        label = "badgeBg",
    )
    val content by animateColorAsState(
        targetValue = if (selected) accent else palette.muted,
        animationSpec = tween(220),
        label = "badgeFg",
    )
    val click = onClick?.let { hapticClick(HapticFeedbackType.TextHandleMove, it) }
    Box(
        modifier = Modifier
            .pressScale(interaction)
            .clip(PillShape)
            .background(background)
            .then(
                if (click != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null, onClick = click)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            color = content,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    danger: Boolean = false,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val click = hapticClick(onClick = onClick)
    Button(
        onClick = click,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pressScale(interaction),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) palette.coral else palette.cobalt,
            contentColor = if (danger) Color.White else palette.onCobalt,
            disabledContainerColor = palette.surfaceElevated,
            disabledContentColor = palette.muted,
        ),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val click = hapticClick(HapticFeedbackType.TextHandleMove, onClick)
    OutlinedButton(
        onClick = click,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .pressScale(interaction),
        shape = ButtonShape,
        border = BorderStroke(1.dp, palette.hairlineStrong),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.ink),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = palette.cobalt)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun Metric(label: String, value: String, modifier: Modifier = Modifier, accent: Color? = null) {
    Column(modifier, horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (accent != null) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Spacer(Modifier.width(6.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SummaryRow(
    leftLabel: String,
    leftValue: String,
    midLabel: String,
    midValue: String,
    rightLabel: String,
    rightValue: String,
) {
    val hairline = LocalJurnalPalette.current.hairlineStrong
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Metric(leftLabel, leftValue, Modifier.weight(1f))
        Box(Modifier.width(1.dp).height(36.dp).background(hairline))
        Metric(midLabel, midValue, Modifier.weight(1f).padding(start = 12.dp))
        Box(Modifier.width(1.dp).height(36.dp).background(hairline))
        Metric(rightLabel, rightValue, Modifier.weight(1f).padding(start = 12.dp))
    }
}

@Composable
fun HairlineDivider(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(LocalJurnalPalette.current.hairline),
    )
}

@Composable
fun TabularText(
    text: String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
) {
    Text(
        text = text,
        modifier = modifier,
        style = style.copy(fontFeatureSettings = "tnum"),
        color = color,
        fontWeight = fontWeight,
    )
}

@Composable
fun AnimatedTabularValue(
    target: Float,
    formatter: (Float) -> String,
    modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.displayMedium,
    color: Color = LocalJurnalPalette.current.ink,
    fontWeight: FontWeight = FontWeight.Bold,
) {
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "animatedValue",
    )
    TabularText(
        text = formatter(animated),
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = fontWeight,
    )
}

@Composable
fun GradientCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    danger: Boolean = false,
) {
    val palette = LocalJurnalPalette.current
    val interaction = rememberPressInteraction()
    val click = hapticClick(onClick = onClick)
    val brush = if (danger) {
        Brush.horizontalGradient(listOf(palette.coral, Color(0xFFF87171)))
    } else {
        Brush.horizontalGradient(listOf(palette.cobalt, palette.cobaltEnd))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .pressScale(interaction)
            .shadow(
                elevation = 8.dp,
                shape = ButtonShape,
                ambientColor = palette.cobalt.copy(alpha = 0.18f),
                spotColor = palette.cobalt.copy(alpha = 0.28f),
            )
            .clip(ButtonShape)
            .background(brush)
            .clickable(interactionSource = interaction, indication = null, onClick = click),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
