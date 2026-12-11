package com.farrelad.dekko.ui

import android.content.Context
import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.farrelad.dekko.R
import com.farrelad.dekko.ui.screens.HomeScreen
import com.farrelad.dekko.ui.screens.ResearchLabScreen
import com.farrelad.dekko.ui.screens.ResultScreen
import com.farrelad.dekko.ui.screens.SettingsScreen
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
@Config(sdk = [34], qualifiers = "en-w360dp-h800dp")
class NavigationPolishTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun researchBackButtonReturnsToModels() {
        var clicked = false
        composeRule.setContent {
            DermaScanTheme {
                ResearchLabScreen(
                    state = DermaScanUiState(),
                    contentPadding = PaddingValues(),
                    onSelectModel = {},
                    onRunBenchmark = {},
                    onBack = { clicked = true },
                )
            }
        }
        composeRule.onNodeWithContentDescription("Back to models").assertIsDisplayed().performClick()
        assertTrue(clicked)
    }

    @Test
    fun resultBackButtonReturnsHome() {
        var clicked = false
        composeRule.setContent {
            DermaScanTheme {
                ResultScreen(
                    state = DermaScanUiState(),
                    contentPadding = PaddingValues(),
                    onTakePhoto = {},
                    onPickGallery = {},
                    onTryFirstSample = {},
                    onBack = { clicked = true },
                    onOpenLab = {},
                    onOpenDisclaimer = {},
                    onViewModeChange = {},
                    onAlphaChange = {},
                )
            }
        }
        composeRule.onNodeWithContentDescription("Back to home").assertIsDisplayed().performClick()
        assertTrue(clicked)
    }

    @Test
    fun homeShortcutCardsKeepTheirActions() {
        var destination = ""
        composeRule.setContent {
            DermaScanTheme {
                HomeScreen(
                    state = DermaScanUiState(),
                    contentPadding = PaddingValues(),
                    onTakePhoto = {},
                    onPickGallery = {},
                    onSelectSample = {},
                    onOpenModels = { destination = "models" },
                    onOpenLearn = { destination = "learn" },
                    onOpenAbcdeGuide = { destination = "guide" },
                    onOpenOnboarding = {},
                    onOpenDisclaimer = {},
                )
            }
        }
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Learn about your skin"))
        composeRule.onNodeWithText("Learn about your skin").performClick()
        assertEquals("learn", destination)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Explore the models"))
        composeRule.onNodeWithText("Explore the models").performClick()
        assertEquals("models", destination)
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("Get to know your skin"))
        composeRule.onNodeWithText("Get to know your skin").performClick()
        assertEquals("guide", destination)
    }

    @Test
    fun settingsDisplaysLanguageSelectorBesideLabel() {
        composeRule.setContent { DermaScanTheme { SettingsScreen(PaddingValues(), onOpenDisclaimer = {}) } }
        val label = composeRule.onNodeWithText("Language").fetchSemanticsNode().boundsInRoot
        val toggle = composeRule.onNodeWithText("EN").fetchSemanticsNode().boundsInRoot
        assertTrue(toggle.left > label.left)
        assertTrue(toggle.top < label.bottom)
        assertTrue(toggle.width >= 48f * composeRule.density.density)
        assertTrue(toggle.height >= 48f * composeRule.density.density)
    }

    @Test
    fun settingsStacksLanguageSelectorForLargeText() {
        composeRule.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply { fontScale = 1.5f }
            val density = LocalDensity.current.density
            CompositionLocalProvider(
                LocalConfiguration provides configuration,
                LocalDensity provides Density(density, fontScale = 1.5f),
            ) {
                DermaScanTheme { SettingsScreen(PaddingValues(), onOpenDisclaimer = {}) }
            }
        }
        val label = composeRule.onNodeWithText("Language").fetchSemanticsNode().boundsInRoot
        val toggle = composeRule.onNodeWithText("EN").fetchSemanticsNode().boundsInRoot
        assertTrue(toggle.top >= label.bottom)
    }

    @Test
    @Config(sdk = [34], qualifiers = "in-w360dp-h800dp")
    fun indonesianUsesHeatmapAndUpdatedModelInstruction() {
        val resources = ApplicationProvider.getApplicationContext<Context>().resources
        assertEquals("Heatmap", resources.getString(R.string.cam_mode_overlay))
        assertEquals("Opasitas heatmap", resources.getString(R.string.cam_opacity_cd))
        assertEquals("Unduh opsi yang diinginkan, lalu pilih pada kartunya.", resources.getString(R.string.models_gallery_intro))
    }
}
