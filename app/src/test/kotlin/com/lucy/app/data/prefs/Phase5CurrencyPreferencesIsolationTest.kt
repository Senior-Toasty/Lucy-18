package com.lucy.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.backup.BackupRepository
import com.lucy.app.data.cloud.AccountDeletionGatewayResult
import com.lucy.app.data.cloud.AuthRepository
import com.lucy.app.data.cloud.CloudAuthGateway
import com.lucy.app.data.cloud.CloudAuthState
import com.lucy.app.data.cloud.CloudAuthUser
import com.lucy.app.data.cloud.NoOpCloudSyncScheduler
import com.lucy.app.data.currency.CachedExchangeRateSnapshot
import com.lucy.app.data.currency.FxRateCacheCodec
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.repository.GamificationRepository
import com.lucy.app.data.repository.ProfileRepository
import com.lucy.app.testutil.FakeGamificationCoreClient
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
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
class Phase5CurrencyPreferencesIsolationTest {

    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepository: UserPreferencesRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var backupRepository: BackupRepository
    private val fakeCore = FakeGamificationCoreClient()
    private val authGateway = FakeCurrencyIsolationAuthGateway()

    private val clock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_764_700_000_000L
        override fun todayIsoLocalDate(): String = "2026-12-02"
        override fun timezoneId(): String = "UTC"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tmpFolder.newFile("phase5_currency_isolation.preferences_pb") },
        )
        prefsRepository = UserPreferencesRepository(dataStore)
        authRepository = AuthRepository(
            authGateway = authGateway,
            db = db,
            syncDao = db.syncDao(),
            preferencesRepository = prefsRepository,
            syncScheduler = NoOpCloudSyncScheduler,
        )
        backupRepository = BackupRepository(
            db = db,
            profileDao = db.profileDao(),
            categoryDao = db.categoryDao(),
            goalDao = db.goalDao(),
            transactionDao = db.transactionDao(),
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            preferencesRepository = prefsRepository,
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun codecsHandleRoundTripCorruptionAndSizeCapsSafely() {
        val config = CurrencyPreferencesConfig(
            preferredBaseCurrency = "jpy",
            sourceCurrency = "jpy",
            targetCurrency = "kwd",
            watchlistCurrencies = listOf("JPY", "USD", "EUR", "USD", "KWD"),
            recentPairs = listOf(CurrencyPair("jpy", "kwd"), CurrencyPair("usd", "usd")),
        )
        val encoded = CurrencyConfigCodec.encode(config)
        val decoded = CurrencyConfigCodec.decodeOrDefault(encoded)

        assertEquals("JPY", decoded.preferredBaseCurrency)
        assertEquals("JPY", decoded.sourceCurrency)
        assertEquals("KWD", decoded.targetCurrency)
        // Base currency JPY excluded from watchlist and duplicates stripped
        assertEquals(listOf("USD", "EUR", "KWD"), decoded.watchlistCurrencies)
        // Self-pair USD->USD stripped
        assertEquals(listOf(CurrencyPair("JPY", "KWD")), decoded.recentPairs)

        assertEquals(CurrencyPreferencesConfig.DEFAULT, CurrencyConfigCodec.decodeOrDefault("not-json"))
        assertEquals(emptyMap<String, CurrencyPreferencesConfig>(), CurrencyConfigCodec.decodeAccountMap("{broken"))

        // FX cache codec rejects invalid rates and preserves valid ones
        val cache = mapOf(
            "usd" to CachedExchangeRateSnapshot(
                baseCurrency = "USD",
                rates = mapOf("EUR" to "0.9200", "BAD" to "-1", "ZERO" to "0"),
                providerName = "ExchangeRate-API",
                providerAttributionUrl = "https://www.exchangerate-api.com",
                fetchedAtMs = 1_000L,
            ),
        )
        val decodedCache = FxRateCacheCodec.decodeOrEmpty(FxRateCacheCodec.encode(cache))
        assertEquals("0.92", decodedCache["USD"]?.rates?.get("EUR"))
        assertFalse(decodedCache["USD"]?.rates?.containsKey("BAD") == true)
        assertFalse(decodedCache["USD"]?.rates?.containsKey("ZERO") == true)
        assertTrue(FxRateCacheCodec.decodeOrEmpty("{corrupt").isEmpty())
    }

    @Test
    fun isolatesCurrencyPreferencesAcrossGuestAccountsBackupAndDeletion() = runTest {
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        val profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepository,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = fakeCore,
            clockProvider = clock,
        )
        profileRepo.completeOnboarding("Guest", "USD", "classic-lucy")
        prefsRepository.setOnboardingDone(true)

        val guestConfig = CurrencyPreferencesConfig(
            preferredBaseCurrency = "JPY",
            sourceCurrency = "JPY",
            targetCurrency = "KWD",
            watchlistCurrencies = listOf("USD", "EUR"),
            recentPairs = listOf(CurrencyPair("JPY", "KWD")),
        )
        val aliceConfig = CurrencyPreferencesConfig(
            preferredBaseCurrency = "GBP",
            sourceCurrency = "GBP",
            targetCurrency = "CHF",
            watchlistCurrencies = listOf("EUR", "USD"),
            recentPairs = listOf(CurrencyPair("GBP", "CHF")),
        )
        val bobConfig = CurrencyPreferencesConfig(
            preferredBaseCurrency = "ZAR",
            sourceCurrency = "ZAR",
            targetCurrency = "AUD",
            watchlistCurrencies = listOf("USD"),
            recentPairs = listOf(CurrencyPair("ZAR", "AUD")),
        )

        prefsRepository.saveCurrencyConfig(null, guestConfig)
        prefsRepository.saveCurrencyConfig("uid_alice", aliceConfig)
        prefsRepository.saveCurrencyConfig("uid_bob", bobConfig)

        var prefs = prefsRepository.preferencesFlow.first()
        assertEquals("JPY", prefs.currencyConfigFor(null).preferredBaseCurrency)
        assertEquals("GBP", prefs.currencyConfigFor("uid_alice").preferredBaseCurrency)
        assertEquals("ZAR", prefs.currencyConfigFor("uid_bob").preferredBaseCurrency)

        // Backup export & restore preserves scoped currency configs
        val exportedJson = (backupRepository.exportBackupJson() as AppResult.Success).data
        val restoreRes = backupRepository.importBackupJson(exportedJson)
        assertTrue(restoreRes is AppResult.Success)
        prefs = prefsRepository.preferencesFlow.first()
        assertEquals("JPY", prefs.currencyConfigFor(null).preferredBaseCurrency)
        assertEquals("GBP", prefs.currencyConfigFor("uid_alice").preferredBaseCurrency)
        assertEquals("ZAR", prefs.currencyConfigFor("uid_bob").preferredBaseCurrency)

        // Account deletion for Alice clears only Alice's currency config
        prefsRepository.setLastCloudAccountSession("uid_alice", "alice@lucy.test")
        authGateway.currentUser = CloudAuthUser(
            uid = "uid_alice",
            email = "alice@lucy.test",
            displayName = "Alice",
            providerIds = listOf("password"),
            isNewUser = false,
        )
        val delRes = authRepository.deleteAccount()
        assertEquals(AppResult.Success(AccountDeletionGatewayResult.Deleted), delRes)

        prefs = prefsRepository.preferencesFlow.first()
        assertEquals(CurrencyPreferencesConfig.DEFAULT, prefs.currencyConfigFor("uid_alice"))
        assertEquals("JPY", prefs.currencyConfigFor(null).preferredBaseCurrency)
        assertEquals("ZAR", prefs.currencyConfigFor("uid_bob").preferredBaseCurrency)
    }

    @Test
    fun resetsToDefaultSafelyWhenCorruptedCurrencyPreferencesAreStored() = runTest {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
            produceFile = { tmpFolder.newFile("phase5_corrupt_prefs.preferences_pb") },
        )
        dataStore.edit {
            it[stringPreferencesKey("guest_currency_config_json")] = "{corrupt"
            it[stringPreferencesKey("account_currency_configs_json")] = "corrupt"
        }
        val repo = UserPreferencesRepository(dataStore)
        val prefs = repo.preferencesFlow.first()
        assertEquals(CurrencyPreferencesConfig.DEFAULT, prefs.currencyConfigFor(null))
        assertEquals(CurrencyPreferencesConfig.DEFAULT, prefs.currencyConfigFor("uid_any"))
    }
}

