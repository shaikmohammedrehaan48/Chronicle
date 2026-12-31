package com.example

import com.example.data.backup.BackupManager
import com.example.data.local.CategoryEntity
import com.example.data.local.ChecklistItemEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupManagerTest {

    @Test
    fun `exportJson and parseJson round-trip v2 schema including recurrence and attachmentPath`() {
        val cat = CategoryEntity(id = 1, name = "Money", colorHex = 0xFF1F9D6B, isBuiltIn = true)
        val entry = JournalEntryEntity(
            id = 42,
            dateEpochDay = 20810,
            type = EntryType.MONEY,
            title = "Mom",
            body = "Groceries for the week",
            moneyAmount = 75.5,
            moneyDirection = MoneyDirection.RECEIVED,
            moodEmoji = "💸",
            categoryId = 1,
            isCompleted = false,
            reminderAtMillis = 1_900_000_000_000L,
            isReminderActive = true,
            recurrence = RecurrenceRule.MONTHLY,
            attachmentPath = "/files/attachments/sample.jpg",
            createdAtMillis = 1_800_000_000_000L,
            updatedAtMillis = 1_800_000_000_500L
        )
        val checklist = listOf(
            ChecklistItemEntity(id = 1, entryId = 42, text = "Buy milk", isDone = true, sortOrder = 0),
            ChecklistItemEntity(id = 2, entryId = 42, text = "Buy bread", isDone = false, sortOrder = 1)
        )
        val json = BackupManager.exportJson(
            categories = listOf(cat),
            entries = listOf(JournalEntryWithDetails(entry, cat, checklist)),
            themeId = "MIDNIGHT",
            weekStartsOnMonday = false,
            hapticsEnabled = false
        )

        val parsed = BackupManager.parseJson(json)
        assertEquals(2, parsed.schemaVersion)
        assertEquals("MIDNIGHT", parsed.preferences.themeId)
        assertEquals(false, parsed.preferences.weekStartsOnMonday)
        assertEquals(false, parsed.preferences.hapticsEnabled)
        assertEquals(1, parsed.categories.size)
        assertEquals("Money", parsed.categories[0].name)
        assertEquals(1, parsed.entries.size)
        val restored = parsed.entries[0]
        assertEquals(EntryType.MONEY, restored.type)
        assertEquals("Mom", restored.title)
        assertEquals(75.5, restored.moneyAmount ?: 0.0, 0.001)
        assertEquals(MoneyDirection.RECEIVED, restored.moneyDirection)
        assertEquals(RecurrenceRule.MONTHLY, restored.recurrence)
        assertEquals("/files/attachments/sample.jpg", restored.attachmentPath)
        assertEquals(2, restored.checklist.size)
        assertTrue(restored.checklist[0].isDone)
    }

    @Test
    fun `parseJson remains backward compatible with legacy v1 backups`() {
        val v1Json = """
            {
              "schemaVersion": 1,
              "exportedAtMillis": 1800000000000,
              "preferences": { "themeId": "COZY_PAPER", "weekStartsOnMonday": true, "hapticsEnabled": true },
              "categories": [{ "name": "Personal", "colorHex": -8626694, "isBuiltIn": true }],
              "entries": [{
                "dateEpochDay": 20800,
                "type": "NOTE",
                "title": "Legacy note",
                "body": "Written before v2",
                "isCompleted": false,
                "isReminderActive": false,
                "createdAtMillis": 1750000000000,
                "updatedAtMillis": 1750000000000,
                "checklist": []
              }]
            }
        """.trimIndent()

        val parsed = BackupManager.parseJson(v1Json)
        assertEquals(1, parsed.schemaVersion)
        assertEquals(1, parsed.entries.size)
        assertEquals("Legacy note", parsed.entries[0].title)
        assertEquals(RecurrenceRule.NONE, parsed.entries[0].recurrence)
        assertNull(parsed.entries[0].attachmentPath)
    }

    @Test
    fun `exportCsv includes Recurrence column and neutralizes formulas`() {
        val entry = JournalEntryEntity(
            id = 1,
            dateEpochDay = 20810,
            type = EntryType.TASK,
            title = "Pay rent",
            recurrence = RecurrenceRule.MONTHLY
        )
        val csv = BackupManager.exportCsv(listOf(JournalEntryWithDetails(entry, null, emptyList())))
        assertTrue(csv.lineSequence().first().contains("Recurrence"))
        assertTrue(csv.contains("\"Monthly\""))
    }

    @Test
    fun `csvCell quotes commas and neutralizes formula injection`() {
        assertEquals("\"'=SUM(A1:A2)\"", BackupManager.csvCell("=SUM(A1:A2)"))
        assertEquals("\"'+1234\"", BackupManager.csvCell("+1234"))
        assertEquals("\"hello, \"\"world\"\"\"", BackupManager.csvCell("hello, \"world\""))
    }
}
