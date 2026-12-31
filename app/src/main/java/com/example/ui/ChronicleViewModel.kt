package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.CategoryEntity
import com.example.data.local.JournalEntryEntity
import com.example.data.media.AttachmentStore
import com.example.data.model.DateRangeFilter
import com.example.data.model.DayGlyphSummary
import com.example.data.model.DraftChecklistItem
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.data.model.SearchFilterState
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.SecurityPreferences
import com.example.data.preferences.SecurityState
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.EntryRepository
import com.example.ui.theme.ThemeTemplate
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ChronicleViewModel(
    private val repository: EntryRepository,
    private val themePreferences: ThemePreferences,
    private val securityPreferences: SecurityPreferences? = null,
    private val initialPreferences: AppPreferences = AppPreferences()
) : ViewModel() {

    private val initialToday = DateUtils.todayEpochDay()
    private val initialYmd = DateUtils.epochDayToYmd(initialToday)

    private val _currentDestination = MutableStateFlow(AppDestination.CALENDAR)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _visibleMonth = MutableStateFlow(MonthKey(initialYmd.year, initialYmd.month1Based))
    val visibleMonth: StateFlow<MonthKey> = _visibleMonth.asStateFlow()

    private val _selectedDay = MutableStateFlow(initialToday)
    val selectedDay: StateFlow<Long> = _selectedDay.asStateFlow()

    private val _timelineFilter = MutableStateFlow(TimelineFilterState())
    val timelineFilter: StateFlow<TimelineFilterState> = _timelineFilter.asStateFlow()

    private val _timelineLimit = MutableStateFlow(100)

    private val _searchFilter = MutableStateFlow(SearchFilterState())
    val searchFilter: StateFlow<SearchFilterState> = _searchFilter.asStateFlow()

    private val _composerState = MutableStateFlow<EntryComposerState?>(null)
    val composerState: StateFlow<EntryComposerState?> = _composerState.asStateFlow()

    private val _isSavingComposer = MutableStateFlow(false)
    val isSavingComposer: StateFlow<Boolean> = _isSavingComposer.asStateFlow()

    private val _isBackupBusy = MutableStateFlow(false)
    val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

    private val _todayEpochDay = MutableStateFlow(initialToday)

    private val _retryTick = MutableStateFlow(0)

    private val _isDayEntriesLoaded = MutableStateFlow(false)
    val isDayEntriesLoaded: StateFlow<Boolean> = _isDayEntriesLoaded.asStateFlow()

    private val _isTimelineLoaded = MutableStateFlow(false)
    val isTimelineLoaded: StateFlow<Boolean> = _isTimelineLoaded.asStateFlow()

    private val _isSearchLoaded = MutableStateFlow(false)
    val isSearchLoaded: StateFlow<Boolean> = _isSearchLoaded.asStateFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    val isComposerOpen: StateFlow<Boolean> = _composerState
        .map { it != null }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _snackbarMessage = MutableSharedFlow<SnackbarNotice>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<SnackbarNotice> = _snackbarMessage.asSharedFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _loadedSecurityState: StateFlow<SecurityState?> = if (securityPreferences != null) {
        securityPreferences.securityState
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    } else {
        MutableStateFlow(SecurityState(false))
    }

    val isSecurityLoaded: StateFlow<Boolean> = _loadedSecurityState
        .map { it != null }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, securityPreferences == null)

    val securityState: StateFlow<SecurityState> = _loadedSecurityState
        .map { it ?: SecurityState(false) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SecurityState(false))

    private var lastDeletedEntry: JournalEntryWithDetails? = null
    private var nextDraftKey = 1L
    private var isVerifyingPin = false
    private val pendingTempAttachments = mutableSetOf<String>()

    val appPreferences: StateFlow<AppPreferences> = themePreferences.preferences
        .onEach { themePreferences.syncBootCache(it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialPreferences)

    val activeTemplate: StateFlow<ThemeTemplate> = appPreferences
        .map { ThemeTemplate.fromId(it.themeId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeTemplate.fromId(initialPreferences.themeId))

    val categories: StateFlow<List<CategoryEntity>> = repository.observeCategories()
        .catch { _loadError.value = "Couldn't load tags." }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val monthGlyphSummaries: StateFlow<Map<Long, DayGlyphSummary>> = combine(
        _visibleMonth,
        _retryTick
    ) { key, _ -> key }
        .flatMapLatest { key ->
            val (prevY, prevM) = DateUtils.shiftMonth(key.year, key.month1Based, -1)
            val (nextY, nextM) = DateUtils.shiftMonth(key.year, key.month1Based, 1)
            val start = DateUtils.ymdToEpochDay(prevY, prevM, 1)
            val end = DateUtils.ymdToEpochDay(nextY, nextM, DateUtils.daysInMonth(nextY, nextM))
            repository.observeGlyphSummariesForRange(start, end)
                .catch {
                    _loadError.value = "Couldn't load calendar entries."
                    emit(emptyMap())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val monthEntryCount: StateFlow<Int> = combine(monthGlyphSummaries, _visibleMonth) { map, key ->
        val start = DateUtils.ymdToEpochDay(key.year, key.month1Based, 1)
        val end = DateUtils.ymdToEpochDay(key.year, key.month1Based, DateUtils.daysInMonth(key.year, key.month1Based))
        var total = 0
        for ((day, summary) in map) {
            if (day in start..end) total += summary.totalCount
        }
        total
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val visibleMonthEntries: StateFlow<List<JournalEntryWithDetails>> = combine(_visibleMonth, _retryTick) { key, _ -> key }
        .flatMapLatest { key ->
            val start = DateUtils.ymdToEpochDay(key.year, key.month1Based, 1)
            val end = DateUtils.ymdToEpochDay(key.year, key.month1Based, DateUtils.daysInMonth(key.year, key.month1Based))
            repository.observeEntriesForRange(start, end).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val onThisDayEntries: StateFlow<List<JournalEntryWithDetails>> = combine(
        _todayEpochDay,
        _retryTick
    ) { today, _ -> today }
        .flatMapLatest { today ->
            repository.observeOnThisDayEntries(today).catch { emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedDayEntries: StateFlow<List<JournalEntryWithDetails>> = combine(
        _selectedDay,
        _retryTick
    ) { day, _ -> day }
        .flatMapLatest { day ->
            repository.observeEntriesForDay(day)
                .onEach {
                    _isDayEntriesLoaded.value = true
                    _loadError.value = null
                }
                .catch {
                    _isDayEntriesLoaded.value = true
                    _loadError.value = "Couldn't load entries for this day."
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredTimelineEntries: StateFlow<List<JournalEntryWithDetails>> = combine(
        _timelineFilter,
        _timelineLimit,
        _retryTick
    ) { filter, limit, _ -> filter to limit }
        .flatMapLatest { (filter, limit) ->
            repository.observeTimelineEntries(filter.type, filter.onlyReminders, limit)
                .onEach {
                    _isTimelineLoaded.value = true
                    _loadError.value = null
                }
                .catch {
                    _isTimelineLoaded.value = true
                    _loadError.value = "Couldn't load timeline entries."
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val timelineTotalCount: StateFlow<Int> = combine(_timelineFilter, _retryTick) { filter, _ -> filter }
        .flatMapLatest { filter ->
            repository.observeTimelineCount(filter.type, filter.onlyReminders).catch { emit(0) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val hasMoreTimelineEntries: StateFlow<Boolean> = combine(
        timelineTotalCount,
        _timelineLimit
    ) { total, limit -> total > limit }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val timelineMoneySummary: StateFlow<Pair<Double, Double>?> = combine(
        _timelineFilter,
        _retryTick
    ) { filter, _ -> filter }
        .flatMapLatest { filter ->
            if (filter.type == EntryType.MONEY) {
                repository.observeAllMoneyTotals().map<Pair<Double, Double>, Pair<Double, Double>?> { it }
                    .catch { emit(null) }
            } else {
                kotlinx.coroutines.flow.flowOf(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val searchResults: StateFlow<List<JournalEntryWithDetails>> = combine(
        _searchFilter.debounce { filter -> if (filter.query.isBlank()) 0L else 120L },
        appPreferences.map { it.weekStartsOnMonday }.distinctUntilChanged(),
        _retryTick
    ) { filter, weekStartsOnMonday, _ -> filter to weekStartsOnMonday }
        .flatMapLatest { (filter, weekStartsOnMonday) ->
            repository.searchEntries(filter, weekStartsOnMonday)
                .onEach {
                    _isSearchLoaded.value = true
                    _loadError.value = null
                }
                .catch {
                    _isSearchLoaded.value = true
                    _loadError.value = "Couldn't search entries."
                    emit(emptyList())
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            runCatching {
                repository.ensureDefaultCategories()
                repository.cleanupExpiredReminders()
            }.onFailure {
                _loadError.value = "Couldn't prepare local database."
            }
        }
    }

    fun retryLoad() {
        _loadError.value = null
        _retryTick.update { it + 1 }
    }

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun selectDay(epochDay: Long) {
        _selectedDay.value = epochDay
        val ymd = DateUtils.epochDayToYmd(epochDay)
        if (ymd.year != _visibleMonth.value.year || ymd.month1Based != _visibleMonth.value.month1Based) {
            _visibleMonth.value = MonthKey(ymd.year, ymd.month1Based)
        }
    }

    fun setVisibleMonth(month: MonthKey) {
        if (_visibleMonth.value != month) _visibleMonth.value = month
    }

    fun refreshTodayIfNeeded() {
        val current = DateUtils.todayEpochDay()
        if (_todayEpochDay.value != current) {
            _todayEpochDay.value = current
        }
    }

    fun jumpToToday() {
        refreshTodayIfNeeded()
        selectDay(_todayEpochDay.value)
    }

    fun jumpToDateFromOutside(epochDay: Long) {
        selectDay(epochDay)
        _currentDestination.value = AppDestination.CALENDAR
    }

    fun handleNotificationLaunch(dateEpochDay: Long, entryId: Long) {
        if (dateEpochDay > 0) {
            selectDay(dateEpochDay)
            _currentDestination.value = AppDestination.CALENDAR
        }
        if (entryId > 0) {
            viewModelScope.launch {
                runCatching { repository.getEntryById(entryId)?.let { openEditEntry(it) } }
                    .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't open that reminder entry.")) }
            }
        }
    }

    fun setTimelineTypeFilter(type: EntryType?) {
        _timelineLimit.value = 100
        _timelineFilter.update { it.copy(type = type, onlyReminders = false) }
    }

    fun toggleTimelineReminderFilter() {
        _timelineLimit.value = 100
        _timelineFilter.update { it.copy(type = null, onlyReminders = !it.onlyReminders) }
    }

    fun loadMoreTimelineEntries() {
        _timelineLimit.update { it + 100 }
    }

    fun updateSearchQuery(query: String) = _searchFilter.update { it.copy(query = query) }
    fun toggleSearchType(type: EntryType) = _searchFilter.update { it.copy(type = if (it.type == type) null else type) }
    fun toggleSearchCategory(id: Long) = _searchFilter.update { it.copy(categoryId = if (it.categoryId == id) null else id) }
    fun toggleSearchMood(emoji: String) = _searchFilter.update { it.copy(moodEmoji = if (it.moodEmoji == emoji) null else emoji) }
    fun toggleSearchReminderOnly() = _searchFilter.update { it.copy(onlyWithReminder = !it.onlyWithReminder) }
    fun setSearchDateRange(range: DateRangeFilter) = _searchFilter.update { it.copy(dateRange = range) }
    fun clearSearchFilters() { _searchFilter.value = SearchFilterState() }

    fun registerTempAttachment(path: String) {
        pendingTempAttachments.add(path)
    }

    fun releaseTempAttachment(path: String) {
        if (pendingTempAttachments.remove(path)) {
            viewModelScope.launch(Dispatchers.IO) {
                AttachmentStore.deleteFileQuietly(path)
            }
        }
    }

    private fun cleanupAllTempAttachments(exceptPath: String? = null) {
        val toDelete = pendingTempAttachments.filter { it != exceptPath }
        pendingTempAttachments.clear()
        if (toDelete.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                toDelete.forEach { AttachmentStore.deleteFileQuietly(it) }
            }
        }
    }

    fun openNewEntry(type: EntryType = EntryType.NOTE, epochDay: Long = _selectedDay.value) {
        pendingTempAttachments.clear()
        val defaultCategory = if (type == EntryType.MONEY) {
            categories.value.firstOrNull { it.name.equals("Money", ignoreCase = true) }?.id
        } else null
        val seedChecklist = if (type == EntryType.TASK) {
            listOf(DraftChecklistItem(localKey = nextDraftKey++, text = "", isDone = false))
        } else emptyList()
        _composerState.value = EntryComposerState(
            dateEpochDay = epochDay,
            type = type,
            categoryId = defaultCategory,
            checklist = seedChecklist,
            reminderEpochDay = epochDay
        )
    }

    fun openEditEntry(details: JournalEntryWithDetails) {
        pendingTempAttachments.clear()
        val entry = details.entry
        val reminderDay = entry.reminderAtMillis?.let { DateUtils.extractLocalEpochDay(it) } ?: entry.dateEpochDay
        val (hour, minute) = entry.reminderAtMillis?.let { DateUtils.extractLocalHourMinute(it) } ?: (9 to 0)
        val formattedAmount = entry.moneyAmount?.let {
            if (it % 1.0 == 0.0) it.toLong().toString() else it.toString()
        }.orEmpty()

        _composerState.value = EntryComposerState(
            editingId = entry.id,
            createdAtMillis = entry.createdAtMillis,
            dateEpochDay = entry.dateEpochDay,
            type = entry.type,
            title = entry.title,
            body = entry.body,
            moneyAmountText = formattedAmount,
            moneyDirection = entry.moneyDirection ?: MoneyDirection.RECEIVED,
            moodEmoji = entry.moodEmoji,
            categoryId = entry.categoryId,
            isCompleted = entry.isCompleted,
            checklist = details.sortedChecklist.map { item ->
                DraftChecklistItem(nextDraftKey++, item.id, item.text, item.isDone)
            },
            hasReminder = entry.isReminderActive && entry.reminderAtMillis != null,
            reminderEpochDay = reminderDay,
            reminderHour = hour,
            reminderMinute = minute,
            recurrence = entry.recurrence,
            attachmentPath = entry.attachmentPath
        )
    }

    fun dismissComposer() {
        cleanupAllTempAttachments()
        _composerState.value = null
    }

    fun updateComposer(transform: (EntryComposerState) -> EntryComposerState) {
        _composerState.update { current -> current?.let { transform(it).copy(errorMessage = null) } }
    }

    fun addChecklistRow() = _composerState.update { state ->
        state?.copy(checklist = state.checklist + DraftChecklistItem(nextDraftKey++, text = "", isDone = false))
    }

    fun updateChecklistRow(localKey: Long, text: String) = _composerState.update { state ->
        state?.copy(checklist = state.checklist.map { if (it.localKey == localKey) it.copy(text = text) else it })
    }

    fun toggleChecklistRow(localKey: Long) = _composerState.update { state ->
        state?.copy(checklist = state.checklist.map { if (it.localKey == localKey) it.copy(isDone = !it.isDone) else it })
    }

    fun removeChecklistRow(localKey: Long) = _composerState.update { state ->
        state?.copy(checklist = state.checklist.filterNot { it.localKey == localKey })
    }

    fun saveComposer() {
        if (_isSavingComposer.value) return
        val state = _composerState.value ?: return
        val trimmedTitle = state.title.trim()
        val trimmedBody = state.body.trim()
        val validChecklist = state.checklist.map { it.text.trim() to it.isDone }.filter { it.first.isNotBlank() }
        val parsedAmount = if (state.type == EntryType.MONEY) {
            state.moneyAmountText.trim().replace(",", "").toDoubleOrNull()
        } else null

        if (state.type == EntryType.MONEY &&
            (parsedAmount == null || !parsedAmount.isFinite() || parsedAmount <= 0.0 || parsedAmount > 1_000_000_000.0)
        ) {
            _composerState.update { it?.copy(errorMessage = "Enter a valid amount for this money log.") }
            return
        }
        if (trimmedTitle.isEmpty() && trimmedBody.isEmpty() && validChecklist.isEmpty() &&
            parsedAmount == null && state.attachmentPath == null
        ) {
            _composerState.update { it?.copy(errorMessage = "Add a title, note, photo, or checklist item first.") }
            return
        }

        val fallbackTitle = when {
            trimmedTitle.isNotEmpty() -> trimmedTitle
            state.type == EntryType.MONEY && parsedAmount != null -> {
                val verb = if (state.moneyDirection == MoneyDirection.RECEIVED) "Received" else "Spent"
                "$verb ${DateUtils.formatCurrency(parsedAmount)}"
            }
            validChecklist.isNotEmpty() -> validChecklist.first().first
            state.attachmentPath != null -> "Photo ${state.type.label.lowercase()}"
            else -> trimmedBody.lineSequence().firstOrNull()?.take(48) ?: state.type.label
        }

        val reminderMillis = if (state.hasReminder) {
            DateUtils.combineLocalDateAndTime(state.reminderEpochDay, state.reminderHour, state.reminderMinute)
        } else null
        val isReminderFuture = reminderMillis != null && reminderMillis > System.currentTimeMillis()
        if (state.hasReminder && !isReminderFuture) {
            _composerState.update { it?.copy(errorMessage = "Pick a future date and time for your reminder.") }
            return
        }

        val entity = JournalEntryEntity(
            id = state.editingId,
            dateEpochDay = state.dateEpochDay,
            type = state.type,
            title = fallbackTitle,
            body = trimmedBody,
            moneyAmount = parsedAmount,
            moneyDirection = if (state.type == EntryType.MONEY) state.moneyDirection else null,
            moodEmoji = state.moodEmoji,
            categoryId = state.categoryId,
            isCompleted = state.isCompleted,
            reminderAtMillis = reminderMillis,
            isReminderActive = isReminderFuture,
            recurrence = if (isReminderFuture) state.recurrence else RecurrenceRule.NONE,
            attachmentPath = state.attachmentPath,
            createdAtMillis = state.createdAtMillis
        )

        val message = when {
            state.editingId > 0L -> "Entry updated"
            isReminderFuture -> "Saved with reminder for ${DateUtils.formatDateTime(reminderMillis)}"
            else -> "${state.type.label} saved to ${DateUtils.shortMonthDay(state.dateEpochDay)}"
        }

        _isSavingComposer.value = true
        viewModelScope.launch {
            runCatching { repository.saveEntry(entity, validChecklist) }
                .onSuccess {
                    cleanupAllTempAttachments(exceptPath = entity.attachmentPath)
                    _selectedDay.value = state.dateEpochDay
                    val ymd = DateUtils.epochDayToYmd(state.dateEpochDay)
                    _visibleMonth.value = MonthKey(ymd.year, ymd.month1Based)
                    _composerState.value = null
                    _isSavingComposer.value = false
                    _snackbarMessage.emit(SnackbarNotice(message))
                }
                .onFailure {
                    _isSavingComposer.value = false
                    _composerState.update { it?.copy(errorMessage = "Couldn't save entry. Please try again.") }
                    _snackbarMessage.emit(SnackbarNotice("Couldn't save entry. Please try again."))
                }
        }
    }

    fun deleteEntry(entryId: Long) {
        cleanupAllTempAttachments()
        _composerState.value = null
        viewModelScope.launch {
            runCatching { repository.deleteEntry(entryId) }
                .onSuccess { deleted ->
                    lastDeletedEntry = deleted
                    _snackbarMessage.emit(
                        SnackbarNotice(
                            message = "Entry deleted",
                            actionLabel = if (deleted != null) "Undo" else null,
                            isUndoDelete = deleted != null
                        )
                    )
                }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't delete entry. Please try again.")) }
        }
    }

    fun undoLastDelete() {
        val snapshot = lastDeletedEntry ?: return
        lastDeletedEntry = null
        viewModelScope.launch {
            runCatching { repository.restoreEntry(snapshot) }
                .onSuccess {
                    selectDay(snapshot.entry.dateEpochDay)
                    _snackbarMessage.emit(SnackbarNotice("Entry restored"))
                }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't restore entry.")) }
        }
    }

    fun toggleChecklistItem(itemId: Long, isDone: Boolean) {
        viewModelScope.launch {
            runCatching { repository.toggleChecklistItem(itemId, isDone) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update checklist item.")) }
        }
    }

    fun toggleTaskCompleted(entryId: Long, isCompleted: Boolean) {
        viewModelScope.launch {
            runCatching { repository.toggleEntryCompleted(entryId, isCompleted) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update task status.")) }
        }
    }

    fun createCustomCategory(name: String, colorHex: Long) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val id = repository.addCategory(trimmed, colorHex)
                if (id > 0L) {
                    _composerState.update { it?.copy(categoryId = id) }
                    _snackbarMessage.emit(SnackbarNotice("Tag \"$trimmed\" ready"))
                }
            }.onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't create tag.")) }
        }
    }

    fun exportBackupJson(writeOutput: (String) -> Unit) {
        if (_isBackupBusy.value) return
        val prefs = appPreferences.value
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                val json = withContext(Dispatchers.IO) {
                    repository.exportJsonBackup(prefs.themeId, prefs.weekStartsOnMonday, prefs.hapticsEnabled)
                }
                withContext(Dispatchers.IO) { writeOutput(json) }
            }.onSuccess { _snackbarMessage.emit(SnackbarNotice("Backup saved")) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't export backup.")) }
            _isBackupBusy.value = false
        }
    }

    fun exportCsv(writeOutput: (String) -> Unit) {
        if (_isBackupBusy.value) return
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                val csv = withContext(Dispatchers.IO) { repository.exportCsv() }
                withContext(Dispatchers.IO) { writeOutput(csv) }
            }.onSuccess { _snackbarMessage.emit(SnackbarNotice("CSV exported")) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't export CSV.")) }
            _isBackupBusy.value = false
        }
    }

    fun exportZipBackup(openOutput: () -> java.io.OutputStream) {
        if (_isBackupBusy.value) return
        val prefs = appPreferences.value
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    openOutput().use { out ->
                        repository.exportZipBackup(out, prefs.themeId, prefs.weekStartsOnMonday, prefs.hapticsEnabled)
                    }
                }
            }.onSuccess { _snackbarMessage.emit(SnackbarNotice("Full backup saved (with photos)")) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't export full backup.")) }
            _isBackupBusy.value = false
        }
    }

    fun exportEncryptedZipBackup(passphrase: String, openOutput: () -> java.io.OutputStream) {
        if (_isBackupBusy.value) return
        val prefs = appPreferences.value
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    openOutput().use { out ->
                        repository.exportEncryptedZipBackup(
                            outputStream = out,
                            passphrase = passphrase,
                            themeId = prefs.themeId,
                            weekStartsOnMonday = prefs.weekStartsOnMonday,
                            hapticsEnabled = prefs.hapticsEnabled
                        )
                    }
                }
            }.onSuccess { _snackbarMessage.emit(SnackbarNotice("Encrypted backup saved (with photos)")) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't export encrypted backup.")) }
            _isBackupBusy.value = false
        }
    }

    fun importEncryptedZipBackup(passphrase: String, openInput: () -> java.io.InputStream) {
        if (_isBackupBusy.value) return
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                val (summary, prefs) = withContext(Dispatchers.IO) {
                    openInput().use { input -> repository.importEncryptedZipBackup(input, passphrase) }
                }
                prefs.themeId?.let { themePreferences.setThemeId(it) }
                prefs.weekStartsOnMonday?.let { themePreferences.setWeekStartsOnMonday(it) }
                prefs.hapticsEnabled?.let { themePreferences.setHapticsEnabled(it) }
                summary
            }.onSuccess { summary ->
                val text = if (summary.skippedDuplicates > 0) {
                    "Restored ${summary.importedEntries} (${summary.skippedDuplicates} skipped)"
                } else {
                    "Restored ${summary.importedEntries} ${if (summary.importedEntries == 1) "entry" else "entries"}"
                }
                _snackbarMessage.emit(SnackbarNotice(text))
            }.onFailure {
                _snackbarMessage.emit(SnackbarNotice("Incorrect passphrase or corrupted backup."))
            }
            _isBackupBusy.value = false
        }
    }

    fun importZipBackup(openInput: () -> java.io.InputStream) {
        if (_isBackupBusy.value) return
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                val (summary, prefs) = withContext(Dispatchers.IO) {
                    openInput().use { input -> repository.importZipBackup(input) }
                }
                prefs.themeId?.let { themePreferences.setThemeId(it) }
                prefs.weekStartsOnMonday?.let { themePreferences.setWeekStartsOnMonday(it) }
                prefs.hapticsEnabled?.let { themePreferences.setHapticsEnabled(it) }
                summary
            }.onSuccess { summary ->
                val text = if (summary.skippedDuplicates > 0) {
                    "Restored ${summary.importedEntries} (${summary.skippedDuplicates} skipped)"
                } else {
                    "Restored ${summary.importedEntries} ${if (summary.importedEntries == 1) "entry" else "entries"}"
                }
                _snackbarMessage.emit(SnackbarNotice(text))
            }.onFailure { _snackbarMessage.emit(SnackbarNotice("Invalid or unreadable ZIP backup.")) }
            _isBackupBusy.value = false
        }
    }

    fun importBackupJson(readInput: () -> String) {
        if (_isBackupBusy.value) return
        _isBackupBusy.value = true
        viewModelScope.launch {
            runCatching {
                val raw = withContext(Dispatchers.IO) { readInput() }
                val (summary, prefs) = withContext(Dispatchers.IO) { repository.importJsonBackup(raw) }
                prefs.themeId?.let { themePreferences.setThemeId(it) }
                prefs.weekStartsOnMonday?.let { themePreferences.setWeekStartsOnMonday(it) }
                prefs.hapticsEnabled?.let { themePreferences.setHapticsEnabled(it) }
                summary
            }.onSuccess { summary ->
                val text = if (summary.skippedDuplicates > 0) {
                    "Restored ${summary.importedEntries} (${summary.skippedDuplicates} skipped)"
                } else {
                    "Restored ${summary.importedEntries} ${if (summary.importedEntries == 1) "entry" else "entries"}"
                }
                _snackbarMessage.emit(SnackbarNotice(text))
            }.onFailure { _snackbarMessage.emit(SnackbarNotice("Invalid or unreadable backup file.")) }
            _isBackupBusy.value = false
        }
    }

    fun unlockWithPin(pin: String, onResult: (Boolean) -> Unit) {
        val sec = securityPreferences ?: run { onResult(true); return }
        if (isVerifyingPin) return
        isVerifyingPin = true
        viewModelScope.launch {
            try {
                val ok = runCatching { sec.verifyPin(pin) }.getOrDefault(false)
                if (ok) _isUnlocked.value = true
                onResult(ok)
            } finally {
                isVerifyingPin = false
            }
        }
    }

    fun verifyPinOnly(pin: String, onResult: (Boolean) -> Unit) {
        val sec = securityPreferences ?: run { onResult(true); return }
        if (isVerifyingPin) return
        isVerifyingPin = true
        viewModelScope.launch {
            try {
                onResult(runCatching { sec.verifyPin(pin) }.getOrDefault(false))
            } finally {
                isVerifyingPin = false
            }
        }
    }

    fun setAppPin(pin: String) {
        val sec = securityPreferences ?: return
        viewModelScope.launch {
            runCatching { sec.setPin(pin) }
                .onSuccess {
                    _isUnlocked.value = true
                    _snackbarMessage.emit(SnackbarNotice("PIN lock enabled"))
                }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't save PIN lock.")) }
        }
    }

    fun disableAppPin() {
        val sec = securityPreferences ?: return
        viewModelScope.launch {
            runCatching { sec.disablePin() }
                .onSuccess {
                    _isUnlocked.value = true
                    _snackbarMessage.emit(SnackbarNotice("PIN lock turned off"))
                }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't turn off PIN lock.")) }
        }
    }

    fun unlockWithBiometric() {
        val state = securityState.value
        if (state.isPinEnabled && state.isBiometricEnabled) {
            _isUnlocked.value = true
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        val sec = securityPreferences ?: return
        viewModelScope.launch {
            runCatching { sec.setBiometricEnabled(enabled) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update biometric setting.")) }
        }
    }

    fun queueAppIcon(iconId: String, displayName: String) {
        viewModelScope.launch {
            runCatching { themePreferences.setPendingAppIconId(iconId) }
                .onSuccess {
                    _snackbarMessage.emit(SnackbarNotice("Icon will switch to $displayName when you leave Chronicle"))
                }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Could not queue app icon change.")) }
        }
    }

    fun cancelPendingAppIcon() {
        viewModelScope.launch {
            runCatching { themePreferences.setPendingAppIconId(null) }
                .onSuccess { _snackbarMessage.emit(SnackbarNotice("Pending icon change cancelled")) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Could not cancel pending icon change.")) }
        }
    }

    fun commitPendingAppIcon(iconId: String) {
        viewModelScope.launch {
            runCatching { themePreferences.commitAppIconId(iconId) }
        }
    }

    fun setAppIcon(iconId: String, displayName: String, applied: Boolean) {
        viewModelScope.launch {
            runCatching {
                if (applied) {
                    themePreferences.setAppIconId(iconId)
                    _snackbarMessage.emit(SnackbarNotice("App icon set to $displayName"))
                } else {
                    _snackbarMessage.emit(SnackbarNotice("Could not change app icon on this device."))
                }
            }
        }
    }

    fun lockNowIfEnabled() {
        if (securityState.value.isPinEnabled) _isUnlocked.value = false
    }

    fun selectTemplate(template: ThemeTemplate) {
        viewModelScope.launch {
            runCatching { themePreferences.setThemeId(template.id) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't save theme.")) }
        }
    }

    fun setFollowSystemTheme(follow: Boolean) {
        viewModelScope.launch {
            runCatching { themePreferences.setFollowSystemTheme(follow) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update theme preference.")) }
        }
    }

    fun setWeekStartsOnMonday(monday: Boolean) {
        viewModelScope.launch {
            runCatching { themePreferences.setWeekStartsOnMonday(monday) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update week setting.")) }
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            runCatching { themePreferences.setHapticsEnabled(enabled) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update haptics setting.")) }
        }
    }

    fun setHideScreenPreview(hide: Boolean) {
        viewModelScope.launch {
            runCatching { themePreferences.setHideScreenPreview(hide) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update privacy setting.")) }
        }
    }

    fun setShowTagEmojis(show: Boolean) {
        viewModelScope.launch {
            runCatching { themePreferences.setShowTagEmojis(show) }
                .onFailure { _snackbarMessage.emit(SnackbarNotice("Couldn't update tag emoji setting.")) }
        }
    }

    class Factory(
        private val repository: EntryRepository,
        private val themePreferences: ThemePreferences,
        private val securityPreferences: SecurityPreferences? = null,
        private val initialPreferences: AppPreferences = AppPreferences()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChronicleViewModel(
                repository,
                themePreferences,
                securityPreferences,
                initialPreferences
            ) as T
        }
    }
}
