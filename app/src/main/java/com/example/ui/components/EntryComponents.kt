package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.AttachmentStore
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.data.model.RecurrenceRule
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun EntryType.glyphColor(): Color {
    val glyphs = ChronicleTheme.style.glyphs
    return when (this) {
        EntryType.NOTE -> glyphs.note
        EntryType.TASK -> glyphs.task
        EntryType.MEMORY -> glyphs.memory
        EntryType.MONEY -> glyphs.moneyIn
    }
}

fun EntryType.glyphIcon(filled: Boolean = true): ImageVector = when (this) {
    EntryType.NOTE -> if (filled) Icons.Rounded.Description else Icons.Outlined.Description
    EntryType.TASK -> if (filled) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle
    EntryType.MEMORY -> if (filled) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder
    EntryType.MONEY -> if (filled) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
}

/**
 * Flat, borderless entry row with accessible 48dp touch targets and WCAG AA contrast.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChronicleEntryRow(
    item: JournalEntryWithDetails,
    onClick: () -> Unit,
    onToggleChecklistItem: (Long, Boolean) -> Unit,
    onToggleTaskComplete: (Long, Boolean) -> Unit,
    showDateBadge: Boolean = false,
    onDateClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val entry = item.entry
    val style = ChronicleTheme.style
    val accent = when (entry.type) {
        EntryType.MONEY -> if (entry.moneyDirection == MoneyDirection.SPENT) {
            style.glyphs.moneyOut
        } else {
            style.glyphs.moneyIn
        }
        else -> entry.type.glyphColor()
    }
    val dateText = remember(entry.dateEpochDay) { DateUtils.shortMonthDay(entry.dateEpochDay) }
    val reminderText = remember(entry.reminderAtMillis) {
        entry.reminderAtMillis?.let { DateUtils.formatDateTime(it) }
    }
    val sortedChecklist = remember(item.checklist) { item.sortedChecklist }
    val completedCount = remember(sortedChecklist) { sortedChecklist.count { it.isDone } }
    val isStandaloneTask = entry.type == EntryType.TASK && sortedChecklist.isEmpty()
    val hasCategory = item.category != null
    val hasReminder = entry.isReminderActive && reminderText != null
    val showMoneyDate = showDateBadge && entry.type == EntryType.MONEY
    val showMetaRow = hasCategory || hasReminder || showMoneyDate || entry.type != EntryType.NOTE

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .testTag("entry_card_${entry.id}"),
        verticalAlignment = Alignment.Top
    ) {
        if (isStandaloneTask) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable { onToggleTaskComplete(entry.id, !entry.isCompleted) }
                    .testTag("task_toggle_${entry.id}"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.isCompleted) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                    contentDescription = stringResource(
                        if (entry.isCompleted) R.string.cd_task_mark_incomplete else R.string.cd_task_mark_done
                    ),
                    tint = if (entry.isCompleted) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .padding(top = 6.dp),
                contentAlignment = Alignment.TopCenter
            ) {
                if (!entry.moodEmoji.isNullOrBlank()) {
                    Text(
                        text = entry.moodEmoji,
                        style = MaterialTheme.typography.titleMedium
                    )
                } else {
                    Icon(
                        imageVector = entry.type.glyphIcon(filled = false),
                        contentDescription = if (showMetaRow) null else entry.type.label,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (item.allTasksCompleted) TextDecoration.LineThrough else TextDecoration.None
                    ),
                    color = if (item.allTasksCompleted) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (entry.type == EntryType.MONEY && entry.moneyAmount != null) {
                    val sign = if (entry.moneyDirection == MoneyDirection.SPENT) "−" else "+"
                    Text(
                        text = "$sign${DateUtils.formatCurrency(entry.moneyAmount)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                } else if (showDateBadge) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (onDateClick != null) {
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(onClick = onDateClick)
                                } else Modifier
                            )
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dateText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (entry.body.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = entry.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (sortedChecklist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Column {
                    sortedChecklist.take(3).forEach { check ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleChecklistItem(check.id, !check.isDone) }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (check.isDone) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                contentDescription = stringResource(
                                    if (check.isDone) R.string.cd_item_completed else R.string.cd_item_incomplete
                                ),
                                tint = if (check.isDone) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = check.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    textDecoration = if (check.isDone) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (check.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (sortedChecklist.size > 3) {
                        Text(
                            text = "$completedCount/${sortedChecklist.size} completed",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 32.dp, top = 2.dp)
                        )
                    }
                }
            }

            if (showMetaRow) {
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.type.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                    if (item.category != null) {
                        val dotColor = if (ChronicleTheme.template.id == "OFFICE") {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else Color(item.category.colorHex)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Text(
                                text = item.category.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (hasReminder) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = stringResource(R.string.cd_reminder),
                                tint = style.glyphs.reminder,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = reminderText,
                                style = MaterialTheme.typography.labelSmall,
                                color = style.glyphs.reminder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (entry.recurrence != RecurrenceRule.NONE) {
                                Icon(
                                    imageVector = Icons.Rounded.Repeat,
                                    contentDescription = entry.recurrence.label,
                                    tint = style.glyphs.reminder,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                    if (showMoneyDate) {
                        Box(
                            modifier = Modifier
                                .then(
                                    if (onDateClick != null) {
                                        Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable(onClick = onDateClick)
                                    } else Modifier
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dateText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }

        val attachmentPath = entry.attachmentPath
        if (!attachmentPath.isNullOrBlank()) {
            val cachedInitial = remember(attachmentPath) {
                AttachmentStore.getCachedThumbnail(attachmentPath, reqSizePx = 160)
            }
            val thumb by produceState<Bitmap?>(initialValue = cachedInitial, attachmentPath) {
                if (value == null) {
                    value = withContext(Dispatchers.IO) {
                        AttachmentStore.loadThumbnail(attachmentPath, reqSizePx = 160)
                    }
                }
            }
            val loadedThumb = thumb
            if (loadedThumb != null) {
                Spacer(modifier = Modifier.width(10.dp))
                Image(
                    bitmap = loadedThumb.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_entry_photo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }
    }
}
