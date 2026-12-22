package dk.jurnalauto.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import dk.jurnalauto.ui.theme.LocalJurnalPalette

fun downsampleRoute(points: List<MapPoint>, maxPoints: Int = 40): List<MapPoint> {
    if (points.size <= maxPoints) return points
    val lastIndex = points.lastIndex
    return (0 until maxPoints).map { index ->
        val source = if (index == maxPoints - 1) lastIndex else (index * lastIndex) / (maxPoints - 1)
        points[source]
    }
}

@Composable
fun MiniRoutePreview(
    points: List<MapPoint>,
    placeholder: String,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    previewHeight: androidx.compose.ui.unit.Dp = 112.dp,
) {
    val preview = remember(points) { downsampleRoute(points) }
    val palette = LocalJurnalPalette.current
    val background = if (palette.isDark) Color(0xFF101826) else Color(0xFFF8FAFC)
    val grid = if (palette.isDark) Color(0xFF1C283A) else Color(0xFFE8EEF5)
    val road = if (palette.isDark) Color(0xFF2A3A50) else Color(0xFFD7E3F0)
    val route = palette.cobalt
    val start = palette.emerald
    val end = palette.cobaltEnd
    val progress = remember { Animatable(0f) }
    val allowMotion = animationsAllowed()
    LaunchedEffect(preview, allowMotion) {
        if (preview.size < 2) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (!allowMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
    }
    Box(
        modifier = modifier
            .then(if (compact) Modifier else Modifier.fillMaxWidth().height(previewHeight))
            .clip(RoundedCornerShape(if (compact) 16.dp else 18.dp))
            .background(background)
            .border(1.dp, palette.hairline, RoundedCornerShape(if (compact) 16.dp else 18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.matchParentSize()) {
            val step = 22.dp.toPx()
            var x = 0f
            while (x < size.width) {
                drawLine(grid, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5f)
                x += step
            }
            var y = 0f
            while (y < size.height) {
                drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5f)
                y += step
            }
            drawLine(road, Offset(0f, size.height * 0.28f), Offset(size.width, size.height * 0.42f), strokeWidth = 7f)
            drawLine(road, Offset(size.width * 0.18f, 0f), Offset(size.width * 0.34f, size.height), strokeWidth = 6f)
            if (preview.size >= 2) {
                val lats = preview.map { it.latitude }
                val lngs = preview.map { it.longitude }
                val minLat = lats.min()
                val maxLat = lats.max()
                val minLng = lngs.min()
                val maxLng = lngs.max()
                val latSpan = (maxLat - minLat).coerceAtLeast(0.0008)
                val lngSpan = (maxLng - minLng).coerceAtLeast(0.0008)
                fun project(point: MapPoint): Offset {
                    val px = ((point.longitude - minLng) / lngSpan).toFloat()
                    val py = (1f - ((point.latitude - minLat) / latSpan).toFloat())
                    return Offset(16f + px * (size.width - 32f), 14f + py * (size.height - 28f))
                }
                val path = Path()
                preview.forEachIndexed { index, point ->
                    val offset = project(point)
                    if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                }
                val drawn = Path()
                val measure = PathMeasure()
                measure.setPath(path, false)
                measure.getSegment(0f, measure.length * progress.value, drawn, true)
                drawPath(
                    drawn,
                    route,
                    style = Stroke(width = 7f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawCircle(Color.White, radius = 8f, center = project(preview.first()))
                drawCircle(start, radius = 6f, center = project(preview.first()))
                if (progress.value > 0.96f) {
                    drawCircle(Color.White, radius = 8f, center = project(preview.last()))
                    drawCircle(end, radius = 6f, center = project(preview.last()))
                }
            }
        }
        if (preview.size < 2) {
            Text(
                placeholder,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
