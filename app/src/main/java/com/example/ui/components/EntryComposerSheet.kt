package com.example.ui.components

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.media.AttachmentStore
import com.example.data.model.EntryType
import com.example.data.model.RecurrenceRule
import com.example.ui.EntryComposerState
import com.example.ui.components.composer.ComposerAttachmentCard
import com.example.ui.components.composer.ComposerChecklistSection
import com.example.ui.components.composer.ComposerDeleteDialog
import com.example.ui.components.composer.ComposerMetadataSection
import com.example.ui.components.composer.ComposerMoneyRow
import com.example.ui.components.composer.ComposerNewTagDialog
import com.example.ui.components.composer.ComposerTopBar
import com.example.ui.components.composer.ComposerTypeSelector
import com.example.ui.components.composer.NotificationHintState
import com.example.util.DateUtils
import com.example.util.NotificationHelper
import com.example.util.TagEmojiMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

private fun enableSmartReminder(state: EntryComposerState): EntryComposerState {
    val candidate = DateUtils.combineLocalDateAndTime(
        state.reminderEpochDay,
        state.reminderHour,
        state.reminderMinute
    )
    if (candidate > System.currentTimeMillis()) {
        return state.copy(hasReminder = true)
    }
    val nextHour = Calendar.getInstance().apply {
        add(Calendar.HOUR_OF_DAY, 1)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return state.copy(
        hasReminder = true,
        reminderEpochDay = DateUtils.extractLocalEpochDay(nextHour.timeInMillis),
        reminderHour = nextHour.get(Calendar.HOUR_OF_DAY),
        reminderMinute = 0
    )
}

/**
 * Same-window page composer with unsaved-changes protection, safe temp-attachment lifecycle,
 * accessible labels, and AA-compliant placeholder contrast.
 */
@Composable
fun EntryComposerSheet(
    state: EntryComposerState,
    categories: List<CategoryEntity>,
    showTagEmojis: Boolean = true,
    isSaving: Boolean = false,
    onRegisterTempAttachment: (String) -> Unit = {},
    onReleaseTempAttachment: (String) -> Unit = {},
    onDismiss: () -> Unit,
    onUpdate: ((EntryComposerState) -> EntryComposerState) -> Unit,
    onAddChecklistRow: () -> Unit,
    onUpdateChecklistRow: (Long, String) -> Unit,
    onToggleChecklistRow: (Long) -> Unit,
    onRemoveChecklistRow: (Long) -> Unit,
    onCreateCategory: (String, Long) -> Unit,
    onSave: () -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val titleFocusRequester = remember { FocusRequester() }
    val bodyFocusRequester = remember { FocusRequester() }
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDiscardConfirm by remember { mutableStateOf(false) }
    var showMetadataPanel by remember {
        mutableStateOf(state.hasReminder || state.categoryId != null || state.moodEmoji != null)
    }
    var notificationHintState by remember { mutableStateOf(NotificationHintState.NONE) }
    val photoCopyErrorMsg = stringResource(R.string.composer_photo_copy_error)
    val photoPickerErrorMsg = stringResource(R.string.composer_photo_picker_error)
    val settingsOpenFailedMsg = stringResource(R.string.composer_notification_settings_failed)
    val initialSnapshot = remember(state.editingId, state.createdAtMillis) { state }

    LifecycleResumeEffect(Unit) {
        if (NotificationHelper.hasNotificationPermission(context)) {
            notificationHintState = NotificationHintState.NONE
        }
        onPauseOrDispose { }
    }

    val hasUnsavedChanges = state.title != initialSnapshot.title ||
        state.body != initialSnapshot.body ||
        state.moneyAmountText != initialSnapshot.moneyAmountText ||
        state.moneyDirection != initialSnapshot.moneyDirection ||
        state.moodEmoji != initialSnapshot.moodEmoji ||
        state.categoryId != initialSnapshot.categoryId ||
        state.hasReminder != initialSnapshot.hasReminder ||
        state.reminderEpochDay != initialSnapshot.reminderEpochDay ||
        state.reminderHour != initialSnapshot.reminderHour ||
        state.reminderMinute != initialSnapshot.reminderMinute ||
        state.recurrence != initialSnapshot.recurrence ||
        state.attachmentPath != initialSnapshot.attachmentPath ||
        state.dateEpochDay != initialSnapshot.dateEpochDay ||
        state.type != initialSnapshot.type ||
        state.checklist.map { it.text to it.isDone } != initialSnapshot.checklist.map { it.text to it.isDone }

    fun requestDismiss() {
        if (isSaving) return
        if (hasUnsavedChanges) {
            showDiscardConfirm = true
        } else {
            onDismiss()
        }
    }

    BackHandler(onBack = ::requestDismiss)

    LaunchedEffect(Unit) {
        if (state.editingId == 0L && state.title.isEmpty()) {
            // Let the composer slide transition finish before opening the IME so frames don't drop.
            delay(260)
            runCatching { titleFocusRequester.requestFocus() }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && NotificationHelper.hasNotificationPermission(context)) {
            notificationHintState = NotificationHintState.NONE
            onUpdate { enableSmartReminder(it) }
        } else {
            val canRetry = NotificationHelper.canShowRuntimePermissionDialog(context)
            notificationHintState = if (canRetry) {
                NotificationHintState.CAN_RETRY
            } else {
                NotificationHintState.RESTRICTED
            }
            onUpdate { it.copy(hasReminder = false) }
        }
    }

    fun requestNotificationAccessOrEnable() {
        runCatching {
            if (NotificationHelper.hasNotificationPermission(context)) {
                notificationHintState = NotificationHintState.NONE
                onUpdate { enableSmartReminder(it) }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                NotificationHelper.canShowRuntimePermissionDialog(context)
            ) {
                NotificationHelper.markAskedRuntimePermission(context)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notificationHintState = NotificationHintState.RESTRICTED
                onUpdate { it.copy(hasReminder = false) }
            }
        }.onFailure {
            notificationHintState = NotificationHintState.RESTRICTED
            onUpdate { it.copy(hasReminder = false) }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val copied = withContext(Dispatchers.IO) {
                    AttachmentStore.copyFromPickerUri(context, uri)
                }
                if (copied != null) {
                    val previousPath = state.attachmentPath
                    if (previousPath != null && previousPath != initialSnapshot.attachmentPath) {
                        onReleaseTempAttachment(previousPath)
                    }
                    onRegisterTempAttachment(copied)
                    onUpdate { it.copy(attachmentPath = copied) }
                } else {
                    onUpdate { it.copy(errorMessage = photoCopyErrorMsg) }
                }
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("entry_composer_page"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            ComposerTopBar(
                context = context,
                state = state,
                isSaving = isSaving,
                onDismiss = ::requestDismiss,
                onPickDate = { picked ->
                    onUpdate {
                        it.copy(
                            dateEpochDay = picked,
                            reminderEpochDay = if (!it.hasReminder) picked else it.reminderEpochDay
                        )
                    }
                },
                onRequestDelete = { showDeleteConfirm = true },
                onSave = onSave
            )

            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

            if (state.errorMessage != null) {
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.TopCenter
            ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ComposerTypeSelector(
                    selectedType = state.type,
                    onSelectType = { type ->
                        val seedRow = type == EntryType.TASK && state.checklist.isEmpty()
                        onUpdate { it.copy(type = type) }
                        if (seedRow) onAddChecklistRow()
                    }
                )

                if (state.type == EntryType.MONEY) {
                    ComposerMoneyRow(
                        direction = state.moneyDirection,
                        amountText = state.moneyAmountText,
                        onDirectionChange = { dir -> onUpdate { it.copy(moneyDirection = dir) } },
                        onAmountChange = { amount -> onUpdate { it.copy(moneyAmountText = amount) } }
                    )
                }

                BasicTextField(
                    value = state.title,
                    onValueChange = { value -> onUpdate { it.copy(title = value) } },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { runCatching { bodyFocusRequester.requestFocus() } }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .focusRequester(titleFocusRequester)
                        .testTag("composer_title_input"),
                    decorationBox = { inner ->
                        Box {
                            if (state.title.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        when (state.type) {
                                            EntryType.NOTE -> R.string.composer_title_note
                                            EntryType.TASK -> R.string.composer_title_task
                                            EntryType.MEMORY -> R.string.composer_title_memory
                                            EntryType.MONEY -> R.string.composer_title_money
                                        }
                                    ),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                                )
                            }
                            inner()
                        }
                    }
                )

                BasicTextField(
                    value = state.body,
                    onValueChange = { value -> onUpdate { it.copy(body = value) } },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .focusRequester(bodyFocusRequester)
                        .testTag("composer_body_input"),
                    decorationBox = { inner ->
                        Box(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                            if (state.body.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        when (state.type) {
                                            EntryType.NOTE -> R.string.composer_body_note
                                            EntryType.TASK -> R.string.composer_body_task
                                            EntryType.MEMORY -> R.string.composer_body_memory
                                            EntryType.MONEY -> R.string.composer_body_money
                                        }
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                                )
                            }
                            inner()
                        }
                    }
                )

                if (state.type == EntryType.TASK) {
                    ComposerChecklistSection(
                        checklist = state.checklist,
                        onToggleRow = onToggleChecklistRow,
                        onUpdateRow = onUpdateChecklistRow,
                        onRemoveRow = onRemoveChecklistRow,
                        onAddRow = onAddChecklistRow
                    )
                }

                ComposerAttachmentCard(
                    attachmentPath = state.attachmentPath,
                    onPickPhoto = {
                        runCatching {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }.onFailure {
                            Toast.makeText(context, photoPickerErrorMsg, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onRemovePhoto = {
                        val current = state.attachmentPath
                        if (current != null && current != initialSnapshot.attachmentPath) {
                            onReleaseTempAttachment(current)
                        }
                        onUpdate { it.copy(attachmentPath = null) }
                    }
                )

                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)

                val activeCat = categories.firstOrNull { it.id == state.categoryId }
                val defaultMetadataLabel = stringResource(R.string.composer_add_metadata)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { showMetadataPanel = !showMetadataPanel },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = buildString {
                            if (activeCat != null) {
                                if (showTagEmojis) append("${TagEmojiMapper.emojiFor(activeCat.name)} ")
                                append(activeCat.name)
                            } else if (showTagEmojis && state.moodEmoji != null) {
                                append(state.moodEmoji)
                            }
                            if (state.hasReminder) {
                                if (isNotEmpty()) append(", ")
                                append(DateUtils.formatTime(state.reminderHour, state.reminderMinute))
                                if (state.recurrence != RecurrenceRule.NONE) {
                                    append(" (${state.recurrence.label})")
                                }
                            }
                            if (isEmpty()) append(defaultMetadataLabel)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (state.moodEmoji != null || activeCat != null || state.hasReminder) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = stringResource(if (showMetadataPanel) R.string.action_hide else R.string.action_edit),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                AnimatedVisibility(
                    visible = showMetadataPanel,
                    enter = fadeIn(tween(150)) + expandVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
                    ),
                    exit = fadeOut(tween(110)) + shrinkVertically(
                        animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
                    )
                ) {
                    ComposerMetadataSection(
                        context = context,
                        state = state,
                        categories = categories,
                        showTagEmojis = showTagEmojis,
                        notificationHintState = notificationHintState,
                        onSelectCategory = { id ->
                            val pickedCat = id?.let { targetId -> categories.firstOrNull { it.id == targetId } }
                            onUpdate {
                                it.copy(
                                    categoryId = id,
                                    moodEmoji = if (pickedCat != null && showTagEmojis) {
                                        TagEmojiMapper.emojiFor(pickedCat.name)
                                    } else null
                                )
                            }
                        },
                        onOpenNewCategory = { showNewCategoryDialog = true },
                        onToggleReminder = { enable ->
                            if (enable) {
                                requestNotificationAccessOrEnable()
                            } else {
                                onUpdate { it.copy(hasReminder = false, recurrence = RecurrenceRule.NONE) }
                            }
                        },
                        onRetryNotificationPermission = ::requestNotificationAccessOrEnable,
                        onOpenNotificationSettings = {
                            if (!NotificationHelper.openAppNotificationSettings(context)) {
                                Toast.makeText(context, settingsOpenFailedMsg, Toast.LENGTH_LONG).show()
                            }
                        },
                        onPickReminderDate = { picked -> onUpdate { it.copy(reminderEpochDay = picked) } },
                        onPickReminderTime = { h, m -> onUpdate { it.copy(reminderHour = h, reminderMinute = m) } },
                        onSelectRecurrence = { rule -> onUpdate { it.copy(recurrence = rule) } }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
            }
        }
    }

    if (showDeleteConfirm) {
        ComposerDeleteDialog(
            onConfirm = {
                showDeleteConfirm = false
                onDelete(state.editingId)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text(stringResource(R.string.composer_discard_title)) },
            text = { Text(stringResource(R.string.composer_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    }
                ) {
                    Text(stringResource(R.string.action_discard), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text(stringResource(R.string.action_keep_editing))
                }
            }
        )
    }

    if (showNewCategoryDialog) {
        ComposerNewTagDialog(
            onCreate = { name, colorHex ->
                onCreateCategory(name, colorHex)
                showNewCategoryDialog = false
            },
            onDismiss = { showNewCategoryDialog = false }
        )
    }
}
