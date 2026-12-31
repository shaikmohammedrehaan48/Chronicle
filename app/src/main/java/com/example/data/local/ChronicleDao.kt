package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import kotlinx.coroutines.flow.Flow

data class MonthGlyphRow(
    val dateEpochDay: Long,
    val type: EntryType,
    val isReminderActive: Boolean,
    val reminderAtMillis: Long?,
    val isCompleted: Boolean
)

data class MoneyTotalRow(
    val direction: String?,
    val total: Double
)

@Dao
interface ChronicleDao {

    @Query(
        """
        SELECT dateEpochDay, type, isReminderActive, reminderAtMillis, isCompleted
        FROM entries
        WHERE dateEpochDay BETWEEN :startDay AND :endDay
        ORDER BY dateEpochDay ASC
        """
    )
    fun observeMonthGlyphRows(startDay: Long, endDay: Long): Flow<List<MonthGlyphRow>>

    @Transaction
    @Query(
        """
        SELECT * FROM entries
        WHERE dateEpochDay = :epochDay
        ORDER BY createdAtMillis DESC
        """
    )
    fun observeEntriesForDay(epochDay: Long): Flow<List<JournalEntryWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM entries
        WHERE dateEpochDay BETWEEN :startDay AND :endDay
        ORDER BY dateEpochDay DESC, createdAtMillis DESC
        """
    )
    fun observeEntriesForRange(startDay: Long, endDay: Long): Flow<List<JournalEntryWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM entries
        ORDER BY dateEpochDay DESC, createdAtMillis DESC
        """
    )
    fun observeAllEntries(): Flow<List<JournalEntryWithDetails>>

    @Transaction
    @Query(
        """
        SELECT * FROM entries
        WHERE (:typeName IS NULL OR type = :typeName)
        AND (:onlyWithReminder = 0 OR isReminderActive = 1)
        ORDER BY dateEpochDay DESC, createdAtMillis DESC
        LIMIT :limit
        """
    )
    fun observeTimelineEntries(
        typeName: String?,
        onlyWithReminder: Boolean,
        limit: Int
    ): Flow<List<JournalEntryWithDetails>>

    @Query(
        """
        SELECT COUNT(*) FROM entries
        WHERE (:typeName IS NULL OR type = :typeName)
        AND (:onlyWithReminder = 0 OR isReminderActive = 1)
        """
    )
    fun observeTimelineCount(typeName: String?, onlyWithReminder: Boolean): Flow<Int>

    @Query(
        """
        SELECT moneyDirection AS direction, COALESCE(SUM(moneyAmount), 0.0) AS total
        FROM entries
        WHERE type = 'MONEY' AND moneyAmount IS NOT NULL
        AND dateEpochDay BETWEEN :startDay AND :endDay
        GROUP BY moneyDirection
        """
    )
    fun observeMoneyTotalsForRange(startDay: Long, endDay: Long): Flow<List<MoneyTotalRow>>

    @Query(
        """
        SELECT moneyDirection AS direction, COALESCE(SUM(moneyAmount), 0.0) AS total
        FROM entries
        WHERE type = 'MONEY' AND moneyAmount IS NOT NULL
        GROUP BY moneyDirection
        """
    )
    fun observeAllMoneyTotals(): Flow<List<MoneyTotalRow>>

    @Transaction
    @Query(
        """
        SELECT * FROM entries
        WHERE dateEpochDay IN (:epochDays)
        ORDER BY dateEpochDay DESC, createdAtMillis DESC
        """
    )
    fun observeEntriesForDays(epochDays: List<Long>): Flow<List<JournalEntryWithDetails>>

    @Transaction
    @Query("SELECT * FROM entries WHERE id = :entryId")
    suspend fun getEntryById(entryId: Long): JournalEntryWithDetails?

    @Query("SELECT * FROM entries WHERE id = :entryId")
    suspend fun getEntryEntityById(entryId: Long): JournalEntryEntity?

    @Query(
        """
        UPDATE entries
        SET reminderAtMillis = :nextMillis, isReminderActive = 1, updatedAtMillis = :updatedAt
        WHERE id = :entryId
        """
    )
    suspend fun updateReminderSchedule(entryId: Long, nextMillis: Long, updatedAt: Long)

    @Transaction
    @Query("SELECT * FROM entries ORDER BY dateEpochDay DESC, createdAtMillis DESC")
    suspend fun getAllEntriesOnce(): List<JournalEntryWithDetails>

    @Query(
        """
        SELECT * FROM entries
        WHERE isReminderActive = 1 AND reminderAtMillis IS NOT NULL AND reminderAtMillis > :nowMillis
        """
    )
    suspend fun getUpcomingReminders(nowMillis: Long): List<JournalEntryEntity>

    @Query(
        """
        UPDATE entries SET isReminderActive = 0, updatedAtMillis = :nowMillis
        WHERE isReminderActive = 1 AND reminderAtMillis IS NOT NULL AND reminderAtMillis <= :nowMillis
        """
    )
    suspend fun deactivateExpiredReminders(nowMillis: Long)

    @Transaction
    @Query(
        """
        SELECT DISTINCT e.* FROM entries e
        LEFT JOIN categories c ON e.categoryId = c.id
        LEFT JOIN checklist_items ci ON ci.entryId = e.id
        WHERE (
            :query = ''
            OR e.title LIKE '%' || :query || '%' ESCAPE '\'
            OR e.body LIKE '%' || :query || '%' ESCAPE '\'
            OR c.name LIKE '%' || :query || '%' ESCAPE '\'
            OR ci.text LIKE '%' || :query || '%' ESCAPE '\'
            OR e.moodEmoji = :query
        )
        AND (:typeName IS NULL OR e.type = :typeName)
        AND (:categoryId IS NULL OR e.categoryId = :categoryId)
        AND (:moodEmoji IS NULL OR e.moodEmoji = :moodEmoji)
        AND (:onlyWithReminder = 0 OR e.isReminderActive = 1)
        AND (:minEpochDay IS NULL OR e.dateEpochDay >= :minEpochDay)
        AND (:maxEpochDay IS NULL OR e.dateEpochDay <= :maxEpochDay)
        ORDER BY e.dateEpochDay DESC, e.createdAtMillis DESC
        """
    )
    fun searchEntries(
        query: String,
        typeName: String?,
        categoryId: Long?,
        moodEmoji: String?,
        onlyWithReminder: Boolean,
        minEpochDay: Long?,
        maxEpochDay: Long? = null
    ): Flow<List<JournalEntryWithDetails>>

    @Transaction
    @Query(
        """
        SELECT DISTINCT e.* FROM entries e
        LEFT JOIN categories c ON e.categoryId = c.id
        LEFT JOIN checklist_items ci ON ci.entryId = e.id
        WHERE (
            e.id IN (SELECT rowid FROM entries_fts WHERE entries_fts MATCH :ftsQuery)
            OR c.name LIKE '%' || :likeQuery || '%' ESCAPE '\'
            OR ci.text LIKE '%' || :likeQuery || '%' ESCAPE '\'
        )
        AND (:typeName IS NULL OR e.type = :typeName)
        AND (:categoryId IS NULL OR e.categoryId = :categoryId)
        AND (:moodEmoji IS NULL OR e.moodEmoji = :moodEmoji)
        AND (:onlyWithReminder = 0 OR e.isReminderActive = 1)
        AND (:minEpochDay IS NULL OR e.dateEpochDay >= :minEpochDay)
        AND (:maxEpochDay IS NULL OR e.dateEpochDay <= :maxEpochDay)
        ORDER BY e.dateEpochDay DESC, e.createdAtMillis DESC
        """
    )
    fun searchEntriesFts(
        ftsQuery: String,
        likeQuery: String,
        typeName: String?,
        categoryId: Long?,
        moodEmoji: String?,
        onlyWithReminder: Boolean,
        minEpochDay: Long?,
        maxEpochDay: Long? = null
    ): Flow<List<JournalEntryWithDetails>>

    @Query("SELECT attachmentPath FROM entries WHERE attachmentPath IS NOT NULL")
    suspend fun getAllAttachmentPaths(): List<String>

    @Query("SELECT * FROM categories ORDER BY isBuiltIn DESC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun findCategoryByNameIgnoreCase(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Query(
        """
        DELETE FROM categories
        WHERE isBuiltIn = 1 AND id NOT IN (
            SELECT MIN(id) FROM categories WHERE isBuiltIn = 1 GROUP BY name
        )
        """
    )
    suspend fun removeDuplicateBuiltInCategories()

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEntry(entry: JournalEntryEntity): Long

    @Update
    suspend fun updateEntry(entry: JournalEntryEntity)

    @Query("DELETE FROM entries WHERE id = :entryId")
    suspend fun deleteEntryById(entryId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChecklistItems(items: List<ChecklistItemEntity>)

    @Query("DELETE FROM checklist_items WHERE entryId = :entryId")
    suspend fun deleteChecklistForEntry(entryId: Long)

    @Query("UPDATE checklist_items SET isDone = :isDone WHERE id = :itemId")
    suspend fun setChecklistItemDone(itemId: Long, isDone: Boolean)

    @Query("UPDATE entries SET isCompleted = :isCompleted, updatedAtMillis = :updatedAt WHERE id = :entryId")
    suspend fun setEntryCompleted(entryId: Long, isCompleted: Boolean, updatedAt: Long)

    @Query("UPDATE entries SET isReminderActive = 0, updatedAtMillis = :updatedAt WHERE id = :entryId")
    suspend fun deactivateReminder(entryId: Long, updatedAt: Long)

    @Transaction
    suspend fun upsertEntryWithChecklist(
        entry: JournalEntryEntity,
        checklistTexts: List<Pair<String, Boolean>>
    ): Long {
        val entryId = if (entry.id == 0L) {
            insertEntry(entry)
        } else {
            updateEntry(entry)
            entry.id
        }
        deleteChecklistForEntry(entryId)
        if (checklistTexts.isNotEmpty()) {
            val entities = checklistTexts.mapIndexed { index, (text, isDone) ->
                ChecklistItemEntity(
                    entryId = entryId,
                    text = text.trim(),
                    isDone = isDone,
                    sortOrder = index
                )
            }
            insertChecklistItems(entities)
        }
        return entryId
    }
}
