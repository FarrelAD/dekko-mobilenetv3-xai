package com.farrelad.dekko.ui

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.farrelad.dekko.ui.components.DermaNavigation
import com.farrelad.dekko.ui.state.DermaTab
import com.farrelad.dekko.ui.theme.DermaScanTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DermaNavigationTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun cameraActionAndDestinationsRemainDistinct() {
        var selectedTab: DermaTab? = null
        var cameraClicks = 0
        composeRule.setContent {
            DermaScanTheme {
                DermaNavigation(
                    active = DermaTab.HOME,
                    onSelect = { selectedTab = it },
                    onTakePhoto = { cameraClicks++ },
                )
            }
        }

        composeRule.onNodeWithText("Home").assertIsSelected()
        val cameraCenter = composeRule.onNodeWithContentDescription("Take a photo").fetchSemanticsNode().boundsInRoot.center.x
        val screenCenter = composeRule.onRoot().fetchSemanticsNode().boundsInRoot.center.x
        assertEquals(screenCenter, cameraCenter, 1f)
        composeRule.onNodeWithContentDescription("Take a photo").performClick()
        assertEquals(1, cameraClicks)
        assertEquals(null, selectedTab)
        composeRule.onNodeWithText("Learn").performClick()
        assertEquals(DermaTab.LEARN, selectedTab)
        composeRule.onNodeWithText("Models").performClick()
        assertEquals(DermaTab.LAB, selectedTab)
        composeRule.onNodeWithText("Settings").performClick()
        assertEquals(DermaTab.SETTINGS, selectedTab)
    }
}
