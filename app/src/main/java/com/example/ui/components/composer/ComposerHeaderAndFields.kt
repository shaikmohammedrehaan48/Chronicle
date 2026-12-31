package com.example.ui.components.composer

import android.app.DatePickerDialog
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DraftChecklistItem
import com.example.data.model.EntryType
import com.example.data.model.MoneyDirection
import com.example.ui.EntryComposerState
import com.example.ui.components.glyphColor
import com.example.ui.components.glyphIcon
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils

@Composable
internal fun ComposerTopBar(
    context: Context,
    state: EntryComposerState,
    isSaving: Boolean = false,
    onDismiss: () -> Unit,
    onPickDate: (Long) -> Unit,
    onRequestDelete: () -> Unit,
    onSave: () -> Unit
) {
    val style = ChronicleTheme.style
    val pickerErrorMsg = stringResource(R.string.composer_picker_error)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onDismiss) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.action_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable {
                    runCatching {
                        val ymd = DateUtils.epochDayToYmd(state.dateEpochDay)
                        DatePickerDialog(
                            context,
                            { _, y, m, d -> onPickDate(DateUtils.ymdToEpochDay(y, m + 1, d)) },
                            ymd.year,
                            ymd.month1Based - 1,
                            ymd.day
                        ).show()
                    }.onFailure {
                        Toast.makeText(context, pickerErrorMsg, Toast.LENGTH_SHORT).show()
                    }
                }
                .padding(horizontal = 10.dp)
                .testTag("composer_date_picker"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = DateUtils.shortMonthDay(state.dateEpochDay),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        if (state.editingId > 0L) {
            IconButton(
                onClick = onRequestDelete,
                modifier = Modifier.testTag("delete_entry_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }

        Button(
            onClick = onSave,
            enabled = !isSaving,
            shape = RoundedCornerShape(style.chipCorner),
            modifier = Modifier
                .padding(end = 4.dp)
                .heightIn(min = 48.dp)
                .testTag("save_entry_button")
        ) {
            Text(
                stringResource(if (isSaving) R.string.action_saving else R.string.action_save),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
internal fun ComposerTypeSelector(
    selectedType: EntryType,
    onSelectType: (EntryType) -> Unit
) {
    val style = ChronicleTheme.style
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(EntryType.entries, key = { it.name }) { type ->
            val isSelected = selectedType == type
            val accent = type.glyphColor()
            val chipShape = RoundedCornerShape(style.chipCorner)
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(chipShape)
                    .background(
                        if (isSelected) MaterialTheme.colorScheme.background
                        else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .then(
                        if (isSelected) Modifier.border(1.5.dp, accent, chipShape)
                        else Modifier
                    )
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    }
                    .clickable { onSelectType(type) }
                    .padding(horizontal = 12.dp, vertical = 9.dp)
                    .testTag("composer_type_${type.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = type.glyphIcon(filled = isSelected),
                    contentDescription = null,
                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = type.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun ComposerMoneyRow(
    direction: MoneyDirection,
    amountText: String,
    onDirectionChange: (MoneyDirection) -> Unit,
    onAmountChange: (String) -> Unit
) {
    val style = ChronicleTheme.style
    val pickerErrorMsg = stringResource(R.string.composer_picker_error)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        MoneyDirection.entries.forEach { dir ->
            val isSelected = direction == dir
            val color = if (dir == MoneyDirection.RECEIVED) style.glyphs.moneyIn else style.glyphs.moneyOut
            val toggleShape = RoundedCornerShape(8.dp)
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(toggleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.background else Color.Transparent)
                    .then(
                        if (isSelected) Modifier.border(1.5.dp, color, toggleShape)
                        else Modifier
                    )
                    .semantics {
                        role = Role.RadioButton
                        selected = isSelected
                    }
                    .clickable { onDirectionChange(dir) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(if (dir == MoneyDirection.RECEIVED) R.string.composer_money_in else R.string.composer_money_out),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) color else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(2.dp))
        Text(
            text = DateUtils.currencySymbol(),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        BasicTextField(
            value = amountText,
            onValueChange = { raw ->
                var seenDot = false
                val filtered = buildString {
                    for (ch in raw) {
                        if (length >= 12) break
                        if (ch.isDigit()) append(ch)
                        else if (ch == '.' && !seenDot) {
                            seenDot = true
                            append(ch)
                        }
                    }
                }
                onAmountChange(filtered)
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleLarge.copy(
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next
            ),
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp)
                .testTag("money_amount_input"),
            decorationBox = { inner ->
                Box {
                            if (amountText.isEmpty()) {
                                Text(
                                    text = "0",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                                )
                            }
                    inner()
                }
            }
        )
    }
}

@Composable
internal fun ComposerChecklistSection(
    checklist: List<DraftChecklistItem>,
    onToggleRow: (Long) -> Unit,
    onUpdateRow: (Long, String) -> Unit,
    onRemoveRow: (Long) -> Unit,
    onAddRow: () -> Unit
) {
    val style = ChronicleTheme.style
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        checklist.forEachIndexed { index, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { onToggleRow(row.localKey) }) {
                    Icon(
                        imageVector = if (row.isDone) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                        contentDescription = stringResource(R.string.cd_toggle_item),
                        tint = if (row.isDone) style.glyphs.task else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(20.dp)
                    )
                }
                BasicTextField(
                    value = row.text,
                    onValueChange = { onUpdateRow(row.localKey, it) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = if (row.isDone) MaterialTheme.colorScheme.onSurfaceVariant
                        else MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            if (index == checklist.lastIndex && row.text.isNotBlank()) onAddRow()
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp),
                    decorationBox = { inner ->
                        Box {
                            if (row.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.composer_todo_hint, index + 1),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f)
                                )
                            }
                            inner()
                        }
                    }
                )
                IconButton(onClick = { onRemoveRow(row.localKey) }) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        TextButton(
            onClick = onAddRow,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("add_checklist_item_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.composer_add_todo))
        }
    }
}
