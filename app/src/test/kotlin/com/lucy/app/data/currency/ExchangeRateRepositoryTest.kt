package com.lucy.app.data.currency

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExchangeRateRepositoryTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var prefsRepository: UserPreferencesRepository
    private val fakeCore = FakeGamificationCoreClient()

    private var fakeNowMs: Long = 1_764_700_000_000L
    private var fakeTodayIso: String = "2026-12-02"
    private var fakeOnline: Boolean = true

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long = fakeNowMs
        override fun todayIsoLocalDate(): String = fakeTodayIso
        override fun timezoneId(): String = "UTC"
    }

    private val connectivity = object : ConnectivityObserver {
        override fun isOnline(): Boolean = fakeOnline
    }

    @Before
    fun setUp() {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tmpFolder.newFile("fx_repo_test.preferences_pb") },
        )
        prefsRepository = UserPreferencesRepository(dataStore)
    }

    @Test
    fun parsesOpenErApiAndFrankfurterJsonStrictlyAndRejectsInvalidRates() {
        val erJson = """
            {
              "result": "success",
              "provider": "https://www.exchangerate-api.com",
              "time_last_update_unix": 1764691200,
              "time_next_update_unix": 1764777600,
              "base_code": "USD",
              "rates": {
                "USD": 1,
                "EUR": 0.92451,
                "JPY": 154.55,
                "KWD": 0.307125,
                "BAD": -5.0,
                "ZERO": 0,
                "STR": "NaN"
              }
            }
        """.trimIndent()

        val parsed = ExchangeRateJsonParser.parseOpenErApiJson(erJson, "USD", fetchedAtMs = 1_000L)
        assertTrue(parsed is ExchangeRateNetworkResponse.Success)
        val snapshot = (parsed as ExchangeRateNetworkResponse.Success).data
        assertEquals("USD", snapshot.baseCurrency)
        assertEquals("0.92451", snapshot.rates["EUR"])
        assertEquals("154.55", snapshot.rates["JPY"])
        assertEquals("0.307125", snapshot.rates["KWD"])
        assertFalse(snapshot.rates.containsKey("BAD"))
        assertFalse(snapshot.rates.containsKey("ZERO"))
        assertFalse(snapshot.rates.containsKey("STR"))
        assertEquals(1764691200_000L, snapshot.providerUpdatedAtMs)

        val errorJson = """{"result":"error","error-type":"unsupported-code"}"""
        val errResp = ExchangeRateJsonParser.parseOpenErApiJson(errorJson, "XYZ", fetchedAtMs = 1_000L)
        assertTrue(errResp is ExchangeRateNetworkResponse.HttpError && errResp.unsupportedPair)

        val frankHistoryJson = """
            {
              "amount": 1.0,
              "base": "USD",
              "start_date": "2026-11-28",
              "end_date": "2026-12-01",
              "rates": {
                "2026-12-01": {"EUR": 0.9255},
                "2026-11-28": {"EUR": 0.9210},
                "2026-11-29": {"EUR": -1}
              }
            }
        """.trimIndent()
        val history = ExchangeRateJsonParser.parseFrankfurterHistoryJson(frankHistoryJson, "EUR")
        assertTrue(history is ExchangeRateNetworkResponse.Success)
        val points = (history as ExchangeRateNetworkResponse.Success).data
        assertEquals(2, points.size)
        assertEquals("2026-11-28" to "0.921", points[0].dateIso to points[0].rateDecimal)
        assertEquals("2026-12-01" to "0.9255", points[1].dateIso to points[1].rateDecimal)
    }

    @Test
    fun cachesLiveResponsesForTwelveHoursAndDetectsStaleAndOfflineCrossRates() = runTest {
        val network = StubExchangeRateNetworkClient()
        network.openErHandler = { base, fetchedAt ->
            ExchangeRateNetworkResponse.Success(
                CachedExchangeRateSnapshot(
                    baseCurrency = base,
                    rates = mapOf("USD" to "1", "EUR" to "0.90", "ZAR" to "18.00", "KWD" to "0.308"),
                    providerName = ExchangeRateJsonParser.OPEN_ER_PROVIDER_NAME,
                    providerAttributionUrl = ExchangeRateJsonParser.OPEN_ER_ATTRIBUTION_URL,
                    providerUpdatedAtMs = fetchedAt - 10_000L,
                    fetchedAtMs = fetchedAt,
                ),
            )
        }

        val repo = ExchangeRateRepository(network, prefsRepository, fakeCore, connectivity, clock)

        // 1. First load fetches live
        val live = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.LIVE, live.snapshot.freshness)
        assertEquals("0.90", live.snapshot.rateFor("EUR"))
        assertEquals(1, network.openErCallCount)

        // 2. Load 2 hours later hits 12h fresh cache without network call
        fakeNowMs += 2L * 60L * 60L * 1000L
        val cached = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.CACHED, cached.snapshot.freshness)
        assertEquals(1, network.openErCallCount)

        // 3. Offline within cache window shows OFFLINE_CACHED
        fakeOnline = false
        val offlineFresh = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.OFFLINE_CACHED, offlineFresh.snapshot.freshness)

        // 4. Offline uncached base EUR derives cross rates via Rust from cached USD snapshot
        val offlineDerived = repo.loadRates("EUR") as ExchangeRateLoadResult.Ready
        assertTrue(offlineDerived.snapshot.isDerivedFromCrossRate)
        assertEquals("USD", offlineDerived.snapshot.derivedFromBaseCurrency)
        assertEquals("20", offlineDerived.snapshot.rateFor("ZAR"))
        assertEquals(RateFreshnessState.OFFLINE_CACHED, offlineDerived.snapshot.freshness)

        // 5. Advance > 24h while providers fail -> STALE warning banner
        fakeOnline = true
        fakeNowMs += 26L * 60L * 60L * 1000L
        network.openErHandler = { _, _ -> ExchangeRateNetworkResponse.NetworkFailure("Timeout", true) }
        network.frankfurterHandler = { _, _ -> ExchangeRateNetworkResponse.HttpError(503, "Service unavailable") }

        val stale = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.STALE, stale.snapshot.freshness)
        assertTrue(stale.snapshot.noticeMessage?.contains("24 hours", ignoreCase = true) == true)

        // 6. Force refresh once online & recovered hits live feed
        network.openErHandler = { base, fetchedAt ->
            ExchangeRateNetworkResponse.Success(
                CachedExchangeRateSnapshot(
                    baseCurrency = base,
                    rates = mapOf("USD" to "1", "EUR" to "0.93", "JPY" to "155.1"),
                    providerName = ExchangeRateJsonParser.OPEN_ER_PROVIDER_NAME,
                    providerAttributionUrl = ExchangeRateJsonParser.OPEN_ER_ATTRIBUTION_URL,
                    providerUpdatedAtMs = fetchedAt,
                    fetchedAtMs = fetchedAt,
                ),
            )
        }
        val refreshed = repo.loadRates("USD", forceRefresh = true) as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.LIVE, refreshed.snapshot.freshness)
        assertEquals("0.93", refreshed.snapshot.rateFor("EUR"))
    }

    @Test
    fun fallsBackToFrankfurterWhenPrimaryFailsAndReturnsUnavailableWithoutCache() = runTest {
        val network = StubExchangeRateNetworkClient().apply {
            openErHandler = { _, _ -> ExchangeRateNetworkResponse.HttpError(429, "Rate limited") }
            frankfurterHandler = { base, fetchedAt ->
                ExchangeRateNetworkResponse.Success(
                    CachedExchangeRateSnapshot(
                        baseCurrency = base,
                        rates = mapOf("USD" to "1", "EUR" to "0.918"),
                        providerName = ExchangeRateJsonParser.FRANKFURTER_PROVIDER_NAME,
                        providerAttributionUrl = ExchangeRateJsonParser.FRANKFURTER_ATTRIBUTION_URL,
                        providerUpdatedAtMs = fetchedAt,
                        fetchedAtMs = fetchedAt,
                    ),
                )
            }
        }
        val repo = ExchangeRateRepository(network, prefsRepository, fakeCore, connectivity, clock)

        val fallback = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.LIVE, fallback.snapshot.freshness)
        assertEquals(ExchangeRateJsonParser.FRANKFURTER_PROVIDER_NAME, fallback.snapshot.providerName)
        assertEquals("0.918", fallback.snapshot.rateFor("EUR"))

        // Clear cache and force all providers to fail -> Unavailable
        prefsRepository.clearFxRatesCache()
        network.frankfurterHandler = { _, _ -> ExchangeRateNetworkResponse.NetworkFailure("Offline", true) }
        val unavailable = repo.loadRates("USD")
        assertTrue(unavailable is ExchangeRateLoadResult.Unavailable)

        // Historical series handles unsupported pair, <2 points, caching, and offline states cleanly
        network.historyHandler = { _, _, _, _ ->
            ExchangeRateNetworkResponse.HttpError(404, "Not found", unsupportedPair = true)
        }
        val histUnsupported = repo.loadHistoricalRates("USD", "TWD", HistoryRange.MONTH_1M)
        assertTrue(histUnsupported is HistoricalSeriesResult.Unavailable && histUnsupported.unsupportedPair)

        // Fewer than 2 real points -> Unavailable (no synthetic/invented chart values)
        network.historyHandler = { _, _, _, _ ->
            ExchangeRateNetworkResponse.Success(listOf(HistoricalRatePoint("2026-12-01", "0.925")))
        }
        val histSingle = repo.loadHistoricalRates("USD", "EUR", HistoryRange.WEEK_7D)
        assertTrue(histSingle is HistoricalSeriesResult.Unavailable)

        // >=2 real points cached per (base, target, range, todayIso), bypassed only on forceRefresh
        val callsBeforeCache = network.historyCallCount
        network.historyHandler = { _, _, _, _ ->
            ExchangeRateNetworkResponse.Success(
                listOf(
                    HistoricalRatePoint("2026-11-26", "0.915"),
                    HistoricalRatePoint("2026-12-02", "0.925"),
                ),
            )
        }
        val histFresh = repo.loadHistoricalRates("USD", "EUR", HistoryRange.WEEK_7D) as HistoricalSeriesResult.Available
        assertFalse(histFresh.isCached)
        assertEquals(callsBeforeCache + 1, network.historyCallCount)

        val histCached = repo.loadHistoricalRates("USD", "EUR", HistoryRange.WEEK_7D) as HistoricalSeriesResult.Available
        assertTrue(histCached.isCached)
        assertEquals(callsBeforeCache + 1, network.historyCallCount)

        val histForced = repo.loadHistoricalRates("USD", "EUR", HistoryRange.WEEK_7D, forceRefresh = true) as HistoricalSeriesResult.Available
        assertFalse(histForced.isCached)
        assertEquals(callsBeforeCache + 2, network.historyCallCount)

        // Different pair uncached while offline -> Unavailable
        fakeOnline = false
        val histOffline = repo.loadHistoricalRates("USD", "GBP", HistoryRange.WEEK_7D)
        assertTrue(histOffline is HistoricalSeriesResult.Unavailable && !histOffline.unsupportedPair)
    }

    @Test
    fun respectsProviderNextUpdateTimestampAfterMinimumCooldown() = runTest {
        val network = StubExchangeRateNetworkClient()
        var callIndex = 0
        network.openErHandler = { base, fetchedAt ->
            callIndex += 1
            ExchangeRateNetworkResponse.Success(
                CachedExchangeRateSnapshot(
                    baseCurrency = base,
                    rates = mapOf("USD" to "1", "EUR" to if (callIndex == 1) "0.90" else "0.91"),
                    providerName = ExchangeRateJsonParser.OPEN_ER_PROVIDER_NAME,
                    providerAttributionUrl = ExchangeRateJsonParser.OPEN_ER_ATTRIBUTION_URL,
                    providerUpdatedAtMs = fetchedAt,
                    fetchedAtMs = fetchedAt,
                    nextUpdateAtMs = fetchedAt + 30L * 60L * 1000L,
                ),
            )
        }
        val repo = ExchangeRateRepository(network, prefsRepository, fakeCore, connectivity, clock)

        val first = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals("0.90", first.snapshot.rateFor("EUR"))
        assertEquals(1, network.openErCallCount)

        // Within provider nextUpdateAtMs (+10m): serves cached
        fakeNowMs += 10L * 60L * 1000L
        val cached = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.CACHED, cached.snapshot.freshness)
        assertEquals(1, network.openErCallCount)

        // Past provider nextUpdateAtMs (+35m total): refreshes once cleanly
        fakeNowMs += 25L * 60L * 1000L
        val updated = repo.loadRates("USD") as ExchangeRateLoadResult.Ready
        assertEquals(RateFreshnessState.LIVE, updated.snapshot.freshness)
        assertEquals("0.91", updated.snapshot.rateFor("EUR"))
        assertEquals(2, network.openErCallCount)
    }
}

