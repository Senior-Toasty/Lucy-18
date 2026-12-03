package com.lucy.app.di

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.lucy.app.data.cloud.AndroidKeyStoreMasterKeyProvider
import com.lucy.app.data.cloud.AuthRepository
import com.lucy.app.data.cloud.AuthSessionService
import com.lucy.app.data.cloud.CloudAuthGateway
import com.lucy.app.data.cloud.CloudFirestoreGateway
import com.lucy.app.data.cloud.CloudSyncScheduler
import com.lucy.app.data.cloud.EntitlementRepository
import com.lucy.app.data.cloud.EntitlementService
import com.lucy.app.data.cloud.FirebaseAuthGateway
import com.lucy.app.data.cloud.FirebaseFirestoreGateway
import com.lucy.app.data.cloud.MasterKeyProvider
import com.lucy.app.data.cloud.RoomSyncOutboxRecorder
import com.lucy.app.data.cloud.SyncOutboxRecorder
import com.lucy.app.data.cloud.WorkManagerCloudSyncScheduler
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class CloudModule {
    @Binds
    @Singleton
    abstract fun bindMasterKeyProvider(
        impl: AndroidKeyStoreMasterKeyProvider,
    ): MasterKeyProvider

    @Binds
    @Singleton
    abstract fun bindCloudAuthGateway(
        impl: FirebaseAuthGateway,
    ): CloudAuthGateway

    @Binds
    @Singleton
    abstract fun bindCloudFirestoreGateway(
        impl: FirebaseFirestoreGateway,
    ): CloudFirestoreGateway

    @Binds
    @Singleton
    abstract fun bindEntitlementService(
        impl: EntitlementRepository,
    ): EntitlementService

    @Binds
    @Singleton
    abstract fun bindAuthSessionService(
        impl: AuthRepository,
    ): AuthSessionService

    @Binds
    @Singleton
    abstract fun bindCloudSyncScheduler(
        impl: WorkManagerCloudSyncScheduler,
    ): CloudSyncScheduler

    @Binds
    @Singleton
    abstract fun bindSyncOutboxRecorder(
        impl: RoomSyncOutboxRecorder,
    ): SyncOutboxRecorder

    companion object {
        @Provides
        @Singleton
        fun provideFirebaseAuth(): FirebaseAuth = FirebaseAuth.getInstance()

        @Provides
        @Singleton
        fun provideFirebaseFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance()
    }
}
