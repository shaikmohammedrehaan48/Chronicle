package com.example.data.backup

import com.example.data.local.CategoryEntity
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.util.DateUtils
import org.json.JSONArray
import org.json.JSONObject

data class BackupChecklistItem(
    val text: String,
    val isDone: Boolean
)

data class BackupEntry(
    val dateEpochDay: Long,
    val type: EntryType,
    val title: String,
    val body: String,
    val moneyAmount: Double?,
    val moneyDirection: MoneyDirection?,
    val moodEmoji: String?,
    val categoryName: String?,
    val isCompleted: Boolean,
    val reminderAtMillis: Long?,
    val isReminderActive: Boolean,
    val recurrence: RecurrenceRule = RecurrenceRule.NONE,
    val attachmentPath: String? = null,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val checklist: List<BackupChecklistItem>
)

data class BackupCategory(
    val name: String,
    val colorHex: Long,
    val isBuiltIn: Boolean
)

data class BackupPreferences(
    val themeId: String? = null,
    val weekStartsOnMonday: Boolean? = null,
    val hapticsEnabled: Boolean? = null
)

data class BackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val categories: List<BackupCategory>,
    val entries: List<BackupEntry>,
    val preferences: BackupPreferences
)

data class ImportSummary(
    val importedEntries: Int,
    val skippedDuplicates: Int,
    val importedCategories: Int
)

/**
 * Dependency-free JSON & CSV serializer/parser using Android's built-in org.json.
 * Schema v2 adds recurrence & attachmentPath while remaining 100% backward-compatible with v1 backups.
 */
object BackupManager {
    const val CURRENT_SCHEMA_VERSION = 2

    fun exportJson(
        categories: List<CategoryEntity>,
        entries: List<JournalEntryWithDetails>,
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean
    ): String {
        val root = JSONObject()
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())

        root.put(
            "preferences",
            JSONObject().apply {
                put("themeId", themeId)
                put("weekStartsOnMonday", weekStartsOnMonday)
                put("hapticsEnabled", hapticsEnabled)
            }
        )

        val catsArr = JSONArray()
        categories.forEach { cat ->
            catsArr.put(
                JSONObject().apply {
                    put("name", cat.name)
                    put("colorHex", cat.colorHex)
                    put("isBuiltIn", cat.isBuiltIn)
                }
            )
        }
        root.put("categories", catsArr)

