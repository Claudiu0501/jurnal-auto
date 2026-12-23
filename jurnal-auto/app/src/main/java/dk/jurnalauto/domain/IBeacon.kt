package dk.jurnalauto.domain

data class ParsedIBeacon(
    val uuid: String,
    val major: Int,
    val minor: Int,
    val txPower: Int,
)

data class SavedBeacon(
    val macAddress: String = "",
    val uuid: String = "",
    val major: Int = -1,
    val minor: Int = -1,
    val label: String = "",
) {
    val isConfigured: Boolean
        get() = macAddress.isNotBlank() || (uuid.isNotBlank() && major >= 0 && minor >= 0)

    val isIBeacon: Boolean
        get() = uuid.isNotBlank() && major >= 0 && minor >= 0
}

data class NearbyBeacon(
    val macAddress: String,
    val name: String?,
    val rssi: Int,
    val iBeacon: ParsedIBeacon?,
) {
    val isIBeacon: Boolean get() = iBeacon != null
}

object IBeaconParser {
    const val APPLE_COMPANY_ID = 0x004C
    private const val IBEACON_TYPE = 0x02
    private const val IBEACON_LENGTH = 0x15

    fun parseManufacturerData(data: ByteArray?): ParsedIBeacon? {
        if (data == null || data.isEmpty()) return null
        val payload = stripCompanyId(data)
        if (payload.size < 23) return null
        if ((payload[0].toInt() and 0xFF) != IBEACON_TYPE) return null
        if ((payload[1].toInt() and 0xFF) != IBEACON_LENGTH) return null
        val uuid = formatUuid(payload.copyOfRange(2, 18))
        val major = unsignedShort(payload[18], payload[19])
        val minor = unsignedShort(payload[20], payload[21])
        val txPower = payload[22].toInt()
        return ParsedIBeacon(uuid = uuid, major = major, minor = minor, txPower = txPower)
    }

    fun parseScanRecord(scanRecord: ByteArray?): ParsedIBeacon? {
        if (scanRecord == null || scanRecord.isEmpty()) return null
        var index = 0
        while (index < scanRecord.size) {
            val length = scanRecord[index].toInt() and 0xFF
            if (length == 0) break
            val next = index + length + 1
            if (next > scanRecord.size || index + 1 >= scanRecord.size) break
            val type = scanRecord[index + 1].toInt() and 0xFF
            if (type == 0xFF && length >= 26) {
                val company = (scanRecord[index + 2].toInt() and 0xFF) or
                    ((scanRecord[index + 3].toInt() and 0xFF) shl 8)
                if (company == APPLE_COMPANY_ID) {
                    val manufacturer = scanRecord.copyOfRange(index + 4, next)
                    parseManufacturerData(manufacturer)?.let { return it }
                }
            }
            index = next
        }
        return null
    }

    fun matches(saved: SavedBeacon, macAddress: String, parsed: ParsedIBeacon?): Boolean {
        if (!saved.isConfigured) return false
        if (saved.macAddress.isNotBlank() && saved.macAddress.equals(macAddress, ignoreCase = true)) {
            return true
        }
        if (parsed != null && saved.isIBeacon) {
            return saved.uuid.equals(parsed.uuid, ignoreCase = true) &&
                saved.major == parsed.major &&
                saved.minor == parsed.minor
        }
        return false
    }

    fun matchesConnectedDevice(saved: SavedBeacon, macAddress: String, deviceName: String?): Boolean {
        if (saved.macAddress.isNotBlank()) {
            return saved.macAddress.equals(macAddress, ignoreCase = true)
        }
        if (!saved.isConfigured && saved.label.isBlank()) return false
        val savedName = saved.label.trim()
        val connectedName = deviceName?.trim().orEmpty()
        if (savedName.isBlank() || connectedName.isBlank()) return false
        return savedName.equals(connectedName, ignoreCase = true) ||
            connectedName.contains(savedName, ignoreCase = true) ||
            savedName.contains(connectedName, ignoreCase = true)
    }

    fun sortForPicker(beacons: List<NearbyBeacon>): List<NearbyBeacon> {
        return beacons.sortedWith(
            compareByDescending<NearbyBeacon> { it.isIBeacon }
                .thenByDescending { it.rssi },
        )
    }

    fun defaultLabel(beacon: NearbyBeacon, plate: String): String {
        val plateSuffix = plate.trim().ifBlank { "EB56889" }
        return when {
            beacon.isIBeacon -> "iBeacon Hyundai $plateSuffix"
            !beacon.name.isNullOrBlank() -> beacon.name
            else -> "BLE ${beacon.macAddress}"
        }
    }

    private fun stripCompanyId(data: ByteArray): ByteArray {
        if (data.size >= 25) {
            val company = (data[0].toInt() and 0xFF) or ((data[1].toInt() and 0xFF) shl 8)
            if (company == APPLE_COMPANY_ID) return data.copyOfRange(2, data.size)
        }
        return data
    }

    private fun unsignedShort(hi: Byte, lo: Byte): Int {
        return ((hi.toInt() and 0xFF) shl 8) or (lo.toInt() and 0xFF)
    }

    private fun formatUuid(bytes: ByteArray): String {
        val hex = bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        return listOf(
            hex.substring(0, 8),
            hex.substring(8, 12),
            hex.substring(12, 16),
            hex.substring(16, 20),
            hex.substring(20, 32),
        ).joinToString("-")
    }
}
