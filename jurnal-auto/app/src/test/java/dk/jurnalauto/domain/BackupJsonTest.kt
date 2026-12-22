package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {
    private val snapshot = BackupSnapshot(
        exportedAtMs = 1_700_000_000_000,
        appVersion = "1.1.0",
        settings = BackupSettings(
            language = "ro",
            currency = "kr",
            ratePerKm = 3.94,
            autoTrackingEnabled = true,
            startSpeedKmh = 18.0,
            stopTimeoutMinutes = 4,
            minTripMeters = 300.0,
            bluetoothAutoTrigger = false,
            bluetoothAddresses = listOf("AA:BB"),
            autoClassifyWork = true,
            autoClassifyWeekdays = true,
            themeMode = "SYSTEM",
            defaultVehicle = "",
            onboardingDone = true,
            companyName = "Andreea Rengøring",
            cvr = "42483028",
            driverName = "",
            plateNumber = "EB56889",
            exportLanguage = "da",
            wifiBackupEnabled = true,
            backupKey = "jurnalauto-backup",
            manualPcAddresses = "192.168.1.20",
        ),
        trips = listOf(
            BackupTrip(
                id = 7,
                startedAtMs = 10,
                endedAtMs = 20,
                startLatitude = 55.67,
                startLongitude = 12.56,
                endLatitude = 55.68,
                endLongitude = 12.57,
                startAddress = "Acasă",
                endAddress = "Familia Hansen",
                startPlaceName = "Acasă",
                endPlaceName = "Familia Hansen",
                distanceMeters = 4200.0,
                classification = "BUSINESS",
                purpose = "Familia Hansen",
                vehicle = "",
                notes = "curățenie",
                isManual = false,
                routePoints = listOf(
                    BackupRoutePoint(1, 7, 10, 55.67, 12.56, 4.2f, 8f),
                    BackupRoutePoint(2, 7, 20, 55.68, 12.57, null, null),
                ),
            ),
        ),
        places = listOf(
            BackupPlace(3, "Familia Hansen", 55.68, 12.57, 200.0, "CLIENT", "Vej 1"),
        ),
    )

    @Test
    fun backupJsonRoundTripRestoresTripsPlacesAndSettings() {
        val encoded = BackupJson.encode(snapshot)
        val decoded = BackupJson.decode(encoded)
        assertEquals(snapshot, decoded)
        assertEquals("42483028", decoded.settings.cvr)
        assertEquals("Familia Hansen", decoded.trips.single().purpose)
        assertEquals(2, decoded.trips.single().routePoints.size)
        assertEquals("CLIENT", decoded.places.single().kind)
    }

    @Test
    fun discoveryReplyAndManualAddresses() {
        val reply = BackupJson.discoveryReply("Andreea-PC")
        val parsed = BackupJson.parseDiscoveryReply(reply, "192.168.1.20")
        assertNotNull(parsed)
        assertEquals("Andreea-PC", parsed!!.host)
        assertEquals(48766, parsed.port)
        assertEquals("192.168.1.20", parsed.address)
        assertNull(BackupJson.parseDiscoveryReply("""{"service":"other"}""", "1.1.1.1"))
        assertEquals(
            listOf("192.168.1.20", "192.168.1.21"),
            BackupJson.parseManualAddresses("192.168.1.20, 192.168.1.21"),
        )
        assertEquals("JURNALAUTO_DISCOVER", BackupProtocol.DISCOVER_PAYLOAD)
    }

    @Test
    fun postPayloadContainsBackupAndDanishCsv() {
        val payload = BackupPostPayload(
            deviceName = "Pixel",
            timestamp = 123L,
            appVersion = "1.2.0",
            backupJson = BackupJson.encode(snapshot),
            danishCsv = "Kørebog\nCVR-nr.;42483028",
        )
        val json = BackupJson.encodePostPayload(payload)
        val root = SimpleJson.asObject(SimpleJson.parse(json))
        assertEquals("Pixel", SimpleJson.asString(root["deviceName"]))
        assertEquals("1.2.0", SimpleJson.asString(root["appVersion"]))
        assertTrue(SimpleJson.asString(root["danishCsv"]).contains("Kørebog"))
        val backup = SimpleJson.asObject(root["backupJson"])
        assertEquals(BackupProtocol.FORMAT, SimpleJson.asString(backup["format"]))
        assertEquals("", SimpleJson.asString(SimpleJson.asObject(backup["settings"])["driverName"]))
        assertEquals("Andreea Rengøring", SimpleJson.asString(SimpleJson.asObject(backup["settings"])["companyName"]))
        assertTrue(SimpleJson.asBoolean(SimpleJson.asObject(backup["settings"])["autoClassifyWeekdays"], false))
        assertEquals("EB56889", SimpleJson.asString(SimpleJson.asObject(backup["settings"])["plateNumber"]))
    }

    @Test
    fun postPayloadIncludesDanishPdfBase64WithoutLineBreaks() {
        val pdfBytes = "%PDF-1.4 fake kørebog".toByteArray()
        val encoded = java.util.Base64.getEncoder().encodeToString(pdfBytes)
        assertTrue(!encoded.contains("\n") && !encoded.contains("\r"))
        val payload = BackupPostPayload(
            deviceName = "Pixel",
            timestamp = 123L,
            appVersion = "1.2.0",
            backupJson = BackupJson.encode(snapshot),
            danishCsv = "Kørebog",
            danishPdfBase64 = encoded,
        )
        val json = BackupJson.encodePostPayload(payload)
        val root = SimpleJson.asObject(SimpleJson.parse(json))
        val decoded = java.util.Base64.getDecoder().decode(SimpleJson.asString(root["danishPdfBase64"]))
        assertEquals("%PDF-1.4 fake kørebog", String(decoded))
    }
}
