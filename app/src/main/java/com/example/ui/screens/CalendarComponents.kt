package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DayGlyphSummary
import com.example.data.model.EntryType
import com.example.ui.MonthKey
import com.example.ui.components.glyphColor
import com.example.ui.components.glyphIcon
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils

@Composable
internal fun MinimalCalendarHeader(
    visibleMonth: MonthKey,
    showTodayButton: Boolean,
    onOpenPicker: () -> Unit,
    onToday: () -> Unit
) {
    val label = remember(visibleMonth) {
        DateUtils.monthYearLabel(visibleMonth.year, visibleMonth.month1Based)
    }
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = ripple(),
                    role = Role.Button,
                    onClick = onOpenPicker
                )
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("month_year_picker_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(R.string.calendar_choose_month_year),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (showTodayButton) {
            TextButton(
                onClick = onToday,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("today_button")
            ) {
                Text(
                    text = stringResource(R.string.action_today),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
internal fun MonthGridPage(
    cells: List<Long?>,
    selectedDay: Long,
    today: Long,
    glyphSummaries: Map<Long, DayGlyphSummary>,
    onSelectDay: (Long) -> Unit
) {
    val rows = remember(cells) { cells.chunked(7) }
    Column(modifier = Modifier.fillMaxSize()) {
        rows.forEach { week ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                week.forEach { epochDay ->
                    if (epochDay == null) {
                        Box(modifier = Modifier.weight(1f).fillMaxHeight())
                    } else {
                        FlatCalendarDayCell(
                            epochDay = epochDay,
                            isSelected = epochDay == selectedDay,
                            isToday = epochDay == today,
                            summary = glyphSummaries[epochDay],
                            onClick = { onSelectDay(epochDay) },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Flat GPU-drawn day cell with ripple/focus indication and merged TalkBack semantics.
 */
@Composable
internal fun FlatCalendarDayCell(
    epochDay: Long,
    isSelected: Boolean,
    isToday: Boolean,
    summary: DayGlyphSummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dayNumber = remember(epochDay) { DateUtils.epochDayToYmd(epochDay).day.toString() }
    val todayLabel = stringResource(R.string.calendar_state_today)
    val activeReminderLabel = stringResource(R.string.calendar_active_reminder_cd)
    val fullDateDesc = remember(epochDay, isToday, summary, activeReminderLabel) {
        buildString {
            append(DateUtils.fullDateLabel(epochDay))
            val count = summary?.totalCount ?: 0
            if (count > 0) {
                append(", $count ${if (count == 1) "entry" else "entries"}")
                val typeNames = summary?.typesPresent?.joinToString(", ") { it.label }.orEmpty()
                if (typeNames.isNotEmpty()) append(" ($typeNames)")
            }
            if (summary?.hasActiveReminder == true) append(", $activeReminderLabel")
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val background = MaterialTheme.colorScheme.background
    val onSurface = MaterialTheme.colorScheme.onSurface
    val reminderColor = ChronicleTheme.style.glyphs.reminder
    val hasReminder = summary?.hasActiveReminder == true
    val interactionSource = remember { MutableInteractionSource() }

    val textColor = when {
        isSelected -> onPrimary
        isToday -> primary
        else -> onSurface
    }

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .drawBehind {
                val circleR = (size.minDimension * 0.42f).coerceAtMost(19.dp.toPx())
                val centerY = size.height * 0.44f
                val center = Offset(size.width / 2f, centerY)
                if (isSelected) {
                    drawCircle(color = primary, radius = circleR, center = center)
                } else if (isToday) {
                    drawCircle(
                        color = primary,
                        radius = circleR,
                        center = center,
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
                if (hasReminder) {
                    // Outer ring + inner dot gives a distinct marker silhouette even without color.
                    val badgeCenter = Offset(size.width / 2f + circleR * 0.80f, centerY - circleR * 0.80f)
                    drawCircle(
                        color = if (isSelected) primary else background,
                        radius = 3.8.dp.toPx(),
                        center = badgeCenter
                    )
                    drawCircle(
                        color = if (isSelected) onPrimary else reminderColor,
                        radius = 2.6.dp.toPx(),
                        center = badgeCenter
                    )
                }
            }
            .semantics(mergeDescendants = true) {
                contentDescription = fullDateDesc
                selected = isSelected
                if (isToday) stateDescription = todayLabel
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                role = Role.Button,
                onClick = onClick
            )
            .testTag("calendar_day_$epochDay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dayNumber,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected || isToday || (summary?.totalCount ?: 0) > 0) {
                        FontWeight.SemiBold
                    } else {
                        FontWeight.Normal
                    }
                ),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(4.dp))

            Box(
                modifier = Modifier.height(10.dp),
                contentAlignment = Alignment.Center
            ) {
                if (summary != null && summary.typesPresent.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        summary.typesPresent.take(3).forEach { type ->
                            Icon(
                                imageVector = type.glyphIcon(filled = true),
                                contentDescription = null,
                                tint = if (isSelected) onPrimary.copy(alpha = 0.9f) else type.glyphColor(),
                                modifier = Modifier.size(9.dp)
                            )
                        }
                        if (summary.typesPresent.size > 3 || summary.totalCount > 3) {
                            Box(
                                modifier = Modifier
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(if (isSelected) onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DayAgendaHeader(
    selectedDay: Long,
    entryCount: Int,
    onAddClick: () -> Unit
) {
    val label = remember(selectedDay) { DateUtils.fullDateLabel(selectedDay) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (entryCount > 0) {
            Text(
                text = "$entryCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 6.dp)
            )
        }
        TextButton(
            onClick = onAddClick,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("empty_day_add_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(stringResource(R.string.action_new), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
internal fun DayEmptyPrompt(
    selectedDay: Long,
    onAddNote: () -> Unit,
    onAddTask: () -> Unit,
    onAddMemory: () -> Unit,
    onAddMoney: () -> Unit
) {
    val dayShort = remember(selectedDay) { DateUtils.shortMonthDay(selectedDay) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.calendar_empty_prompt, dayShort),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GhostActionItem(EntryType.NOTE, onAddNote, Modifier.weight(1f))
            GhostActionItem(EntryType.TASK, onAddTask, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GhostActionItem(EntryType.MEMORY, onAddMemory, Modifier.weight(1f))
            GhostActionItem(EntryType.MONEY, onAddMoney, Modifier.weight(1f))
        }
    }
}

@Composable
internal fun GhostActionItem(
    type: EntryType,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = type.glyphColor()
    val shape = RoundedCornerShape(ChronicleTheme.style.chipCorner.coerceAtMost(12.dp))
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("quick_add_${type.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = type.glyphIcon(filled = false),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = type.label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
