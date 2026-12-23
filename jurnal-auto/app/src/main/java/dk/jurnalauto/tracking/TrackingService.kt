package dk.jurnalauto.tracking

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import dk.jurnalauto.JurnalAutoApp
import dk.jurnalauto.MainActivity
import dk.jurnalauto.R
import dk.jurnalauto.data.prefs.AppSettings
import dk.jurnalauto.domain.BleScanDuty
import dk.jurnalauto.domain.DetectorConfig
import dk.jurnalauto.domain.DetectorEvent
import dk.jurnalauto.domain.Geo
import dk.jurnalauto.domain.GeoPointSample
import dk.jurnalauto.domain.GpsPowerMode
import dk.jurnalauto.domain.IBeaconParser
import dk.jurnalauto.domain.TrackingPowerInput
import dk.jurnalauto.domain.TrackingPowerPolicy
import dk.jurnalauto.domain.TripDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

class TrackingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val detector = TripDetector()
    private val fused by lazy { LocationServices.getFusedLocationProviderClient(this) }
    private var lastSample: GeoPointSample? = null
    private var autoOn = false
    private var manualSession = false
    private var bluetoothRegistered = false
    private var bluetoothCarConnected = false
    private var settings: AppSettings = AppSettings()
    private val beaconScanner by lazy { BleBeaconScanner(this) }
    private var beaconScanJob: Job? = null
    private var locationMode: GpsPowerMode = GpsPowerMode.OFF
    private var lastNotificationText: String? = null
    private var lastPersistAtMs: Long = 0L
    private var lastSpeedKmh: Double = 0.0

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { handleLocation(it) }
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!settings.bluetoothAutoTrigger) return
            val device = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
            } ?: return
            val address = device.address ?: return
            if (address !in settings.bluetoothAddresses) return
            when (intent.action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    bluetoothCarConnected = true
                    syncLocationPower()
                    applyEvent(detector.onBluetoothConnected(System.currentTimeMillis(), lastSample))
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    bluetoothCarConnected = false
                    applyEvent(detector.onBluetoothDisconnected(System.currentTimeMillis()))
                    syncLocationPower()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            settings = app().container.settingsStore.settings.first()
            applySettings(settings)
            restoreActiveTrip()
            syncTrackingHardware()
        }
        scope.launch {
            app().container.settingsStore.settings.collect { next ->
                val previous = settings
                settings = next
                applySettings(next)
                if (hardwareSettingsChanged(previous, next)) {
                    syncTrackingHardware()
                }
                publishState()
                updateNotification()
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        when (intent?.action) {
            ACTION_START_AUTO -> {
                autoOn = true
                syncTrackingHardware()
            }
            ACTION_STOP_AUTO -> {
                autoOn = false
                bluetoothCarConnected = false
                syncBeaconScan()
                if (!detector.isRecording) {
                    stopLocationUpdates()
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                syncLocationPower()
            }
            ACTION_MANUAL_START -> {
                manualSession = true
                applyEvent(detector.startManually(System.currentTimeMillis(), lastSample))
                syncLocationPower()
            }
            ACTION_MANUAL_STOP -> {
                applyEvent(detector.stopManually(System.currentTimeMillis(), applyMinDistance = false))
                manualSession = false
                if (!autoOn) {
                    stopLocationUpdates()
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                syncLocationPower()
            }
            else -> {
                if (settings.autoTrackingEnabled) {
                    autoOn = true
                    syncTrackingHardware()
                }
            }
        }
        publishState()
        updateNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        stopLocationUpdates()
        unregisterBluetooth()
        stopBeaconScan()
        scope.cancel()
        super.onDestroy()
    }

    private fun app() = application as JurnalAutoApp

    private fun applySettings(settings: AppSettings) {
        detector.config = DetectorConfig(
            startSpeedKmh = settings.startSpeedKmh,
            stopTimeoutMs = settings.stopTimeoutMinutes * 60_000L,
            minTripMeters = settings.minTripMeters,
        )
        autoOn = settings.autoTrackingEnabled || autoOn
        detector.beaconAssistEnabled = settings.beaconAssistActive()
        detector.recordOnlyNearBeacon = settings.beaconAssistActive() && settings.recordOnlyNearBeacon
        detector.beaconNearbyWindowMs = TrackingPowerPolicy.BEACON_NEARBY_WINDOW_MS
    }

    private fun hardwareSettingsChanged(previous: AppSettings, next: AppSettings): Boolean {
        return previous.autoTrackingEnabled != next.autoTrackingEnabled ||
            previous.bluetoothAutoTrigger != next.bluetoothAutoTrigger ||
            previous.bluetoothAddresses != next.bluetoothAddresses ||
            previous.ibeaconEnabled != next.ibeaconEnabled ||
            previous.ibeaconMac != next.ibeaconMac ||
            previous.ibeaconUuid != next.ibeaconUuid ||
            previous.ibeaconMajor != next.ibeaconMajor ||
            previous.ibeaconMinor != next.ibeaconMinor ||
            previous.recordOnlyNearBeacon != next.recordOnlyNearBeacon
    }

    private fun syncTrackingHardware() {
        syncBluetoothReceiver()
        syncBeaconScan()
        syncLocationPower()
        startAsForeground()
    }

    private fun sensorGated(): Boolean {
        return TrackingPowerPolicy.sensorGated(
            beaconAssistActive = settings.beaconAssistActive(),
            recordOnlyNearBeacon = settings.recordOnlyNearBeacon,
            bluetoothAutoTrigger = settings.bluetoothAutoTrigger,
            bluetoothAddresses = settings.bluetoothAddresses,
            beaconScanAvailable = beaconScanner.canScan() || beaconScanner.canReadConnectedDevices(),
        )
    }

    private fun desiredGpsMode(): GpsPowerMode {
        return TrackingPowerPolicy.gpsMode(
            TrackingPowerInput(
                autoOn = autoOn || settings.autoTrackingEnabled,
                recording = detector.isRecording,
                manualSession = manualSession,
                sensorGated = sensorGated(),
                beaconNearby = detector.beaconNearby(System.currentTimeMillis()),
                bluetoothCarConnected = bluetoothCarConnected,
                lastSpeedKmh = lastSpeedKmh,
            ),
        )
    }

    private fun syncLocationPower() {
        val desired = desiredGpsMode()
        if (desired == locationMode) return
        if (desired == GpsPowerMode.OFF) {
            stopLocationUpdates()
        } else {
            requestLocationUpdates(desired)
        }
        startAsForeground()
    }

    @SuppressLint("MissingPermission")
    private fun requestLocationUpdates(mode: GpsPowerMode) {
        if (!PermissionHelper.granted(this, android.Manifest.permission.ACCESS_FINE_LOCATION)) return
        stopLocationUpdates()
        val request = when (mode) {
            GpsPowerMode.HIGH_ACCURACY -> LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                TrackingPowerPolicy.HIGH_INTERVAL_MS,
            )
                .setMinUpdateIntervalMillis(TrackingPowerPolicy.HIGH_MIN_INTERVAL_MS)
                .setMinUpdateDistanceMeters(TrackingPowerPolicy.HIGH_MIN_DISTANCE_M)
                .build()
            GpsPowerMode.IDLE_LOW -> LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                TrackingPowerPolicy.IDLE_INTERVAL_MS,
            )
                .setMinUpdateIntervalMillis(TrackingPowerPolicy.IDLE_INTERVAL_MS)
                .setMinUpdateDistanceMeters(TrackingPowerPolicy.IDLE_MIN_DISTANCE_M)
                .setMaxUpdateDelayMillis(TrackingPowerPolicy.IDLE_INTERVAL_MS * 2)
                .build()
            GpsPowerMode.OFF -> return
        }
        fused.requestLocationUpdates(request, locationCallback, Looper.getMainLooper())
        locationMode = mode
        fused.lastLocation.addOnSuccessListener { location ->
            if (location != null) handleLocation(location)
        }
    }

    private fun stopLocationUpdates() {
        fused.removeLocationUpdates(locationCallback)
        locationMode = GpsPowerMode.OFF
    }

    private fun handleLocation(location: Location) {
        val sample = GeoPointSample(
            timestampMs = if (location.time > 0) location.time else System.currentTimeMillis(),
            latitude = location.latitude,
            longitude = location.longitude,
            speedMps = if (location.hasSpeed()) location.speed else null,
            accuracyM = if (location.hasAccuracy()) location.accuracy else null,
        )
        lastSample = sample
        lastSpeedKmh = sample.speedMps?.times(3.6)?.toDouble() ?: lastSpeedKmh
        applyEvent(detector.onSample(sample))
        persistIfRecording()
        publishState()
        updateNotification()
        syncLocationPower()
    }

    private fun applyEvent(event: DetectorEvent) {
        when (event) {
            DetectorEvent.None -> Unit
            DetectorEvent.TripStarted -> persistIfRecording(force = true)
            is DetectorEvent.TripProgress -> persistIfRecording()
            DetectorEvent.TripDiscarded -> {
                lastPersistAtMs = 0L
                scope.launch { app().container.settingsStore.setActiveTripJson(null) }
            }
            is DetectorEvent.TripCompleted -> {
                lastPersistAtMs = 0L
                val completed = event.trip
                val manual = manualSession
                scope.launch {
                    val locale = Locale(settings.language)
                    val startAddress = app().container.addressResolver.resolve(
                        completed.startLatitude,
                        completed.startLongitude,
                        locale,
                    )
                    val endAddress = app().container.addressResolver.resolve(
                        completed.endLatitude,
                        completed.endLongitude,
                        locale,
                    )
                    app().container.tripRepository.saveCompletedTrip(
                        completed = completed,
                        startAddress = startAddress,
                        endAddress = endAddress,
                        vehicle = settings.plateNumber.ifBlank { settings.defaultVehicle },
                        autoClassifyWork = settings.autoClassifyWork,
                        autoClassifyWeekdays = settings.autoClassifyWeekdays,
                        isManual = manual,
                    )
                    app().container.settingsStore.setActiveTripJson(null)
                }
                manualSession = false
            }
        }
        if (event is DetectorEvent.TripCompleted || event is DetectorEvent.TripDiscarded) {
            lastSpeedKmh = 0.0
            syncLocationPower()
        }
        publishState()
        updateNotification()
    }

    private fun persistIfRecording(force: Boolean = false) {
        val snapshot = detector.snapshot(System.currentTimeMillis())
        if (!snapshot.recording || snapshot.startedAtMs == null) return
        val now = System.currentTimeMillis()
        if (!force && now - lastPersistAtMs < TrackingPowerPolicy.PERSIST_INTERVAL_MS) return
        lastPersistAtMs = now
        val json = ActiveTripStore.encode(
            PersistedActiveTrip(
                startedAtMs = snapshot.startedAtMs,
                manual = manualSession,
                distanceMeters = snapshot.distanceMeters,
                points = snapshot.points,
            ),
        )
        scope.launch { app().container.settingsStore.setActiveTripJson(json) }
    }

    private suspend fun restoreActiveTrip() {
        val persisted = ActiveTripStore.decode(app().container.settingsStore.activeTripJson.first()) ?: return
        detector.restoreRecording(
            startedAt = persisted.startedAtMs,
            restoredPoints = persisted.points,
            restoredDistance = persisted.distanceMeters,
            manual = persisted.manual,
        )
        manualSession = persisted.manual
        lastSample = persisted.points.lastOrNull()
        syncLocationPower()
        publishState()
    }

    private fun publishState() {
        val snapshot = detector.snapshot(System.currentTimeMillis())
        TrackingRuntime.publish(
            TrackingUiState(
                autoTrackingOn = autoOn || settings.autoTrackingEnabled,
                recording = snapshot.recording,
                paused = (autoOn || settings.autoTrackingEnabled) && !snapshot.recording,
                distanceMeters = snapshot.distanceMeters,
                elapsedMs = snapshot.elapsedMs,
                speedKmh = snapshot.speedKmh,
                startedAtMs = snapshot.startedAtMs,
                lastLatitude = lastSample?.latitude,
                lastLongitude = lastSample?.longitude,
            ),
        )
    }

    private fun startAsForeground() {
        val notification = buildNotification()
        lastNotificationText = notification.extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        if (Build.VERSION.SDK_INT >= 29) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                foregroundTypes(),
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun foregroundTypes(): Int {
        var types = 0
        if (locationMode != GpsPowerMode.OFF || detector.isRecording || manualSession) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }
        if (settings.beaconAssistActive() && beaconScanner.canScan()) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        if (types == 0) {
            types = if (settings.beaconAssistActive()) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            }
        }
        return types
    }

    private fun updateNotification() {
        val text = notificationText()
        if (text == lastNotificationText) return
        lastNotificationText = text
        val manager = getSystemService(NOTIFICATION_SERVICE) as android.app.NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun notificationText(): String {
        val snapshot = detector.snapshot(System.currentTimeMillis())
        return if (snapshot.recording) {
            getString(
                R.string.notification_recording,
                Geo.formatKm(snapshot.distanceMeters),
            )
        } else {
            getString(R.string.notification_idle)
        }
    }

    private fun buildNotification(): Notification {
        val launch = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, JurnalAutoApp.TRACKING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_tracking)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(notificationText())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(launch)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    private fun syncBluetoothReceiver() {
        if (settings.bluetoothAutoTrigger && settings.bluetoothAddresses.isNotEmpty() && autoOn) {
            registerBluetooth()
        } else {
            bluetoothCarConnected = false
            unregisterBluetooth()
        }
    }

    private fun registerBluetooth() {
        if (bluetoothRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(bluetoothReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(bluetoothReceiver, filter)
        }
        bluetoothRegistered = true
    }

    private fun unregisterBluetooth() {
        if (!bluetoothRegistered) return
        runCatching { unregisterReceiver(bluetoothReceiver) }
        bluetoothRegistered = false
    }

    private fun syncBeaconScan() {
        if (autoOn && settings.beaconAssistActive()) {
            startBeaconScan()
        } else {
            stopBeaconScan()
        }
    }

    private fun startBeaconScan() {
        if (beaconScanJob?.isActive == true) return
        if (!beaconScanner.canScan() && !beaconScanner.canReadConnectedDevices()) return
        startAsForeground()
        beaconScanJob = scope.launch {
            while (isActive) {
                noteConnectedBeaconIfPresent()
                val recording = detector.isRecording
                val scanning = beaconScanner.canScan() && beaconScanner.start(
                    lowPower = true,
                    savedBeacon = settings.savedBeacon(),
                    firstMatch = true,
                    onBeacon = { nearby ->
                        if (IBeaconParser.matches(settings.savedBeacon(), nearby.macAddress, nearby.iBeacon)) {
                            scope.launch {
                                applyEvent(detector.onBeaconSeen(System.currentTimeMillis()))
                                syncLocationPower()
                            }
                        }
                    },
                )
                if (scanning) {
                    delay(BleScanDuty.scanMs(recording))
                    beaconScanner.stop()
                }
                noteConnectedBeaconIfPresent()
                applyEvent(detector.onBeaconTick(System.currentTimeMillis()))
                if (!detector.isRecording && !detector.beaconNearby(System.currentTimeMillis())) {
                    lastSpeedKmh = 0.0
                }
                syncLocationPower()
                delay(BleScanDuty.waitMs(detector.isRecording))
            }
        }
    }

    private fun noteConnectedBeaconIfPresent() {
        if (!settings.beaconAssistActive()) return
        if (!beaconScanner.isSavedBeaconConnected(settings.savedBeacon())) return
        applyEvent(detector.onBeaconSeen(System.currentTimeMillis()))
        syncLocationPower()
    }

    private fun stopBeaconScan() {
        beaconScanJob?.cancel()
        beaconScanJob = null
        beaconScanner.stop()
    }

    private fun stopSelfSafely() {
        TrackingRuntime.publish(TrackingUiState())
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val ACTION_START_AUTO = "dk.jurnalauto.START_AUTO"
        const val ACTION_STOP_AUTO = "dk.jurnalauto.STOP_AUTO"
        const val ACTION_MANUAL_START = "dk.jurnalauto.MANUAL_START"
        const val ACTION_MANUAL_STOP = "dk.jurnalauto.MANUAL_STOP"
        private const val NOTIFICATION_ID = 42
    }
}
