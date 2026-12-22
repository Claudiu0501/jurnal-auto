package dk.jurnalauto.domain

object BackupJson {
    fun encode(snapshot: BackupSnapshot): String = SimpleJson.stringify(snapshot.toMap())

    fun decode(json: String): BackupSnapshot {
        val root = SimpleJson.asObject(SimpleJson.parse(json))
        val format = SimpleJson.asString(root["format"])
        require(format == BackupProtocol.FORMAT) { "Fișierul nu este un backup JurnalAuto." }
        return BackupSnapshot(
            format = format,
            version = SimpleJson.asLong(root["version"], BackupProtocol.VERSION.toLong()).toInt(),
            exportedAtMs = SimpleJson.asLong(root["exportedAtMs"]),
            appVersion = SimpleJson.asString(root["appVersion"]),
            settings = decodeSettings(SimpleJson.asObject(root["settings"])),
            trips = SimpleJson.asArray(root["trips"]).map { decodeTrip(SimpleJson.asObject(it)) },
            places = SimpleJson.asArray(root["places"]).map { decodePlace(SimpleJson.asObject(it)) },
        )
    }

    fun encodePostPayload(payload: BackupPostPayload): String {
        return SimpleJson.stringify(
            linkedMapOf(
                "deviceName" to payload.deviceName,
                "timestamp" to payload.timestamp,
                "appVersion" to payload.appVersion,
                "backupJson" to SimpleJson.parse(payload.backupJson),
                "danishCsv" to payload.danishCsv,
                "danishPdfBase64" to payload.danishPdfBase64,
            ),
        )
    }

    fun discoveryReply(host: String, port: Int = BackupProtocol.HTTP_PORT): String {
        return SimpleJson.stringify(
            linkedMapOf(
                "service" to BackupProtocol.SERVICE_NAME,
                "host" to host,
                "port" to port,
            ),
        )
    }

    fun parseDiscoveryReply(payload: String, address: String): DiscoveredPc? {
        val obj = runCatching { SimpleJson.asObject(SimpleJson.parse(payload.trim())) }.getOrNull() ?: return null
        if (SimpleJson.asString(obj["service"]) != BackupProtocol.SERVICE_NAME) return null
        val host = SimpleJson.asString(obj["host"]).ifBlank { address }
        val port = SimpleJson.asLong(obj["port"], BackupProtocol.HTTP_PORT.toLong()).toInt()
        return DiscoveredPc(host = host, port = port, address = address)
    }

    fun parseManualAddresses(raw: String): List<String> {
        return raw.split(',', ';', ' ')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }

    private fun BackupSnapshot.toMap(): Map<String, Any?> = linkedMapOf(
        "format" to format,
        "version" to version,
        "exportedAtMs" to exportedAtMs,
        "appVersion" to appVersion,
        "settings" to settings.toMap(),
        "trips" to trips.map { it.toMap() },
        "places" to places.map { it.toMap() },
    )

    private fun BackupSettings.toMap(): Map<String, Any?> = linkedMapOf(
        "language" to language,
        "currency" to currency,
        "ratePerKm" to ratePerKm,
        "autoTrackingEnabled" to autoTrackingEnabled,
        "startSpeedKmh" to startSpeedKmh,
        "stopTimeoutMinutes" to stopTimeoutMinutes,
        "minTripMeters" to minTripMeters,
        "bluetoothAutoTrigger" to bluetoothAutoTrigger,
        "bluetoothAddresses" to bluetoothAddresses,
        "autoClassifyWork" to autoClassifyWork,
        "autoClassifyWeekdays" to autoClassifyWeekdays,
        "themeMode" to themeMode,
        "defaultVehicle" to defaultVehicle,
        "onboardingDone" to onboardingDone,
        "companyName" to companyName,
        "cvr" to cvr,
        "driverName" to driverName,
        "plateNumber" to plateNumber,
        "exportLanguage" to exportLanguage,
        "wifiBackupEnabled" to wifiBackupEnabled,
        "backupKey" to backupKey,
        "manualPcAddresses" to manualPcAddresses,
        "ibeaconEnabled" to ibeaconEnabled,
        "ibeaconMac" to ibeaconMac,
        "ibeaconUuid" to ibeaconUuid,
        "ibeaconMajor" to ibeaconMajor,
        "ibeaconMinor" to ibeaconMinor,
        "ibeaconLabel" to ibeaconLabel,
        "recordOnlyNearBeacon" to recordOnlyNearBeacon,
    )

