package com.farrelad.dekko.ui.components

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.farrelad.dekko.ui.theme.DermaScanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp")
class LegalInfoContentTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `LegalDocumentDialog renders privacy policy and triggers callbacks`() {
        var openedUrl: String? = null
        var dismissed = false

        composeRule.setContent {
            DermaScanTheme {
                LegalDocumentDialog(
                    documentType = LegalDocumentType.PRIVACY_POLICY,
                    onOpenUrl = { openedUrl = it },
                    onDismiss = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Privacy Policy").assertIsDisplayed()
        composeRule.onNodeWithText("On-Device Photos & Inference").assertIsDisplayed()

        composeRule.onNodeWithText("View Online").performClick()
        assertEquals(LegalDocumentType.PRIVACY_POLICY.externalUrl, openedUrl)

        composeRule.onNodeWithText("Close").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `LegalDocumentDialog renders terms and acknowledgements`() {
        composeRule.setContent {
            DermaScanTheme {
                LegalDocumentDialog(
                    documentType = LegalDocumentType.TERMS,
                    onOpenUrl = {},
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Terms & Conditions").assertIsDisplayed()
        composeRule.onNodeWithText("Not a Medical Device").assertIsDisplayed()
    }
}
