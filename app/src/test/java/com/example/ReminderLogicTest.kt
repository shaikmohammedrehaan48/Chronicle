package com.example

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.reminder.ReminderScheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReminderLogicTest {

    @Test
    fun `requestCodeFor is deterministic and separates distinct entry ids`() {
        assertEquals(ReminderScheduler.requestCodeFor(42L), ReminderScheduler.requestCodeFor(42L))
        assertNotEquals(ReminderScheduler.requestCodeFor(42L), ReminderScheduler.requestCodeFor(43L))
    }

    @Test
    fun `schedule adds alarm and cancel removes scheduled alarm`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadow = shadowOf(alarmManager)

        val futureMillis = System.currentTimeMillis() + 3_600_000L
        val entry = JournalEntryEntity(
            id = 99L,
            dateEpochDay = 20810L,
            type = EntryType.TASK,
            title = "Submit invoice",
            reminderAtMillis = futureMillis,
            isReminderActive = true
        )

        ReminderScheduler.schedule(context, entry)
        assertTrue(shadow.scheduledAlarms.isNotEmpty())

        ReminderScheduler.cancel(context, entry.id)
        assertTrue(shadow.scheduledAlarms.isEmpty())
    }
}
