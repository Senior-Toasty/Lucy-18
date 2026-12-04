package com.lucy.app.ui

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.ui.onboarding.OnboardingScreen
import com.lucy.app.ui.theme.LucyTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import uniffi.lucy_core.CurrencyInfo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp")
class OnboardingRedesignUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val sampleCurrencies = listOf(
        CurrencyInfo("USD", 2u, "US$", "US Dollar"),
        CurrencyInfo("EUR", 2u, "€", "Euro"),
        CurrencyInfo("GBP", 2u, "£", "British Pound"),
        CurrencyInfo("JPY", 0u, "¥", "Japanese Yen"),
        CurrencyInfo("KWD", 3u, "KD", "Kuwaiti Dinar"),
        CurrencyInfo("CAD", 2u, "CA$", "Canadian Dollar"),
    )

    @Test
    fun welcomeNavigationOpensNameStepWithoutShowingCurrencySelectionTogether() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithText("Welcome to Lucy").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()

        // Step 2A shows Name input only; currency search is separated into Step 2B
        composeRule.onNodeWithText("What should Lucy call you?").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_name_input").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_name_skip_button").assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_currency_search").assertCountEquals(0)
        composeRule.onAllNodesWithTag("onboarding_selected_currency_card").assertCountEquals(0)
    }

    @Test
    fun enterKeyOnNameInputAdvancesToCurrencyStepAndPreservesName() {
        var latestPreferredName = ""
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onPreferredNameChanged = { latestPreferredName = it },
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Lucas")
        composeRule.onNodeWithTag("onboarding_name_input").performImeAction()

        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("Nice to meet you, Lucas", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_selected_currency_card").assertIsDisplayed()
        assertEquals("Lucas", latestPreferredName)
    }

    @Test
    fun newlineEnterInputOnNameFieldStripsNewlineAndAdvancesToCurrencyStep() {
        var latestPreferredName = ""
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onPreferredNameChanged = { latestPreferredName = it },
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Nadia\n")

        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("Nice to meet you, Nadia", substring = true).assertIsDisplayed()
        assertEquals("Nadia", latestPreferredName)
    }

    @Test
    fun overlyLongNameShowsValidationFeedbackAndAllowsSkipWithoutForcingInput() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("A".repeat(55))
        composeRule.onNodeWithText("Please keep your name under 50 characters.").assertIsDisplayed()

        // Pressing Continue blocks progression and displays clear error banner
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithText("Name must be at most 50 characters.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("What should Lucy call you?").assertIsDisplayed()

        // Skip for now still lets user move past without being trapped
        composeRule.onNodeWithTag("onboarding_name_skip_button").performScrollTo().performClick()
        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
    }

    @Test
    fun skippingNameEntryIsAllowedAndCompletesWithFriendDefault() {
        var completedName: String? = null
        var completedCurrency: String? = null

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        completedName = name
                        completedCurrency = currency
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_skip_button")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        // Lands cleanly on Currency selection greeting with Friend
        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("Nice to meet you, Friend", substring = true).assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_account_skip_button").performClick()

        composeRule.onNodeWithText("You're All Set, Friend!").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_finish_button").performClick()

        assertEquals("Friend", completedName)
        assertEquals("USD", completedCurrency)
    }

    @Test
    fun currencySearchFiltersByNameIsoCodeSymbolAndHandlesEmptyRecovery() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "Sam",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Search by currency name
        composeRule.onNodeWithTag("onboarding_currency_search").performTextInput("Kuwaiti Dinar")
        composeRule.onNodeWithText("Showing 1 of 6 currencies").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_currency_option_KWD").assertIsDisplayed()
        composeRule.onAllNodesWithTag("onboarding_currency_option_USD").assertCountEquals(0)

        // Search by ISO code
        composeRule.onNodeWithTag("onboarding_currency_search").performTextReplacement("eur")
        composeRule.onNodeWithText("Showing 1 of 6 currencies").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_currency_option_EUR").assertIsDisplayed()

        // Search by symbol
        composeRule.onNodeWithTag("onboarding_currency_search").performTextReplacement("£")
        composeRule.onNodeWithText("Showing 1 of 6 currencies").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_currency_option_GBP").assertIsDisplayed().performClick()

        // Selected summary card reflects GBP even after switching search to empty state
        composeRule.onNodeWithTag("onboarding_currency_search").performTextReplacement("zzz_none")
        composeRule.onNodeWithTag("onboarding_currency_empty_state").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("British Pound").assertIsDisplayed()
        composeRule.onNodeWithText("GBP · 2 decimal places").assertIsDisplayed()

        // Clear search restores all currencies
        composeRule.onNodeWithTag("onboarding_currency_clear_empty").performScrollTo().performClick()
        composeRule.onNodeWithText("Showing 6 of 6 currencies").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_currency_option_GBP").performScrollTo().assertIsSelected()
    }

    @Test
    fun backNavigationAcrossStepsAndSubstepsPreservesNameCurrencyAndTheme() {
        var completedName: String? = null
        var completedCurrency: String? = null
        var completedTheme: String? = null

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        completedName = name
                        completedCurrency = currency
                        completedTheme = theme
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // Welcome -> Name (enter "Ari") -> Currency (select "JPY") -> Appearance (select "Midnight Indigo")
        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Ari")
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        composeRule.onNodeWithTag("onboarding_currency_option_JPY").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        composeRule.onNodeWithText("Midnight Indigo").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_live_preview_card").performScrollTo().assertIsDisplayed()

        // Back from Step 3 (Appearance) lands on Step 2B (Currency) with JPY preserved
        composeRule.onNodeWithTag("onboarding_back_button").performClick()
        composeRule.onNodeWithText("Choose your primary currency").assertIsDisplayed()
        composeRule.onNodeWithText("Japanese Yen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_currency_option_JPY").performScrollTo().assertIsSelected()

        // Back from Step 2B (Currency) lands on Step 2A (Name) with "Ari" preserved
        composeRule.onNodeWithTag("onboarding_back_button").performClick()
        composeRule.onNodeWithText("What should Lucy call you?").assertIsDisplayed()
        composeRule.onNodeWithText("Ari").assertIsDisplayed()

        // Forward again through Currency -> Appearance -> Guest -> Finalize with tutorial tour
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithText("Japanese Yen").assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithText("Preview: Midnight Indigo", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()

        // Step 4 Guest -> Step 5 Overview
        composeRule.onNodeWithTag("onboarding_account_skip_button").performClick()
        composeRule.onNodeWithText("You're All Set, Ari!").assertIsDisplayed()
        composeRule.onNodeWithText("Currency: JPY (¥)", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Account: Guest (Local only)", substring = true).performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_guide_stop_4").performScrollTo().performClick()
        composeRule.onNodeWithText("Quick App Preview · 5 of 8").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_finish_button").performClick()
        assertEquals("Ari", completedName)
        assertEquals("JPY", completedCurrency)
        assertEquals("midnight-indigo", completedTheme)
    }

    @Test
    fun completeAndStartTutorialCallbackTriggersAndReducedMotionDisabledTransitionsWork() {
        var startedTutorialName: String? = null

        composeRule.setContent {
            // Exercise animated transitions (reducedMotion = false) across sequential onboarding flow
            LucyTheme(themeId = "classic-lucy", reducedMotion = false) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { _, _, _ -> error("expected tutorial completion callback") },
                    onCompleteAndStartTutorial = { name, currency, theme ->
                        startedTutorialName = "$name:$currency:$theme"
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        composeRule.onNodeWithTag("onboarding_get_started_button").performClick()
        composeRule.onNodeWithTag("onboarding_name_input").performTextInput("Chloe")
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_currency_option_EUR").performScrollTo().performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_account_skip_button").performClick()

        composeRule.onNodeWithTag("onboarding_start_tutorial_button").performClick()
        assertEquals("Chloe:EUR:classic-lucy", startedTutorialName)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp")
    fun compactViewportPreserves48dpTouchTargetsAcrossSequentialPersonalizationAndOverview() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                OnboardingScreen(
                    initialName = "",
                    initialCurrency = "USD",
                    initialThemeId = "classic-lucy",
                    currencies = sampleCurrencies,
                    categoryCount = 13,
                    onComplete = { name, currency, theme ->
                        AppResult.Success(ProfileEntity(1, name, currency, "UTC", theme, 1L))
                    },
                )
            }
        }

        // Welcome -> Name
        composeRule.onNodeWithTag("onboarding_get_started_button").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("onboarding_name_skip_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_back_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_next_button").assertHeightIsAtLeast(48.dp).performClick()

        // Currency
        composeRule.onNodeWithTag("onboarding_currency_option_USD").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_next_button").assertHeightIsAtLeast(48.dp).performClick()

        // Appearance -> Guest -> Overview
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.onNodeWithTag("onboarding_account_skip_button").assertHeightIsAtLeast(48.dp).performClick()
        composeRule.onNodeWithTag("onboarding_finish_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("onboarding_start_tutorial_button").assertHeightIsAtLeast(48.dp)
        assertTrue(true)
    }
}