private class FakeCurrencyIsolationAuthGateway : CloudAuthGateway {
    private val stateFlow = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
    override val authStateFlow: Flow<CloudAuthState> = stateFlow

    var currentUser: CloudAuthUser? = null
        set(value) {
            field = value
            stateFlow.value = if (value == null) CloudAuthState.SignedOut else CloudAuthState.SignedIn(value)
        }

    override fun currentUser(): CloudAuthUser? = currentUser

    override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
        AppResult.Success(
            CloudAuthUser(
                uid = "uid_alice",
                email = email,
                displayName = "Alice",
                providerIds = listOf("password"),
                isNewUser = true,
            ),
        )

    override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> =
        AppResult.Success(
            CloudAuthUser(
                uid = "uid_alice",
                email = email,
                displayName = "Alice",
                providerIds = listOf("password"),
                isNewUser = false,
            ),
        )

    override suspend fun sendPasswordReset(email: String): AppResult<Unit> = AppResult.Success(Unit)

    override suspend fun deleteAccount(): AppResult<AccountDeletionGatewayResult> {
        currentUser = null
        return AppResult.Success(AccountDeletionGatewayResult.Deleted)
    }

    override suspend fun reauthenticateAndDeleteAccount(email: String, password: String): AppResult<Unit> {
        currentUser = null
        return AppResult.Success(Unit)
    }

    override suspend fun signOut(): AppResult<Unit> {
        currentUser = null
        return AppResult.Success(Unit)
    }
}
