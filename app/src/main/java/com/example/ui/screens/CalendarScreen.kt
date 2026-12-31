package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.data.model.DayGlyphSummary
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.ui.MonthKey
import com.example.ui.components.ChronicleEntryRow
import com.example.ui.components.MonthYearPickerDialog
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private const val TOTAL_PAGER_MONTHS = 2400
private const val CENTER_PAGE = 1200

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CalendarScreen(
    visibleMonth: MonthKey,
    selectedDay: Long,
    weekStartsOnMonday: Boolean,
    hapticsEnabled: Boolean,
    monthEntryCount: Int,
    monthMoneyTotals: Pair<Double, Double> = 0.0 to 0.0,
    onThisDayEntries: List<JournalEntryWithDetails> = emptyList(),
    glyphSummaries: Map<Long, DayGlyphSummary>,
    selectedDayEntries: List<JournalEntryWithDetails>,
    isLoaded: Boolean = true,
    loadError: String? = null,
    onRetry: () -> Unit = {},
    onSetVisibleMonth: (MonthKey) -> Unit,
    onSelectDay: (Long) -> Unit,
    onJumpToToday: () -> Unit,
    onQuickAdd: (EntryType) -> Unit,
    onEditEntry: (JournalEntryWithDetails) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onToggleTaskComplete: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val fontScale = LocalDensity.current.fontScale
    val pagerHeight = (288f * fontScale.coerceIn(1f, 1.8f)).dp

    var today by remember { mutableLongStateOf(DateUtils.todayEpochDay()) }
    LifecycleResumeEffect(Unit) {
        val current = DateUtils.todayEpochDay()
        if (current != today) today = current
        onPauseOrDispose { }
    }
    val todayYmd = remember(today) { DateUtils.epochDayToYmd(today) }
    val anchorMonth = remember { MonthKey(todayYmd.year, todayYmd.month1Based) }
    var showMonthYearPicker by remember { mutableStateOf(false) }

    fun monthForPage(page: Int): MonthKey {
        val delta = page - CENTER_PAGE
        val (y, m) = DateUtils.shiftMonth(anchorMonth.year, anchorMonth.month1Based, delta)
        return MonthKey(y, m)
    }

    fun pageForMonth(month: MonthKey): Int {
        val delta = (month.year - anchorMonth.year) * 12 + (month.month1Based - anchorMonth.month1Based)
        return (CENTER_PAGE + delta).coerceIn(0, TOTAL_PAGER_MONTHS - 1)
    }

    val pagerState = rememberPagerState(
        initialPage = pageForMonth(visibleMonth),
        pageCount = { TOTAL_PAGER_MONTHS }
    )
    val latestVisibleMonth by rememberUpdatedState(visibleMonth)

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val targetMonth = monthForPage(page)
                if (targetMonth != latestVisibleMonth) {
                    onSetVisibleMonth(targetMonth)
                }
            }
    }

    LaunchedEffect(visibleMonth) {
        val desired = pageForMonth(visibleMonth)
        if (desired != pagerState.currentPage &&
            !pagerState.isScrollInProgress &&
            desired != pagerState.targetPage
        ) {
            pagerState.scrollToPage(desired)
        }
    }

    if (showMonthYearPicker) {
        MonthYearPickerDialog(
            initialMonth = visibleMonth,
            currentYear = todayYmd.year,
            currentMonth1Based = todayYmd.month1Based,
            onSelect = { picked ->
                showMonthYearPicker = false
                onSetVisibleMonth(picked)
                val targetPage = pageForMonth(picked)
                scope.launch { pagerState.scrollToPage(targetPage) }
            },
            onJumpToToday = {
                showMonthYearPicker = false
                onJumpToToday()
                val currentToday = DateUtils.epochDayToYmd(DateUtils.todayEpochDay())
                val targetPage = pageForMonth(MonthKey(currentToday.year, currentToday.month1Based))
                scope.launch { pagerState.scrollToPage(targetPage) }
            },
            onDismiss = { showMonthYearPicker = false }
        )
    }

    val isCurrentMonth = visibleMonth.year == todayYmd.year && visibleMonth.month1Based == todayYmd.month1Based

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 700.dp

        val headerBlock: @Composable () -> Unit = {
            MinimalCalendarHeader(
                visibleMonth = visibleMonth,
                showTodayButton = !isCurrentMonth || selectedDay != today,
                onOpenPicker = { showMonthYearPicker = true },
                onToday = {
                    onJumpToToday()
                    val currentToday = DateUtils.epochDayToYmd(DateUtils.todayEpochDay())
                    val targetPage = pageForMonth(MonthKey(currentToday.year, currentToday.month1Based))
                    scope.launch { pagerState.scrollToPage(targetPage) }
                }
            )
        }

        val mon = stringResource(R.string.weekday_mon)
        val tue = stringResource(R.string.weekday_tue)
        val wed = stringResource(R.string.weekday_wed)
        val thu = stringResource(R.string.weekday_thu)
        val fri = stringResource(R.string.weekday_fri)
        val sat = stringResource(R.string.weekday_sat)
        val sun = stringResource(R.string.weekday_sun)
        val weekdayHeaders = remember(weekStartsOnMonday, mon, tue, wed, thu, fri, sat, sun) {
            if (weekStartsOnMonday) {
                listOf("M" to mon, "T" to tue, "W" to wed, "T" to thu, "F" to fri, "S" to sat, "S" to sun)
            } else {
                listOf("S" to sun, "M" to mon, "T" to tue, "W" to wed, "T" to thu, "F" to fri, "S" to sat)
            }
        }

        val pagerBlock: @Composable () -> Unit = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    weekdayHeaders.forEach { (shortLabel, fullLabel) ->
                        Text(
                            text = shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = fullLabel }
                        )
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        snapPositionalThreshold = 0.25f
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pagerHeight)
                        .padding(horizontal = 8.dp)
                ) { page ->
                    val pageMonth = remember(page) { monthForPage(page) }
                    val cells = remember(pageMonth, weekStartsOnMonday) {
                        DateUtils.buildMonthGrid(pageMonth.year, pageMonth.month1Based, weekStartsOnMonday)
                    }
                    val pageGlyphs = remember(glyphSummaries, pageMonth) {
                        val start = DateUtils.ymdToEpochDay(pageMonth.year, pageMonth.month1Based, 1)
                        val end = DateUtils.ymdToEpochDay(
                            pageMonth.year,
                            pageMonth.month1Based,
                            DateUtils.daysInMonth(pageMonth.year, pageMonth.month1Based)
                        )
                        glyphSummaries.filterKeys { it in start..end }
                    }
                    MonthGridPage(
                        cells = cells,
                        selectedDay = selectedDay,
                        today = today,
                        glyphSummaries = pageGlyphs,
                        onSelectDay = { day ->
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectDay(day)
                        }
                    )
                }
            }
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 6.dp)
                ) {
                    headerBlock()
                    Spacer(modifier = Modifier.height(8.dp))
                    pagerBlock()
                }
                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                DayAgendaPane(
                    selectedDay = selectedDay,
                    entries = selectedDayEntries,
                    monthEntryCount = monthEntryCount,
                    monthMoneyTotals = monthMoneyTotals,
                    onThisDayEntries = if (selectedDay == today) onThisDayEntries else emptyList(),
                    isLoaded = isLoaded,
                    loadError = loadError,
                    onRetry = onRetry,
                    onQuickAdd = onQuickAdd,
                    onSelectDay = onSelectDay,
                    onEditEntry = onEditEntry,
                    onToggleChecklistItem = onToggleChecklistItem,
                    onToggleTaskComplete = onToggleTaskComplete,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                item(key = "cal_header") {
                    Box(modifier = Modifier.padding(top = 4.dp)) { headerBlock() }
                }
                item(key = "cal_pager") { pagerBlock() }
                item(key = "divider") {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                }
                item(key = "agenda_header") {
                    DayAgendaHeader(
                        selectedDay = selectedDay,
                        entryCount = selectedDayEntries.size,
                        onAddClick = { onQuickAdd(EntryType.NOTE) }
                    )
                }
                when {
                    loadError != null -> {
                        item(key = "error_state") {
                            AgendaErrorState(message = loadError, onRetry = onRetry)
                        }
                    }
                    !isLoaded -> Unit
                    selectedDayEntries.isEmpty() -> {
                        item(key = "empty_prompt") {
                            DayEmptyPrompt(
                                selectedDay = selectedDay,
                                onAddNote = { onQuickAdd(EntryType.NOTE) },
                                onAddTask = { onQuickAdd(EntryType.TASK) },
                                onAddMemory = { onQuickAdd(EntryType.MEMORY) },
                                onAddMoney = { onQuickAdd(EntryType.MONEY) }
                            )
                        }
                    }
                    else -> {
                        itemsIndexed(
                            items = selectedDayEntries,
                            key = { _, item -> item.entry.id },
                            contentType = { _, item -> item.entry.type }
                        ) { _, item ->
                            Column(modifier = Modifier.animateItem()) {
                                ChronicleEntryRow(
                                    item = item,
                                    onClick = { onEditEntry(item) },
                                    onToggleChecklistItem = onToggleChecklistItem,
                                    onToggleTaskComplete = onToggleTaskComplete,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.padding(horizontal = 16.dp)
                                )
                            }
                        }
                    }
                }
                if (selectedDay == today && onThisDayEntries.isNotEmpty()) {
                    item(key = "on_this_day_header") {
                        Text(
                            text = stringResource(R.string.calendar_on_this_day),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 4.dp)
                        )
                    }
                    itemsIndexed(
                        items = onThisDayEntries,
                        key = { _, item -> "otd_${item.entry.id}" },
                        contentType = { _, item -> item.entry.type }
                    ) { _, item ->
                        Column(modifier = Modifier.animateItem()) {
                            ChronicleEntryRow(
                                item = item,
                                onClick = { onEditEntry(item) },
                                onToggleChecklistItem = onToggleChecklistItem,
                                onToggleTaskComplete = onToggleTaskComplete,
                                showDateBadge = true,
                                onDateClick = { onSelectDay(item.entry.dateEpochDay) },
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
                if (monthEntryCount > 0) {
                    item(key = "month_footer") {
                        MonthSummaryFooter(monthEntryCount, monthMoneyTotals)
                    }
                }
            }
        }
    }
}

