package com.farrelad.dekko.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import com.farrelad.dekko.ml.DermaModel
import com.farrelad.dekko.ui.screens.LearnScreen
import com.farrelad.dekko.ui.screens.ModelsScreen
import com.farrelad.dekko.ui.state.DermaScanUiState
import com.farrelad.dekko.ui.theme.DermaScanTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en")
class LearningAndModelsTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun learningIncludesAdviceAndModelLimitations() {
        composeRule.setContent { DermaScanTheme { LearnScreen(PaddingValues()) } }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Understanding melanoma"))
        composeRule.onNodeWithText("Understanding melanoma").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("When to seek advice"))
        composeRule.onNodeWithText("When to seek advice").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("How Dekko works"))
        composeRule.onNodeWithText("How Dekko works").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], qualifiers = "in")
    fun learningIsAvailableInIndonesian() {
        composeRule.setContent { DermaScanTheme { LearnScreen(PaddingValues()) } }
        composeRule.onNodeWithText("Kenali kulit Anda").assertIsDisplayed()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Kapan mencari bantuan"))
        composeRule.onNodeWithText("Kapan mencari bantuan").assertIsDisplayed()
    }

    @Test
    fun gallerySelectsInstalledModelsAndOpensResearch() {
        var selection: DermaModel? = null
        var download: DermaModel? = null
        var advancedOpened = false
        val state =
            DermaScanUiState(
                selectedModel = DermaModel.MOBILENET_V3_SMALL,
                installedModels = setOf(DermaModel.MOBILENET_V3_SMALL, DermaModel.MOBILENET_V3_LARGE),
            )
        composeRule.setContent {
            DermaScanTheme {
                ModelsScreen(
                    state = state,
                    contentPadding = PaddingValues(),
                    onSelectModel = { selection = it },
                    onDownloadModel = { download = it },
                    onCancelDownload = {},
                    onRemoveModel = {},
                    onImportModel = {},
                    onOpenAdvanced = { advancedOpened = true },
                )
            }
        }
        composeRule.onNodeWithText("MobileNetV3-Large").performScrollTo().performClick()
        assertEquals(DermaModel.MOBILENET_V3_LARGE, selection)
        composeRule.onNodeWithTag("models_pager").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollAction())[0].performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Download · 8.5 MB").performScrollTo().performClick()
        assertEquals(DermaModel.MOBILENET_V2, download)
        composeRule.onNodeWithText("Open advanced research tools").performScrollTo().performClick()
        assertTrue(advancedOpened)
    }
}
