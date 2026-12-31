package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.ui.TimelineFilterState
import com.example.ui.components.ChronicleEntryRow
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils

@Composable
fun TimelineScreen(
    entries: List<JournalEntryWithDetails>,
    filter: TimelineFilterState,
    isLoaded: Boolean = true,
    loadError: String? = null,
    hasMoreEntries: Boolean = false,
    moneySummaryOverride: Pair<Double, Double>? = null,
    onLoadMore: () -> Unit = {},
    onRetry: () -> Unit = {},
    onSelectType: (EntryType?) -> Unit,
    onToggleReminders: () -> Unit,
    onEditEntry: (JournalEntryWithDetails) -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onToggleTaskComplete: (Long, Boolean) -> Unit,
    onJumpToDate: (Long) -> Unit,
    onAddEntry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val grouped = remember(entries) {
        entries.groupBy { it.entry.dateEpochDay }
            .toSortedMap(compareByDescending { it })
    }
    val style = ChronicleTheme.style

    val moneySummary = moneySummaryOverride ?: remember(entries, filter.type) {
        if (filter.type == EntryType.MONEY) {
            val received = entries.filter { it.entry.moneyDirection != MoneyDirection.SPENT }
                .sumOf { it.entry.moneyAmount ?: 0.0 }
            val spent = entries.filter { it.entry.moneyDirection == MoneyDirection.SPENT }
                .sumOf { it.entry.moneyAmount ?: 0.0 }
            received to spent
        } else null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, top = 8.dp)
        ) {
            Text(
                text = stringResource(R.string.timeline_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filter.type == null && !filter.onlyReminders,
                        onClick = { onSelectType(null) },
                        label = { Text(stringResource(R.string.action_all)) },
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(style.chipCorner),
                        modifier = Modifier.testTag("timeline_filter_all")
                    )
                }
                items(EntryType.entries) { type ->
                    FilterChip(
                        selected = filter.type == type && !filter.onlyReminders,
                        onClick = { onSelectType(if (filter.type == type) null else type) },
                        label = { Text(type.label) },
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(style.chipCorner),
                        modifier = Modifier.testTag("timeline_filter_${type.name.lowercase()}")
                    )
                }
                item {
                    FilterChip(
                        selected = filter.onlyReminders,
                        onClick = onToggleReminders,
                        label = { Text(stringResource(R.string.action_alerts)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        border = null,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        shape = RoundedCornerShape(style.chipCorner),
                        modifier = Modifier.testTag("timeline_filter_reminders")
                    )
                }
            }

            if (moneySummary != null && (moneySummary.first > 0 || moneySummary.second > 0)) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${stringResource(R.string.composer_money_in)} +${DateUtils.formatCurrency(moneySummary.first)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = style.glyphs.moneyIn
                    )
                    Text(
                        text = "${stringResource(R.string.composer_money_out)} −${DateUtils.formatCurrency(moneySummary.second)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = style.glyphs.moneyOut
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

        when {
            loadError != null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.error_load_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = loadError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        TextButton(onClick = onRetry) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }

                    if (hasMoreEntries) {
                        item(key = "tl_load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("timeline_load_more_button")
                                ) {
                                    Text(stringResource(R.string.timeline_load_more))
                                }
                            }
                        }
                    }
                }
            }
            !isLoaded -> Box(modifier = Modifier.fillMaxSize())
            grouped.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = when {
                                filter.onlyReminders -> stringResource(R.string.timeline_empty_alerts)
                                filter.type != null -> stringResource(R.string.timeline_empty_type, filter.type.label.lowercase())
                                else -> stringResource(R.string.timeline_empty_all)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.timeline_empty_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = onAddEntry,
                            shape = RoundedCornerShape(style.chipCorner),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_add_entry))
                        }
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    grouped.forEach { (epochDay, dayItems) ->
                        item(key = "tl_h_$epochDay", contentType = "day_header") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 10.dp, top = 16.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Text(
                                    text = DateUtils.fullDateLabel(epochDay),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { onJumpToDate(epochDay) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.action_open_day),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        items(
                            items = dayItems,
                            key = { "tl_${it.entry.id}" },
                            contentType = { it.entry.type }
                        ) { item ->
                            Column(modifier = Modifier.animateItem()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                ) {
                                    // Subtle Chronicle journal date rail linking entries under the same day.
                                    Box(
                                        modifier = Modifier
                                            .padding(start = 19.dp)
                                            .width(1.5.dp)
                                            .fillMaxHeight()
                                            .background(MaterialTheme.colorScheme.outlineVariant)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        ChronicleEntryRow(
                                            item = item,
                                            onClick = { onEditEntry(item) },
                                            onToggleChecklistItem = onToggleChecklistItem,
                                            onToggleTaskComplete = onToggleTaskComplete,
                                            modifier = Modifier.padding(start = 4.dp, end = 12.dp)
                                        )
                                        HorizontalDivider(
                                            thickness = 0.5.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            modifier = Modifier.padding(start = 12.dp, end = 18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (hasMoreEntries) {
                        item(key = "tl_load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    onClick = onLoadMore,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("timeline_load_more_button")
                                ) {
                                    Text(stringResource(R.string.timeline_load_more))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
