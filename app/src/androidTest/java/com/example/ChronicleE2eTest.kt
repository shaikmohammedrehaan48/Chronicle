package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end instrumented UI test running against the real encrypted Room + SQLCipher MainActivity.
 */
@RunWith(AndroidJUnit4::class)
class ChronicleE2eTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun createSearchAndSwitchThemeJourney() {
        val uniqueTitle = "E2E Note ${System.currentTimeMillis()}"

        rule.onNodeWithTag("quick_add_note").assertIsDisplayed().performClick()
        rule.onNodeWithTag("composer_title_input").performTextInput(uniqueTitle)
        rule.onNodeWithTag("save_entry_button").performClick()

        rule.onNodeWithText(uniqueTitle).assertIsDisplayed()

        rule.onNodeWithTag("nav_search").performClick()
        rule.onNodeWithTag("search_input").performTextInput(uniqueTitle)
        rule.onNodeWithText(uniqueTitle).assertIsDisplayed()

        rule.onNodeWithTag("nav_themes").performClick()
        rule.onNodeWithTag("follow_system_theme_switch").assertIsDisplayed()
    }
}
