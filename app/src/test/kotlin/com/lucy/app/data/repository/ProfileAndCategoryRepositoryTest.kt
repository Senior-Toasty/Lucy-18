package com.lucy.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.NativeLucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
class ProfileAndCategoryRepositoryTest {
    @get:Rule
    val tmpFolder = TemporaryFolder()

    private lateinit var db: AppDatabase
    private lateinit var prefsRepo: UserPreferencesRepository
    private lateinit var profileRepo: ProfileRepository
    private lateinit var categoryRepo: CategoryRepository

    private val fixedClock = object : ClockProvider {
        override fun nowEpochMs(): Long = 1_700_000_000_000L
        override fun todayIsoLocalDate(): String = "2026-11-29"
        override fun timezoneId(): String = "America/Los_Angeles"
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .addCallback(AppDatabase.seedCallback())
            .allowMainThreadQueries()
            .build()
        prefsRepo = UserPreferencesRepository(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
                produceFile = { tmpFolder.newFile("profile_prefs.preferences_pb") },
            ),
        )
        val client = NativeLucyCoreClient()
        val gamificationRepo = GamificationRepository(
            db = db,
            rewardLedgerDao = db.rewardLedgerDao(),
            achievementDao = db.achievementDao(),
            dailyClaimDao = db.dailyClaimDao(),
            streakStateDao = db.streakStateDao(),
            profileDao = db.profileDao(),
            transactionDao = db.transactionDao(),
            goalDao = db.goalDao(),
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        profileRepo = ProfileRepository(
            db = db,
            profileDao = db.profileDao(),
            preferencesRepository = prefsRepo,
            gamificationRepository = gamificationRepo,
            lucyCoreClient = client,
            clockProvider = fixedClock,
        )
        categoryRepo = CategoryRepository(
            db = db,
            categoryDao = db.categoryDao(),
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun onboardingPersistsProfileAndRejectsBlankNameOrInvalidCurrency() = runTest {
        val blankRes = profileRepo.completeOnboarding("   ", "USD", "classic-lucy")
        assertTrue(blankRes is AppResult.Failure && blankRes.error is AppError.Validation)

        val badCurrency = profileRepo.completeOnboarding("Alex", "ZZZ", "classic-lucy")
        assertTrue(badCurrency is AppResult.Failure && badCurrency.error is AppError.Validation)

        val success = profileRepo.completeOnboarding("  Alex  ", "zar", "midnight-indigo")
        assertTrue(success is AppResult.Success)
        val profile = (success as AppResult.Success).data
        assertEquals("Alex", profile.displayName)
        assertEquals("ZAR", profile.currency)
        assertEquals("midnight-indigo", profile.themeId)

        val prefs = prefsRepo.preferencesFlow.first()
        assertTrue(prefs.onboardingDone)
        assertEquals("midnight-indigo", prefs.themeId)
    }

    @Test
    fun categoriesProtectDefaultsRejectDuplicatesAndPreserveTransactionsOnDelete() = runTest {
        // Trigger seed
        assertEquals(13, categoryRepo.observeCategories().first().size)

        val dupDefault = categoryRepo.createCategory("food & dining", "🍔", "#ef4444")
        assertTrue(dupDefault is AppResult.Failure && dupDefault.error is AppError.Validation)

        val delDefault = categoryRepo.deleteCategory("cat_food")
        assertTrue(delDefault is AppResult.Failure)

        val created = categoryRepo.createCategory("Coffee", "☕", "#8B5CF6") as AppResult.Success
        assertEquals(14, categoryRepo.observeCategories().first().size)

        // Attach a transaction to the custom category, then delete category -> txn kept with null categoryId
        db.transactionDao().insert(
            TransactionEntity(
                id = "txn-coffee-1",
                kind = "expense",
                amountMinor = 450L,
                currency = "USD",
                categoryId = created.data.id,
                description = "Latte",
                notes = null,
                localDate = "2026-11-29",
                timezoneId = "America/Los_Angeles",
                createdAtMs = 1_000L,
            ),
        )

        val delCustom = categoryRepo.deleteCategory(created.data.id)
        assertTrue(delCustom is AppResult.Success)
        val preservedTxn = db.transactionDao().getById("txn-coffee-1")
        assertEquals("Latte", preservedTxn?.description)
        assertNull(preservedTxn?.categoryId)
    }
}
