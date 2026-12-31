package com.example

import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DateUtilsTest {

    @Test
    fun `ymdToEpochDay and epochDayToYmd round-trip including leap years`() {
        val samples = listOf(
            DateUtils.Ymd(1970, 1, 1),
            DateUtils.Ymd(2000, 2, 29),
            DateUtils.Ymd(2024, 2, 29),
            DateUtils.Ymd(2026, 12, 31),
            DateUtils.Ymd(2099, 7, 4)
        )
        for (ymd in samples) {
            val epoch = DateUtils.ymdToEpochDay(ymd.year, ymd.month1Based, ymd.day)
            assertEquals(ymd, DateUtils.epochDayToYmd(epoch))
        }
        assertEquals(29, DateUtils.daysInMonth(2024, 2))
        assertEquals(28, DateUtils.daysInMonth(2026, 2))
    }

    @Test
    fun `shiftMonth wraps cleanly across year boundaries`() {
        assertEquals(2027 to 1, DateUtils.shiftMonth(2026, 12, 1))
        assertEquals(2025 to 12, DateUtils.shiftMonth(2026, 1, -1))
        assertEquals(2024 to 6, DateUtils.shiftMonth(2026, 12, -30))
        assertEquals(2029 to 2, DateUtils.shiftMonth(2026, 12, 26))
    }

    @Test
    fun `buildMonthGrid always produces 42 slots aligned to week start`() {
        // December 2026 starts on Tuesday (DAY_OF_WEEK == TUESDAY)
        val mondayStart = DateUtils.buildMonthGrid(2026, 12, weekStartsOnMonday = true)
        assertEquals(42, mondayStart.size)
        assertNull(mondayStart[0]) // Monday empty
        assertNotNull(mondayStart[1]) // Tuesday Dec 1
        assertEquals(31, mondayStart.count { it != null })

        val sundayStart = DateUtils.buildMonthGrid(2026, 12, weekStartsOnMonday = false)
        assertEquals(42, sundayStart.size)
        assertNull(sundayStart[0]) // Sunday empty
        assertNull(sundayStart[1]) // Monday empty
        assertNotNull(sundayStart[2]) // Tuesday Dec 1
        assertEquals(31, sundayStart.count { it != null })
    }

    @Test
    fun `isoDateLabel formats zero-padded YYYY-MM-DD`() {
        val day = DateUtils.ymdToEpochDay(2026, 3, 7)
        assertEquals("2026-03-07", DateUtils.isoDateLabel(day))
    }

    @Test
    fun `combineLocalDateAndTime preserves local hour and minute`() {
        val day = DateUtils.ymdToEpochDay(2026, 8, 15)
        val millis = DateUtils.combineLocalDateAndTime(day, 14, 35)
        assertEquals(day, DateUtils.extractLocalEpochDay(millis))
        assertEquals(14 to 35, DateUtils.extractLocalHourMinute(millis))
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        assertEquals(0, cal.get(Calendar.SECOND))
    }

    @Test
    fun `formatCurrency handles whole and fractional values cleanly`() {
        val whole = DateUtils.formatCurrency(50.0)
        val cents = DateUtils.formatCurrency(12.5)
        assertTrue("Expected 50 without trailing decimals, got $whole", whole.contains("50") && !whole.contains(".00"))
        assertTrue("Expected 12.50 with decimals, got $cents", cents.contains("12") && cents.contains("50"))
    }

    @Test
    fun `nextOccurrenceMillis returns null for NONE and advances DAILY and WEEKLY accurately`() {
        val baseDay = DateUtils.ymdToEpochDay(2026, 5, 10)
        val baseMillis = DateUtils.combineLocalDateAndTime(baseDay, 9, 30)

        assertNull(
            DateUtils.nextOccurrenceMillis(
                baseMillis,
                com.example.data.model.RecurrenceRule.NONE,
                nowMillis = baseMillis
            )
        )

        val nextDaily = DateUtils.nextOccurrenceMillis(
            baseMillis,
            com.example.data.model.RecurrenceRule.DAILY,
            nowMillis = baseMillis
        )!!
        assertEquals(DateUtils.ymdToEpochDay(2026, 5, 11), DateUtils.extractLocalEpochDay(nextDaily))
        assertEquals(9 to 30, DateUtils.extractLocalHourMinute(nextDaily))

        val nextWeekly = DateUtils.nextOccurrenceMillis(
            baseMillis,
            com.example.data.model.RecurrenceRule.WEEKLY,
            nowMillis = baseMillis
        )!!
        assertEquals(DateUtils.ymdToEpochDay(2026, 5, 17), DateUtils.extractLocalEpochDay(nextWeekly))
        assertEquals(9 to 30, DateUtils.extractLocalHourMinute(nextWeekly))
    }

    @Test
    fun `nextOccurrenceMillis clamps monthly Jan 31 to Feb 28 and leap year Feb 29`() {
        val jan2026 = DateUtils.combineLocalDateAndTime(DateUtils.ymdToEpochDay(2026, 1, 31), 8, 15)
        val feb2026 = DateUtils.nextOccurrenceMillis(
            jan2026,
            com.example.data.model.RecurrenceRule.MONTHLY,
            nowMillis = jan2026
        )!!
        assertEquals(DateUtils.Ymd(2026, 2, 28), DateUtils.epochDayToYmd(DateUtils.extractLocalEpochDay(feb2026)))
        assertEquals(8 to 15, DateUtils.extractLocalHourMinute(feb2026))

        val jan2024 = DateUtils.combineLocalDateAndTime(DateUtils.ymdToEpochDay(2024, 1, 31), 8, 15)
        val feb2024 = DateUtils.nextOccurrenceMillis(
            jan2024,
            com.example.data.model.RecurrenceRule.MONTHLY,
            nowMillis = jan2024
        )!!
        assertEquals(DateUtils.Ymd(2024, 2, 29), DateUtils.epochDayToYmd(DateUtils.extractLocalEpochDay(feb2024)))
    }
}
