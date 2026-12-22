package dk.jurnalauto.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class RegnskabSyncTest {
    private val utc = TimeZone.getTimeZone("UTC")

    @Test
    fun externalIdIsStableAndPrefixed() {
        assertEquals("jurnal-auto-42", RegnskabIds.externalId(42))
    }

    @Test
    fun payloadSendsOnlyBusinessTripsAndKeepsExactKilometers() {
        val request = RegnskabPayloadBuilder.build(
            trips = listOf(
                trip(id = 1, classification = TripClassification.BUSINESS, meters = 14800.0, purpose = "Rengøring hos kunde"),
                trip(id = 2, classification = TripClassification.PRIVATE, meters = 5000.0),
                trip(id = 3, classification = TripClassification.UNCLASSIFIED, meters = 2200.0),
            ),
            pendingDeletes = emptySet(),
            defaultPlate = "EB56889",
            timeZone = utc,
        )
        assertEquals(1, request.trips.size)
        val payload = request.trips.single()
        assertEquals("jurnal-auto-1", payload.externalId)
        assertEquals("2026-03-15", payload.date)
        assertEquals("Startvej 1", payload.startAddress)
        assertEquals("Kundevej 8", payload.endAddress)
        assertEquals(14.8, payload.distanceKm, 0.0001)
        assertEquals("Rengøring hos kunde", payload.purpose)
        assertEquals("EB56889", payload.vehiclePlate)
        assertTrue(payload.isBusiness)
        assertTrue(request.deletedExternalIds.isEmpty())
    }

    @Test
    fun payloadUsesDefaultPlateAndPlaceNamesWhenTripFieldsAreBlank() {
        val request = RegnskabPayloadBuilder.build(
            trips = listOf(
                trip(
                    id = 9,
                    classification = TripClassification.BUSINESS,
                    meters = 1000.0,
                    purpose = "",
                    vehicle = "",
                    startPlaceName = "Acasă",
                    endPlaceName = "Client Maria",
                ),
            ),
            pendingDeletes = emptySet(),
            defaultPlate = "EB56889",
            timeZone = utc,
        )
        val payload = request.trips.single()
        assertEquals("Acasă", payload.startAddress)
        assertEquals("Client Maria", payload.endAddress)
        assertEquals("Client Maria", payload.purpose)
        assertEquals("EB56889", payload.vehiclePlate)
    }

    @Test
    fun deletedAndReclassifiedIdsAreSentUntilTheTripIsBusinessAgain() {
        var pending = emptySet<String>()
        pending = RegnskabDeletionTracker.afterDelete(pending, 4)
        pending = RegnskabDeletionTracker.afterClassificationChange(
            pending,
            tripId = 5,
            from = TripClassification.BUSINESS,
            to = TripClassification.PRIVATE,
        )
        pending = RegnskabDeletionTracker.afterClassificationChange(
            pending,
            tripId = 6,
            from = TripClassification.BUSINESS,
            to = TripClassification.UNCLASSIFIED,
        )
        val request = RegnskabPayloadBuilder.build(
            trips = listOf(
                trip(id = 5, classification = TripClassification.PRIVATE),
                trip(id = 7, classification = TripClassification.BUSINESS),
            ),
            pendingDeletes = pending + "jurnal-auto-7",
            defaultPlate = "EB56889",
            timeZone = utc,
        )
        assertEquals(listOf("jurnal-auto-4", "jurnal-auto-5", "jurnal-auto-6"), request.deletedExternalIds)
        assertEquals(listOf("jurnal-auto-7"), request.trips.map { it.externalId })
    }

    @Test
    fun turningATripBackToBusinessRemovesItFromPendingDeletes() {
        val pending = RegnskabDeletionTracker.afterClassificationChange(
            pending = setOf("jurnal-auto-8"),
            tripId = 8,
            from = TripClassification.PRIVATE,
            to = TripClassification.BUSINESS,
        )
        assertTrue(pending.isEmpty())
        val afterUpsert = RegnskabDeletionTracker.afterUpsert(setOf("jurnal-auto-8"), 8, TripClassification.BUSINESS)
        assertTrue(afterUpsert.isEmpty())
    }

    @Test
    fun restoreQueuesDeletesForRemovedTripsAndBusinessToPrivateChanges() {
        val pending = RegnskabDeletionTracker.afterRestore(
            pending = emptySet(),
            previous = listOf(
                1L to TripClassification.BUSINESS,
                2L to TripClassification.BUSINESS,
                3L to TripClassification.PRIVATE,
            ),
            restored = listOf(
                2L to TripClassification.PRIVATE,
                3L to TripClassification.PRIVATE,
            ),
        )
        assertEquals(setOf("jurnal-auto-1", "jurnal-auto-2"), pending)
    }

    @Test
    fun encodedPayloadContainsContractFields() {
        val json = RegnskabPayloadBuilder.encode(
            RegnskabSyncRequest(
                trips = listOf(
                    RegnskabTripPayload(
                        externalId = "jurnal-auto-1",
                        date = "2026-03-15",
                        startAddress = "Start",
                        endAddress = "End",
                        distanceKm = 14.8,
                        purpose = "Rengøring hos kunde",
                        vehiclePlate = "EB56889",
                        notes = "note",
                        isBusiness = true,
                    ),
                ),
                deletedExternalIds = listOf("jurnal-auto-2"),
            ),
        )
        val root = SimpleJson.asObject(SimpleJson.parse(json))
        val trip = SimpleJson.asObject(SimpleJson.asArray(root["trips"]).single())
        assertEquals("jurnal-auto-1", SimpleJson.asString(trip["externalId"]))
        assertEquals("2026-03-15", SimpleJson.asString(trip["date"]))
        assertEquals(14.8, SimpleJson.asDouble(trip["distanceKm"]), 0.0001)
        assertEquals("EB56889", SimpleJson.asString(trip["vehiclePlate"]))
        assertTrue(SimpleJson.asBoolean(trip["isBusiness"]))
        assertEquals("jurnal-auto-2", SimpleJson.asString(SimpleJson.asArray(root["deletedExternalIds"]).single()))
    }

    @Test
    fun statusParserAcceptsLiveContractAndRejectsUnauthorized() {
        val ok = RegnskabResponseParser.parseStatus(
            200,
            """{"ok":true,"companyName":"Andreea Rengøring","year":2026,"month":3,"currentMonthKm":42.5,"currentMonthTrips":4,"totalYearKm":120.0,"totalYearTrips":11,"kmRate":3.94,"lastSyncAt":"2026-03-15T10:00:00Z"}""",
        ).getOrThrow()
        assertEquals("Andreea Rengøring", ok.companyName)
        assertEquals(42.5, ok.currentMonthKm, 0.0001)
        assertEquals(4, ok.currentMonthTrips)

        val unauthorized = RegnskabResponseParser.parseStatus(401, """{"ok":false}""")
        assertTrue(unauthorized.isFailure)
        assertEquals("Token invalid", unauthorized.exceptionOrNull()?.message)
    }

    @Test
    fun syncParserReadsMonthlySummaryAndRequiresOk() {
        val ok = RegnskabResponseParser.parseSync(
            200,
            """{"ok":true,"inserted":2,"updated":1,"deleted":1,"skipped":0,"lastSyncAt":"2026-03-15T10:00:00Z","monthlySummary":{"currentMonthKm":18.4,"currentMonthTrips":3}}""",
        ).getOrThrow()
        assertEquals(2, ok.inserted)
        assertEquals(1, ok.updated)
        assertEquals(1, ok.deleted)
        assertEquals(18.4, ok.currentMonthKm, 0.0001)
        assertEquals(3, ok.currentMonthTrips)

        val failed = RegnskabResponseParser.parseSync(200, """{"ok":false}""")
        assertTrue(failed.isFailure)
        assertFalse(failed.isSuccess)
    }

    @Test
    fun serverUrlIsTrimmed() {
        assertEquals("https://regnskab.andreearengoering.com", normalizeRegnskabUrl("  https://regnskab.andreearengoering.com/  "))
        assertEquals(DEFAULT_REGNSKAB_URL, "https://regnskab.andreearengoering.com")
    }

    private fun trip(
        id: Long,
        classification: TripClassification,
        meters: Double = 1000.0,
        purpose: String = "Client",
        vehicle: String = "EB56889",
        startPlaceName: String? = null,
        endPlaceName: String? = null,
    ) = RegnskabTripSource(
        id = id,
        startedAtMs = 1_773_532_800_000, // 2026-03-15 00:00:00 UTC
        startAddress = "Startvej 1",
        endAddress = "Kundevej 8",
        startPlaceName = startPlaceName,
        endPlaceName = endPlaceName,
        distanceMeters = meters,
        classification = classification,
        purpose = purpose,
        vehicle = vehicle,
        notes = "",
    )
}
