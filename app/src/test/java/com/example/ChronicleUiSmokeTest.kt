package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.local.JournalEntryEntity
import com.example.data.model.EntryType
import com.example.data.model.JournalEntryWithDetails
import com.example.data.model.MoneyDirection
import com.example.data.model.SearchFilterState
import com.example.ui.MonthKey
import com.example.ui.TimelineFilterState
import com.example.ui.components.PinLockScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.theme.ChronicleTheme
import com.example.ui.theme.ThemeTemplate
import com.example.util.DateUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ChronicleUiSmokeTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `PinLockScreen completes 4-digit PIN and blocks input during lockout`() {
        var entered: String? = null
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.COZY_PAPER) {
                PinLockScreen(
                    title = "Chronicle",
                    subtitle = "Enter PIN",
                    errorMessage = null,
                    onPinComplete = { entered = it }
                )
            }
        }
        composeRule.onNodeWithTag("pin_key_2").performClick()
        composeRule.onNodeWithTag("pin_key_5").performClick()
        composeRule.onNodeWithTag("pin_key_8").performClick()
        composeRule.onNodeWithTag("pin_key_0").performClick()
        assertEquals("2580", entered)
    }

    @Test
    fun `PinLockScreen displays cooldown and ignores taps when locked out`() {
        var entered: String? = null
        val futureLockout = System.currentTimeMillis() + 30_000L
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.MIDNIGHT) {
                PinLockScreen(
                    title = "Chronicle",
                    subtitle = "Enter PIN",
                    errorMessage = null,
                    lockoutUntilMillis = futureLockout,
                    onPinComplete = { entered = it }
                )
            }
        }
        composeRule.onNodeWithTag("pin_lock_error").assertIsDisplayed()
        composeRule.onNodeWithTag("pin_key_1").performClick()
        composeRule.onNodeWithTag("pin_key_2").performClick()
        composeRule.onNodeWithTag("pin_key_3").performClick()
        composeRule.onNodeWithTag("pin_key_4").performClick()
        assertNull(entered)
    }

    @Test
    fun `CalendarScreen renders empty quick-add controls and invokes callback`() {
        var addedType: EntryType? = null
        val today = DateUtils.todayEpochDay()
        val ymd = DateUtils.epochDayToYmd(today)
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.COZY_PAPER) {
                CalendarScreen(
                    visibleMonth = MonthKey(ymd.year, ymd.month1Based),
                    selectedDay = today,
                    weekStartsOnMonday = true,
                    hapticsEnabled = false,
                    monthEntryCount = 0,
                    glyphSummaries = emptyMap(),
                    selectedDayEntries = emptyList(),
                    isLoaded = true,
                    onSetVisibleMonth = {},
                    onSelectDay = {},
                    onJumpToToday = {},
                    onQuickAdd = { addedType = it },
                    onEditEntry = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTaskComplete = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("month_year_picker_button").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_add_note").performClick()
        assertEquals(EntryType.NOTE, addedType)
    }

    @Test
    fun `TimelineScreen wires filter chip selection`() {
        var selectedFilter: EntryType? = null
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.SOFT_SAGE) {
                TimelineScreen(
                    entries = emptyList(),
                    filter = TimelineFilterState(),
                    isLoaded = true,
                    onSelectType = { selectedFilter = it },
                    onToggleReminders = {},
                    onEditEntry = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTaskComplete = { _, _ -> },
                    onJumpToDate = {},
                    onAddEntry = {}
                )
            }
        }
        composeRule.onNodeWithTag("timeline_filter_task").performClick()
        assertEquals(EntryType.TASK, selectedFilter)
    }

    @Test
    fun `SearchScreen accepts text input`() {
        var query = ""
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.SKY_MINIMAL) {
                SearchScreen(
                    filter = SearchFilterState(query = query),
                    categories = emptyList(),
                    results = emptyList(),
                    isLoaded = true,
                    onQueryChange = { query = it },
                    onToggleType = {},
                    onToggleCategory = {},
                    onToggleMood = {},
                    onToggleReminderOnly = {},
                    onSelectDateRange = {},
                    onClearFilters = {},
                    onEditEntry = {},
                    onJumpToDate = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTaskComplete = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("search_input").performTextInput("coffee")
        assertEquals("coffee", query)
    }

    @Test
    fun `PinLockScreen triggers biometric callback when enabled`() {
        var biometricClicked = false
        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.COZY_PAPER) {
                PinLockScreen(
                    title = "Chronicle",
                    subtitle = "Enter PIN",
                    errorMessage = null,
                    showBiometricButton = true,
                    onBiometricClick = { biometricClicked = true },
                    onPinComplete = {}
                )
            }
        }
        composeRule.onNodeWithTag("pin_biometric_button").performClick()
        assertEquals(true, biometricClicked)
    }

    @Test
    fun `CalendarScreen month summary dots open filtered details popup`() {
        val today = DateUtils.todayEpochDay()
        val ymd = DateUtils.epochDayToYmd(today)
        val moneyIn = JournalEntryWithDetails(
            entry = JournalEntryEntity(
                id = 1,
                dateEpochDay = today,
                type = EntryType.MONEY,
                title = "Salary Bonus",
                moneyAmount = 500.0,
                moneyDirection = MoneyDirection.RECEIVED
            ),
            category = null,
            checklist = emptyList()
        )
        val moneyOut = JournalEntryWithDetails(
            entry = JournalEntryEntity(
                id = 2,
                dateEpochDay = today,
                type = EntryType.MONEY,
                title = "Grocery Run",
                moneyAmount = 45.0,
                moneyDirection = MoneyDirection.SPENT
            ),
            category = null,
            checklist = emptyList()
        )
        val memory = JournalEntryWithDetails(
            entry = JournalEntryEntity(
                id = 3,
                dateEpochDay = today,
                type = EntryType.MEMORY,
                title = "Sunset Walk"
            ),
            category = null,
            checklist = emptyList()
        )
        val task = JournalEntryWithDetails(
            entry = JournalEntryEntity(
                id = 4,
                dateEpochDay = today,
                type = EntryType.TASK,
                title = "Call Dentist"
            ),
            category = null,
            checklist = emptyList()
        )

        composeRule.setContent {
            ChronicleTheme(template = ThemeTemplate.COZY_PAPER) {
                CalendarScreen(
                    visibleMonth = MonthKey(ymd.year, ymd.month1Based),
                    selectedDay = today,
                    weekStartsOnMonday = true,
                    hapticsEnabled = false,
                    monthEntryCount = 4,
                    visibleMonthEntries = listOf(moneyIn, moneyOut, memory, task),
                    glyphSummaries = emptyMap(),
                    selectedDayEntries = emptyList(),
                    isLoaded = true,
                    onSetVisibleMonth = {},
                    onSelectDay = {},
                    onJumpToToday = {},
                    onQuickAdd = {},
                    onEditEntry = {},
                    onToggleChecklistItem = { _, _ -> },
                    onToggleTaskComplete = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("month_summary_money_in").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("month_summary_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("Salary Bonus").assertIsDisplayed()
    }
}
