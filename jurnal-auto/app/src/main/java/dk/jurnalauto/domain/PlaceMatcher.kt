package dk.jurnalauto.domain

object PlaceMatcher {
    fun match(
        latitude: Double,
        longitude: Double,
        places: List<SavedPlace>,
    ): SavedPlace? {
        return places
            .map { place ->
                place to Geo.haversineMeters(latitude, longitude, place.latitude, place.longitude)
            }
            .filter { (place, distance) -> distance <= place.radiusMeters }
            .minByOrNull { it.second }
            ?.first
    }

    fun labelFor(
        latitude: Double,
        longitude: Double,
        places: List<SavedPlace>,
        fallback: String,
    ): String = match(latitude, longitude, places)?.name ?: fallback

    fun autoClassification(
        start: SavedPlace?,
        end: SavedPlace?,
        autoClassifyWork: Boolean,
    ): TripClassification {
        if (!autoClassifyWork) return TripClassification.UNCLASSIFIED
        val touchesClient = start?.kind == PlaceKind.CLIENT || end?.kind == PlaceKind.CLIENT
        return if (touchesClient) TripClassification.BUSINESS else TripClassification.UNCLASSIFIED
    }

    fun purposeFromPlaces(start: SavedPlace?, end: SavedPlace?): String {
        val clients = listOfNotNull(start, end)
            .filter { it.kind == PlaceKind.CLIENT }
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return clients.joinToString(" → ")
    }
}