        val entriesArr = JSONArray()
        entries.forEach { item ->
            val e = item.entry
            val checklistArr = JSONArray()
            item.sortedChecklist.forEach { check ->
                checklistArr.put(
                    JSONObject().apply {
                        put("text", check.text)
                        put("isDone", check.isDone)
                    }
                )
            }
            entriesArr.put(
                JSONObject().apply {
                    put("dateEpochDay", e.dateEpochDay)
                    put("type", e.type.name)
                    put("title", e.title)
                    put("body", e.body)
                    if (e.moneyAmount != null) put("moneyAmount", e.moneyAmount)
                    if (e.moneyDirection != null) put("moneyDirection", e.moneyDirection.name)
                    if (e.moodEmoji != null) put("moodEmoji", e.moodEmoji)
                    if (item.category != null) put("categoryName", item.category.name)
                    put("isCompleted", e.isCompleted)
                    if (e.reminderAtMillis != null) put("reminderAtMillis", e.reminderAtMillis)
                    put("isReminderActive", e.isReminderActive)
                    put("recurrence", e.recurrence.name)
                    if (e.attachmentPath != null) put("attachmentPath", e.attachmentPath)
                    put("createdAtMillis", e.createdAtMillis)
                    put("updatedAtMillis", e.updatedAtMillis)
                    put("checklist", checklistArr)
                }
            )
        }
        root.put("entries", entriesArr)
        return root.toString(2)
    }

    fun parseJson(raw: String): BackupPayload {
        val root = JSONObject(raw)
        val version = root.optInt("schemaVersion", 1)
        val exportedAt = root.optLong("exportedAtMillis", System.currentTimeMillis())

        val prefsObj = root.optJSONObject("preferences")
        val prefs = if (prefsObj != null) {
            BackupPreferences(
                themeId = prefsObj.optString("themeId").takeIf { it.isNotBlank() },
                weekStartsOnMonday = if (prefsObj.has("weekStartsOnMonday")) {
                    prefsObj.optBoolean("weekStartsOnMonday")
                } else null,
                hapticsEnabled = if (prefsObj.has("hapticsEnabled")) {
                    prefsObj.optBoolean("hapticsEnabled")
                } else null
            )
        } else BackupPreferences()

        val categories = mutableListOf<BackupCategory>()
        val catsArr = root.optJSONArray("categories")
        if (catsArr != null) {
            for (i in 0 until catsArr.length()) {
                val obj = catsArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                categories.add(
                    BackupCategory(
                        name = name,
                        colorHex = obj.optLong("colorHex", 0xFF7C5DFA),
                        isBuiltIn = obj.optBoolean("isBuiltIn", false)
                    )
                )
            }
        }

        val entries = mutableListOf<BackupEntry>()
        val entriesArr = root.optJSONArray("entries")
        if (entriesArr != null) {
            for (i in 0 until entriesArr.length()) {
                val obj = entriesArr.optJSONObject(i) ?: continue
                val typeName = obj.optString("type", EntryType.NOTE.name)
                val type = EntryType.entries.firstOrNull { it.name == typeName } ?: EntryType.NOTE
                val dirName = obj.optString("moneyDirection").takeIf { it.isNotBlank() }
                val direction = dirName?.let { n -> MoneyDirection.entries.firstOrNull { it.name == n } }
                val amount = if (obj.has("moneyAmount") && !obj.isNull("moneyAmount")) {
                    obj.optDouble("moneyAmount")
                } else null
                val reminderAt = if (obj.has("reminderAtMillis") && !obj.isNull("reminderAtMillis")) {
                    obj.optLong("reminderAtMillis")
                } else null
                val recName = obj.optString("recurrence", RecurrenceRule.NONE.name)
                val recurrence = RecurrenceRule.entries.firstOrNull { it.name == recName } ?: RecurrenceRule.NONE
                val attachmentPath = obj.optString("attachmentPath").takeIf { it.isNotBlank() }

                val checklist = mutableListOf<BackupChecklistItem>()
                val checkArr = obj.optJSONArray("checklist")
                if (checkArr != null) {
                    for (j in 0 until checkArr.length()) {
                        val c = checkArr.optJSONObject(j) ?: continue
                        val text = c.optString("text").trim()
                        if (text.isNotEmpty()) {
                            checklist.add(BackupChecklistItem(text = text, isDone = c.optBoolean("isDone", false)))
                        }
                    }
                }

                entries.add(
                    BackupEntry(
                        dateEpochDay = obj.optLong("dateEpochDay", DateUtils.todayEpochDay()),
                        type = type,
                        title = obj.optString("title", type.label),
                        body = obj.optString("body", ""),
                        moneyAmount = amount,
                        moneyDirection = direction,
                        moodEmoji = obj.optString("moodEmoji").takeIf { it.isNotBlank() },
                        categoryName = obj.optString("categoryName").takeIf { it.isNotBlank() },
                        isCompleted = obj.optBoolean("isCompleted", false),
                        reminderAtMillis = reminderAt,
                        isReminderActive = obj.optBoolean("isReminderActive", false),
                        recurrence = recurrence,
                        attachmentPath = attachmentPath,
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                        updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                        checklist = checklist
                    )
                )
            }
        }

        return BackupPayload(
            schemaVersion = version,
            exportedAtMillis = exportedAt,
            categories = categories,
            entries = entries,
            preferences = prefs
        )
    }

    fun exportCsv(entries: List<JournalEntryWithDetails>): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Title,Body,MoneyDirection,MoneyAmount,Mood,Category,Recurrence,Completed,Checklist")
        entries.forEach { item ->
            val e = item.entry
            val checklistSummary = item.sortedChecklist.joinToString("; ") { c ->
                val mark = if (c.isDone) "[x]" else "[ ]"
                "$mark ${c.text}"
            }
            sb.append(csvCell(DateUtils.isoDateLabel(e.dateEpochDay))).append(',')
            sb.append(csvCell(e.type.label)).append(',')
            sb.append(csvCell(e.title)).append(',')
            sb.append(csvCell(e.body)).append(',')
            sb.append(csvCell(e.moneyDirection?.label.orEmpty())).append(',')
            sb.append(csvCell(e.moneyAmount?.toString().orEmpty())).append(',')
            sb.append(csvCell(e.moodEmoji.orEmpty())).append(',')
            sb.append(csvCell(item.category?.name.orEmpty())).append(',')
            sb.append(csvCell(e.recurrence.label)).append(',')
            sb.append(csvCell(if (e.isCompleted) "Yes" else "No")).append(',')
            sb.append(csvCell(checklistSummary)).append('\n')
        }
        return sb.toString()
    }

    internal fun csvCell(raw: String): String {
        val safe = if (raw.isNotEmpty() && raw[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$raw"
        } else {
            raw
        }
        val escaped = safe.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