@Composable
private fun DayAgendaPane(
    selectedDay: Long,
    entries: List<JournalEntryWithDetails>,
    monthEntryCount: Int,
    monthMoneyTotals: Pair<Double, Double>,
    onThisDayEntries: List<JournalEntryWithDetails>,
    isLoaded: Boolean,
    loadError: String?,
    onRetry: () -> Unit,
    onQuickAdd: (EntryType) -> Unit,
    onSelectDay: (Long) -> Unit,
    onEditEntry: (JournalEntryWithDetails) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onToggleTaskComplete: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        item(key = "pane_header") {
            DayAgendaHeader(
                selectedDay = selectedDay,
                entryCount = entries.size,
                onAddClick = { onQuickAdd(EntryType.NOTE) }
            )
        }
        when {
            loadError != null -> {
                item(key = "pane_error") {
                    AgendaErrorState(message = loadError, onRetry = onRetry)
                }
            }
            !isLoaded -> Unit
            entries.isEmpty() -> {
                item(key = "pane_empty") {
                    DayEmptyPrompt(
                        selectedDay = selectedDay,
                        onAddNote = { onQuickAdd(EntryType.NOTE) },
                        onAddTask = { onQuickAdd(EntryType.TASK) },
                        onAddMemory = { onQuickAdd(EntryType.MEMORY) },
                        onAddMoney = { onQuickAdd(EntryType.MONEY) }
                    )
                }
            }
            else -> {
                itemsIndexed(
                    items = entries,
                    key = { _, item -> item.entry.id },
                    contentType = { _, item -> item.entry.type }
                ) { _, item ->
                    Column(modifier = Modifier.animateItem()) {
                        ChronicleEntryRow(
                            item = item,
                            onClick = { onEditEntry(item) },
                            onToggleChecklistItem = onToggleChecklistItem,
                            onToggleTaskComplete = onToggleTaskComplete,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
        if (onThisDayEntries.isNotEmpty()) {
            item(key = "pane_otd_header") {
                Text(
                    text = stringResource(R.string.calendar_on_this_day),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 4.dp)
                )
            }
            itemsIndexed(
                items = onThisDayEntries,
                key = { _, item -> "pane_otd_${item.entry.id}" },
                contentType = { _, item -> item.entry.type }
            ) { _, item ->
                Column(modifier = Modifier.animateItem()) {
                    ChronicleEntryRow(
                        item = item,
                        onClick = { onEditEntry(item) },
                        onToggleChecklistItem = onToggleChecklistItem,
                        onToggleTaskComplete = onToggleTaskComplete,
                        showDateBadge = true,
                        onDateClick = { onSelectDay(item.entry.dateEpochDay) },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
        if (monthEntryCount > 0) {
            item(key = "month_footer") {
                MonthSummaryFooter(monthEntryCount, monthMoneyTotals)
            }
        }
    }
}

@Composable
private fun MonthSummaryFooter(
    monthEntryCount: Int,
    monthMoneyTotals: Pair<Double, Double>
) {
    val glyphs = ChronicleTheme.style.glyphs
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(
                if (monthEntryCount == 1) R.string.calendar_month_summary_one
                else R.string.calendar_month_summary_many,
                monthEntryCount
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (monthMoneyTotals.first > 0.0) {
            Text(
                text = "+${DateUtils.formatCurrency(monthMoneyTotals.first)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glyphs.moneyIn
            )
        }
        if (monthMoneyTotals.second > 0.0) {
            Text(
                text = "−${DateUtils.formatCurrency(monthMoneyTotals.second)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = glyphs.moneyOut
            )
        }
    }
}

@Composable
private fun AgendaErrorState(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = stringResource(R.string.error_load_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onRetry) {
            Text(stringResource(R.string.action_retry))
        }
    }
}
