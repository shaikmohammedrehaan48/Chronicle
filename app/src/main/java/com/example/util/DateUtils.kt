package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lightweight, allocation-conscious, timezone-safe date helpers compatible with minSdk 24.
 * Reuses thread-local Calendar/SimpleDateFormat instances to eliminate scroll/frame jank.
 */
object DateUtils {
    private const val MS_PER_DAY = 86_400_000L
    private val UTC_TZ: TimeZone = TimeZone.getTimeZone("UTC")

    private val utcCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance(UTC_TZ)
    }

    private val localCalendar = object : ThreadLocal<Calendar>() {
        override fun initialValue(): Calendar = Calendar.getInstance()
    }

    private val numberFmt = object : ThreadLocal<NumberFormat>() {
        override fun initialValue(): NumberFormat = NumberFormat.getCurrencyInstance(Locale.getDefault())
    }

    private val cachedCurrencySymbol: String by lazy {
        runCatching {
            NumberFormat.getCurrencyInstance(Locale.getDefault()).currency?.symbol ?: "$"
        }.getOrDefault("$")
    }

    private val monthYearFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    }

    private val shortMonthDayFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("MMM d", Locale.getDefault())
    }

    private val dayDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("EEE, MMM d", Locale.getDefault())
    }

    private val dayDateYearFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    }

    private val timeFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat =
            SimpleDateFormat("h:mm a", Locale.getDefault())
    }

    private fun localCal(): Calendar = localCalendar.get() ?: Calendar.getInstance()

    fun todayEpochDay(): Long {
        val cal = localCal()
        cal.timeInMillis = System.currentTimeMillis()
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun ymdToEpochDay(year: Int, month1Based: Int, dayOfMonth: Int): Long {
        val cal = utcCalendar.get() ?: Calendar.getInstance(UTC_TZ)
        cal.clear()
        cal.set(year, month1Based - 1, dayOfMonth, 0, 0, 0)
        return Math.floorDiv(cal.timeInMillis, MS_PER_DAY)
    }

    data class Ymd(val year: Int, val month1Based: Int, val day: Int)

    fun epochDayToYmd(epochDay: Long): Ymd {
        val cal = utcCalendar.get() ?: Calendar.getInstance(UTC_TZ)
        cal.clear()
        cal.timeInMillis = epochDay * MS_PER_DAY
        return Ymd(
            year = cal.get(Calendar.YEAR),
            month1Based = cal.get(Calendar.MONTH) + 1,
            day = cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun dayOfWeek(epochDay: Long): Int {
        val cal = utcCalendar.get() ?: Calendar.getInstance(UTC_TZ)
        cal.clear()
        cal.timeInMillis = epochDay * MS_PER_DAY
        return cal.get(Calendar.DAY_OF_WEEK)
    }

    fun daysInMonth(year: Int, month1Based: Int): Int {
        val cal = utcCalendar.get() ?: Calendar.getInstance(UTC_TZ)
        cal.clear()
        cal.set(year, month1Based - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun shiftMonth(year: Int, month1Based: Int, deltaMonths: Int): Pair<Int, Int> {
        val totalMonths = (year * 12 + (month1Based - 1)) + deltaMonths
        val newYear = Math.floorDiv(totalMonths, 12)
        val newMonth = Math.floorMod(totalMonths, 12) + 1
        return newYear to newMonth
    }

    fun monthYearLabel(year: Int, month1Based: Int): String {
        val cal = localCal()
        cal.clear()
        cal.set(year, month1Based - 1, 1)
        return (monthYearFmt.get() ?: SimpleDateFormat("MMMM yyyy", Locale.getDefault())).format(cal.time)
    }

    fun shortMonthDay(epochDay: Long): String {
        val ymd = epochDayToYmd(epochDay)
        val cal = localCal()
        cal.clear()
        cal.set(ymd.year, ymd.month1Based - 1, ymd.day)
        return (shortMonthDayFmt.get() ?: SimpleDateFormat("MMM d", Locale.getDefault())).format(cal.time)
    }

    fun fullDateLabel(epochDay: Long): String {
        val today = todayEpochDay()
        return when (epochDay) {
            today -> "Today, ${shortMonthDay(epochDay)}"
            today - 1 -> "Yesterday, ${shortMonthDay(epochDay)}"
            today + 1 -> "Tomorrow, ${shortMonthDay(epochDay)}"
            else -> {
                val ymd = epochDayToYmd(epochDay)
                val todayYmd = epochDayToYmd(today)
                val cal = localCal()
                cal.clear()
                cal.set(ymd.year, ymd.month1Based - 1, ymd.day)
                val fmt = if (ymd.year == todayYmd.year) {
                    dayDateFmt.get() ?: SimpleDateFormat("EEE, MMM d", Locale.getDefault())
                } else {
                    dayDateYearFmt.get() ?: SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
                }
                fmt.format(cal.time)
            }
        }
    }

    fun formatDateTime(millis: Long): String {
        val (epochDay, timeText) = localCal().let { cal ->
            cal.timeInMillis = millis
            val day = ymdToEpochDay(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
            val time = (timeFmt.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())).format(Date(millis))
            day to time
        }
        return "${shortMonthDay(epochDay)}, $timeText"
    }

    fun shortMonthNames(): List<String> {
        val cal = localCal()
        val fmt = SimpleDateFormat("MMM", Locale.getDefault())
        return (0 until 12).map { monthIdx ->
            cal.clear()
            cal.set(2026, monthIdx, 1)
            fmt.format(cal.time)
        }
    }

    fun startOfCurrentWeekEpochDay(weekStartsOnMonday: Boolean): Long {
        val today = todayEpochDay()
        val dow = dayOfWeek(today)
        val offset = if (weekStartsOnMonday) (dow + 5) % 7 else dow - 1
        return today - offset
    }

    fun startOfCurrentMonthEpochDay(): Long {
        val ymd = epochDayToYmd(todayEpochDay())
        return ymdToEpochDay(ymd.year, ymd.month1Based, 1)
    }

    fun endOfCurrentMonthEpochDay(): Long {
        val ymd = epochDayToYmd(todayEpochDay())
        return ymdToEpochDay(ymd.year, ymd.month1Based, daysInMonth(ymd.year, ymd.month1Based))
    }

    fun formatTime(hourOfDay: Int, minute: Int): String {
        val cal = localCal()
        cal.clear()
        cal.set(Calendar.HOUR_OF_DAY, hourOfDay)
        cal.set(Calendar.MINUTE, minute)
        return (timeFmt.get() ?: SimpleDateFormat("h:mm a", Locale.getDefault())).format(cal.time)
    }

    fun combineLocalDateAndTime(epochDay: Long, hourOfDay: Int, minute: Int): Long {
        val ymd = epochDayToYmd(epochDay)
        val cal = localCal()
        cal.clear()
        cal.set(ymd.year, ymd.month1Based - 1, ymd.day, hourOfDay, minute, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun extractLocalHourMinute(millis: Long): Pair<Int, Int> {
        val cal = localCal()
        cal.timeInMillis = millis
        return cal.get(Calendar.HOUR_OF_DAY) to cal.get(Calendar.MINUTE)
    }

    fun extractLocalEpochDay(millis: Long): Long {
        val cal = localCal()
        cal.timeInMillis = millis
        return ymdToEpochDay(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun isoDateLabel(epochDay: Long): String {
        val ymd = epochDayToYmd(epochDay)
        return String.format(Locale.US, "%04d-%02d-%02d", ymd.year, ymd.month1Based, ymd.day)
    }

    /**
     * Advances [currentTriggerMillis] by [rule] until strictly after [nowMillis].
     * Preserves local clock time and clamps month-end days safely (e.g., Jan 31 -> Feb 28/29).
     */
    fun nextOccurrenceMillis(
        currentTriggerMillis: Long,
        rule: com.example.data.model.RecurrenceRule,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (rule == com.example.data.model.RecurrenceRule.NONE) return null
        val cal = Calendar.getInstance()
        cal.timeInMillis = currentTriggerMillis
        val anchorDay = cal.get(Calendar.DAY_OF_MONTH)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        var guard = 0
        do {
            when (rule) {
                com.example.data.model.RecurrenceRule.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
                com.example.data.model.RecurrenceRule.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                com.example.data.model.RecurrenceRule.MONTHLY -> {
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.add(Calendar.MONTH, 1)
                    val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                    cal.set(Calendar.DAY_OF_MONTH, anchorDay.coerceAtMost(maxDay))
                }
                com.example.data.model.RecurrenceRule.NONE -> return null
            }
            cal.set(Calendar.HOUR_OF_DAY, hour)
            cal.set(Calendar.MINUTE, minute)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            guard++
        } while (cal.timeInMillis <= nowMillis && guard < 1000)
        return cal.timeInMillis
    }

    fun formatCurrency(amount: Double): String {
        val fmt = numberFmt.get() ?: NumberFormat.getCurrencyInstance(Locale.getDefault())
        if (amount % 1.0 == 0.0) {
            fmt.minimumFractionDigits = 0
            fmt.maximumFractionDigits = 0
        } else {
            fmt.minimumFractionDigits = 2
            fmt.maximumFractionDigits = 2
        }
        return fmt.format(amount)
    }

    fun currencySymbol(): String = cachedCurrencySymbol

    /**
     * Always builds a fixed 42-slot (6-row x 7-column) calendar grid so switching months
     * never changes container height or shifts the layout below the calendar.
     */
    fun buildMonthGrid(year: Int, month1Based: Int, weekStartsOnMonday: Boolean): List<Long?> {
        val firstDay = ymdToEpochDay(year, month1Based, 1)
        val daysCount = daysInMonth(year, month1Based)
        val firstDow = dayOfWeek(firstDay)
        val leadingEmpty = if (weekStartsOnMonday) {
            (firstDow + 5) % 7
        } else {
            firstDow - 1
        }
        val cells = ArrayList<Long?>(42)
        repeat(leadingEmpty) { cells.add(null) }
        for (d in 0 until daysCount) {
            cells.add(firstDay + d)
        }
        while (cells.size < 42) {
            cells.add(null)
        }
        return cells
    }
}
