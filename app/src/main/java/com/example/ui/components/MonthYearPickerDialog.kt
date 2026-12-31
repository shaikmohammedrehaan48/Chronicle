package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.ui.MonthKey
import com.example.ui.theme.ChronicleTheme
import com.example.util.DateUtils

private const val PICKER_MIN_YEAR = 1950
private const val PICKER_MAX_YEAR = 2100

private val PickerYears = (PICKER_MIN_YEAR..PICKER_MAX_YEAR).toList()

/**
 * Minimal, zero-lag Month & Year picker dialog.
 * - Pick any month in 1 tap from the 3x4 grid.
 * - Tap the year header to open a fast scrollable 4-column year grid (1950..2100),
 *   or step ±1 year with the inline year chevrons.
 */
@Composable
fun MonthYearPickerDialog(
    initialMonth: MonthKey,
    currentYear: Int,
    currentMonth1Based: Int,
    onSelect: (MonthKey) -> Unit,
    onJumpToToday: () -> Unit,
    onDismiss: () -> Unit
) {
    var draftYear by remember(initialMonth) {
        mutableIntStateOf(initialMonth.year.coerceIn(PICKER_MIN_YEAR, PICKER_MAX_YEAR))
    }
    var showYears by remember { mutableStateOf(false) }
    val shortMonthNames = remember { DateUtils.shortMonthNames() }
    val style = ChronicleTheme.style
    val chipShape = RoundedCornerShape(style.chipCorner.coerceAtMost(12.dp))

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.background,
            tonalElevation = 0.dp,
            shadowElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("month_year_picker_dialog")
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                // Year selector header row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(chipShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable { showYears = !showYears }
                            .padding(horizontal = 14.dp)
                            .testTag("picker_year_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = draftYear.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = if (showYears) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(
                                if (showYears) R.string.picker_show_months else R.string.picker_show_years
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (!showYears) {
                        IconButton(
                            onClick = { if (draftYear > PICKER_MIN_YEAR) draftYear-- },
                            enabled = draftYear > PICKER_MIN_YEAR,
                            modifier = Modifier.testTag("picker_prev_year")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.picker_prev_year),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { if (draftYear < PICKER_MAX_YEAR) draftYear++ },
                            enabled = draftYear < PICKER_MAX_YEAR,
                            modifier = Modifier.testTag("picker_next_year")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.picker_next_year),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                if (showYears) {
                    // Open directly centered on the selected/current year on frame 1 (no jump from 1950).
                    val initialIndex = remember(draftYear) {
                        val idx = (draftYear - PICKER_MIN_YEAR).coerceIn(0, PickerYears.lastIndex)
                        val rowStart = (idx / 4) * 4
                        (rowStart - 4).coerceAtLeast(0)
                    }
                    val gridState = rememberLazyGridState(initialFirstVisibleItemIndex = initialIndex)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        state = gridState,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(228.dp)
                            .testTag("picker_years_grid")
                    ) {
                        items(PickerYears, key = { it }) { year ->
                            val isSelected = year == draftYear
                            val isThisYear = year == currentYear
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(chipShape)
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            isThisYear -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        }
                                    )
                                    .clickable {
                                        draftYear = year
                                        showYears = false
                                    }
                                    .testTag("picker_year_$year"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = year.toString(),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (isSelected || isThisYear) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = when {
                                        isSelected -> MaterialTheme.colorScheme.onPrimary
                                        isThisYear -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("picker_months_grid"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shortMonthNames.chunked(3).forEachIndexed { rowIdx, rowMonths ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowMonths.forEachIndexed { colIdx, label ->
                                    val month1Based = rowIdx * 3 + colIdx + 1
                                    val isSelected = draftYear == initialMonth.year && month1Based == initialMonth.month1Based
                                    val isThisMonth = draftYear == currentYear && month1Based == currentMonth1Based
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(chipShape)
                                            .background(
                                                when {
                                                    isSelected -> MaterialTheme.colorScheme.primary
                                                    isThisMonth -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                                    else -> MaterialTheme.colorScheme.surfaceContainerLow
                                                }
                                            )
                                            .clickable {
                                                onSelect(MonthKey(draftYear, month1Based))
                                            }
                                            .testTag("picker_month_$month1Based"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontWeight = if (isSelected || isThisMonth) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = when {
                                                isSelected -> MaterialTheme.colorScheme.onPrimary
                                                isThisMonth -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onJumpToToday,
                        modifier = Modifier.testTag("picker_today_button")
                    ) {
                        Text(stringResource(R.string.action_today), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("picker_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