    private fun BackupTrip.toMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "startedAtMs" to startedAtMs,
        "endedAtMs" to endedAtMs,
        "startLatitude" to startLatitude,
        "startLongitude" to startLongitude,
        "endLatitude" to endLatitude,
        "endLongitude" to endLongitude,
        "startAddress" to startAddress,
        "endAddress" to endAddress,
        "startPlaceName" to startPlaceName,
        "endPlaceName" to endPlaceName,
        "distanceMeters" to distanceMeters,
        "classification" to classification,
        "purpose" to purpose,
        "vehicle" to vehicle,
        "notes" to notes,
        "isManual" to isManual,
        "routePoints" to routePoints.map { it.toMap() },
    )

    private fun BackupRoutePoint.toMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "tripId" to tripId,
        "timestampMs" to timestampMs,
        "latitude" to latitude,
        "longitude" to longitude,
        "speedMps" to speedMps,
        "accuracyM" to accuracyM,
    )

    private fun BackupPlace.toMap(): Map<String, Any?> = linkedMapOf(
        "id" to id,
        "name" to name,
        "latitude" to latitude,
        "longitude" to longitude,
        "radiusMeters" to radiusMeters,
        "kind" to kind,
        "address" to address,
    )

    private fun decodeSettings(obj: Map<String, Any?>) = BackupSettings(
        language = SimpleJson.asString(obj["language"], "ro"),
        currency = SimpleJson.asString(obj["currency"], "kr"),
        ratePerKm = SimpleJson.asDouble(obj["ratePerKm"], 3.94),
        autoTrackingEnabled = SimpleJson.asBoolean(obj["autoTrackingEnabled"]),
        startSpeedKmh = SimpleJson.asDouble(obj["startSpeedKmh"], 18.0),
        stopTimeoutMinutes = SimpleJson.asLong(obj["stopTimeoutMinutes"], 4).toInt(),
        minTripMeters = SimpleJson.asDouble(obj["minTripMeters"], 300.0),
        bluetoothAutoTrigger = SimpleJson.asBoolean(obj["bluetoothAutoTrigger"]),
        bluetoothAddresses = SimpleJson.asArray(obj["bluetoothAddresses"]).map { SimpleJson.asString(it) },
        autoClassifyWork = SimpleJson.asBoolean(obj["autoClassifyWork"], true),
        autoClassifyWeekdays = SimpleJson.asBoolean(obj["autoClassifyWeekdays"], true),
        themeMode = SimpleJson.asString(obj["themeMode"], "SYSTEM"),
        defaultVehicle = SimpleJson.asString(obj["defaultVehicle"]),
        onboardingDone = SimpleJson.asBoolean(obj["onboardingDone"], true),
        companyName = SimpleJson.asString(obj["companyName"]),
        cvr = SimpleJson.asString(obj["cvr"], "42483028"),
        driverName = SimpleJson.asString(obj["driverName"]),
        plateNumber = SimpleJson.asString(obj["plateNumber"]),
        exportLanguage = SimpleJson.asString(obj["exportLanguage"], "da"),
        wifiBackupEnabled = SimpleJson.asBoolean(obj["wifiBackupEnabled"], true),
        backupKey = SimpleJson.asString(obj["backupKey"], BackupProtocol.DEFAULT_BACKUP_KEY),
        manualPcAddresses = SimpleJson.asString(obj["manualPcAddresses"]),
        ibeaconEnabled = SimpleJson.asBoolean(obj["ibeaconEnabled"]),
        ibeaconMac = SimpleJson.asString(obj["ibeaconMac"]),
        ibeaconUuid = SimpleJson.asString(obj["ibeaconUuid"]),
        ibeaconMajor = SimpleJson.asLong(obj["ibeaconMajor"], -1).toInt(),
        ibeaconMinor = SimpleJson.asLong(obj["ibeaconMinor"], -1).toInt(),
        ibeaconLabel = SimpleJson.asString(obj["ibeaconLabel"]),
        recordOnlyNearBeacon = SimpleJson.asBoolean(obj["recordOnlyNearBeacon"], true),
    )

    private fun decodeTrip(obj: Map<String, Any?>) = BackupTrip(
        id = SimpleJson.asLong(obj["id"]),
        startedAtMs = SimpleJson.asLong(obj["startedAtMs"]),
        endedAtMs = SimpleJson.asLong(obj["endedAtMs"]),
        startLatitude = SimpleJson.asDouble(obj["startLatitude"]),
        startLongitude = SimpleJson.asDouble(obj["startLongitude"]),
        endLatitude = SimpleJson.asDouble(obj["endLatitude"]),
        endLongitude = SimpleJson.asDouble(obj["endLongitude"]),
        startAddress = SimpleJson.asString(obj["startAddress"]),
        endAddress = SimpleJson.asString(obj["endAddress"]),
        startPlaceName = obj["startPlaceName"]?.let { SimpleJson.asString(it) },
        endPlaceName = obj["endPlaceName"]?.let { SimpleJson.asString(it) },
        distanceMeters = SimpleJson.asDouble(obj["distanceMeters"]),
        classification = SimpleJson.asString(obj["classification"], "UNCLASSIFIED"),
        purpose = SimpleJson.asString(obj["purpose"]),
        vehicle = SimpleJson.asString(obj["vehicle"]),
        notes = SimpleJson.asString(obj["notes"]),
        isManual = SimpleJson.asBoolean(obj["isManual"]),
        routePoints = SimpleJson.asArray(obj["routePoints"]).map { decodePoint(SimpleJson.asObject(it)) },
    )

    private fun decodePoint(obj: Map<String, Any?>) = BackupRoutePoint(
        id = SimpleJson.asLong(obj["id"]),
        tripId = SimpleJson.asLong(obj["tripId"]),
        timestampMs = SimpleJson.asLong(obj["timestampMs"]),
        latitude = SimpleJson.asDouble(obj["latitude"]),
        longitude = SimpleJson.asDouble(obj["longitude"]),
        speedMps = obj["speedMps"]?.let { SimpleJson.asDouble(it).toFloat() },
        accuracyM = obj["accuracyM"]?.let { SimpleJson.asDouble(it).toFloat() },
    )

    private fun decodePlace(obj: Map<String, Any?>) = BackupPlace(
        id = SimpleJson.asLong(obj["id"]),
        name = SimpleJson.asString(obj["name"]),
        latitude = SimpleJson.asDouble(obj["latitude"]),
        longitude = SimpleJson.asDouble(obj["longitude"]),
        radiusMeters = SimpleJson.asDouble(obj["radiusMeters"], 200.0),
        kind = SimpleJson.asString(obj["kind"], "OTHER"),
        address = SimpleJson.asString(obj["address"]),
    )
}
