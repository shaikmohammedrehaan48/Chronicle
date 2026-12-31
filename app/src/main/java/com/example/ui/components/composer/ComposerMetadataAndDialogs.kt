package com.example.ui.components.composer

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateFormat
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.media.AttachmentStore
import com.example.data.model.RecurrenceRule
import com.example.ui.EntryComposerState
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils
import com.example.util.TagEmojiMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class NotificationHintState {
    NONE,
    CAN_RETRY,
    RESTRICTED
}

private data class TagColorChoice(val hex: Long, val name: String)

private val PresetTagColors = listOf(
    TagColorChoice(0xFF7C5DFA, "Violet"),
    TagColorChoice(0xFFE86F51, "Coral"),
    TagColorChoice(0xFF1F9D6B, "Emerald"),
    TagColorChoice(0xFF2B6CB0, "Blue"),
    TagColorChoice(0xFF0E9AA7, "Teal"),
    TagColorChoice(0xFFD97706, "Amber"),
    TagColorChoice(0xFFDB2777, "Rose"),
    TagColorChoice(0xFF475569, "Slate")
)

@Composable
internal fun ComposerAttachmentCard(
    attachmentPath: String?,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit
) {
    val style = ChronicleTheme.style
    val shape = RoundedCornerShape(12.dp)

    if (attachmentPath.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .clickable(role = Role.Button, onClick = onPickPhoto)
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("composer_attach_photo_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AddPhotoAlternate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.composer_add_photo),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    } else {
        val cachedInitial = remember(attachmentPath) {
            AttachmentStore.getCachedThumbnail(attachmentPath, reqSizePx = 960)
        }
        val bitmap by produceState<Bitmap?>(initialValue = cachedInitial, attachmentPath) {
            if (value == null) {
                value = withContext(Dispatchers.IO) {
                    AttachmentStore.loadThumbnail(attachmentPath, reqSizePx = 960)
                }
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = stringResource(R.string.cd_attached_photo),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .clip(RoundedCornerShape(style.chipCorner.coerceAtMost(10.dp)))
                        .clickable(onClick = onPickPhoto)
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 112.dp)
                        .clip(RoundedCornerShape(style.chipCorner.coerceAtMost(10.dp)))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.composer_photo_missing),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onPickPhoto,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("composer_replace_photo_button")
                ) {
                    Text(stringResource(R.string.composer_change_photo))
                }
                TextButton(
                    onClick = onRemovePhoto,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("composer_remove_photo_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        stringResource(R.string.composer_remove_photo),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ComposerMetadataSection(
    context: Context,
    state: EntryComposerState,
    categories: List<CategoryEntity>,
    showTagEmojis: Boolean = true,
    notificationHintState: NotificationHintState = NotificationHintState.NONE,
    onSelectCategory: (Long?) -> Unit,
    onOpenNewCategory: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onRetryNotificationPermission: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onPickReminderDate: (Long) -> Unit,
    onPickReminderTime: (Int, Int) -> Unit,
    onSelectRecurrence: (RecurrenceRule) -> Unit
) {
    val style = ChronicleTheme.style
    val pickerErrorMsg = stringResource(R.string.composer_picker_error)
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = stringResource(R.string.composer_tags_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val isSelected = state.categoryId == cat.id
                    val dotColor = if (ChronicleTheme.template.id == "OFFICE") {
                        MaterialTheme.colorScheme.onSurface
                    } else Color(cat.colorHex)
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(style.chipCorner))
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.background
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                            .then(
                                if (isSelected) Modifier.border(1.5.dp, dotColor, RoundedCornerShape(style.chipCorner))
                                else Modifier
                            )
                            .toggleable(
                                value = isSelected,
                                role = Role.Checkbox,
                                onValueChange = { onSelectCategory(if (isSelected) null else cat.id) }
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("tag_chip_${cat.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (showTagEmojis) {
                            Text(
                                text = TagEmojiMapper.emojiFor(cat.name),
                                style = MaterialTheme.typography.labelMedium
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                        }
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(style.chipCorner))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(role = Role.Button, onClick = onOpenNewCategory)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = stringResource(R.string.composer_new_tag),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = state.hasReminder,
                        role = Role.Switch,
                        onValueChange = onToggleReminder
                    )
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (state.hasReminder) Icons.Rounded.NotificationsActive
                    else Icons.Rounded.NotificationsNone,
                    contentDescription = null,
                    tint = if (state.hasReminder) style.glyphs.reminder
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.composer_reminder_label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = state.hasReminder,
                    onCheckedChange = null,
                    modifier = Modifier.testTag("reminder_switch")
                )
            }

            when (notificationHintState) {
                NotificationHintState.CAN_RETRY -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.testTag("notification_retry_hint")
                    ) {
                        Text(
                            text = stringResource(R.string.composer_notification_retry_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = onRetryNotificationPermission,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.composer_notification_allow_action))
                        }
                    }
                }
                NotificationHintState.RESTRICTED -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.testTag("notification_restricted_hint")
                    ) {
                        Text(
                            text = stringResource(R.string.composer_notification_restricted_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = onOpenNotificationSettings,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.composer_notification_open_settings))
                        }
                    }
                }
                NotificationHintState.NONE -> Unit
            }

            if (state.hasReminder) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable(role = Role.Button) {
                                runCatching {
                                    val ymd = DateUtils.epochDayToYmd(state.reminderEpochDay)
                                    DatePickerDialog(
                                        context,
                                        { _, y, m, d -> onPickReminderDate(DateUtils.ymdToEpochDay(y, m + 1, d)) },
                                        ymd.year,
                                        ymd.month1Based - 1,
                                        ymd.day
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(context, pickerErrorMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(15.dp), tint = style.glyphs.reminder)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = DateUtils.shortMonthDay(state.reminderEpochDay),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable(role = Role.Button) {
                                runCatching {
                                    TimePickerDialog(
                                        context,
                                        { _, hour, minute -> onPickReminderTime(hour, minute) },
                                        state.reminderHour,
                                        state.reminderMinute,
                                        DateFormat.is24HourFormat(context)
                                    ).show()
                                }.onFailure {
                                    Toast.makeText(context, pickerErrorMsg, Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Schedule, null, Modifier.size(15.dp), tint = style.glyphs.reminder)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = DateUtils.formatTime(state.reminderHour, state.reminderMinute),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = style.glyphs.reminder,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.composer_reminder_repeat),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RecurrenceRule.entries, key = { it.name }) { rule ->
                            val isSelected = state.recurrence == rule
                            val ruleShape = RoundedCornerShape(style.chipCorner)
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(ruleShape)
                                    .background(
                                        if (isSelected) MaterialTheme.colorScheme.background
                                        else MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(1.5.dp, style.glyphs.reminder, ruleShape)
                                        else Modifier
                                    )
                                    .semantics {
                                        role = Role.RadioButton
                                        selected = isSelected
                                    }
                                    .clickable { onSelectRecurrence(rule) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .testTag("recurrence_chip_${rule.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = rule.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) style.glyphs.reminder
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ComposerDeleteDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.composer_delete_title)) },
        text = { Text(stringResource(R.string.composer_delete_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ComposerNewTagDialog(
    onCreate: (String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(PresetTagColors.first().hex) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.composer_new_tag)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { if (it.length <= 32) newName = it },
                    label = { Text(stringResource(R.string.composer_tag_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PresetTagColors.forEach { choice ->
                        val isChosen = selectedColor == choice.hex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .semantics {
                                    contentDescription = "${choice.name} tag color"
                                    role = Role.RadioButton
                                    selected = isChosen
                                }
                                .clickable { selectedColor = choice.hex },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(choice.hex))
                                    .then(
                                        if (isChosen) {
                                            Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else Modifier
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isChosen) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (newName.isNotBlank()) onCreate(newName, selectedColor)
                }
            ) {
                Text(stringResource(R.string.action_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
