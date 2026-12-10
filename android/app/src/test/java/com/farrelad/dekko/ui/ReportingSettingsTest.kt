package com.farrelad.dekko.ui

import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.farrelad.dekko.ui.screens.ReportingSettingsCard
import com.farrelad.dekko.ui.theme.DermaScanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class ReportingSettingsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun reportingControlsExposeStoredStateAndSeparateActions() {
        var uploadChange: Boolean? = null
        var healthChange: Boolean? = null
        composeRule.setContent {
            DermaScanTheme {
                ReportingSettingsCard(
                    benchmarkUploadEnabled = false,
                    healthEnabled = false,
                    pendingBenchmarks = 3,
                    onBenchmarkChange = { uploadChange = it },
                    onHealthChange = { healthChange = it },
                )
            }
        }
        composeRule.onNodeWithText("Pending benchmark uploads: 3").assertExists()
        composeRule.onNodeWithContentDescription("Upload benchmark results").assertIsOff().performClick()
        assertEquals(true, uploadChange)
        assertEquals(null, healthChange)
        composeRule.onNodeWithContentDescription("Allow app health reporting").assertIsOff().performClick()
        assertEquals(true, healthChange)
    }
}
