package dk.jurnalauto.geo

import android.content.Context
import android.location.Geocoder
import android.os.Build
import dk.jurnalauto.domain.Geo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

class AddressResolver(private val context: Context) {
    suspend fun resolve(latitude: Double, longitude: Double, locale: Locale = Locale("ro")): String {
        val fallback = Geo.formatCoordinate(latitude, longitude)
        if (!Geocoder.isPresent()) return fallback
        return withContext(Dispatchers.IO) {
            runCatching {
                val geocoder = Geocoder(context, locale)
                val address = if (Build.VERSION.SDK_INT >= 33) {
                    suspendCancellableCoroutine { cont ->
                        geocoder.getFromLocation(latitude, longitude, 1) { list ->
                            if (cont.isActive) cont.resume(list.firstOrNull())
                        }
                    }
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
                }
                formatAddress(address) ?: fallback
            }.getOrDefault(fallback)
        }
    }

    private fun formatAddress(address: android.location.Address?): String? {
        if (address == null) return null
        val line = address.getAddressLine(0)?.trim().orEmpty()
        if (line.isNotBlank()) return line
        val street = listOfNotNull(address.thoroughfare, address.subThoroughfare)
            .joinToString(" ")
            .trim()
        val city = listOfNotNull(address.postalCode, address.locality)
            .joinToString(" ")
            .trim()
        val combined = listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
        return combined.ifBlank { null }
    }
}
