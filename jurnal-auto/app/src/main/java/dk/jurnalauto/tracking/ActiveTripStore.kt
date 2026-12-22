package dk.jurnalauto.tracking

import dk.jurnalauto.domain.GeoPointSample
import org.json.JSONArray
import org.json.JSONObject

data class PersistedActiveTrip(
    val startedAtMs: Long,
    val manual: Boolean,
    val distanceMeters: Double,
    val points: List<GeoPointSample>,
)

object ActiveTripStore {
    fun encode(trip: PersistedActiveTrip): String {
        val root = JSONObject()
        root.put("startedAtMs", trip.startedAtMs)
        root.put("manual", trip.manual)
        root.put("distanceMeters", trip.distanceMeters)
        val array = JSONArray()
        trip.points.forEach { point ->
            array.put(
                JSONObject()
                    .put("t", point.timestampMs)
                    .put("lat", point.latitude)
                    .put("lng", point.longitude)
                    .put("spd", point.speedMps ?: JSONObject.NULL)
                    .put("acc", point.accuracyM ?: JSONObject.NULL),
            )
        }
        root.put("points", array)
        return root.toString()
    }

    fun decode(json: String?): PersistedActiveTrip? {
        if (json.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(json)
            val array = root.getJSONArray("points")
            val points = buildList {
                for (i in 0 until array.length()) {
                    val item = array.getJSONObject(i)
                    add(
                        GeoPointSample(
                            timestampMs = item.getLong("t"),
                            latitude = item.getDouble("lat"),
                            longitude = item.getDouble("lng"),
                            speedMps = if (item.isNull("spd")) null else item.getDouble("spd").toFloat(),
                            accuracyM = if (item.isNull("acc")) null else item.getDouble("acc").toFloat(),
                        ),
                    )
                }
            }
            PersistedActiveTrip(
                startedAtMs = root.getLong("startedAtMs"),
                manual = root.optBoolean("manual"),
                distanceMeters = root.optDouble("distanceMeters"),
                points = points,
            )
        }.getOrNull()
    }
}