private class StubExchangeRateNetworkClient : ExchangeRateNetworkClient {
    var openErCallCount: Int = 0
    var historyCallCount: Int = 0
    var openErHandler: (String, Long) -> ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> = { _, _ ->
        ExchangeRateNetworkResponse.NetworkFailure("Not configured", true)
    }
    var frankfurterHandler: (String, Long) -> ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> = { _, _ ->
        ExchangeRateNetworkResponse.NetworkFailure("Not configured", true)
    }
    var historyHandler: (String, String, String, String) -> ExchangeRateNetworkResponse<List<HistoricalRatePoint>> =
        { _, _, _, _ -> ExchangeRateNetworkResponse.InvalidPayload("Empty") }

    override suspend fun fetchLatestFromOpenErApi(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> {
        openErCallCount += 1
        return openErHandler(baseCurrency, fetchedAtMs)
    }

    override suspend fun fetchLatestFromFrankfurter(
        baseCurrency: String,
        fetchedAtMs: Long,
    ): ExchangeRateNetworkResponse<CachedExchangeRateSnapshot> = frankfurterHandler(baseCurrency, fetchedAtMs)

    override suspend fun fetchHistoryFromFrankfurter(
        baseCurrency: String,
        targetCurrency: String,
        startDateIso: String,
        endDateIso: String,
    ): ExchangeRateNetworkResponse<List<HistoricalRatePoint>> {
        historyCallCount += 1
        return historyHandler(baseCurrency, targetCurrency, startDateIso, endDateIso)
    }
}
