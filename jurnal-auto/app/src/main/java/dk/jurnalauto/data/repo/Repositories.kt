package dk.jurnalauto.data.repo

import dk.jurnalauto.data.db.PlaceDao
import dk.jurnalauto.data.db.PlaceEntity
import dk.jurnalauto.data.db.RoutePointDao
import dk.jurnalauto.data.db.RoutePointEntity
import dk.jurnalauto.data.db.TripDao
import dk.jurnalauto.data.db.TripEntity
import dk.jurnalauto.domain.CompletedTrip
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.domain.PlaceMatcher
import dk.jurnalauto.domain.SavedPlace
import dk.jurnalauto.domain.RegnskabDeletionTracker
import dk.jurnalauto.domain.RegnskabIds
import dk.jurnalauto.domain.TripAutoClassifier
import dk.jurnalauto.domain.TripClassification
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class TripRepository(
    private val tripDao: TripDao,
    private val routePointDao: RoutePointDao,
    private val placeDao: PlaceDao,
    private val pendingDeletes: suspend () -> Set<String> = { emptySet() },
    private val savePendingDeletes: suspend (Set<String>) -> Unit = {},
    private val onTripsChanged: () -> Unit = {},
) {
    fun observeTrips(): Flow<List<TripEntity>> = tripDao.observeAll()
    fun observeTrip(id: Long): Flow<TripEntity?> = tripDao.observeById(id)
    fun observeRoute(id: Long): Flow<List<RoutePointEntity>> = routePointDao.observeForTrip(id)
    fun observeAllRoutes(): Flow<List<RoutePointEntity>> = routePointDao.observeAll()
    fun observeUnclassifiedCount(): Flow<Int> = tripDao.observeUnclassifiedCount()

    suspend fun getTrip(id: Long) = tripDao.getById(id)
    suspend fun getAll() = tripDao.getAll()
    suspend fun getBetween(from: Long, to: Long) = tripDao.getBetween(from, to)
    suspend fun getRoute(id: Long) = routePointDao.getForTrip(id)

    suspend fun saveCompletedTrip(
        completed: CompletedTrip,
        startAddress: String,
        endAddress: String,
        vehicle: String,
        autoClassifyWork: Boolean,
        autoClassifyWeekdays: Boolean,
        isManual: Boolean,
    ): Long {
        val places = placeDao.getAll().map { it.toSavedPlace() }
        val startPlace = PlaceMatcher.match(completed.startLatitude, completed.startLongitude, places)
        val endPlace = PlaceMatcher.match(completed.endLatitude, completed.endLongitude, places)
        val classification = TripAutoClassifier.classify(
            startedAtMs = completed.startedAtMs,
            start = startPlace,
            end = endPlace,
            autoClassifyWork = autoClassifyWork,
            autoClassifyWeekdays = autoClassifyWeekdays,
        )
        val purpose = PlaceMatcher.purposeFromPlaces(startPlace, endPlace)
        val tripId = tripDao.insert(
            TripEntity(
                startedAtMs = completed.startedAtMs,
                endedAtMs = completed.endedAtMs,
                startLatitude = completed.startLatitude,
                startLongitude = completed.startLongitude,
                endLatitude = completed.endLatitude,
                endLongitude = completed.endLongitude,
                startAddress = startPlace?.name ?: startAddress,
                endAddress = endPlace?.name ?: endAddress,
                startPlaceName = startPlace?.name,
                endPlaceName = endPlace?.name,
                distanceMeters = completed.distanceMeters,
                classification = classification,
                purpose = purpose,
                vehicle = vehicle,
                notes = "",
                isManual = isManual,
            ),
        )
        if (completed.points.isNotEmpty()) {
            routePointDao.insertAll(
                completed.points.map { point ->
                    RoutePointEntity(
                        tripId = tripId,
                        timestampMs = point.timestampMs,
                        latitude = point.latitude,
                        longitude = point.longitude,
                        speedMps = point.speedMps,
                        accuracyM = point.accuracyM,
                    )
                },
            )
        }
        notifyUpsert(null, tripDao.getById(tripId))
        return tripId
    }

    suspend fun insertManual(
        trip: TripEntity,
        autoClassifyWork: Boolean,
        autoClassifyWeekdays: Boolean,
    ): Long {
        val places = placeDao.getAll().map { it.toSavedPlace() }
        val startPlace = PlaceMatcher.match(trip.startLatitude, trip.startLongitude, places)
        val endPlace = PlaceMatcher.match(trip.endLatitude, trip.endLongitude, places)
        val purpose = trip.purpose.ifBlank { PlaceMatcher.purposeFromPlaces(startPlace, endPlace) }
        val classification = if (trip.classification == TripClassification.UNCLASSIFIED) {
            TripAutoClassifier.classify(
                startedAtMs = trip.startedAtMs,
                start = startPlace,
                end = endPlace,
                autoClassifyWork = autoClassifyWork,
                autoClassifyWeekdays = autoClassifyWeekdays,
            )
        } else {
            trip.classification
        }
        val id = tripDao.insert(
            trip.copy(
                startAddress = startPlace?.name ?: trip.startAddress,
                endAddress = endPlace?.name ?: trip.endAddress,
                startPlaceName = startPlace?.name ?: trip.startPlaceName,
                endPlaceName = endPlace?.name ?: trip.endPlaceName,
                purpose = purpose,
                classification = classification,
            ),
        )
        notifyUpsert(null, tripDao.getById(id))
        return id
    }

    suspend fun update(trip: TripEntity) {
        val before = tripDao.getById(trip.id)
        tripDao.update(trip)
        notifyUpsert(before, trip)
    }

    suspend fun delete(trip: TripEntity) {
        routePointDao.deleteForTrip(trip.id)
        tripDao.delete(trip)
        savePendingDeletes(RegnskabDeletionTracker.afterDelete(pendingDeletes(), trip.id))
        onTripsChanged()
    }

    suspend fun classify(id: Long, classification: TripClassification) {
        val before = tripDao.getById(id)
        tripDao.updateClassification(id, classification)
        val after = tripDao.getById(id)
        if (before != null && after != null) notifyUpsert(before, after)
    }

    suspend fun updateAddresses(id: Long, start: String, end: String) {
        val before = tripDao.getById(id)
        tripDao.updateAddresses(id, start, end)
        val after = tripDao.getById(id)
        if (before != null && after != null) notifyUpsert(before, after)
    }

    suspend fun rematchTripsAgainstPlaces(
        autoClassifyWork: Boolean,
        autoClassifyWeekdays: Boolean,
    ) {
        val places = placeDao.getAll().map { it.toSavedPlace() }
        tripDao.getAll().forEach { trip ->
            val startPlace = PlaceMatcher.match(trip.startLatitude, trip.startLongitude, places)
            val endPlace = PlaceMatcher.match(trip.endLatitude, trip.endLongitude, places)
            val purpose = PlaceMatcher.purposeFromPlaces(startPlace, endPlace).ifBlank { trip.purpose }
            val classification = if (trip.classification == TripClassification.UNCLASSIFIED) {
                TripAutoClassifier.classify(
                    startedAtMs = trip.startedAtMs,
                    start = startPlace,
                    end = endPlace,
                    autoClassifyWork = autoClassifyWork,
                    autoClassifyWeekdays = autoClassifyWeekdays,
                )
            } else {
                trip.classification
            }
            val updated = trip.copy(
                startAddress = startPlace?.name ?: trip.startAddress,
                endAddress = endPlace?.name ?: trip.endAddress,
                startPlaceName = startPlace?.name ?: trip.startPlaceName,
                endPlaceName = endPlace?.name ?: trip.endPlaceName,
                purpose = purpose,
                classification = classification,
            )
            if (updated != trip) {
                tripDao.update(updated)
                notifyUpsert(trip, updated)
            }
        }
    }

    private suspend fun notifyUpsert(before: TripEntity?, after: TripEntity?) {
        if (after == null) return
        var pending = pendingDeletes()
        pending = if (before == null) {
            RegnskabDeletionTracker.afterUpsert(pending, after.id, after.classification)
        } else {
            RegnskabDeletionTracker.afterClassificationChange(
                pending,
                after.id,
                before.classification,
                after.classification,
            )
        }
        if (after.classification == TripClassification.BUSINESS) {
            pending = pending - RegnskabIds.externalId(after.id)
        }
        savePendingDeletes(pending)
        onTripsChanged()
    }
}

