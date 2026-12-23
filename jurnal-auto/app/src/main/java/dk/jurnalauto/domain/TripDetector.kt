package dk.jurnalauto.domain

/**
 * Pure GPS trip detector: speed hysteresis, start confirmation, stop timeout,
 * accuracy/jitter filtering and minimum-distance discard.
 */
class TripDetector(
    var config: DetectorConfig = DetectorConfig(),
) {
    private enum class Phase { IDLE, RECORDING }

    private var phase: Phase = Phase.IDLE
    private var lastAccepted: GeoPointSample? = null
    private var movingSinceMs: Long? = null
    private var stationarySinceMs: Long? = null
    private var startedAtMs: Long = 0L
    private var distanceMeters: Double = 0.0
    private var lastSpeedKmh: Double = 0.0
    private val points = mutableListOf<GeoPointSample>()
    private val pendingStartPoints = mutableListOf<GeoPointSample>()
    private var manualSession: Boolean = false
    var beaconAssistEnabled: Boolean = false
    var recordOnlyNearBeacon: Boolean = false
    var beaconNearbyWindowMs: Long = 25_000L
    var beaconLostTimeoutMs: Long = 105_000L
    var beaconLostStationaryMs: Long = 30_000L
    private var lastBeaconSeenMs: Long = -1L
    private var beaconArmed: Boolean = false

    val isRecording: Boolean get() = phase == Phase.RECORDING

    fun beaconNearby(nowMs: Long): Boolean {
        return lastBeaconSeenMs >= 0L && nowMs - lastBeaconSeenMs <= beaconNearbyWindowMs
    }

    fun onBeaconSeen(nowMs: Long): DetectorEvent {
        lastBeaconSeenMs = nowMs
        return DetectorEvent.None
    }

    fun onBeaconTick(nowMs: Long): DetectorEvent {
        if (phase == Phase.RECORDING && canFinishOnBeaconLoss(nowMs)) {
            return finishTrip(nowMs, applyMinDistance = true)
        }
        return DetectorEvent.None
    }

    fun snapshot(nowMs: Long = lastAccepted?.timestampMs ?: 0L): LiveTripSnapshot {
        val elapsed = if (phase == Phase.RECORDING && startedAtMs > 0L) {
            (nowMs - startedAtMs).coerceAtLeast(0L)
        } else {
            0L
        }
        return LiveTripSnapshot(
            recording = phase == Phase.RECORDING,
            startedAtMs = startedAtMs.takeIf { phase == Phase.RECORDING },
            distanceMeters = distanceMeters,
            speedKmh = lastSpeedKmh,
            elapsedMs = elapsed,
            points = points.toList(),
        )
    }

    fun reset() {
        phase = Phase.IDLE
        lastAccepted = null
        movingSinceMs = null
        stationarySinceMs = null
        startedAtMs = 0L
        distanceMeters = 0.0
        lastSpeedKmh = 0.0
        points.clear()
        pendingStartPoints.clear()
        manualSession = false
        beaconArmed = false
    }

    fun restoreRecording(
        startedAt: Long,
        restoredPoints: List<GeoPointSample>,
        restoredDistance: Double,
        manual: Boolean,
    ) {
        phase = Phase.RECORDING
        startedAtMs = startedAt
        points.clear()
        points.addAll(restoredPoints)
        distanceMeters = restoredDistance
        lastAccepted = restoredPoints.lastOrNull()
        lastSpeedKmh = 0.0
        movingSinceMs = null
        stationarySinceMs = null
        pendingStartPoints.clear()
        manualSession = manual
    }

    fun startManually(nowMs: Long, seed: GeoPointSample? = lastAccepted): DetectorEvent {
        if (phase == Phase.RECORDING) return DetectorEvent.None
        beginRecording(nowMs, seed, manual = true)
        return DetectorEvent.TripStarted
    }

    fun stopManually(nowMs: Long, applyMinDistance: Boolean = false): DetectorEvent {
        if (phase != Phase.RECORDING) return DetectorEvent.None
        return finishTrip(nowMs, applyMinDistance)
    }

    fun onBluetoothConnected(nowMs: Long, seed: GeoPointSample? = lastAccepted): DetectorEvent {
        return startManually(nowMs, seed)
    }

    fun onBluetoothDisconnected(nowMs: Long): DetectorEvent {
        return stopManually(nowMs, applyMinDistance = true)
    }

    fun onSample(sample: GeoPointSample): DetectorEvent {
        val accepted = acceptSample(sample) ?: return DetectorEvent.None
        val speed = estimateSpeedKmh(accepted)
        lastSpeedKmh = speed
        lastAccepted = accepted

        return when (phase) {
            Phase.IDLE -> handleIdle(accepted, speed)
            Phase.RECORDING -> handleRecording(accepted, speed)
        }
    }

    private fun handleIdle(sample: GeoPointSample, speedKmh: Double): DetectorEvent {
        val nearby = beaconNearby(sample.timestampMs)
        if (beaconAssistEnabled && recordOnlyNearBeacon && !nearby) {
            movingSinceMs = null
            pendingStartPoints.clear()
            return DetectorEvent.None
        }
        if (speedKmh >= config.startSpeedKmh) {
            if (movingSinceMs == null) {
                movingSinceMs = sample.timestampMs
                pendingStartPoints.clear()
            }
            pendingStartPoints.add(sample)
            val movingFor = sample.timestampMs - (movingSinceMs ?: sample.timestampMs)
            val confirmMs = if (beaconAssistEnabled && nearby) 2_000L else config.startConfirmMs
            if (movingFor >= confirmMs) {
                val startPoints = pendingStartPoints.toList()
                beginRecording(movingSinceMs ?: sample.timestampMs, startPoints.firstOrNull(), manual = false)
                startPoints.drop(1).forEach { pending ->
                    appendPoint(pending, estimateSpeedKmh(pending))
                }
                pendingStartPoints.clear()
                return DetectorEvent.TripStarted
            }
        } else {
            movingSinceMs = null
            pendingStartPoints.clear()
        }
        return DetectorEvent.None
    }

    private fun handleRecording(sample: GeoPointSample, speedKmh: Double): DetectorEvent {
        appendPoint(sample, speedKmh)

        if (speedKmh < config.stopSpeedKmh) {
            if (stationarySinceMs == null) stationarySinceMs = sample.timestampMs
            val stoppedFor = sample.timestampMs - (stationarySinceMs ?: sample.timestampMs)
            if (stoppedFor >= config.stopTimeoutMs) {
                return finishTrip(sample.timestampMs, applyMinDistance = true)
            }
        } else if (speedKmh >= config.resumeSpeedKmh) {
            stationarySinceMs = null
        }

        if (canFinishOnBeaconLoss(sample.timestampMs)) {
            return finishTrip(sample.timestampMs, applyMinDistance = true)
        }

        return DetectorEvent.TripProgress(snapshot(sample.timestampMs))
    }

    private fun beginRecording(nowMs: Long, seed: GeoPointSample?, manual: Boolean) {
        phase = Phase.RECORDING
        startedAtMs = nowMs
        distanceMeters = 0.0
        points.clear()
        stationarySinceMs = null
        movingSinceMs = null
        manualSession = manual
        beaconArmed = !manual && beaconAssistEnabled && beaconNearby(nowMs)
        if (seed != null) {
            points.add(seed)
            lastAccepted = seed
        }
    }

    private fun appendPoint(sample: GeoPointSample, speedKmh: Double) {
        val previous = points.lastOrNull()
        if (previous != null) {
            val delta = Geo.haversineMeters(
                previous.latitude,
                previous.longitude,
                sample.latitude,
                sample.longitude,
            )
            val moving = speedKmh >= config.stopSpeedKmh
            if (delta >= config.jitterMeters || moving) {
                distanceMeters += delta
                points.add(sample)
            }
        } else {
            points.add(sample)
        }
    }

    private fun beaconLost(nowMs: Long): Boolean {
        return beaconArmed && lastBeaconSeenMs >= 0L && nowMs - lastBeaconSeenMs >= beaconLostTimeoutMs
    }

    private fun canFinishOnBeaconLoss(nowMs: Long): Boolean {
        if (!beaconLost(nowMs)) return false
        if (lastSpeedKmh >= config.stopSpeedKmh) return false
        val stationarySince = stationarySinceMs ?: return false
        val stationaryFor = (nowMs - stationarySince).coerceAtLeast(0L)
        val lastSampleMs = lastAccepted?.timestampMs
        val noRecentMovingSample = lastSampleMs == null ||
            lastSpeedKmh < config.stopSpeedKmh ||
            nowMs - lastSampleMs >= beaconLostStationaryMs
        return stationaryFor >= beaconLostStationaryMs || noRecentMovingSample
    }

    private fun finishTrip(nowMs: Long, applyMinDistance: Boolean): DetectorEvent {
        val tripPoints = points.toList()
        val distance = distanceMeters
        val start = tripPoints.firstOrNull() ?: lastAccepted
        val end = tripPoints.lastOrNull() ?: lastAccepted
        val started = startedAtMs
        val tooShort = applyMinDistance && distance < config.minTripMeters
        resetKeepingLastFix()
        if (tooShort || start == null || end == null) {
            return DetectorEvent.TripDiscarded
        }
        return DetectorEvent.TripCompleted(
            CompletedTrip(
                startedAtMs = started,
                endedAtMs = nowMs.coerceAtLeast(started),
                distanceMeters = distance,
                points = tripPoints,
                startLatitude = start.latitude,
                startLongitude = start.longitude,
                endLatitude = end.latitude,
                endLongitude = end.longitude,
            ),
        )
    }

    private fun resetKeepingLastFix() {
        val last = lastAccepted
        reset()
        lastAccepted = last
    }

    private fun acceptSample(sample: GeoPointSample): GeoPointSample? {
        val accuracy = sample.accuracyM
        if (accuracy != null && accuracy > config.maxAccuracyM) return null

        val previous = lastAccepted ?: return sample
        val dt = sample.timestampMs - previous.timestampMs
        if (dt <= 0L) return null

        val delta = Geo.haversineMeters(
            previous.latitude,
            previous.longitude,
            sample.latitude,
            sample.longitude,
        )
        val implied = Geo.speedKmh(delta, dt)
        if (implied > config.maxPlausibleSpeedKmh) return null
        return sample
    }

    private fun estimateSpeedKmh(sample: GeoPointSample): Double {
        val previous = points.lastOrNull() ?: lastAccepted
        val derived = if (previous != null && sample.timestampMs > previous.timestampMs) {
            val delta = Geo.haversineMeters(
                previous.latitude,
                previous.longitude,
                sample.latitude,
                sample.longitude,
            )
            Geo.speedKmh(delta, sample.timestampMs - previous.timestampMs)
        } else {
            0.0
        }

        val gps = sample.speedMps?.takeIf { it >= 0f }?.times(3.6)?.toDouble()
        if (gps == null) return derived

        // GPS speed can spike while the device barely moved (urban canyon / jitter).
        if (previous != null) {
            val delta = Geo.haversineMeters(
                previous.latitude,
                previous.longitude,
                sample.latitude,
                sample.longitude,
            )
            if (gps > 25.0 && derived < 5.0 && delta < 15.0) {
                return derived
            }
        }
        return gps
    }
}
