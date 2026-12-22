package dk.jurnalauto.tracking

data class TrackingUiState(
    val autoTrackingOn: Boolean = false,
    val recording: Boolean = false,
    val paused: Boolean = false,
    val distanceMeters: Double = 0.0,
    val elapsedMs: Long = 0L,
    val speedKmh: Double = 0.0,
    val startedAtMs: Long? = null,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
)
