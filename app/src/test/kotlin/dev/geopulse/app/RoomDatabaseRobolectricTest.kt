package dev.geopulse.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.geopulse.app.data.db.GeoPulseDatabase
import dev.geopulse.app.data.repository.DefaultLocationHistoryRepository
import dev.geopulse.app.domain.model.DeliveryRecord
import dev.geopulse.app.domain.model.DeliveryStatus
import dev.geopulse.app.domain.model.DestinationType
import dev.geopulse.app.domain.model.ScheduleItem
import dev.geopulse.app.domain.model.TriggerMode
import dev.geopulse.app.fakes.sampleGps
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RoomDatabaseRobolectricTest {

    private lateinit var db: GeoPulseDatabase
    private lateinit var repo: DefaultLocationHistoryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, GeoPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = DefaultLocationHistoryRepository(
            db.locationEventDao(),
            db.deliveryLogDao(),
            db.scheduleDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun insertEventsDeliveriesAndSchedules_persistsAndClearsCleanly() = runTest {
        val eventId = repo.insertLocationEvent(sampleGps(), TriggerMode.PERIODIC)
        repo.insertDeliveryRecord(
            DeliveryRecord(
                eventId = eventId,
                destinationId = "d1",
                destinationName = "Telegram",
                destinationType = DestinationType.TELEGRAM,
                status = DeliveryStatus.SUCCESS,
                attemptCount = 1,
                httpCode = 200,
                message = "Delivered (HTTP 200)",
                timestampMillis = 1_766_592_000_000L,
            ),
        )

        val events = repo.eventsWithDeliveries.first()
        assertEquals(1, events.size)
        assertEquals(1, events.first().deliveries.size)
        assertEquals("Telegram", events.first().deliveries.first().destinationName)
        assertEquals(37.422094, repo.getLatestSample()!!.latitude, 0.0001)

        val schedule = ScheduleItem(
            id = "s1",
            label = "Commute 10m",
            intervalMinutes = 10,
            minDistanceMeters = 50f,
            highAccuracy = true,
            enabled = true,
            createdAtMillis = 1_000L,
        )
        repo.upsertSchedule(schedule)
        assertEquals(1, repo.schedules.first().size)
        repo.setScheduleEnabled("s1", false)
        assertEquals(false, repo.schedules.first().first().enabled)
        repo.deleteSchedule("s1")
        assertTrue(repo.schedules.first().isEmpty())

        repo.clearHistory()
        assertTrue(repo.eventsWithDeliveries.first().isEmpty())
        assertNull(repo.getLatestSample())
    }
}
