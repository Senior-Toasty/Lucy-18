package com.lucy.app.di

import android.content.Context
import com.lucy.app.data.local.AchievementDao
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryDao
import com.lucy.app.data.local.CollectibleUnlockDao
import com.lucy.app.data.local.DailyClaimDao
import com.lucy.app.data.local.GamificationActionDao
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalMilestoneDao
import com.lucy.app.data.local.MissionClaimDao
import com.lucy.app.data.local.ProfileDao
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.ShopInventoryDao
import com.lucy.app.data.local.StreakStateDao
import com.lucy.app.data.local.SyncDao
import com.lucy.app.data.local.TransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        AppDatabase.create(context)

    @Provides
    fun provideProfileDao(db: AppDatabase): ProfileDao = db.profileDao()

    @Provides
    fun provideCategoryDao(db: AppDatabase): CategoryDao = db.categoryDao()

    @Provides
    fun provideGoalDao(db: AppDatabase): GoalDao = db.goalDao()

    @Provides
    fun provideGoalMilestoneDao(db: AppDatabase): GoalMilestoneDao = db.goalMilestoneDao()

    @Provides
    fun provideTransactionDao(db: AppDatabase): TransactionDao = db.transactionDao()

    @Provides
    fun provideRewardLedgerDao(db: AppDatabase): RewardLedgerDao = db.rewardLedgerDao()

    @Provides
    fun provideAchievementDao(db: AppDatabase): AchievementDao = db.achievementDao()

    @Provides
    fun provideDailyClaimDao(db: AppDatabase): DailyClaimDao = db.dailyClaimDao()

    @Provides
    fun provideStreakStateDao(db: AppDatabase): StreakStateDao = db.streakStateDao()

    @Provides
    fun provideSyncDao(db: AppDatabase): SyncDao = db.syncDao()

    @Provides
    fun provideShopInventoryDao(db: AppDatabase): ShopInventoryDao = db.shopInventoryDao()

    @Provides
    fun provideMissionClaimDao(db: AppDatabase): MissionClaimDao = db.missionClaimDao()

    @Provides
    fun provideGamificationActionDao(db: AppDatabase): GamificationActionDao = db.gamificationActionDao()

    @Provides
    fun provideCollectibleUnlockDao(db: AppDatabase): CollectibleUnlockDao = db.collectibleUnlockDao()
}
