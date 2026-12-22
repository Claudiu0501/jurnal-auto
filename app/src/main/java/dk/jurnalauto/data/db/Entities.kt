package dk.jurnalauto.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import dk.jurnalauto.domain.PlaceKind
import dk.jurnalauto.domain.TripClassification

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val endedAtMs: Long,
    val startLatitude: Double,
    val startLongitude: Double,
    val endLatitude: Double,
    val endLongitude: Double,
    val startAddress: String,
    val endAddress: String,
    val startPlaceName: String?,
    val endPlaceName: String?,
    val distanceMeters: Double,
    val classification: TripClassification,
    val purpose: String,
    val vehicle: String,
    val notes: String,
    val isManual: Boolean,
)

@Entity(
    tableName = "route_points",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("tripId")],
)
data class RoutePointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tripId: Long,
    val timestampMs: Long,
    val latitude: Double,
    val longitude: Double,
    val speedMps: Float?,
    val accuracyM: Float?,
)

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double,
    val kind: PlaceKind,
    val address: String,
)

class Converters {
    @TypeConverter
    fun fromClassification(value: TripClassification): String = value.name

    @TypeConverter
    fun toClassification(value: String): TripClassification =
        runCatching { TripClassification.valueOf(value) }.getOrDefault(TripClassification.UNCLASSIFIED)

    @TypeConverter
    fun fromPlaceKind(value: PlaceKind): String = value.name

    @TypeConverter
    fun toPlaceKind(value: String): PlaceKind =
        runCatching { PlaceKind.valueOf(value) }.getOrDefault(PlaceKind.OTHER)
}
