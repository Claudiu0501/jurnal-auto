package dk.jurnalauto.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import dk.jurnalauto.domain.TripClassification
import kotlinx.coroutines.flow.Flow

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startedAtMs DESC")
    fun observeAll(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips WHERE id = :id")
    fun observeById(id: Long): Flow<TripEntity?>

    @Query("SELECT * FROM trips WHERE id = :id")
    suspend fun getById(id: Long): TripEntity?

    @Query("SELECT * FROM trips ORDER BY startedAtMs DESC")
    suspend fun getAll(): List<TripEntity>

    @Query("SELECT * FROM trips WHERE startedAtMs BETWEEN :fromMs AND :toMs ORDER BY startedAtMs ASC")
    suspend fun getBetween(fromMs: Long, toMs: Long): List<TripEntity>

    @Query("SELECT COUNT(*) FROM trips WHERE classification = 'UNCLASSIFIED'")
    fun observeUnclassifiedCount(): Flow<Int>

    @Insert
    suspend fun insert(trip: TripEntity): Long

    @Update
    suspend fun update(trip: TripEntity)

    @Delete
    suspend fun delete(trip: TripEntity)

    @Query("UPDATE trips SET classification = :classification WHERE id = :id")
    suspend fun updateClassification(id: Long, classification: TripClassification)

    @Query("UPDATE trips SET startAddress = :startAddress, endAddress = :endAddress WHERE id = :id")
    suspend fun updateAddresses(id: Long, startAddress: String, endAddress: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReplace(trip: TripEntity)

    @Query("DELETE FROM trips")
    suspend fun deleteAll()
}

@Dao
interface RoutePointDao {
    @Query("SELECT * FROM route_points WHERE tripId = :tripId ORDER BY timestampMs ASC")
    fun observeForTrip(tripId: Long): Flow<List<RoutePointEntity>>

    @Query("SELECT * FROM route_points WHERE tripId = :tripId ORDER BY timestampMs ASC")
    suspend fun getForTrip(tripId: Long): List<RoutePointEntity>

    @Insert
    suspend fun insertAll(points: List<RoutePointEntity>)

    @Query("DELETE FROM route_points WHERE tripId = :tripId")
    suspend fun deleteForTrip(tripId: Long)

    @Query("SELECT * FROM route_points ORDER BY tripId ASC, timestampMs ASC")
    suspend fun getAll(): List<RoutePointEntity>

    @Query("SELECT * FROM route_points ORDER BY tripId ASC, timestampMs ASC")
    fun observeAll(): Flow<List<RoutePointEntity>>

    @Query("DELETE FROM route_points")
    suspend fun deleteAll()
}

@Dao
interface PlaceDao {
    @Query("SELECT * FROM places ORDER BY kind ASC, name ASC")
    fun observeAll(): Flow<List<PlaceEntity>>

    @Query("SELECT * FROM places ORDER BY kind ASC, name ASC")
    suspend fun getAll(): List<PlaceEntity>

    @Query("SELECT * FROM places WHERE id = :id")
    suspend fun getById(id: Long): PlaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(place: PlaceEntity): Long

    @Update
    suspend fun update(place: PlaceEntity)

    @Delete
    suspend fun delete(place: PlaceEntity)

    @Query("DELETE FROM places")
    suspend fun deleteAll()
}
