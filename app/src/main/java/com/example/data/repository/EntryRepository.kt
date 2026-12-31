package com.example.data.repository

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.backup.BackupPreferences
import com.example.data.backup.BackupPayload
import com.example.data.backup.EncryptedZipEnvelope
import com.example.data.backup.ImportSummary
import com.example.data.backup.ZipBackupManager
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import com.example.data.local.CategoryEntity
import com.example.data.local.ChronicleDao
import com.example.data.local.ChronicleDatabase
import com.example.data.local.JournalEntryEntity
import com.example.data.media.AttachmentStore
import com.example.data.model.DateRangeFilter
import com.example.data.model.DayGlyphSummary
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.SearchFilterState
import com.example.reminder.ReminderScheduler
import com.example.util.DateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class EntryRepository(
    private val context: Context,
    private val dao: ChronicleDao
) {
    private val seedMutex = Mutex()

    fun observeCategories(): Flow<List<CategoryEntity>> = dao.observeCategories()

    suspend fun ensureDefaultCategories() {
        seedMutex.withLock {
            dao.removeDuplicateBuiltInCategories()
            val existingNames = dao.getAllCategoriesOnce().map { it.name.lowercase() }.toSet()
            val missing = ChronicleDatabase.DEFAULT_CATEGORIES.filter {
                it.name.lowercase() !in existingNames
            }
            if (missing.isNotEmpty()) {
                dao.insertCategories(missing)
            }
        }
    }

    suspend fun cleanupExpiredReminders() {
        dao.deactivateExpiredReminders(System.currentTimeMillis())
    }

    fun observeGlyphSummariesForRange(
        startDay: Long,
        endDay: Long
    ): Flow<Map<Long, DayGlyphSummary>> = dao.observeMonthGlyphRows(startDay, endDay).map { rows ->
        val now = System.currentTimeMillis()
        rows.groupBy { it.dateEpochDay }.mapValues { (day, dayRows) ->
            val typeSet = HashSet<EntryType>(4)
            var hasReminder = false
            var hasIncompleteTask = false

            for (row in dayRows) {
                typeSet.add(row.type)
                if (row.isReminderActive && (row.reminderAtMillis == null || row.reminderAtMillis >= now)) {
                    hasReminder = true
                }
                if (row.type == EntryType.TASK && !row.isCompleted) {
                    hasIncompleteTask = true
                }
            }

            val orderedTypes = buildList(4) {
                if (EntryType.NOTE in typeSet) add(EntryType.NOTE)
                if (EntryType.TASK in typeSet) add(EntryType.TASK)
                if (EntryType.MEMORY in typeSet) add(EntryType.MEMORY)
                if (EntryType.MONEY in typeSet) add(EntryType.MONEY)
            }

            DayGlyphSummary(
                epochDay = day,
                typesPresent = orderedTypes,
                totalCount = dayRows.size,
                hasActiveReminder = hasReminder,
                hasIncompleteTask = hasIncompleteTask
            )
        }
    }

    fun observeEntriesForDay(epochDay: Long): Flow<List<JournalEntryWithDetails>> =
        dao.observeEntriesForDay(epochDay)

    fun observeEntriesForRange(startDay: Long, endDay: Long): Flow<List<JournalEntryWithDetails>> =
        dao.observeEntriesForRange(startDay, endDay)

    fun observeAllEntries(): Flow<List<JournalEntryWithDetails>> = dao.observeAllEntries()

    fun observeTimelineEntries(
        type: EntryType?,
        onlyWithReminder: Boolean,
        limit: Int
    ): Flow<List<JournalEntryWithDetails>> =
        dao.observeTimelineEntries(type?.name, onlyWithReminder, limit)

    fun observeTimelineCount(type: EntryType?, onlyWithReminder: Boolean): Flow<Int> =
        dao.observeTimelineCount(type?.name, onlyWithReminder)

    fun observeAllMoneyTotals(): Flow<Pair<Double, Double>> =
        dao.observeAllMoneyTotals().map { rows ->
            var received = 0.0
            var spent = 0.0
            rows.forEach { row ->
                if (row.direction == "SPENT") spent += row.total else received += row.total
            }
            received to spent
        }

    fun observeMoneyTotalsForRange(startDay: Long, endDay: Long): Flow<Pair<Double, Double>> =
        dao.observeMoneyTotalsForRange(startDay, endDay).map { rows ->
            var received = 0.0
            var spent = 0.0
            rows.forEach { row ->
                if (row.direction == "SPENT") spent += row.total else received += row.total
            }
            received to spent
        }

    fun observeOnThisDayEntries(todayEpochDay: Long, lookbackYears: Int = 15): Flow<List<JournalEntryWithDetails>> {
        val todayYmd = DateUtils.epochDayToYmd(todayEpochDay)
        val pastDays = (1..lookbackYears).mapNotNull { delta ->
            val year = todayYmd.year - delta
            if (year < 1950) return@mapNotNull null
            val maxDay = DateUtils.daysInMonth(year, todayYmd.month1Based)
            if (todayYmd.day > maxDay) return@mapNotNull null
            DateUtils.ymdToEpochDay(year, todayYmd.month1Based, todayYmd.day)
        }
        return if (pastDays.isEmpty()) kotlinx.coroutines.flow.flowOf(emptyList())
        else dao.observeEntriesForDays(pastDays)
    }

    fun searchEntries(
        filter: SearchFilterState,
        weekStartsOnMonday: Boolean = true
    ): Flow<List<JournalEntryWithDetails>> {
        val rawQuery = filter.query.trim()
        val escapedQuery = rawQuery
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

        val (minDay, maxDay) = when (filter.dateRange) {
            DateRangeFilter.ALL -> null to null
            DateRangeFilter.THIS_WEEK -> {
                val start = DateUtils.startOfCurrentWeekEpochDay(weekStartsOnMonday)
                start to (start + 6L)
            }
            DateRangeFilter.THIS_MONTH -> {
                DateUtils.startOfCurrentMonthEpochDay() to DateUtils.endOfCurrentMonthEpochDay()
            }
        }

        val ftsQuery = buildSafeFtsPrefixQuery(rawQuery)
        return if (ftsQuery != null) {
            dao.searchEntriesFts(
                ftsQuery = ftsQuery,
                likeQuery = escapedQuery,
                typeName = filter.type?.name,
                categoryId = filter.categoryId,
                moodEmoji = filter.moodEmoji,
                onlyWithReminder = filter.onlyWithReminder,
                minEpochDay = minDay,
                maxEpochDay = maxDay
            )
        } else {
            dao.searchEntries(
                query = escapedQuery,
                typeName = filter.type?.name,
                categoryId = filter.categoryId,
                moodEmoji = filter.moodEmoji,
                onlyWithReminder = filter.onlyWithReminder,
                minEpochDay = minDay,
                maxEpochDay = maxDay
            )
        }
    }

    /**
     * Deletes unreferenced image files older than [minAgeMs] from app-private filesDir/attachments
     * so cancelled drafts or crash leftovers cannot leak storage indefinitely.
     */
    suspend fun clearOrphanedAttachments(minAgeMs: Long = 86_400_000L): Int {
        val dir = java.io.File(context.filesDir, "attachments")
        if (!dir.exists() || !dir.isDirectory) return 0
        val referenced = dao.getAllAttachmentPaths().toSet()
        val cutoff = System.currentTimeMillis() - minAgeMs
        var deleted = 0
        dir.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in referenced && file.lastModified() < cutoff) {
                if (file.delete()) deleted++
            }
        }
        return deleted
    }

    private fun buildSafeFtsPrefixQuery(raw: String): String? {
        if (raw.length < 2) return null
        // Use FTS4 only for pure letter/digit/space terms; fall back to escaped LIKE for symbols like 50% or A_B.
        if (!raw.all { it.isLetterOrDigit() || it.isWhitespace() }) return null
        val tokens = raw.split(Regex("\\s+")).filter { it.length >= 2 }
        if (tokens.isEmpty()) return null
        return tokens.joinToString(" ") { "$it*" }
    }

    suspend fun getEntryById(entryId: Long): JournalEntryWithDetails? = dao.getEntryById(entryId)

    suspend fun saveEntry(
        entry: JournalEntryEntity,
        checklistItems: List<Pair<String, Boolean>>,
        preserveTimestamps: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val toSave = entry.copy(
            createdAtMillis = if (preserveTimestamps || entry.id != 0L) entry.createdAtMillis else now,
            updatedAtMillis = if (preserveTimestamps) entry.updatedAtMillis else now
        )
        val previousAttachment = if (entry.id != 0L) {
            dao.getEntryEntityById(entry.id)?.attachmentPath
        } else null
        val savedId = dao.upsertEntryWithChecklist(toSave, checklistItems)
        if (!previousAttachment.isNullOrBlank() && previousAttachment != entry.attachmentPath) {
            AttachmentStore.deleteFileQuietly(previousAttachment)
        }
        val finalEntry = toSave.copy(id = savedId)
        if (finalEntry.isReminderActive && finalEntry.reminderAtMillis != null &&
            finalEntry.reminderAtMillis > now
        ) {
            ReminderScheduler.schedule(context, finalEntry)
        } else {
            ReminderScheduler.cancel(context, savedId)
        }
        return savedId
    }

    suspend fun restoreEntry(details: JournalEntryWithDetails): Long {
        val checklistPairs = details.sortedChecklist.map { it.text to it.isDone }
        return saveEntry(
            entry = details.entry.copy(id = 0L),
            checklistItems = checklistPairs,
            preserveTimestamps = true
        )
    }

    suspend fun deleteEntry(entryId: Long): JournalEntryWithDetails? {
        val snapshot = dao.getEntryById(entryId)
        ReminderScheduler.cancel(context, entryId)
        dao.deleteEntryById(entryId)
        return snapshot
    }

    suspend fun toggleChecklistItem(itemId: Long, isDone: Boolean) {
        dao.setChecklistItemDone(itemId, isDone)
    }

    suspend fun toggleEntryCompleted(entryId: Long, isCompleted: Boolean) {
        dao.setEntryCompleted(entryId, isCompleted, System.currentTimeMillis())
    }

    suspend fun clearReminder(entryId: Long) {
        ReminderScheduler.cancel(context, entryId)
        dao.deactivateReminder(entryId, System.currentTimeMillis())
    }

    suspend fun addCategory(name: String, colorHex: Long): Long {
        val cleanName = name.trim().take(32)
        if (cleanName.isEmpty()) return -1L
        val existing = dao.findCategoryByNameIgnoreCase(cleanName)
        if (existing != null) return existing.id
        val insertedId = dao.insertCategory(
            CategoryEntity(name = cleanName, colorHex = colorHex, isBuiltIn = false)
        )
        return if (insertedId > 0L) {
            insertedId
        } else {
            dao.findCategoryByNameIgnoreCase(cleanName)?.id ?: -1L
        }
    }

    suspend fun exportJsonBackup(
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean
    ): String {
        val categories = dao.getAllCategoriesOnce()
        val entries = dao.getAllEntriesOnce()
        return BackupManager.exportJson(
            categories = categories,
            entries = entries,
            themeId = themeId,
            weekStartsOnMonday = weekStartsOnMonday,
            hapticsEnabled = hapticsEnabled
        )
    }

    suspend fun exportCsv(): String {
        return BackupManager.exportCsv(dao.getAllEntriesOnce())
    }

    suspend fun exportZipBackup(
        outputStream: OutputStream,
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean
    ) {
        val categories = dao.getAllCategoriesOnce()
        val entries = dao.getAllEntriesOnce()
        ZipBackupManager.exportZip(
            outputStream = outputStream,
            categories = categories,
            entries = entries,
            themeId = themeId,
            weekStartsOnMonday = weekStartsOnMonday,
            hapticsEnabled = hapticsEnabled
        )
    }

    suspend fun exportEncryptedZipBackup(
        outputStream: OutputStream,
        passphrase: String,
        themeId: String,
        weekStartsOnMonday: Boolean,
        hapticsEnabled: Boolean
    ) {
        val tempZip = File.createTempFile("chronicle_export_", ".zip", context.cacheDir)
        try {
            tempZip.outputStream().use { out ->
                exportZipBackup(out, themeId, weekStartsOnMonday, hapticsEnabled)
            }
            tempZip.inputStream().use { plainIn ->
                EncryptedZipEnvelope.encryptStream(plainIn, outputStream, passphrase)
            }
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    suspend fun importEncryptedZipBackup(
        inputStream: InputStream,
        passphrase: String
    ): Pair<ImportSummary, BackupPreferences> {
        val tempZip = File.createTempFile("chronicle_import_", ".zip", context.cacheDir)
        try {
            tempZip.outputStream().use { plainOut ->
                EncryptedZipEnvelope.decryptStream(inputStream, plainOut, passphrase)
            }
            return tempZip.inputStream().use { zipIn ->
                importZipBackup(zipIn)
            }
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    suspend fun importZipBackup(inputStream: InputStream): Pair<ImportSummary, BackupPreferences> {
        val attachmentsDir = File(context.filesDir, "attachments")
        val extracted = ZipBackupManager.extractZip(inputStream, attachmentsDir)
        return try {
            val result = importPayload(extracted.payload)
            // Immediately remove extracted photos that belonged only to skipped duplicate entries.
            if (extracted.restoredPhotoPaths.isNotEmpty()) {
                val referenced = dao.getAllAttachmentPaths().toSet()
                extracted.restoredPhotoPaths.values.forEach { path ->
                    if (path !in referenced) AttachmentStore.deleteFileQuietly(path)
                }
            }
            result
        } catch (t: Throwable) {
            extracted.restoredPhotoPaths.values.forEach { path ->
                AttachmentStore.deleteFileQuietly(path)
            }
            throw t
        }
    }

    suspend fun importJsonBackup(rawJson: String): Pair<ImportSummary, BackupPreferences> =
        importPayload(BackupManager.parseJson(rawJson))

    private fun sanitizeImportedAttachmentPath(rawPath: String?): String? {
        if (rawPath.isNullOrBlank()) return null
        return runCatching {
            val attachmentsBase = File(context.filesDir, "attachments").canonicalPath + File.separator
            val candidate = File(rawPath).canonicalPath
            if (candidate.startsWith(attachmentsBase)) candidate else null
        }.getOrNull()
    }

    private suspend fun importPayload(payload: BackupPayload): Pair<ImportSummary, BackupPreferences> {
        val existingCats = dao.getAllCategoriesOnce()
            .associateBy { it.name.lowercase() }
            .toMutableMap()

        var importedCats = 0
        payload.categories.forEach { cat ->
            val key = cat.name.lowercase()
            if (key !in existingCats) {
                val id = addCategory(cat.name, cat.colorHex)
                if (id > 0L) {
                    existingCats[key] = CategoryEntity(
                        id = id,
                        name = cat.name,
                        colorHex = cat.colorHex,
                        isBuiltIn = cat.isBuiltIn
                    )
                    importedCats++
                }
            }
        }

        val existingKeys = dao.getAllEntriesOnce().map { item ->
            entryFingerprint(
                item.entry.dateEpochDay,
                item.entry.type,
                item.entry.title,
                item.entry.createdAtMillis
            )
        }.toMutableSet()

        val now = System.currentTimeMillis()
        var importedEntries = 0
        var skipped = 0

        payload.entries.forEach { entry ->
            val fp = entryFingerprint(entry.dateEpochDay, entry.type, entry.title, entry.createdAtMillis)
            if (fp in existingKeys) {
                skipped++
                return@forEach
            }
            val categoryId = entry.categoryName?.lowercase()?.let { existingCats[it]?.id }
            val futureReminder = entry.isReminderActive &&
                entry.reminderAtMillis != null &&
                entry.reminderAtMillis > now

            val entity = JournalEntryEntity(
                id = 0L,
                dateEpochDay = entry.dateEpochDay,
                type = entry.type,
                title = entry.title,
                body = entry.body,
                moneyAmount = entry.moneyAmount,
                moneyDirection = entry.moneyDirection,
                moodEmoji = entry.moodEmoji,
                categoryId = categoryId,
                isCompleted = entry.isCompleted,
                reminderAtMillis = entry.reminderAtMillis,
                isReminderActive = futureReminder,
                recurrence = entry.recurrence,
                attachmentPath = sanitizeImportedAttachmentPath(entry.attachmentPath),
                createdAtMillis = entry.createdAtMillis,
                updatedAtMillis = entry.updatedAtMillis
            )
            saveEntry(
                entry = entity,
                checklistItems = entry.checklist.map { it.text to it.isDone },
                preserveTimestamps = true
            )
            existingKeys.add(fp)
            importedEntries++
        }

        return ImportSummary(
            importedEntries = importedEntries,
            skippedDuplicates = skipped,
            importedCategories = importedCats
        ) to payload.preferences
    }

    private fun entryFingerprint(
        dateEpochDay: Long,
        type: EntryType,
        title: String,
        createdAtMillis: Long
    ): String = "$dateEpochDay|${type.name}|$title|$createdAtMillis"
}
