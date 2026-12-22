package dk.jurnalauto.domain

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

const val DEFAULT_REGNSKAB_URL = "https://regnskab.andreearengoering.com"

data class RegnskabTripPayload(
    val externalId: String,
    val date: String,
    val startAddress: String,
    val endAddress: String,
    val distanceKm: Double,
    val purpose: String,
    val vehiclePlate: String,
    val notes: String,
    val isBusiness: Boolean,
)

data class RegnskabSyncRequest(
    val trips: List<RegnskabTripPayload>,
    val deletedExternalIds: List<String>,
)

data class RegnskabStatus(
    val ok: Boolean,
    val companyName: String,
    val year: Int,
    val month: Int,
    val currentMonthKm: Double,
    val currentMonthTrips: Int,
    val totalYearKm: Double,
    val totalYearTrips: Int,
    val kmRate: Double,
    val lastSyncAt: String,
)

data class RegnskabSyncResponse(
    val ok: Boolean,
    val inserted: Int,
    val updated: Int,
    val deleted: Int,
    val skipped: Int,
    val lastSyncAt: String,
    val currentMonthKm: Double,
    val currentMonthTrips: Int,
)

data class RegnskabHttpResult(
    val code: Int,
    val body: String,
)

object RegnskabIds {
    fun externalId(tripId: Long): String = "jurnal-auto-$tripId"
}

object RegnskabDeletionTracker {
    fun afterDelete(pending: Set<String>, tripId: Long): Set<String> {
        return pending + RegnskabIds.externalId(tripId)
    }

    fun afterClassificationChange(
        pending: Set<String>,
        tripId: Long,
        from: TripClassification,
        to: TripClassification,
    ): Set<String> {
        val id = RegnskabIds.externalId(tripId)
        return when {
            from == TripClassification.BUSINESS && to != TripClassification.BUSINESS -> pending + id
            to == TripClassification.BUSINESS -> pending - id
            else -> pending
        }
    }

    fun afterUpsert(
        pending: Set<String>,
        tripId: Long,
        classification: TripClassification,
    ): Set<String> {
        val id = RegnskabIds.externalId(tripId)
        return if (classification == TripClassification.BUSINESS) pending - id else pending
    }

    fun afterRestore(
        pending: Set<String>,
        previous: List<Pair<Long, TripClassification>>,
        restored: List<Pair<Long, TripClassification>>,
    ): Set<String> {
        val previousById = previous.toMap()
        val restoredIds = restored.map { it.first }.toSet()
        var next = pending
        previous.forEach { (id, _) ->
            if (id !in restoredIds) next = afterDelete(next, id)
        }
        restored.forEach { (id, classification) ->
            val before = previousById[id]
            next = if (before == null) {
                afterUpsert(next, id, classification)
            } else {
                afterClassificationChange(next, id, before, classification)
            }
            if (classification == TripClassification.BUSINESS) {
                next = next - RegnskabIds.externalId(id)
            }
        }
        return next
    }
}

object RegnskabPayloadBuilder {
    fun build(
        trips: List<RegnskabTripSource>,
        pendingDeletes: Set<String>,
        defaultPlate: String,
        timeZone: TimeZone = TimeZone.getDefault(),
    ): RegnskabSyncRequest {
        val business = trips.filter { it.classification == TripClassification.BUSINESS }
        val businessIds = business.map { RegnskabIds.externalId(it.id) }.toSet()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        return RegnskabSyncRequest(
            trips = business.sortedBy { it.startedAtMs }.map { trip ->
                RegnskabTripPayload(
                    externalId = RegnskabIds.externalId(trip.id),
                    date = dateFormat.format(Date(trip.startedAtMs)),
                    startAddress = trip.startPlaceName ?: trip.startAddress,
                    endAddress = trip.endPlaceName ?: trip.endAddress,
                    distanceKm = trip.distanceMeters / 1000.0,
                    purpose = trip.purpose.ifBlank { trip.endPlaceName ?: trip.endAddress },
                    vehiclePlate = trip.vehicle.ifBlank { defaultPlate },
                    notes = trip.notes,
                    isBusiness = true,
                )
            },
            deletedExternalIds = (pendingDeletes - businessIds).sorted(),
        )
    }