class PlaceRepository(private val placeDao: PlaceDao) {
    fun observePlaces(): Flow<List<PlaceEntity>> = placeDao.observeAll()
    suspend fun getAll() = placeDao.getAll()
    suspend fun getById(id: Long) = placeDao.getById(id)
    suspend fun save(place: PlaceEntity): Long {
        return if (place.id == 0L) placeDao.insert(place) else {
            placeDao.update(place)
            place.id
        }
    }
    suspend fun delete(place: PlaceEntity) = placeDao.delete(place)

    suspend fun saveClientFromTrip(
        name: String,
        latitude: Double,
        longitude: Double,
        address: String,
        radiusMeters: Double = 200.0,
    ): Long {
        return placeDao.insert(
            PlaceEntity(
                name = name.trim(),
                latitude = latitude,
                longitude = longitude,
                radiusMeters = radiusMeters,
                kind = PlaceKind.CLIENT,
                address = address,
            ),
        )
    }
}

fun PlaceEntity.toSavedPlace() = SavedPlace(
    id = id,
    name = name,
    latitude = latitude,
    longitude = longitude,
    radiusMeters = radiusMeters,
    kind = kind,
)

fun defaultPlaceKindName(kind: PlaceKind, home: String, client: String, other: String): String {
    return when (kind) {
        PlaceKind.HOME -> home
        PlaceKind.CLIENT -> client
        PlaceKind.OTHER -> other
    }
}
