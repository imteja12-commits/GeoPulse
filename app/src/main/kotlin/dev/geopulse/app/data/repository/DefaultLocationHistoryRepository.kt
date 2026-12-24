package dev.geopulse.app.data.repository

import dev.geopulse.app.data.db.DeliveryLogDao
import dev.geopulse.app.data.db.LocationEventDao
import dev.geopulse.app.data.db.ScheduleDao
import dev.geopulse.app.data.db.toDomain
import dev.geopulse.app.data.db.toEntity
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.LocationEventWithDeliveries
import dev.geopulse.app.domain.model.LocationSample
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.domain.repository.LocationHistoryRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class DefaultLocationHistoryRepository @Inject constructor(
    private val locationEventDao: LocationEventDao,
    private val deliveryLogDao: DeliveryLogDao,
    private val scheduleDao: ScheduleDao,
) : LocationHistoryRepository {

    override val eventsWithDeliveries: Flow<List<LocationEventWithDeliveries>> =
        locationEventDao.observeEventsWithDeliveries().map { relations ->
            relations.map { it.toDomain() }
        }

    override val schedules: Flow<List<ScheduleItem>> =
        scheduleDao.observeAll().map { items ->
            items.map { it.toDomain() }
        }

    override suspend fun insertLocationEvent(sample: LocationSample, triggerMode: TriggerMode): Long =
        locationEventDao.insert(sample.toEntity(triggerMode))

    override suspend fun insertDeliveryRecord(record: DeliveryRecord) {
        deliveryLogDao.insert(record.toEntity())
    }

    override suspend fun clearHistory() {
        deliveryLogDao.clearAll()
        locationEventDao.clearAll()
    }

    override suspend fun getLatestSample(): LocationSample? =
        locationEventDao.getLatest()?.toDomain()

    override suspend fun upsertSchedule(schedule: ScheduleItem) {
        scheduleDao.upsert(schedule.toEntity())
    }

    override suspend fun setScheduleEnabled(id: String, enabled: Boolean) {
        scheduleDao.setEnabled(id, enabled)
    }

    override suspend fun deleteSchedule(id: String) {
        scheduleDao.deleteById(id)
    }
}
