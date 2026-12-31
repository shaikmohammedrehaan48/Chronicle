package com.example.ui

import androidx.compose.runtime.Immutable
import com.example.data.model.DraftChecklistItem
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.util.DateUtils

enum class AppDestination(val label: String) {
    CALENDAR("Calendar"),
    TIMELINE("Timeline"),
    SEARCH("Search"),
    THEMES("Themes")
}

@Immutable
data class SnackbarNotice(
    val message: String,
    val actionLabel: String? = null,
    val isUndoDelete: Boolean = false
)

@Immutable
data class TimelineFilterState(
    val type: EntryType? = null,
    val onlyReminders: Boolean = false
)

@Immutable
data class EntryComposerState(
    val editingId: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val dateEpochDay: Long = DateUtils.todayEpochDay(),
    val type: EntryType = EntryType.NOTE,
    val title: String = "",
    val body: String = "",
    val moneyAmountText: String = "",
    val moneyDirection: MoneyDirection = MoneyDirection.RECEIVED,
    val moodEmoji: String? = null,
    val categoryId: Long? = null,
    val isCompleted: Boolean = false,
    val checklist: List<DraftChecklistItem> = emptyList(),
    val hasReminder: Boolean = false,
    val reminderEpochDay: Long = DateUtils.todayEpochDay(),
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val attachmentPath: String? = null,
    val errorMessage: String? = null
)

@Immutable
data class MonthKey(val year: Int, val month1Based: Int)
