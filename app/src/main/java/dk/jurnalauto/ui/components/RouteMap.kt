package dk.jurnalauto.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import dk.jurnalauto.ui.theme.LocalJurnalPalette
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline

data class MapPoint(val latitude: Double, val longitude: Double)

@Composable
fun RouteMap(
    points: List<MapPoint>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalJurnalPalette.current
    val progress = remember { Animatable(0f) }
    val allowMotion = animationsAllowed()
    LaunchedEffect(points, allowMotion) {
        if (points.size < 2) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        if (!allowMotion) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        progress.snapTo(0f)
        progress.animateTo(1f, tween(350, easing = FastOutSlowInEasing))
    }
    if (points.size < 2) {
        RouteSketch(points, modifier, progress.value)
        return
    }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
        }
    }
    DisposableEffect(Unit) {
        mapView.onResume()
        onDispose { mapView.onPause() }
    }
    val drawnCount = (points.size * progress.value).toInt().coerceIn(2, points.size)
    val drawnPoints = points.take(drawnCount)
    val zoomedFor = remember { arrayOf<List<MapPoint>?>(null) }
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(240.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp)),
        factory = { mapView },
        update = { map ->
            map.overlays.clear()
            val geoPoints = drawnPoints.map { GeoPoint(it.latitude, it.longitude) }
            val polyline = Polyline().apply {
                setPoints(geoPoints)
                outlinePaint.color = android.graphics.Color.parseColor("#10B981")
                outlinePaint.strokeWidth = 10f
            }
            map.overlays.add(polyline)
            if (zoomedFor[0] != points) {
                val box = BoundingBox.fromGeoPoints(points.map { GeoPoint(it.latitude, it.longitude) })
                map.post { map.zoomToBoundingBox(box.increaseByScale(1.3f), false) }
                zoomedFor[0] = points
            }
            map.invalidate()
        },
    )
}

@Composable
fun RouteSketch(
    points: List<MapPoint>,
    modifier: Modifier = Modifier,
    progress: Float = 1f,
) {
    val palette = LocalJurnalPalette.current
    val stroke = palette.emerald
    val bg = palette.surfaceElevated
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .border(1.dp, palette.hairline, RoundedCornerShape(20.dp)),
    ) {
        if (points.isEmpty()) return@Canvas
        val lats = points.map { it.latitude }
        val lngs = points.map { it.longitude }
        val minLat = lats.min()
        val maxLat = lats.max()
        val minLng = lngs.min()
        val maxLng = lngs.max()
        val latSpan = (maxLat - minLat).coerceAtLeast(0.0008)
        val lngSpan = (maxLng - minLng).coerceAtLeast(0.0008)
        fun project(point: MapPoint): Offset {
            val x = ((point.longitude - minLng) / lngSpan).toFloat()
            val y = (1f - ((point.latitude - minLat) / latSpan).toFloat())
            return Offset(24f + x * (size.width - 48f), 24f + y * (size.height - 48f))
        }
        val path = Path()
        points.forEachIndexed { index, point ->
            val offset = project(point)
            if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
        }
        val drawn = Path()
        val measure = PathMeasure()
        measure.setPath(path, false)
        measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), drawn, true)
        drawPath(drawn, stroke, style = Stroke(width = 8f, cap = StrokeCap.Round))
        drawCircle(stroke, radius = 10f, center = project(points.first()))
        if (progress > 0.96f) {
            drawCircle(palette.sky, radius = 10f, center = project(points.last()))
        }
    }
}
