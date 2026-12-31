package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ChronicleDatabase
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.data.model.SearchFilterState
import com.example.data.repository.EntryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ChronicleRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: ChronicleDatabase
    private lateinit var repository: EntryRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ChronicleDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = EntryRepository(context, db.chronicleDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `ensureDefaultCategories is idempotent and addCategory prevents case-insensitive duplicates`() = runTest {
        repository.ensureDefaultCategories()
        repository.ensureDefaultCategories()
        val seeded = repository.observeCategories().first()
        assertEquals(ChronicleDatabase.DEFAULT_CATEGORIES.size, seeded.size)

        val workId = repository.addCategory("work", 0xFF000000)
        val existingWork = seeded.first { it.name == "Work" }
        assertEquals(existingWork.id, workId)
        assertEquals(seeded.size, repository.observeCategories().first().size)
    }

    @Test
    fun `search escapes SQL LIKE wildcards accurately`() = runTest {
        repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20800,
                type = EntryType.NOTE,
                title = "Discount 50% off",
                body = "Use code A_B"
            ),
            checklistItems = emptyList()
        )
        repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20801,
                type = EntryType.NOTE,
                title = "Discount 500 off",
                body = "Use code AXB"
            ),
            checklistItems = emptyList()
        )

        val pctResults = repository.searchEntries(SearchFilterState(query = "50%")).first()
        assertEquals(1, pctResults.size)
        assertEquals("Discount 50% off", pctResults[0].entry.title)

        val underscoreResults = repository.searchEntries(SearchFilterState(query = "A_B")).first()
        assertEquals(1, underscoreResults.size)
        assertEquals("Discount 50% off", underscoreResults[0].entry.title)
    }

    @Test
    fun `search uses FTS4 prefix matching for alphanumeric words`() = runTest {
        repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20803,
                type = EntryType.NOTE,
                title = "Groceries list",
                body = "Buy fresh strawberries and sourdough"
            ),
            checklistItems = emptyList()
        )
        repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20804,
                type = EntryType.NOTE,
                title = "Car service",
                body = "Replace wiper blades"
            ),
            checklistItems = emptyList()
        )

        val ftsResults = repository.searchEntries(SearchFilterState(query = "strawber")).first()
        assertEquals(1, ftsResults.size)
        assertEquals("Groceries list", ftsResults[0].entry.title)
    }

    @Test
    fun `clearOrphanedAttachments removes stale unreferenced files only`() = runTest {
        val dir = java.io.File(context.filesDir, "attachments").apply { mkdirs() }
        val referenced = java.io.File(dir, "keep.jpg").apply {
            writeText("keep")
            setLastModified(System.currentTimeMillis() - 100_000_000L)
        }
        val staleOrphan = java.io.File(dir, "orphan.jpg").apply {
            writeText("drop")
            setLastModified(System.currentTimeMillis() - 100_000_000L)
        }
        val freshOrphan = java.io.File(dir, "fresh.jpg").apply {
            writeText("recent")
        }
        try {
            repository.saveEntry(
                entry = JournalEntryEntity(
                    dateEpochDay = 20809,
                    type = EntryType.MEMORY,
                    title = "Photo entry",
                    attachmentPath = referenced.absolutePath
                ),
                checklistItems = emptyList()
            )
            val removed = repository.clearOrphanedAttachments(minAgeMs = 86_400_000L)
            assertEquals(1, removed)
            assertTrue(referenced.exists())
            assertFalse(staleOrphan.exists())
            assertTrue(freshOrphan.exists())
        } finally {
            referenced.delete()
            staleOrphan.delete()
            freshOrphan.delete()
        }
    }

    @Test
    fun `cleanupExpiredReminders deactivates past reminders only`() = runTest {
        val now = System.currentTimeMillis()
        val pastId = repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20800,
                type = EntryType.TASK,
                title = "Past alert",
                reminderAtMillis = now - 60_000L,
                isReminderActive = true
            ),
            checklistItems = emptyList()
        )
        val futureId = repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20802,
                type = EntryType.TASK,
                title = "Future alert",
                reminderAtMillis = now + 3_600_000L,
                isReminderActive = true
            ),
            checklistItems = emptyList()
        )

        repository.cleanupExpiredReminders()
        assertFalse(repository.getEntryById(pastId)!!.entry.isReminderActive)
        assertTrue(repository.getEntryById(futureId)!!.entry.isReminderActive)
    }

    @Test
    fun `deleteEntry returns snapshot that restoreEntry brings back with checklist and photo`() = runTest {
        val id = repository.saveEntry(
            entry = JournalEntryEntity(
                dateEpochDay = 20805,
                type = EntryType.TASK,
                title = "Pack bag",
                body = "Trip tomorrow",
                recurrence = RecurrenceRule.WEEKLY,
                attachmentPath = "/tmp/nonexistent-test-photo.jpg"
            ),
            checklistItems = listOf("Charger" to true, "Passport" to false)
        )
        val deleted = repository.deleteEntry(id)
        assertEquals(0, repository.observeAllEntries().first().size)

        val restoredId = repository.restoreEntry(deleted!!)
        val restored = repository.getEntryById(restoredId)!!
        assertEquals("Pack bag", restored.entry.title)
        assertEquals(RecurrenceRule.WEEKLY, restored.entry.recurrence)
        assertEquals("/tmp/nonexistent-test-photo.jpg", restored.entry.attachmentPath)
        assertEquals(2, restored.sortedChecklist.size)
        assertTrue(restored.sortedChecklist[0].isDone)
    }

    @Test
    fun `backup export and import restores entries, sanitizes external paths, and skips duplicates`() = runTest {
        repository.ensureDefaultCategories()
        val moneyCatId = repository.addCategory("Money", 0xFF1F9D6B)
        val safeDir = java.io.File(context.filesDir, "attachments").apply { mkdirs() }
        val safePhoto = java.io.File(safeDir, "receipt.jpg").apply { writeText("img") }
        try {
            repository.saveEntry(
                entry = JournalEntryEntity(
                    dateEpochDay = 20806,
                    type = EntryType.MONEY,
                    title = "Mom",
                    body = "Train ticket",
                    moneyAmount = 40.0,
                    moneyDirection = MoneyDirection.RECEIVED,
                    categoryId = moneyCatId,
                    recurrence = RecurrenceRule.MONTHLY,
                    attachmentPath = safePhoto.absolutePath,
                    createdAtMillis = 1_750_000_000_000L
                ),
                checklistItems = emptyList(),
                preserveTimestamps = true
            )
            repository.saveEntry(
                entry = JournalEntryEntity(
                    dateEpochDay = 20807,
                    type = EntryType.NOTE,
                    title = "Tampered path",
                    attachmentPath = "/data/user/0/com.aistudio.chronicle.kqvzmt/databases/chronicle.db",
                    createdAtMillis = 1_750_000_000_500L
                ),
                checklistItems = emptyList(),
                preserveTimestamps = true
            )
            val json = repository.exportJsonBackup("COZY_PAPER", true, true)

            db.clearAllTables()
            val (firstImport, prefs) = repository.importJsonBackup(json)
            assertEquals(2, firstImport.importedEntries)
            assertEquals(0, firstImport.skippedDuplicates)
            assertEquals("COZY_PAPER", prefs.themeId)

            val importedEntries = repository.observeAllEntries().first()
            val money = importedEntries.first { it.entry.title == "Mom" }.entry
            val tampered = importedEntries.first { it.entry.title == "Tampered path" }.entry
            assertEquals(RecurrenceRule.MONTHLY, money.recurrence)
            assertEquals(safePhoto.canonicalPath, money.attachmentPath)
            assertNull(tampered.attachmentPath)

            val (secondImport, _) = repository.importJsonBackup(json)
            assertEquals(0, secondImport.importedEntries)
            assertEquals(2, secondImport.skippedDuplicates)
        } finally {
            safePhoto.delete()
        }
    }

    @Test
    fun `observeTimelineEntries enforces SQL limit and observeMoneyTotals sums accurately`() = runTest {
        for (i in 1..5) {
            repository.saveEntry(
                entry = JournalEntryEntity(
                    dateEpochDay = 20800L + i,
                    type = EntryType.MONEY,
                    title = "Log $i",
                    moneyAmount = 10.0 * i,
                    moneyDirection = if (i % 2 == 0) MoneyDirection.SPENT else MoneyDirection.RECEIVED
                ),
                checklistItems = emptyList()
            )
        }

        val limited = repository.observeTimelineEntries(null, false, limit = 2).first()
        assertEquals(2, limited.size)
        assertEquals(5, repository.observeTimelineCount(null, false).first())

        val (received, spent) = repository.observeAllMoneyTotals().first()
        assertEquals(90.0, received, 0.001) // 10 + 30 + 50
        assertEquals(60.0, spent, 0.001)    // 20 + 40
    }

    @Test
    fun `observeOnThisDayEntries returns same month and day from prior years only`() = runTest {
        val today = com.example.util.DateUtils.ymdToEpochDay(2026, 12, 31)
        val lastYear = com.example.util.DateUtils.ymdToEpochDay(2025, 12, 31)
        val otherDay = com.example.util.DateUtils.ymdToEpochDay(2025, 12, 30)

        repository.saveEntry(JournalEntryEntity(dateEpochDay = today, type = EntryType.NOTE, title = "Today"), emptyList())
        repository.saveEntry(JournalEntryEntity(dateEpochDay = lastYear, type = EntryType.MEMORY, title = "Last NYE"), emptyList())
        repository.saveEntry(JournalEntryEntity(dateEpochDay = otherDay, type = EntryType.NOTE, title = "Wrong day"), emptyList())

        val onThisDay = repository.observeOnThisDayEntries(today).first()
        assertEquals(1, onThisDay.size)
        assertEquals("Last NYE", onThisDay.single().entry.title)
    }

    @Test
    fun `MIGRATION_1_2 deduplicates case-insensitive categories and MIGRATION_2_3 adds v3 columns`() {
        val dbName = "migration_test_${System.nanoTime()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, colorHex INTEGER NOT NULL, isBuiltIn INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "CREATE TABLE entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, dateEpochDay INTEGER NOT NULL, type TEXT NOT NULL, title TEXT NOT NULL, body TEXT NOT NULL, moneyAmount REAL, moneyDirection TEXT, moodEmoji TEXT, categoryId INTEGER, isCompleted INTEGER NOT NULL, reminderAtMillis INTEGER, isReminderActive INTEGER NOT NULL, createdAtMillis INTEGER NOT NULL, updatedAtMillis INTEGER NOT NULL)"
                        )
                        db.execSQL("INSERT INTO categories (id, name, colorHex, isBuiltIn) VALUES (1, 'Work', 100, 1)")
                        db.execSQL("INSERT INTO categories (id, name, colorHex, isBuiltIn) VALUES (2, 'work', 200, 0)")
                        db.execSQL(
                            "INSERT INTO entries (id, dateEpochDay, type, title, body, categoryId, isCompleted, isReminderActive, createdAtMillis, updatedAtMillis) VALUES (10, 20800, 'NOTE', 'Standup', '', 2, 0, 0, 1, 1)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        try {
            val supportDb = helper.writableDatabase
            ChronicleDatabase.MIGRATION_1_2.migrate(supportDb)
            ChronicleDatabase.MIGRATION_2_3.migrate(supportDb)
            ChronicleDatabase.MIGRATION_3_4.migrate(supportDb)

            supportDb.query("SELECT COUNT(*) FROM categories").use { c ->
                c.moveToFirst()
                assertEquals(1, c.getInt(0))
            }
            supportDb.query("SELECT categoryId, recurrence, attachmentPath FROM entries WHERE id = 10").use { c ->
                c.moveToFirst()
                assertEquals(1L, c.getLong(0))
                assertEquals("NONE", c.getString(1))
                assertNull(c.getString(2))
            }
            supportDb.query("SELECT name FROM sqlite_master WHERE type = 'index' AND name = 'index_categories_name'").use { c ->
                assertTrue(c.moveToFirst())
            }
            supportDb.query("SELECT title FROM entries_fts WHERE entries_fts MATCH 'Standup*'").use { c ->
                assertTrue(c.moveToFirst())
                assertEquals("Standup", c.getString(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}
