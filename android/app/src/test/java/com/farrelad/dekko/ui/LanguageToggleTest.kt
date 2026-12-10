package com.farrelad.dekko.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.farrelad.dekko.ui.components.LanguageTogglePill
import com.farrelad.dekko.ui.theme.DermaScanTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguageToggleTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun languageToggleRendersAndHandlesClicks() {
        composeRule.setContent {
            DermaScanTheme {
                LanguageTogglePill()
            }
        }
        composeRule.onNodeWithText("EN").assertIsDisplayed()
        composeRule.onNodeWithText("ID").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("EN").performClick()
    }
}
