package dk.jurnalauto.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dk.jurnalauto.ui.theme.Cobalt
import dk.jurnalauto.ui.theme.Emerald
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import dk.jurnalauto.ui.theme.MintGlow
import dk.jurnalauto.ui.theme.SkyGlow

@Composable
fun JurnalAutoLogoMark(
    size: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.28f)),
    ) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(Cobalt, Emerald),
                start = Offset.Zero,
                end = Offset(this.size.width, this.size.height),
            ),
        )
        val road = Path().apply {
            moveTo(this@Canvas.size.width * 0.18f, this@Canvas.size.height * 0.70f)
            cubicTo(
                this@Canvas.size.width * 0.34f,
                this@Canvas.size.height * 0.62f,
                this@Canvas.size.width * 0.30f,
                this@Canvas.size.height * 0.38f,
                this@Canvas.size.width * 0.50f,
                this@Canvas.size.height * 0.42f,
            )
            cubicTo(
                this@Canvas.size.width * 0.68f,
                this@Canvas.size.height * 0.46f,
                this@Canvas.size.width * 0.62f,
                this@Canvas.size.height * 0.28f,
                this@Canvas.size.width * 0.78f,
                this@Canvas.size.height * 0.30f,
            )
        }
        drawPath(road, Color.White, style = Stroke(width = this.size.minDimension * 0.09f, cap = StrokeCap.Round))
        val pinX = this.size.width * 0.74f
        val pinY = this.size.height * 0.30f
        val pinR = this.size.minDimension * 0.11f
        drawCircle(Color.White, radius = pinR, center = Offset(pinX, pinY))
        val tip = Path().apply {
            moveTo(pinX - pinR * 0.72f, pinY + pinR * 0.35f)
            lineTo(pinX, pinY + pinR * 1.85f)
            lineTo(pinX + pinR * 0.72f, pinY + pinR * 0.35f)
            close()
        }
        drawPath(tip, Color.White)
        drawCircle(Cobalt, radius = pinR * 0.38f, center = Offset(pinX, pinY))
    }
}

@Composable
fun HeroRouteBackdrop(
    recording: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalJurnalPalette.current
    val animate = animationsAllowed()
    val transition = rememberInfiniteTransition(label = "heroRoute")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (recording) 4200 else 7200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
        ),
        label = "orbDrift",
    )
    val travel by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (recording) 2800 else 5200, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "markerTravel",
    )
    val motion = if (animate) drift else 0.35f
    val marker = if (animate) travel else 0.62f
    Canvas(modifier = modifier) {
        val glowPeak = if (palette.isDark) 0.14f else 0.10f
        val sky = if (palette.isDark) Cobalt else SkyGlow
        val mint = if (palette.isDark) Emerald else MintGlow
        val skyCenter = Offset(size.width * (0.18f + motion * 0.10f), size.height * (0.22f + motion * 0.06f))
        val mintCenter = Offset(size.width * (0.82f - motion * 0.08f), size.height * (0.18f + motion * 0.08f))
        val skyRadius = size.minDimension * 0.58f
        val mintRadius = size.minDimension * 0.50f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(sky.copy(alpha = glowPeak), Color.Transparent),
                center = skyCenter,
                radius = skyRadius,
            ),
            radius = skyRadius,
            center = skyCenter,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(mint.copy(alpha = glowPeak), Color.Transparent),
                center = mintCenter,
                radius = mintRadius,
            ),
            radius = mintRadius,
            center = mintCenter,
        )
        val road = Path().apply {
            moveTo(size.width * 0.06f, size.height * 0.62f)
            cubicTo(
                size.width * 0.28f,
                size.height * 0.18f,
                size.width * 0.46f,
                size.height * 0.86f,
                size.width * 0.68f,
                size.height * 0.40f,
            )
            cubicTo(
                size.width * 0.80f,
                size.height * 0.16f,
                size.width * 0.90f,
                size.height * 0.34f,
                size.width * 0.96f,
                size.height * 0.28f,
            )
        }
        drawPath(
            road,
            palette.cobalt.copy(alpha = 0.18f),
            style = Stroke(width = 10f, cap = StrokeCap.Round),
        )
        drawPath(
            road,
            palette.cobalt.copy(alpha = 0.55f),
            style = Stroke(
                width = 2.4f,
                cap = StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 12f)),
            ),
        )
        val measure = PathMeasure()
        measure.setPath(road, false)
        val point = measure.getPosition(measure.length * marker)
        drawCircle(palette.emerald.copy(alpha = 0.22f), radius = 16f, center = point)
        drawCircle(palette.cobalt, radius = 6.5f, center = point)
        drawCircle(Color.White, radius = 2.6f, center = point)
    }
}

@Composable
fun EmptyRouteIllustration(modifier: Modifier = Modifier) {
    val palette = LocalJurnalPalette.current
    val animate = animationsAllowed()
    val transition = rememberInfiniteTransition(label = "emptyRoute")
    val bob by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pinBob",
    )
    val lift = if (animate) bob else 0.4f
    Canvas(modifier = modifier.size(width = 168.dp, height = 92.dp)) {
        val road = Path().apply {
            moveTo(size.width * 0.08f, size.height * 0.72f)
            cubicTo(
                size.width * 0.30f,
                size.height * 0.78f,
                size.width * 0.38f,
                size.height * 0.28f,
                size.width * 0.58f,
                size.height * 0.40f,
            )
            cubicTo(
                size.width * 0.74f,
                size.height * 0.50f,
                size.width * 0.78f,
                size.height * 0.30f,
                size.width * 0.90f,
                size.height * 0.34f,
            )
        }
        drawPath(road, palette.cobalt.copy(alpha = 0.18f), style = Stroke(width = 12f, cap = StrokeCap.Round))
        drawPath(
            road,
            palette.cobalt,
            style = Stroke(
                width = 3f,
                cap = StrokeCap.Round,
                pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 10f)),
            ),
        )
        drawCircle(palette.emerald, radius = 6f, center = Offset(size.width * 0.08f, size.height * 0.72f))
        val pinX = size.width * 0.90f
        val pinY = size.height * (0.30f - lift * 0.06f)
        drawCircle(palette.cobalt, radius = 9f, center = Offset(pinX, pinY))
        val tip = Path().apply {
            moveTo(pinX - 6f, pinY + 4f)
            lineTo(pinX, pinY + 16f)
            lineTo(pinX + 6f, pinY + 4f)
            close()
        }
        drawPath(tip, palette.cobalt)
        drawCircle(Color.White, radius = 3.2f, center = Offset(pinX, pinY))
    }
}
