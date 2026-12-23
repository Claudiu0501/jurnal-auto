package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IBeaconParserTest {
    @Test
    fun parsesAppleManufacturerFrame() {
        val parsed = IBeaconParser.parseManufacturerData(applePayload())
        assertEquals("E2C56DB5-DFFB-48D2-B060-D0F5A71096E0", parsed!!.uuid)
        assertEquals(1, parsed.major)
        assertEquals(2, parsed.minor)
        assertEquals(-59, parsed.txPower)
    }

    @Test
    fun parsesFrameThatStillIncludesCompanyId() {
        val withCompany = byteArrayOf(0x4C, 0x00) + applePayload()
        val parsed = IBeaconParser.parseManufacturerData(withCompany)
        assertEquals(1, parsed!!.major)
        assertEquals(2, parsed.minor)
    }

    @Test
    fun parsesFullScanRecordAdvertisement() {
        val payload = applePayload()
        val record = byteArrayOf(
            0x1A, 0xFF.toByte(), 0x4C, 0x00,
        ) + payload
        val parsed = IBeaconParser.parseScanRecord(record)
        assertEquals("E2C56DB5-DFFB-48D2-B060-D0F5A71096E0", parsed!!.uuid)
        assertEquals(1, parsed.major)
        assertEquals(2, parsed.minor)
    }

    @Test
    fun connectedGattDeviceMatchesSavedMacOrName() {
        val savedMac = SavedBeacon(macAddress = "DA:89:C8:08:84:87", label = "Saphe One+")
        assertTrue(IBeaconParser.matchesConnectedDevice(savedMac, "da:89:c8:08:84:87", "Other"))
        assertFalse(IBeaconParser.matchesConnectedDevice(savedMac, "AA:BB:CC:DD:EE:FF", "Saphe One+"))

        val savedName = SavedBeacon(macAddress = "", label = "Saphe One+")
        assertTrue(IBeaconParser.matchesConnectedDevice(savedName, "DA:89:C8:08:84:87", "Saphe One+"))
        assertFalse(IBeaconParser.matchesConnectedDevice(savedName, "DA:89:C8:08:84:87", "Headphones"))
    }

    @Test
    fun rejectsNonIBeaconManufacturerData() {
        assertNull(IBeaconParser.parseManufacturerData(byteArrayOf(0x01, 0x02, 0x03)))
    }

    @Test
    fun matchesByMacOrUuidMajorMinor() {
        val saved = SavedBeacon(
            macAddress = "AA:BB:CC:DD:EE:FF",
            uuid = "E2C56DB5-DFFB-48D2-B060-D0F5A71096E0",
            major = 1,
            minor = 2,
            label = "iBeacon Hyundai EB56889",
        )
        val parsed = ParsedIBeacon(saved.uuid, 1, 2, -59)
        assertTrue(IBeaconParser.matches(saved, "aa:bb:cc:dd:ee:ff", null))
        assertTrue(IBeaconParser.matches(saved, "11:22:33:44:55:66", parsed))
        assertFalse(IBeaconParser.matches(saved, "11:22:33:44:55:66", parsed.copy(minor = 9)))
    }

    @Test
    fun pickerPutsIBeaconsFirstThenStrongestSignal() {
        val named = NearbyBeacon("11:11:11:11:11:11", "Headphones", -40, null)
        val weakBeacon = NearbyBeacon("22:22:22:22:22:22", null, -80, ParsedIBeacon("A", 1, 1, -59))
        val strongBeacon = NearbyBeacon("33:33:33:33:33:33", "Driversnote", -50, ParsedIBeacon("A", 1, 2, -59))
        val sorted = IBeaconParser.sortForPicker(listOf(named, weakBeacon, strongBeacon))
        assertEquals(listOf("33:33:33:33:33:33", "22:22:22:22:22:22", "11:11:11:11:11:11"), sorted.map { it.macAddress })
    }

    private fun applePayload(): ByteArray {
        val uuid = byteArrayOf(
            0xE2.toByte(), 0xC5.toByte(), 0x6D, 0xB5.toByte(),
            0xDF.toByte(), 0xFB.toByte(), 0x48, 0xD2.toByte(),
            0xB0.toByte(), 0x60, 0xD0.toByte(), 0xF5.toByte(),
            0xA7.toByte(), 0x10, 0x96.toByte(), 0xE0.toByte(),
        )
        return byteArrayOf(0x02, 0x15) + uuid + byteArrayOf(0x00, 0x01, 0x00, 0x02, 0xC5.toByte())
    }
}
