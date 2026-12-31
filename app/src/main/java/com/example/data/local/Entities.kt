package com.example.data.local

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule

@Immutable
@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val colorHex: Long,
    val isBuiltIn: Boolean = false
)

@Immutable
@Entity(
    tableName = "entries",
    indices = [
        Index(value = ["dateEpochDay"]),
        Index(value = ["type"]),
        Index(value = ["categoryId"]),
        Index(value = ["isReminderActive", "reminderAtMillis"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class JournalEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateEpochDay: Long,
    val type: EntryType,
    val title: String,
    val body: String = "",
    val moneyAmount: Double? = null,
    val moneyDirection: MoneyDirection? = null,
    val moodEmoji: String? = null,
    val categoryId: Long? = null,
    val isCompleted: Boolean = false,
    val reminderAtMillis: Long? = null,
    val isReminderActive: Boolean = false,
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val attachmentPath: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Immutable
@Entity(
    tableName = "checklist_items",
    indices = [Index(value = ["entryId"])],
    foreignKeys = [
        ForeignKey(
            entity = JournalEntryEntity::class,
            parentColumns = ["id"],
            childColumns = ["entryId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class ChecklistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    val text: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

/**
 * External-content FTS4 virtual table kept in sync with entries(title, body)
 * for fast offline full-text prefix search as journals grow into thousands of entries.
 */
@Fts4(contentEntity = JournalEntryEntity::class)
@Entity(tableName = "entries_fts")
data class JournalEntryFtsEntity(
    val title: String,
    val body: String
)
