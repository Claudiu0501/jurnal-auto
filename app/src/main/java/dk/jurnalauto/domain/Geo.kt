package dk.jurnalauto.domain

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object Geo {
    private const val EARTH_RADIUS_M = 6_371_000.0

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double,
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun speedKmh(distanceMeters: Double, durationMs: Long): Double {
        if (durationMs <= 0L) return 0.0
        val hours = durationMs / 3_600_000.0
        return (distanceMeters / 1000.0) / hours
    }

    fun metersToKm(meters: Double): Double = meters / 1000.0

    fun formatKm(meters: Double, decimals: Int = 1): String {
        val km = metersToKm(meters)
        return "%.${decimals}f".format(java.util.Locale.US, km)
    }

    fun formatCoordinate(lat: Double, lon: Double): String {
        return "%.5f, %.5f".format(java.util.Locale.US, lat, lon)
    }
}