    fun encode(request: RegnskabSyncRequest): String {
        return SimpleJson.stringify(
            linkedMapOf(
                "trips" to request.trips.map { trip ->
                    linkedMapOf(
                        "externalId" to trip.externalId,
                        "date" to trip.date,
                        "startAddress" to trip.startAddress,
                        "endAddress" to trip.endAddress,
                        "distanceKm" to trip.distanceKm,
                        "purpose" to trip.purpose,
                        "vehiclePlate" to trip.vehiclePlate,
                        "notes" to trip.notes,
                        "isBusiness" to trip.isBusiness,
                    )
                },
                "deletedExternalIds" to request.deletedExternalIds,
            ),
        )
    }
}

data class RegnskabTripSource(
    val id: Long,
    val startedAtMs: Long,
    val startAddress: String,
    val endAddress: String,
    val startPlaceName: String?,
    val endPlaceName: String?,
    val distanceMeters: Double,
    val classification: TripClassification,
    val purpose: String,
    val vehicle: String,
    val notes: String,
)

object RegnskabResponseParser {
    fun parseStatus(code: Int, body: String): Result<RegnskabStatus> {
        if (code == 401) return Result.failure(IllegalStateException("Token invalid"))
        if (code !in 200..299) return Result.failure(IllegalStateException("HTTP $code"))
        val obj = runCatching { SimpleJson.asObject(SimpleJson.parse(body)) }.getOrElse {
            return Result.failure(IllegalStateException("Răspuns invalid"))
        }
        if (!SimpleJson.asBoolean(obj["ok"], true) && obj.containsKey("ok")) {
            return Result.failure(IllegalStateException("Serverul a răspuns ok=false"))
        }
        return Result.success(
            RegnskabStatus(
                ok = SimpleJson.asBoolean(obj["ok"], true),
                companyName = SimpleJson.asString(obj["companyName"]),
                year = SimpleJson.asLong(obj["year"]).toInt(),
                month = SimpleJson.asLong(obj["month"]).toInt(),
                currentMonthKm = SimpleJson.asDouble(obj["currentMonthKm"]),
                currentMonthTrips = SimpleJson.asLong(obj["currentMonthTrips"]).toInt(),
                totalYearKm = SimpleJson.asDouble(obj["totalYearKm"]),
                totalYearTrips = SimpleJson.asLong(obj["totalYearTrips"]).toInt(),
                kmRate = SimpleJson.asDouble(obj["kmRate"]),
                lastSyncAt = SimpleJson.asString(obj["lastSyncAt"]),
            ),
        )
    }

    fun parseSync(code: Int, body: String): Result<RegnskabSyncResponse> {
        if (code == 401) return Result.failure(IllegalStateException("Token invalid"))
        if (code !in 200..299) return Result.failure(IllegalStateException("HTTP $code"))
        val obj = runCatching { SimpleJson.asObject(SimpleJson.parse(body)) }.getOrElse {
            return Result.failure(IllegalStateException("Răspuns invalid"))
        }
        if (!SimpleJson.asBoolean(obj["ok"])) {
            return Result.failure(IllegalStateException("Sincronizarea a eșuat"))
        }
        val summary = SimpleJson.asObject(obj["monthlySummary"])
        return Result.success(
            RegnskabSyncResponse(
                ok = true,
                inserted = SimpleJson.asLong(obj["inserted"]).toInt(),
                updated = SimpleJson.asLong(obj["updated"]).toInt(),
                deleted = SimpleJson.asLong(obj["deleted"]).toInt(),
                skipped = SimpleJson.asLong(obj["skipped"]).toInt(),
                lastSyncAt = SimpleJson.asString(obj["lastSyncAt"]),
                currentMonthKm = SimpleJson.asDouble(summary["currentMonthKm"] ?: obj["currentMonthKm"]),
                currentMonthTrips = SimpleJson.asLong(summary["currentMonthTrips"] ?: obj["currentMonthTrips"]).toInt(),
            ),
        )
    }
}

fun normalizeRegnskabUrl(raw: String): String {
    return raw.trim().trimEnd('/')
}
