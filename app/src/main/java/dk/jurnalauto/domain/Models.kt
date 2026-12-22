package dk.jurnalauto.domain

enum class TripClassification {
    UNCLASSIFIED,
    BUSINESS,
    PRIVATE,
}

enum class PlaceKind {
    HOME,
    CLIENT,
    OTHER,
}

data class GeoPointSample(
    val timestampMs: Long,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float? = null,
    val accuracyM: Float? = null,
)

data class SavedPlace(
    val id: Long,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val kind: PlaceKind,
)

data class DetectorConfig(
    val startSpeedKmh: Double = 18.0,
    val stopSpeedKmh: Double = 6.0,
    val resumeSpeedKmh: Double = 10.0,
    val startConfirmMs: Long = 8_000L,
    val stopTimeoutMs: Long = 4 * 60_000L,
    val minTripMeters: Double = 300.0,
    val maxAccuracyM: Float = 45f,
    val maxPlausibleSpeedKmh: Double = 190.0,
    val jitterMeters: Double = 8.0,
)

data class CompletedTrip(
    val startedAtMs: Long,
    val endedAtMs: Long,
    val distanceMeters: Double,
    val points: List<GeoPointSample>,
    val startLatitude: Double,
    val startLongitude: Double,
    val endLatitude: Double,
    val endLongitude: Double,
)

data class LiveTripSnapshot(
    val recording: Boolean,
    val startedAtMs: Long?,
    val distanceMeters: Double,
    val speedKmh: Double,
    val elapsedMs: Long,
    val points: List<GeoPointSample>,
)

sealed class DetectorEvent {
    data object None : DetectorEvent()
    data object TripStarted : DetectorEvent()
    data class TripProgress(val snapshot: LiveTripSnapshot) : DetectorEvent()
    data class TripCompleted(val trip: CompletedTrip) : DetectorEvent()
    data object TripDiscarded : DetectorEvent()
}

data class ReportTripRow(
    val startedAtMs: Long,
    val startLabel: String,
    val endLabel: String,
    val classification: TripClassification,
    val purpose: String,
    val notes: String,
    val distanceMeters: Double,
)

data class CompanyProfile(
    val companyName: String = "Andreea Rengøring",
    val cvr: String = "42483028",
    val driverName: String = "",
    val plateNumber: String = "EB56889",
    val currency: String = "kr",
    val ratePerKm: Double = 3.94,
)

data class ReportTotals(
    val tripCount: Int,
    val businessMeters: Double,
    val privateMeters: Double,
    val unclassifiedMeters: Double,
    val totalMeters: Double,
    val businessAmount: Double,
    val privateAmount: Double,
    val totalAmount: Double,
)
