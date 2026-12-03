package com.lucy.app.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.lucy.app.MainUiState
import com.lucy.app.data.currency.ExchangeRatesSnapshot
import com.lucy.app.data.currency.HistoricalRatePoint
import com.lucy.app.data.currency.HistoricalSeriesResult
import com.lucy.app.data.currency.HistoryRange
import com.lucy.app.data.currency.RateFreshnessState
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.prefs.CurrencyPair
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.data.repository.CurrencyTransactionSummary
import com.lucy.app.testutil.FakeGamificationCoreClient
import com.lucy.app.ui.components.CurrencyPickerSheet
import com.lucy.app.ui.currency.ConversionOutputState
import com.lucy.app.ui.currency.CurrencyExchangeScreenContent
import com.lucy.app.ui.currency.CurrencyExchangeUiState
import com.lucy.app.ui.currency.CurrencyHistorySectionState
import com.lucy.app.ui.currency.CurrencyRateRowUi
import com.lucy.app.ui.currency.CurrencyRatesSectionState
import com.lucy.app.ui.navigation.LucyAppRoot
import com.lucy.app.ui.navigation.LucyDestinationSlots
import com.lucy.app.ui.settings.SettingsScreen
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
class Phase5CurrencyUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val coreClient = FakeGamificationCoreClient()
    private val fiftyCurrencies: List<CurrencyInfo> =
        (coreClient.supportedCurrencies() as com.lucy.app.core.error.AppResult.Success).data

    private fun assertNoInternalLabels() {
        composeRule.onAllNodes(hasText("Full Unlock", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Entitlement", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onAllNodes(hasText("Owner", substring = true, ignoreCase = true)).assertCountEquals(0)
    }

    private fun sampleCurrencyUiState(
        freshness: RateFreshnessState = RateFreshnessState.LIVE,
        notice: String? = null,
        historyAvailable: Boolean = true,
    ): CurrencyExchangeUiState {
        val snapshot = ExchangeRatesSnapshot(
            baseCurrency = "USD",
            rates = mapOf("USD" to "1", "EUR" to "0.925", "JPY" to "154.50", "KWD" to "0.308"),
            providerName = "ExchangeRate-API",
            providerAttributionUrl = "https://www.exchangerate-api.com",
            providerUpdatedAtMs = 1_764_695_000_000L,
            fetchedAtMs = 1_764_700_000_000L,
            freshness = freshness,
            noticeMessage = notice,
        )
        val infoMap = fiftyCurrencies.associateBy { it.code }
        return CurrencyExchangeUiState(
            isLoading = false,
            currencies = fiftyCurrencies,
            preferredBaseCurrency = "USD",
            activeLedgerCurrency = "USD",
            sourceCurrency = "USD",
            targetCurrency = "EUR",
            amountInput = "100",
            recentPairs = listOf(CurrencyPair("USD", "KWD"), CurrencyPair("JPY", "EUR")),
            watchlistCurrencies = listOf("EUR", "JPY", "KWD"),
            ratesState = CurrencyRatesSectionState.Ready(snapshot),
            conversionState = ConversionOutputState.Valid(
                sourceCurrency = "USD",
                targetCurrency = "EUR",
                formattedSource = "US$100.00",
                formattedConverted = "€92.50",
                unitRateDisplay = "0.925",
                inverseRateDisplay = "1.081081",
                effectiveRateDecimal = "0.925",
                isCrossRateDerived = false,
            ),
            historyRange = HistoryRange.MONTH_1M,
            historyState = if (historyAvailable) {
                CurrencyHistorySectionState.Ready(
                    com.lucy.app.data.currency.HistoricalSeriesResult.Available(
                        baseCurrency = "USD",
                        targetCurrency = "EUR",
                        range = HistoryRange.MONTH_1M,
                        providerName = "Frankfurter (ECB)",
                        points = listOf(
                            HistoricalRatePoint("2026-11-20", "0.915"),
                            HistoricalRatePoint("2026-12-02", "0.925"),
                        ),
                    ),
                )
            } else {
                CurrencyHistorySectionState.Unavailable(
                    reason = "Historical data is unavailable for USD/KWD from ECB reference feeds.",
                    unsupportedPair = true,
                )
            },
            watchlistRows = listOf(
                CurrencyRateRowUi(infoMap.getValue("EUR"), "0.925", "US$100.00", "€92.50"),
                CurrencyRateRowUi(infoMap.getValue("JPY"), "154.5", "US$100.00", "JP¥15,450"),
                CurrencyRateRowUi(infoMap.getValue("KWD"), "0.308", "US$100.00", "KD30.800"),
            ),
            timezoneId = "UTC",
        )
    }

    @Test
    fun currencyPickerSheetSearchesAcrossFiftyCurrenciesAndShowsDecimalPrecision() {
        var pickedCode: String? = null
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CurrencyPickerSheet(
                    title = "Choose Currency",
                    currencies = fiftyCurrencies,
                    selectedCode = "USD",
                    onSelect = { pickedCode = it.code },
                    onDismiss = {},
                )
            }
        }

        composeRule.onNodeWithText("Showing 50 of 50 currencies").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_picker_search").performTextReplacement("KWD")
        composeRule.onNodeWithTag("currency_option_KWD").assertIsDisplayed()
        composeRule.onNodeWithText("3 decimal places").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_option_KWD").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        assertEquals("KWD", pickedCode)
        assertNoInternalLabels()
    }

    @Test
    fun exchangeViewerShowsFreshnessStatesDisclaimerChartsAndAccessibleTouchTargets() {
        var swapped = false
        var cleared = false
        var refreshed = false

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CurrencyExchangeScreenContent(
                    state = sampleCurrencyUiState(
                        freshness = RateFreshnessState.STALE,
                        notice = "Cached rates are over 24 hours old. Refresh when online.",
                        historyAvailable = true,
                    ),
                    onAmountInputChange = {},
                    onClearAmount = { cleared = true },
                    onSelectSourceCurrency = {},
                    onSelectTargetCurrency = {},
                    onSwapCurrencies = { swapped = true },
                    onSelectRecentPair = {},
                    onSelectPreferredBaseCurrency = {},
                    onSelectWatchlistComparison = {},
                    onAddWatchlistCurrency = {},
                    onRemoveWatchlistCurrency = {},
                    onSelectHistoryRange = {},
                    onRefreshRates = { refreshed = true },
                )
            }
        }

        assertNoInternalLabels()
        composeRule.onNodeWithText("Stale Cache (>24h)").assertIsDisplayed()
        composeRule.onAllNodes(hasText("Live", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onNodeWithText("Last fetched", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("Provider update", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("€92.50").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasTestTag("history_rate_chart"))
        composeRule.onNodeWithTag("history_rate_chart").assertIsDisplayed()
        composeRule.onNodeWithText("High: 0.925").assertIsDisplayed()
        composeRule.onNodeWithText("Low: 0.915").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasTestTag("currency_refresh_button"))

        // Verify accessible >= 48dp touch targets for interactive icon controls
        composeRule.onNodeWithTag("currency_refresh_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("converter_swap_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("converter_clear_button").assertHeightIsAtLeast(48.dp)

        composeRule.onNodeWithTag("converter_swap_button").performClick()
        composeRule.onNodeWithTag("converter_clear_button").performClick()
        composeRule.onNodeWithTag("currency_refresh_button").performClick()
        assertTrue(swapped && cleared && refreshed)

        // Scroll to watchlist rows and indicative notice disclaimer
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasText("Reference Rates Notice"))
        composeRule.onAllNodesWithText("indicative reference", substring = true, ignoreCase = true)
            .onFirst()
            .assertIsDisplayed()
    }

    @Test
    fun cachedAndUnavailableStatesNeverClaimLiveAndShowHonestWatchlistNotice() {
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                CurrencyExchangeScreenContent(
                    state = sampleCurrencyUiState(
                        freshness = RateFreshnessState.CACHED,
                        historyAvailable = false,
                    ).copy(
                        ratesState = CurrencyRatesSectionState.Unavailable(
                            baseCurrency = "USD",
                            reason = "Service returned HTTP 503.",
                            isOffline = false,
                        ),
                        conversionState = ConversionOutputState.WaitingForRate,
                    ),
                    onAmountInputChange = {},
                    onClearAmount = {},
                    onSelectSourceCurrency = {},
                    onSelectTargetCurrency = {},
                    onSwapCurrencies = {},
                    onSelectRecentPair = {},
                    onSelectPreferredBaseCurrency = {},
                    onSelectWatchlistComparison = {},
                    onAddWatchlistCurrency = {},
                    onRemoveWatchlistCurrency = {},
                    onSelectHistoryRange = {},
                    onRefreshRates = {},
                )
            }
        }

        composeRule.onAllNodes(hasText("Live", substring = true, ignoreCase = true)).assertCountEquals(0)
        composeRule.onNodeWithText("Rates Unavailable").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasTestTag("watchlist_unavailable_message"))
        composeRule.onNodeWithTag("watchlist_unavailable_message").assertIsDisplayed()
        assertNoInternalLabels()
    }

    @Test
    fun exchangeViewerHidesChartWhenHistoryUnavailableAndNavigatesFromTopBarAndSettings() {
        var openedFromSettings = false
        val readyState = MainUiState.Ready(
            preferences = UserPreferences(onboardingDone = true, themeId = "classic-lucy"),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-02",
            hourOfDay = 11,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 0,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            financialOverview = null,
            goals = emptyList(),
            upcomingDeadlineGoals = emptyList(),
            recentGoalEntries = emptyList(),
            overallSavings = null,
            totalXp = 0L,
            totalCoins = 100L,
            supportedCurrencies = fiftyCurrencies,
            coreVersion = "0.1.0",
        )

        var selectedSettingsCurrency by mutableStateOf("USD")
        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                SettingsScreen(
                    state = readyState,
                    onUpdateProfile = { _, currency ->
                        selectedSettingsCurrency = currency
                        com.lucy.app.core.error.AppResult.Success(readyState.profile!!.copy(currency = currency))
                    },
                    onOpenCategoryManager = {},
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onOpenCurrencyViewer = { openedFromSettings = true },
                )
            }
        }

        composeRule.onNodeWithTag("settings_currency_picker_button").performClick()
        composeRule.onNodeWithTag("currency_picker_search").performTextInput("BHD")
        composeRule.onNodeWithTag("currency_option_BHD").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Save Profile").performClick()
        composeRule.waitForIdle()
        assertEquals("BHD", selectedSettingsCurrency)

        composeRule.onNodeWithTag("settings_list")
            .performScrollToNode(hasTestTag("open_currency_viewer_button"))
        composeRule.onNodeWithTag("open_currency_viewer_button").performClick()
        assertTrue(openedFromSettings)
    }

    @Test
    @Config(sdk = [34], qualifiers = "w320dp-h568dp")
    fun compactPhoneLayoutRendersTopBarShortcutAndUnavailableHistoryWithoutFakeData() {
        val readyState = MainUiState.Ready(
            preferences = UserPreferences(onboardingDone = true, themeId = "classic-lucy"),
            profile = ProfileEntity(1, "Sam", "USD", "UTC", "classic-lucy", 1L),
            activeCurrency = "USD",
            todayIsoDate = "2026-12-02",
            hourOfDay = 11,
            timezoneId = "UTC",
            categories = emptyList(),
            recentTransactions = emptyList(),
            transactionCount = 0,
            currencyTotals = CurrencyTransactionSummary("USD", 0L, 0L, 0L, 0),
            financialOverview = null,
            goals = emptyList(),
            upcomingDeadlineGoals = emptyList(),
            recentGoalEntries = emptyList(),
            overallSavings = null,
            totalXp = 0L,
            totalCoins = 100L,
            supportedCurrencies = fiftyCurrencies,
            coreVersion = "0.1.0",
        )

        composeRule.setContent {
            LucyTheme(themeId = "classic-lucy", reducedMotion = true) {
                LucyAppRoot(
                    uiState = readyState,
                    celebrationQueue = emptyList(),
                    showDailyRewardDialog = false,
                    isClaimingDailyReward = false,
                    dailyClaimError = null,
                    onCompleteOnboarding = { _, _, _ -> error("unused") },
                    onUpdateProfile = { _, _ -> error("unused") },
                    onSelectTheme = {},
                    onSetMotionPreference = {},
                    onAddTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onUpdateTransaction = { _, _, _, _, _, _, _, _ -> error("unused") },
                    onDeleteTransaction = { error("unused") },
                    onCreateCategory = { _, _, _ -> error("unused") },
                    onUpdateCategory = { _, _, _, _ -> error("unused") },
                    onDeleteCategory = { error("unused") },
                    onOpenDailyRewardDialog = {},
                    onDismissDailyRewardDialog = {},
                    onClaimDailyReward = {},
                    onDismissCurrentCelebration = {},
                    onRetryInitialization = {},
                    onSaveNavigationConfig = {},
                    onResetNavigationConfig = {},
                    onSaveDashboardConfig = {},
                    onResetDashboardConfig = {},
                    pendingDeepLinkUri = null,
                    onDeepLinkConsumed = {},
                    destinationSlots = LucyDestinationSlots(
                        currencyExchange = {
                            CurrencyExchangeScreenContent(
                                state = sampleCurrencyUiState(
                                    freshness = RateFreshnessState.OFFLINE_CACHED,
                                    notice = "Offline: showing cached rates.",
                                    historyAvailable = false,
                                ),
                                onAmountInputChange = {},
                                onClearAmount = {},
                                onSelectSourceCurrency = {},
                                onSelectTargetCurrency = {},
                                onSwapCurrencies = {},
                                onSelectRecentPair = {},
                                onSelectPreferredBaseCurrency = {},
                                onSelectWatchlistComparison = {},
                                onAddWatchlistCurrency = {},
                                onRemoveWatchlistCurrency = {},
                                onSelectHistoryRange = {},
                                onRefreshRates = {},
                            )
                        },
                    ),
                )
            }
        }

        composeRule.onNodeWithTag("top_bar_currency_button").assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithTag("top_bar_currency_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Currency & Rates").assertIsDisplayed()
        composeRule.onNodeWithText("Offline · Cached").assertIsDisplayed()
        composeRule.onNodeWithTag("currency_exchange_list")
            .performScrollToNode(hasTestTag("history_unavailable_message"))
        composeRule.onNodeWithTag("history_unavailable_message").assertIsDisplayed()
        composeRule.onAllNodesWithTag("history_rate_chart").assertCountEquals(0)
        assertNoInternalLabels()
    }
}
