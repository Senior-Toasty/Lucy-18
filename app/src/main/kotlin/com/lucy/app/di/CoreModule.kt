package com.lucy.app.di

import com.lucy.app.core.notifications.ReminderScheduler
import com.lucy.app.core.notifications.WorkManagerReminderScheduler
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.rust.NativeLucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.SystemClockProvider
import com.lucy.app.data.currency.AndroidConnectivityObserver
import com.lucy.app.data.currency.ConnectivityObserver
import com.lucy.app.data.currency.ExchangeRateNetworkClient
import com.lucy.app.data.currency.HttpsExchangeRateNetworkClient
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class DefaultDispatcher

@Module
@InstallIn(SingletonComponent::class)
abstract class CoreModule {
    @Binds
    @Singleton
    abstract fun bindLucyCoreClient(impl: NativeLucyCoreClient): LucyCoreClient

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindExchangeRateNetworkClient(
        impl: HttpsExchangeRateNetworkClient,
    ): ExchangeRateNetworkClient

    @Binds
    @Singleton
    abstract fun bindConnectivityObserver(
        impl: AndroidConnectivityObserver,
    ): ConnectivityObserver

    companion object {
        @Provides
        @Singleton
        fun provideClockProvider(): ClockProvider = SystemClockProvider()

        @Provides
        @DefaultDispatcher
        fun provideDefaultDispatcher(): CoroutineDispatcher = Dispatchers.Default
    }
}
