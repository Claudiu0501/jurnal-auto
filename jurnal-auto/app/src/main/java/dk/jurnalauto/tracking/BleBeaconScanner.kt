package dk.jurnalauto.tracking

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.ParcelUuid
import dk.jurnalauto.domain.BleAdvertisementFilter
import dk.jurnalauto.domain.IBeaconParser
import dk.jurnalauto.domain.NearbyBeacon
import dk.jurnalauto.domain.SavedBeacon

class BleBeaconScanner(private val context: Context) {
    private var callback: ScanCallback? = null
    private var lastStart: ScanRequest? = null

    private data class ScanRequest(
        val lowPower: Boolean,
        val savedBeacon: SavedBeacon?,
        val firstMatch: Boolean,
        val onBeacon: (NearbyBeacon) -> Unit,
    )

    val isBluetoothOn: Boolean
        get() = adapter()?.isEnabled == true

    fun canReadConnectedDevices(): Boolean {
        if (Build.VERSION.SDK_INT >= 31 &&
            !PermissionHelper.granted(context, android.Manifest.permission.BLUETOOTH_CONNECT)
        ) {
            return false
        }
        return adapter() != null && isBluetoothOn
    }

    @SuppressLint("MissingPermission")
    fun isSavedBeaconConnected(saved: SavedBeacon): Boolean {
        if (!saved.isConfigured || !canReadConnectedDevices()) return false
        val manager = context.getSystemService(BluetoothManager::class.java) ?: return false
        return runCatching {
            manager.getConnectedDevices(BluetoothProfile.GATT).any { device ->
                IBeaconParser.matchesConnectedDevice(
                    saved = saved,
                    macAddress = device.address.orEmpty(),
                    deviceName = runCatching { device.name }.getOrNull(),
                )
            }
        }.getOrDefault(false)
    }

    fun canScan(): Boolean {
        if (Build.VERSION.SDK_INT >= 31 &&
            !PermissionHelper.granted(context, android.Manifest.permission.BLUETOOTH_SCAN)
        ) {
            return false
        }
        if (Build.VERSION.SDK_INT < 31 &&
            !PermissionHelper.granted(context, android.Manifest.permission.ACCESS_FINE_LOCATION)
        ) {
            return false
        }
        return adapter()?.bluetoothLeScanner != null && isBluetoothOn
    }

    fun start(lowPower: Boolean, onBeacon: (NearbyBeacon) -> Unit): Boolean {
        return start(
            lowPower = lowPower,
            savedBeacon = null,
            firstMatch = false,
            onBeacon = onBeacon,
        )
    }

    @SuppressLint("MissingPermission")
    fun start(
        lowPower: Boolean,
        savedBeacon: SavedBeacon?,
        firstMatch: Boolean,
        onBeacon: (NearbyBeacon) -> Unit,
    ): Boolean {
        stop()
        if (!canScan()) return false
        val scanner = adapter()?.bluetoothLeScanner ?: return false
        lastStart = ScanRequest(lowPower, savedBeacon, firstMatch, onBeacon)
        val scanCallback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                onBeacon(result.toNearbyBeacon())
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                results.forEach { onBeacon(it.toNearbyBeacon()) }
            }

            override fun onScanFailed(errorCode: Int) {
                callback = null
                val previous = lastStart
                if (previous?.firstMatch == true) {
                    start(
                        lowPower = previous.lowPower,
                        savedBeacon = previous.savedBeacon,
                        firstMatch = false,
                        onBeacon = previous.onBeacon,
                    )
                }
            }
        }
        val filters = savedBeacon?.let { hardwareFilters(it) }
        val started = startScan(scanner, scanCallback, lowPower, firstMatch, filters)
        if (started) {
            callback = scanCallback
            return true
        }
        if (firstMatch) {
            val fallback = startScan(scanner, scanCallback, lowPower, firstMatch = false, filters)
            if (fallback) {
                callback = scanCallback
                return true
            }
        }
        return false
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        lastStart = null
        val scanCallback = callback ?: return
        runCatching { adapter()?.bluetoothLeScanner?.stopScan(scanCallback) }
        callback = null
    }

    @SuppressLint("MissingPermission")
    private fun startScan(
        scanner: android.bluetooth.le.BluetoothLeScanner,
        scanCallback: ScanCallback,
        lowPower: Boolean,
        firstMatch: Boolean,
        filters: List<ScanFilter>?,
    ): Boolean {
        val settings = ScanSettings.Builder()
            .setScanMode(if (lowPower) ScanSettings.SCAN_MODE_LOW_POWER else ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setReportDelay(0)
            .apply {
                if (Build.VERSION.SDK_INT >= 23) {
                    setCallbackType(
                        if (firstMatch) ScanSettings.CALLBACK_TYPE_FIRST_MATCH
                        else ScanSettings.CALLBACK_TYPE_ALL_MATCHES,
                    )
                    setMatchMode(ScanSettings.MATCH_MODE_STICKY)
                    setNumOfMatches(ScanSettings.MATCH_NUM_ONE_ADVERTISEMENT)
                }
            }
            .build()
        return runCatching {
            scanner.startScan(filters, settings, scanCallback)
            true
        }.getOrDefault(false)
    }

    private fun hardwareFilters(saved: SavedBeacon): List<ScanFilter>? {
        val filters = mutableListOf<ScanFilter>()
        val mac = saved.macAddress.trim()
        if (mac.isNotBlank() && BluetoothAdapter.checkBluetoothAddress(mac.uppercase())) {
            filters += ScanFilter.Builder().setDeviceAddress(mac.uppercase()).build()
        }
        if (saved.isIBeacon) {
            val data = BleAdvertisementFilter.iBeaconManufacturerData(saved.uuid, saved.major, saved.minor)
            val mask = BleAdvertisementFilter.iBeaconManufacturerMask(matchMajorMinor = saved.major >= 0 && saved.minor >= 0)
            if (data != null) {
                filters += ScanFilter.Builder()
                    .setManufacturerData(IBeaconParser.APPLE_COMPANY_ID, data, mask)
                    .build()
            }
            runCatching { ParcelUuid(java.util.UUID.fromString(saved.uuid)) }.getOrNull()?.let { parcel ->
                filters += ScanFilter.Builder().setServiceUuid(parcel).build()
            }
        }
        return filters.takeIf { it.isNotEmpty() }
    }

    private fun adapter(): BluetoothAdapter? {
        return context.getSystemService(BluetoothManager::class.java)?.adapter
    }

    @SuppressLint("MissingPermission")
    private fun ScanResult.toNearbyBeacon(): NearbyBeacon {
        val record = scanRecord
        val apple = record?.getManufacturerSpecificData(IBeaconParser.APPLE_COMPANY_ID)
        val parsed = IBeaconParser.parseManufacturerData(apple)
            ?: IBeaconParser.parseScanRecord(record?.bytes)
        val deviceName = runCatching { device?.name }.getOrNull() ?: record?.deviceName
        return NearbyBeacon(
            macAddress = device?.address.orEmpty(),
            name = deviceName,
            rssi = rssi,
            iBeacon = parsed,
        )
    }
}
