package dev.geopulse.app.data.db

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocationEventDao {
    @Insert
    suspend fun insert(entity: LocationEventEntity): Long

    @Transaction
    @Query("SELECT * FROM location_events ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeEventsWithDeliveries(limit: Int = 250): Flow<List<LocationEventWithDeliveriesRelation>>

    @Query("SELECT * FROM location_events ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatest(): LocationEventEntity?

    @Query("DELETE FROM location_events")
    suspend fun clearAll()
}

@Dao
interface DeliveryLogDao {
    @Insert
    suspend fun insert(entity: DeliveryLogEntity): Long

    @Query("DELETE FROM delivery_logs")
    suspend fun clearAll()
}

@Dao
interface DiagnosticLogDao {
    @Insert
    suspend fun insert(entity: DiagnosticLogEntity): Long

    @Query("SELECT * FROM diagnostic_logs ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeAll(limit: Int = 300): Flow<List<DiagnosticLogEntity>>

    @Query("DELETE FROM diagnostic_logs")
    suspend fun clearAll()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<ScheduleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduleEntity)

    @Query("UPDATE schedules SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM schedules WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        LocationEventEntity::class,
        DeliveryLogEntity::class,
        DiagnosticLogEntity::class,
        ScheduleEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class GeoPulseDatabase : RoomDatabase() {
    abstract fun locationEventDao(): LocationEventDao
    abstract fun deliveryLogDao(): DeliveryLogDao
    abstract fun diagnosticLogDao(): DiagnosticLogDao
    abstract fun scheduleDao(): ScheduleDao
}
