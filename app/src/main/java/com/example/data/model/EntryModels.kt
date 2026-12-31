package com.example.data.model

import androidx.compose.runtime.Immutable
import androidx.room.Embedded
import androidx.room.Relation
import com.example.data.local.CategoryEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.JournalEntryEntity

enum class EntryType(val label: String) {
    NOTE("Note"),
    TASK("Task"),
    MEMORY("Memory"),
    MONEY("Money")
}

enum class MoneyDirection(val label: String) {
    RECEIVED("Received"),
    SPENT("Spent")
}

enum class RecurrenceRule(val label: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

@Immutable
data class MoodOption(val emoji: String, val label: String)

val DefaultMoodOptions = listOf(
    MoodOption("😊", "Happy"),
    MoodOption("😌", "Calm"),
    MoodOption("💡", "Idea"),
    MoodOption("🔥", "Focused"),
    MoodOption("💸", "Money"),
    MoodOption("❤️", "Grateful"),
    MoodOption("🎉", "Win"),
    MoodOption("😴", "Tired"),
    MoodOption("🤔", "Thinking"),
    MoodOption("⚡", "Busy")
)

@Immutable
data class JournalEntryWithDetails(
    @Embedded val entry: JournalEntryEntity,
    @Relation(
        parentColumn = "categoryId",
        entityColumn = "id"
    )
    val category: CategoryEntity?,
    @Relation(
        parentColumn = "id",
        entityColumn = "entryId"
    )
    val checklist: List<ChecklistItemEntity>
) {
    val sortedChecklist: List<ChecklistItemEntity>
        get() = checklist.sortedBy { it.sortOrder }

    val allTasksCompleted: Boolean
        get() = entry.type == EntryType.TASK &&
            ((checklist.isNotEmpty() && checklist.all { it.isDone }) ||
                (checklist.isEmpty() && entry.isCompleted))
}

@Immutable
data class DayGlyphSummary(
    val epochDay: Long,
    val typesPresent: List<EntryType>,
    val totalCount: Int,
    val hasActiveReminder: Boolean,
    val hasIncompleteTask: Boolean
)

@Immutable
data class DraftChecklistItem(
    val localKey: Long,
    val existingId: Long = 0L,
    val text: String,
    val isDone: Boolean = false
)

enum class DateRangeFilter(val label: String) {
    ALL("All Time"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month")
}

@Immutable
data class SearchFilterState(
    val query: String = "",
    val type: EntryType? = null,
    val categoryId: Long? = null,
    val moodEmoji: String? = null,
    val onlyWithReminder: Boolean = false,
    val dateRange: DateRangeFilter = DateRangeFilter.ALL
)
