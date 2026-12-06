package com.lucy.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.lucy.app.ui.adaptive.LucyAdaptiveTwoPane
import com.lucy.app.ui.navigation.HomeRoute
import com.lucy.app.ui.navigation.LucyAdaptiveNavigationRail
import com.lucy.app.ui.navigation.NavigationTabCatalog
import com.lucy.app.ui.adaptive.LucyResponsiveContent
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class ResponsiveLayoutUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun twoPaneStacksVerticallyOnCompactWidth() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LucyAdaptiveTwoPane(
                        first = { Text("Compact left", modifier = Modifier.testTag("pane_left")) },
                        second = { Text("Compact right", modifier = Modifier.testTag("pane_right")) },
                    )
                }
            }
        }

        val left = composeRule.onNodeWithTag("pane_left").assertIsDisplayed().getBoundsInRoot()
        val right = composeRule.onNodeWithTag("pane_right").assertIsDisplayed().getBoundsInRoot()
        assertTrue(
            "Expected the second pane below the first on compact widths",
            right.top >= left.bottom,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h900dp")
    fun navigationRailExposesTopLevelDestinationsOnExpandedWidth() {
        var selectedRoute: Any? = null
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LucyAdaptiveNavigationRail(
                        tabs = NavigationTabCatalog.entries,
                        currentDestination = null,
                        onSelect = { selectedRoute = it },
                    )
                }
            }
        }

        composeRule.onNodeWithTag("bottom_nav_home").assertIsDisplayed().performClick()
        assertTrue("Expected the rail to forward the Home route", selectedRoute == HomeRoute)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w900dp-h900dp")
    fun twoPaneSplitsIntoColumnsOnExpandedWidth() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LucyAdaptiveTwoPane(
                        first = { Text("Expanded left", modifier = Modifier.testTag("pane_left")) },
                        second = { Text("Expanded right", modifier = Modifier.testTag("pane_right")) },
                    )
                }
            }
        }

        val left = composeRule.onNodeWithTag("pane_left").assertIsDisplayed().getBoundsInRoot()
        val right = composeRule.onNodeWithTag("pane_right").assertIsDisplayed().getBoundsInRoot()
        assertTrue(
            "Expected the second pane to the right of the first on expanded widths",
            right.left > left.left,
        )
        assertTrue(
            "Expected both panes to start on the same row",
            right.top == left.top,
        )
    }

    @Test
    @Config(sdk = [34], qualifiers = "w1200dp-h900dp")
    fun responsiveContentKeepsReadableWidthAndCentresOnLargeScreens() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    LucyResponsiveContent {
                        Text("Readable content", modifier = Modifier.testTag("responsive_content"))
                    }
                }
            }
        }

        val bounds = composeRule.onNodeWithTag("responsive_content")
            .assertIsDisplayed()
            .getBoundsInRoot()
        assertTrue("Expected content to be inset from the large-screen edge", bounds.left > 0.dp)
        assertTrue(
            "Expected content width to stay within the readable maximum",
            bounds.right - bounds.left <= 1200.dp,
        )
    }
}
