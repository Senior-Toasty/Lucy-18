package com.lucy.app.data.cloud

import androidx.room.withTransaction
import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.rust.LucyCoreClient
import com.lucy.app.core.time.ClockProvider
import com.lucy.app.core.time.IsoDateValidator
import com.lucy.app.data.backup.BackupSerializer
import com.lucy.app.data.local.AchievementDao
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.AppDatabase
import com.lucy.app.data.local.CategoryDao
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.CollectibleUnlockDao
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.DailyClaimDao
import com.lucy.app.data.local.DailyClaimEntity
import com.lucy.app.data.local.GamificationActionDao
import com.lucy.app.data.local.GamificationActionEntity
import com.lucy.app.data.local.GoalDao
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.GoalMilestoneDao
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.local.MissionClaimDao
import com.lucy.app.data.local.MissionClaimEntity
import com.lucy.app.data.local.ProfileDao
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.RewardLedgerDao
import com.lucy.app.data.local.ShopInventoryDao
import com.lucy.app.data.local.ShopInventoryEntity
import com.lucy.app.data.local.StreakStateDao
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.SyncConflictEntity
import com.lucy.app.data.local.SyncDao
import com.lucy.app.data.local.SyncMetadataEntity
import com.lucy.app.data.local.SyncOutboxEntity
import com.lucy.app.data.local.TransactionDao
import com.lucy.app.data.local.TransactionEntity
import com.lucy.app.data.prefs.UserPreferencesRepository
import com.lucy.app.data.repository.toRustEntry
import com.lucy.app.data.repository.toRustState
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.theme.ThemeCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudSyncRepository @Inject constructor(
    private val db: AppDatabase,
    private val syncDao: SyncDao,
    private val profileDao: ProfileDao,
    private val categoryDao: CategoryDao,
    private val goalDao: GoalDao,
    private val goalMilestoneDao: GoalMilestoneDao,
    private val transactionDao: TransactionDao,
    private val rewardLedgerDao: RewardLedgerDao,
    private val achievementDao: AchievementDao,
    private val dailyClaimDao: DailyClaimDao,
    private val streakStateDao: StreakStateDao,
    private val authRepository: AuthRepository,
    private val firestoreGateway: CloudFirestoreGateway,
    private val preferencesRepository: UserPreferencesRepository,
    private val syncScheduler: CloudSyncScheduler,
    private val lucyCoreClient: LucyCoreClient,
    private val clockProvider: ClockProvider,
    private val shopInventoryDao: ShopInventoryDao = db.shopInventoryDao(),
    private val missionClaimDao: MissionClaimDao = db.missionClaimDao(),
    private val gamificationActionDao: GamificationActionDao = db.gamificationActionDao(),
    private val collectibleUnlockDao: CollectibleUnlockDao = db.collectibleUnlockDao(),
) {
    private val syncMutex = Mutex()

    fun observePendingOutboxCount(): Flow<Int> = syncDao.observePendingOutboxCount()

    fun observeConflicts(): Flow<List<SyncConflictEntity>> = syncDao.observeConflicts()

    fun observeConflictCount(): Flow<Int> = syncDao.observeConflictCount()

    suspend fun setCloudSyncEnabled(enabled: Boolean): AppResult<Unit> {
        if (enabled) {
            val user = authRepository.currentUser()
                ?: return AppResult.Failure(AppError.Validation("Sign in before enabling cloud sync."))
            if (authRepository.pendingAccountTransition.value != null) {
                return AppResult.Failure(
                    AppError.Validation("Choose what to do with your local device data before enabling cloud sync."),
                )
            }
            val prefs = preferencesRepository.preferencesFlow.first()
            if (prefs.localLedgerOwnerUid != null && prefs.localLedgerOwnerUid != user.uid) {
                return AppResult.Failure(
                    AppError.Validation("Local data belongs to another account. Resolve account transition first."),
                )
            }
            if (!prefs.cloudConsentAccepted) {
                return AppResult.Failure(AppError.Validation("Accept cloud sync consent before enabling cloud sync."))
            }
        }
        preferencesRepository.setCloudSyncEnabled(enabled)
        syncScheduler.ensurePeriodicSync(enabled)
        if (enabled) {
            syncMutex.withLock {
                seedMissingLocalOutboxLocked()
            }
            syncScheduler.enqueueImmediateSync()
        } else {
            syncScheduler.cancelAllSyncWork()
        }
        return AppResult.Success(Unit)
    }

    suspend fun syncNow(): AppResult<SyncRunResult> = syncMutex.withLock {
        syncNowLocked()
    }

    private suspend fun syncNowLocked(): AppResult<SyncRunResult> {
        val user = authRepository.currentUser()
            ?: return AppResult.Success(
                SyncRunResult(0, 0, 0, 0, skippedReason = "Signed out"),
            )
        if (authRepository.pendingAccountTransition.value != null) {
            return AppResult.Success(
                SyncRunResult(0, 0, 0, 0, skippedReason = "Pending account transition"),
            )
        }
        val prefs = preferencesRepository.preferencesFlow.first()
        if (prefs.localLedgerOwnerUid != null && prefs.localLedgerOwnerUid != user.uid) {
            return AppResult.Success(
                SyncRunResult(0, 0, 0, 0, skippedReason = "Account isolation active"),
            )
        }
        if (!prefs.cloudConsentAccepted || !prefs.cloudSyncEnabled) {
            return AppResult.Success(
                SyncRunResult(0, 0, 0, 0, skippedReason = "Sync disabled"),
            )
        }

        val nowMs = clockProvider.nowEpochMs()
        var pushed = 0
        var pulled = 0
        var conflicts = 0
        var failed = 0
        var lastFailureMessage: String? = null

        return try {
            // 1. Ensure any pre-existing local entities without sync_metadata are queued once
            seedMissingLocalOutboxLocked()

            // 2. Push pending/retryable outbox ops in dependency order
            val readyOps = syncDao.getReadyOutbox(nowMs)
                .sortedWith(
                    compareBy<SyncOutboxEntity> {
                        SyncEntityType.fromStorageKey(it.entityType)?.dependencyOrder ?: Int.MAX_VALUE
                    }.thenBy { it.createdAtMs },
                )

            for (op in readyOps) {
                val pushRes = firestoreGateway.upsertSyncDocument(
                    uid = user.uid,
                    entityKey = SyncEntityType.entityKey(
                        SyncEntityType.fromStorageKey(op.entityType) ?: continue,
                        op.entityId,
                    ),
                    entityType = op.entityType,
                    entityId = op.entityId,
                    operation = op.operation,
                    payloadJson = op.payloadJson,
                    payloadHash = op.payloadHash,
                    expectedBaseVersion = op.baseVersion,
                    updatedAtMs = nowMs,
                )

                when (pushRes) {
                    is AppResult.Success -> when (val outcome = pushRes.data) {
                        is UpsertSyncOutcome.Success -> {
                            db.withTransaction {
                                syncDao.deleteOutboxById(op.opId)
                                val key = "${op.entityType}:${op.entityId}"
                                val existingMeta = syncDao.getMetadata(key)
                                syncDao.upsertMetadata(
                                    SyncMetadataEntity(
                                        entityKey = key,
                                        entityType = op.entityType,
                                        entityId = op.entityId,
                                        remoteVersion = outcome.newVersion,
                                        lastSyncedHash = op.payloadHash,
                                        lastSyncedAtMs = nowMs,
                                        deletedTombstoneAtMs = if (op.operation == SyncOperation.DELETE.storageValue) {
                                            existingMeta?.deletedTombstoneAtMs ?: nowMs
                                        } else {
                                            null
                                        },
                                        accountUid = user.uid,
                                    ),
                                )
                            }
                            pushed++
                        }

                        is UpsertSyncOutcome.VersionConflict -> {
                            val remote = outcome.remoteDocument
                            if (remote.payloadHash == op.payloadHash && remote.operation == op.operation) {
                                db.withTransaction {
                                    syncDao.deleteOutboxById(op.opId)
                                    syncDao.upsertMetadata(
                                        SyncMetadataEntity(
                                            entityKey = remote.entityKey,
                                            entityType = op.entityType,
                                            entityId = op.entityId,
                                            remoteVersion = remote.version,
                                            lastSyncedHash = remote.payloadHash,
                                            lastSyncedAtMs = nowMs,
                                            deletedTombstoneAtMs = if (remote.operation == SyncOperation.DELETE.storageValue) nowMs else null,
                                            accountUid = user.uid,
                                        ),
                                    )
                                }
                                pushed++
                            } else {
                                recordConflictFromPush(op, remote, nowMs)
                                conflicts++
                            }
                        }
                    }

                    is AppResult.Failure -> {
                        val nextAttempt = op.attemptCount + 1
                        val backoffMs = computeBackoffMs(nextAttempt)
                        syncDao.upsertOutbox(
                            op.copy(
                                attemptCount = nextAttempt,
                                lastError = pushRes.error.userMessage,
                                nextRetryAtMs = nowMs + backoffMs,
                                status = SyncOutboxStatus.FAILED.storageValue,
                            ),
                        )
                        failed++
                        lastFailureMessage = pushRes.error.userMessage
                    }
                }
            }

            // 3. Pull remote changes and validate/apply inside atomic Room transaction
            val remoteListRes = firestoreGateway.listSyncDocuments(user.uid)
            if (remoteListRes is AppResult.Failure) {
                preferencesRepository.recordCloudSyncResult(
                    timestampMs = null,
                    status = "Error",
                    error = remoteListRes.error.userMessage,
                )
                return remoteListRes
            }
            val remoteDocs = (remoteListRes as AppResult.Success).data
                .sortedWith(
                    compareBy<RemoteSyncDocument> {
                        SyncEntityType.fromStorageKey(it.entityType)?.dependencyOrder ?: Int.MAX_VALUE
                    }.thenBy { it.updatedAtMs },
                )

            val supportedCurrencies = (lucyCoreClient.supportedCurrencies() as? AppResult.Success)
                ?.data?.map { it.code }?.toSet()
                ?: emptySet()

            db.withTransaction {
                val existingConflicts = syncDao.getAllConflicts().associateBy { "${it.entityType}:${it.entityId}" }
                for (remote in remoteDocs) {
                    val key = "${remote.entityType}:${remote.entityId}"
                    if (existingConflicts.containsKey(key)) {
                        continue
                    }
                    val meta = syncDao.getMetadata(key)
                    if (meta != null &&
                        meta.accountUid == user.uid &&
                        meta.remoteVersion >= remote.version &&
                        meta.lastSyncedHash == remote.payloadHash
                    ) {
                        continue
                    }

                    val pendingOutbox = syncDao.getOutboxForEntity(remote.entityType, remote.entityId)
                        .firstOrNull { it.status != SyncOutboxStatus.CONFLICT.storageValue }
                    if (pendingOutbox != null) {
                        if (pendingOutbox.payloadHash == remote.payloadHash &&
                            pendingOutbox.operation == remote.operation
                        ) {
                            syncDao.deleteOutboxById(pendingOutbox.opId)
                            syncDao.upsertMetadata(
                                SyncMetadataEntity(
                                    entityKey = key,
                                    entityType = remote.entityType,
                                    entityId = remote.entityId,
                                    remoteVersion = remote.version,
                                    lastSyncedHash = remote.payloadHash,
                                    lastSyncedAtMs = nowMs,
                                    deletedTombstoneAtMs = if (remote.operation == SyncOperation.DELETE.storageValue) nowMs else null,
                                    accountUid = user.uid,
                                ),
                            )
                        } else {
                            recordConflictFromPullInTx(pendingOutbox, remote, nowMs)
                            conflicts++
                        }
                        continue
                    }

                    val applyError = applyRemoteDocumentInTx(
                        remote = remote,
                        supportedCurrencies = supportedCurrencies,
                        accountUid = user.uid,
                        nowMs = nowMs,
                    )
                    if (applyError == null) {
                        pulled++
                    } else {
                        failed++
                        lastFailureMessage = applyError
                    }
                }
            }

            val finalConflicts = syncDao.getAllConflicts().size
            val statusLabel = when {
                finalConflicts > 0 -> "Conflict ($finalConflicts)"
                failed > 0 -> "Partial ($failed failed)"
                else -> "Synced"
            }
            preferencesRepository.recordCloudSyncResult(
                timestampMs = if (failed == 0) nowMs else null,
                status = statusLabel,
                error = lastFailureMessage,
            )

            AppResult.Success(
                SyncRunResult(
                    pushedCount = pushed,
                    pulledCount = pulled,
                    conflictCount = finalConflicts,
                    failedCount = failed,
                ),
            )
        } catch (t: Throwable) {
            val msg = t.message ?: "Cloud synchronisation failed."
            preferencesRepository.recordCloudSyncResult(
                timestampMs = null,
                status = "Error",
                error = msg,
            )
            AppResult.Failure(AppError.Persistence(msg))
        }
    }

    suspend fun resolveConflict(
        conflictId: String,
        choice: ConflictResolutionChoice,
    ): AppResult<Unit> = syncMutex.withLock {
        val user = authRepository.currentUser()
            ?: return@withLock AppResult.Failure(AppError.Validation("Sign in to resolve cloud sync conflicts."))
        val conflict = syncDao.getConflict(conflictId)
            ?: return@withLock AppResult.Failure(AppError.Persistence("Sync conflict no longer exists."))
        val nowMs = clockProvider.nowEpochMs()

        when (choice) {
            ConflictResolutionChoice.KEEP_LOCAL -> {
                val decodedLocal = runCatching { SyncCodec.decodePayload(conflict.localJson) }
                db.withTransaction {
                    val existingOutbox = syncDao.getOutboxForEntity(conflict.entityType, conflict.entityId)
                    val op = existingOutbox.firstOrNull()
                    if (op != null) {
                        syncDao.upsertOutbox(
                            op.copy(
                                baseVersion = conflict.remoteVersion,
                                status = SyncOutboxStatus.PENDING.storageValue,
                                attemptCount = 0,
                                lastError = null,
                                nextRetryAtMs = nowMs,
                            ),
                        )
                    } else {
                        val dto = decodedLocal.getOrElse { err ->
                            throw IllegalStateException("Corrupt local conflict payload: ${err.message}")
                        }
                        syncDao.upsertOutbox(
                            SyncOutboxEntity(
                                opId = UUID.randomUUID().toString(),
                                entityType = conflict.entityType,
                                entityId = conflict.entityId,
                                operation = dto.operation,
                                payloadJson = conflict.localJson,
                                payloadHash = SyncCodec.contentHash(dto),
                                baseVersion = conflict.remoteVersion,
                                createdAtMs = nowMs,
                                attemptCount = 0,
                                lastError = null,
                                nextRetryAtMs = nowMs,
                                status = SyncOutboxStatus.PENDING.storageValue,
                            ),
                        )
                    }
                    syncDao.deleteConflict(conflict.id)
                }
                when (val res = syncNowLocked()) {
                    is AppResult.Success -> AppResult.Success(Unit)
                    is AppResult.Failure -> res
                }
            }

            ConflictResolutionChoice.USE_CLOUD -> {
                val supported = (lucyCoreClient.supportedCurrencies() as? AppResult.Success)
                    ?.data?.map { it.code }?.toSet()
                    ?: emptySet()
                val dto = try {
                    SyncCodec.decodePayload(conflict.remoteJson)
                } catch (t: Throwable) {
                    return@withLock AppResult.Failure(
                        AppError.Validation("Malformed remote conflict payload: ${t.message ?: "invalid JSON"}"),
                    )
                }
                val remoteDoc = RemoteSyncDocument(
                    entityKey = "${conflict.entityType}:${conflict.entityId}",
                    entityType = conflict.entityType,
                    entityId = conflict.entityId,
                    operation = dto.operation,
                    payloadJson = conflict.remoteJson,
                    payloadHash = SyncCodec.contentHash(dto),
                    version = conflict.remoteVersion,
                    updatedAtMs = conflict.remoteUpdatedAtMs,
                )
                var applyError: String? = null
                db.withTransaction {
                    applyError = applyRemoteDocumentInTx(
                        remote = remoteDoc,
                        supportedCurrencies = supported,
                        accountUid = user.uid,
                        nowMs = nowMs,
                    )
                    if (applyError == null) {
                        syncDao.deleteOutboxForEntity(conflict.entityType, conflict.entityId)
                        syncDao.deleteConflict(conflict.id)
                    }
                }
                if (applyError != null) {
                    AppResult.Failure(AppError.FinancialRule(applyError!!))
                } else {
                    AppResult.Success(Unit)
                }
            }
        }
    }

    suspend fun seedMissingLocalOutboxInTx() {
        syncMutex.withLock {
            seedMissingLocalOutboxLocked()
        }
    }

    private suspend fun seedMissingLocalOutboxLocked() {
        val prefs = preferencesRepository.preferencesFlow.first()
        val activeUid = prefs.lastCloudAccountUid?.takeIf { it.isNotBlank() } ?: return
        if (!prefs.cloudConsentAccepted || !prefs.cloudSyncEnabled) {
            return
        }
        if (prefs.localLedgerOwnerUid != null && prefs.localLedgerOwnerUid != activeUid) {
            return
        }
        val nowMs = clockProvider.nowEpochMs()
        db.withTransaction {
            val metaKeys = syncDao.getAllMetadata().mapTo(HashSet()) { it.entityKey }
            val outboxKeys = syncDao.getAllOutbox().mapTo(HashSet()) { "${it.entityType}:${it.entityId}" }

            suspend fun enqueueIfUntracked(type: SyncEntityType, entityId: String, dto: SyncPayloadDto) {
                val key = SyncEntityType.entityKey(type, entityId)
                if (key in metaKeys || key in outboxKeys) return
                syncDao.upsertOutbox(
                    SyncOutboxEntity(
                        opId = UUID.randomUUID().toString(),
                        entityType = type.storageKey,
                        entityId = entityId,
                        operation = SyncOperation.UPSERT.storageValue,
                        payloadJson = SyncCodec.encodePayload(dto),
                        payloadHash = SyncCodec.contentHash(dto),
                        baseVersion = 0L,
                        createdAtMs = nowMs,
                        attemptCount = 0,
                        lastError = null,
                        nextRetryAtMs = nowMs,
                        status = SyncOutboxStatus.PENDING.storageValue,
                    ),
                )
            }

            profileDao.getProfile()?.let { enqueueIfUntracked(SyncEntityType.PROFILE, "1", SyncCodec.profilePayload(it, nowMs)) }
            categoryDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.CATEGORY, it.id, SyncCodec.categoryPayload(it, nowMs)) }
            goalDao.getGoals().forEach { enqueueIfUntracked(SyncEntityType.GOAL, it.id, SyncCodec.goalPayload(it, nowMs)) }
            goalDao.getAllEntries().forEach { enqueueIfUntracked(SyncEntityType.GOAL_ENTRY, it.id, SyncCodec.goalEntryPayload(it, nowMs)) }
            goalMilestoneDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.GOAL_MILESTONE, it.id, SyncCodec.goalMilestonePayload(it, nowMs)) }
            transactionDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.TRANSACTION, it.id, SyncCodec.transactionPayload(it, nowMs)) }
            rewardLedgerDao.getAllEvents().forEach { enqueueIfUntracked(SyncEntityType.REWARD_EVENT, it.id, SyncCodec.rewardEventPayload(it, nowMs)) }
            achievementDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.ACHIEVEMENT_UNLOCK, it.code, SyncCodec.achievementUnlockPayload(it, nowMs)) }
            dailyClaimDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.DAILY_CLAIM, it.localDate, SyncCodec.dailyClaimPayload(it, nowMs)) }
            streakStateDao.get()?.let { enqueueIfUntracked(SyncEntityType.STREAK_STATE, "1", SyncCodec.streakStatePayload(it, nowMs)) }
            shopInventoryDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.SHOP_INVENTORY, it.itemId, SyncCodec.shopInventoryPayload(it, nowMs)) }
            missionClaimDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.MISSION_CLAIM, it.claimKey, SyncCodec.missionClaimPayload(it, nowMs)) }
            gamificationActionDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.GAMIFICATION_ACTION, it.actionKey, SyncCodec.gamificationActionPayload(it, nowMs)) }
            collectibleUnlockDao.getAll().forEach { enqueueIfUntracked(SyncEntityType.COLLECTIBLE_UNLOCK, it.collectibleId, SyncCodec.collectibleUnlockPayload(it, nowMs)) }
        }
    }

    private suspend fun recordConflictFromPush(
        op: SyncOutboxEntity,
        remote: RemoteSyncDocument,
        nowMs: Long,
    ) {
        db.withTransaction {
            recordConflictFromPullInTx(op, remote, nowMs)
        }
    }

    private suspend fun recordConflictFromPullInTx(
        localOp: SyncOutboxEntity,
        remote: RemoteSyncDocument,
        nowMs: Long,
    ) {
        val localDto = runCatching { SyncCodec.decodePayload(localOp.payloadJson) }.getOrNull()
        val label = localDto?.displayLabel ?: "${localOp.entityType} (${localOp.entityId})"
        val conflictId = "${localOp.entityType}:${localOp.entityId}"
        syncDao.upsertConflict(
            SyncConflictEntity(
                id = conflictId,
                entityType = localOp.entityType,
                entityId = localOp.entityId,
                displayLabel = label,
                localJson = localOp.payloadJson,
                remoteJson = remote.payloadJson,
                localUpdatedAtMs = localOp.createdAtMs,
                remoteUpdatedAtMs = remote.updatedAtMs,
                remoteVersion = remote.version,
                reason = "Modified both locally and in the cloud.",
                detectedAtMs = nowMs,
            ),
        )
        syncDao.upsertOutbox(
            localOp.copy(status = SyncOutboxStatus.CONFLICT.storageValue),
        )
    }

    private suspend fun applyRemoteDocumentInTx(
        remote: RemoteSyncDocument,
        supportedCurrencies: Set<String>,
        accountUid: String,
        nowMs: Long,
    ): String? {
        val type = SyncEntityType.fromStorageKey(remote.entityType)
            ?: return "Unknown entity type '${remote.entityType}'"
        val expectedKey = SyncEntityType.entityKey(type, remote.entityId)
        if (remote.entityKey != expectedKey) {
            return "Mismatched sync key '${remote.entityKey}'"
        }
        val dto = try {
            SyncCodec.decodePayload(remote.payloadJson)
        } catch (t: Throwable) {
            return "Malformed sync payload: ${t.message}"
        }
        if (dto.entityType != type.storageKey || dto.entityId != remote.entityId) {
            return "Mismatched sync payload entity metadata"
        }

        if (remote.operation == SyncOperation.DELETE.storageValue) {
            when (type) {
                SyncEntityType.TRANSACTION -> transactionDao.deleteById(remote.entityId)
                SyncEntityType.CATEGORY -> {
                    val existing = categoryDao.getById(remote.entityId)
                    if (existing != null && !existing.isDefault) {
                        categoryDao.deleteById(remote.entityId)
                    }
                }
                SyncEntityType.GOAL -> {
                    goalMilestoneDao.deleteForGoal(remote.entityId)
                    goalDao.deleteEntriesForGoal(remote.entityId)
                    goalDao.deleteGoalById(remote.entityId)
                }
                SyncEntityType.GOAL_ENTRY -> {
                    goalDao.deleteEntryById(remote.entityId)
                }
                SyncEntityType.GOAL_MILESTONE -> {
                    goalMilestoneDao.deleteById(remote.entityId)
                }
                else -> Unit
            }
            syncDao.upsertMetadata(
                SyncMetadataEntity(
                    entityKey = "${type.storageKey}:${remote.entityId}",
                    entityType = type.storageKey,
                    entityId = remote.entityId,
                    remoteVersion = remote.version,
                    lastSyncedHash = remote.payloadHash,
                    lastSyncedAtMs = nowMs,
                    deletedTombstoneAtMs = nowMs,
                    accountUid = accountUid,
                ),
            )
            return null
        }

        when (type) {
            SyncEntityType.PROFILE -> {
                val p = dto.profile ?: return "Missing profile payload"
                val cur = p.currency.trim().uppercase(Locale.US)
                if (supportedCurrencies.isNotEmpty() && cur !in supportedCurrencies) {
                    return "Unsupported currency $cur"
                }
                val cleanName = p.displayName.trim()
                if (cleanName.isEmpty() || cleanName.length > 50) return "Invalid profile name"
                if (!BackupSerializer.isValidTimezoneId(p.timezoneId) || p.createdAtMs < 0L) {
                    return "Invalid profile timezone or timestamp"
                }
                val entity = ProfileEntity(
                    id = 1,
                    displayName = cleanName,
                    currency = cur,
                    timezoneId = p.timezoneId.trim(),
                    themeId = ThemeCatalog.findOrDefault(p.themeId.trim()).id,
                    createdAtMs = p.createdAtMs,
                )
                profileDao.upsert(entity)
                preferencesRepository.setThemeId(entity.themeId)
                preferencesRepository.setOnboardingDone(true)
            }

            SyncEntityType.CATEGORY -> {
                val c = dto.category ?: return "Missing category payload"
                val cleanId = c.id.trim()
                val cleanName = c.name.trim()
                val cleanIcon = c.icon.trim()
                val cleanColor = c.color.trim()
                if (cleanId.isEmpty() || cleanName.isEmpty() || cleanName.length > 40 ||
                    cleanIcon.isEmpty() || cleanIcon.length > 32 ||
                    !HEX_COLOR_REGEX.matches(cleanColor) || c.sortOrder < 0
                ) {
                    return "Invalid category payload"
                }
                val existing = categoryDao.getById(cleanId)
                val byName = categoryDao.findByNameIgnoreCase(cleanName)
                if (byName != null && byName.id != cleanId) {
                    return "Category name conflict '$cleanName'"
                }
                val entity = CategoryEntity(
                    id = cleanId,
                    name = cleanName,
                    icon = cleanIcon,
                    color = cleanColor,
                    isDefault = c.isDefault,
                    sortOrder = c.sortOrder,
                )
                if (existing == null) categoryDao.insert(entity) else categoryDao.update(entity)
            }

            SyncEntityType.GOAL -> {
                val g = dto.goal ?: return "Missing goal payload"
                val cur = g.currency.trim().uppercase(Locale.US)
                val cleanId = g.id.trim()
                val cleanName = g.name.trim()
                val cleanDesc = g.description?.trim()?.takeIf { it.isNotEmpty() }
                val cleanColor = g.color.trim().ifEmpty { "#f59e0b" }
                if (cleanId.isEmpty() || cleanName.isEmpty() || cleanName.length > 80 ||
                    g.targetMinor <= 0L || g.targetMinor > MAX_MONEY_MINOR ||
                    (cleanDesc != null && cleanDesc.length > 300) ||
                    !HEX_COLOR_REGEX.matches(cleanColor) ||
                    g.createdAtMs < 0L ||
                    (g.archivedAtMs != null && g.archivedAtMs < 0L) ||
                    (g.completedAtMs != null && g.completedAtMs < 0L)
                ) {
                    return "Invalid goal payload"
                }
                if (supportedCurrencies.isNotEmpty() && cur !in supportedCurrencies) return "Unsupported currency $cur"
                val existingGoal = goalDao.getGoal(cleanId)
                if (existingGoal != null && existingGoal.currency != cur &&
                    goalDao.getEntriesForGoal(cleanId).any { it.deletedAtMs == null }
                ) {
                    return "Cannot change goal currency while active entries exist"
                }
                val entity = GoalEntity(
                    id = cleanId,
                    name = cleanName,
                    description = cleanDesc,
                    targetMinor = g.targetMinor,
                    currency = cur,
                    deadlineDate = g.deadlineDate?.takeIf { it.isNotBlank() }?.let {
                        IsoDateValidator.normalizeAndValidate(it) ?: return "Invalid goal deadline date"
                    },
                    icon = g.icon.trim().ifEmpty { "target" },
                    color = cleanColor,
                    archivedAtMs = g.archivedAtMs,
                    completedAtMs = g.completedAtMs,
                    rewardGranted = g.rewardGranted,
                    createdAtMs = g.createdAtMs,
                )
                if (existingGoal == null) goalDao.insertGoal(entity) else goalDao.updateGoal(entity)
            }

            SyncEntityType.GOAL_ENTRY -> {
                val ge = dto.goalEntry ?: return "Missing goal entry payload"
                val cleanKind = ge.kind.trim().lowercase(Locale.US)
                val cleanNote = ge.note?.trim()?.takeIf { it.isNotEmpty() }
                if (ge.id.isBlank() ||
                    ge.amountMinor <= 0L || ge.amountMinor > MAX_MONEY_MINOR ||
                    (cleanKind != "contribution" && cleanKind != "withdrawal") ||
                    (cleanNote != null && cleanNote.length > 200) ||
                    ge.occurredAtMs < 0L ||
                    (ge.deletedAtMs != null && ge.deletedAtMs < 0L)
                ) {
                    return "Invalid goal entry payload"
                }
                val goal = goalDao.getGoal(ge.goalId) ?: return "Missing parent goal '${ge.goalId}'"
                val entity = GoalEntryEntity(
                    id = ge.id.trim(),
                    goalId = ge.goalId.trim(),
                    kind = cleanKind,
                    amountMinor = ge.amountMinor,
                    note = cleanNote,
                    occurredAtMs = ge.occurredAtMs,
                    deletedAtMs = ge.deletedAtMs,
                )
                val existingEntries = goalDao.getEntriesForGoal(goal.id).filter { it.id != entity.id } + entity
                val ledgerCheck = lucyCoreClient.summarizeGoal(
                    goal = goal.toRustState(),
                    entries = existingEntries.map { it.toRustEntry() },
                )
                if (ledgerCheck is AppResult.Failure) {
                    return ledgerCheck.error.userMessage
                }
                if (goalDao.getEntry(entity.id) == null) goalDao.insertEntry(entity) else goalDao.updateEntry(entity)
            }

            SyncEntityType.GOAL_MILESTONE -> {
                val m = dto.goalMilestone ?: return "Missing milestone payload"
                if (m.percent !in listOf(25, 50, 75, 100)) return "Invalid milestone percent ${m.percent}"
                if (m.updatedAtMs < 0L ||
                    (m.firstReachedAtMs != null && m.firstReachedAtMs < 0L) ||
                    (m.lastReachedAtMs != null && m.lastReachedAtMs < 0L)
                ) {
                    return "Invalid goal milestone timestamps"
                }
                if (goalDao.getGoal(m.goalId) == null) return "Missing parent goal '${m.goalId}'"
                val existing = goalMilestoneDao.getById(m.id)
                val mergedRewardGranted = (existing?.rewardGranted == true) || m.rewardGranted
                val entity = GoalMilestoneEntity(
                    id = m.id,
                    goalId = m.goalId,
                    percent = m.percent,
                    currentlyReached = m.currentlyReached,
                    rewardGranted = mergedRewardGranted,
                    firstReachedAtMs = listOfNotNull(existing?.firstReachedAtMs, m.firstReachedAtMs).minOrNull(),
                    lastReachedAtMs = listOfNotNull(existing?.lastReachedAtMs, m.lastReachedAtMs).maxOrNull(),
                    rewardEventId = m.rewardEventId ?: existing?.rewardEventId,
                    updatedAtMs = m.updatedAtMs,
                )
                goalMilestoneDao.upsert(entity)
            }

            SyncEntityType.TRANSACTION -> {
                val t = dto.transaction ?: return "Missing transaction payload"
                val cur = t.currency.trim().uppercase(Locale.US)
                val cleanKind = t.kind.trim().lowercase(Locale.US)
                val cleanDesc = t.description.trim()
                val cleanNotes = t.notes?.trim()?.takeIf { it.isNotEmpty() }
                if (t.id.isBlank() ||
                    (cleanKind != "income" && cleanKind != "expense") ||
                    t.amountMinor <= 0L || t.amountMinor > MAX_MONEY_MINOR ||
                    cleanDesc.isEmpty() || cleanDesc.length > MAX_TXN_DESCRIPTION_LEN ||
                    (cleanNotes != null && cleanNotes.length > MAX_TXN_NOTES_LEN) ||
                    !BackupSerializer.isValidTimezoneId(t.timezoneId) ||
                    t.createdAtMs < 0L
                ) {
                    return "Invalid transaction payload"
                }
                if (supportedCurrencies.isNotEmpty() && cur !in supportedCurrencies) return "Unsupported currency $cur"
                val validDate = IsoDateValidator.normalizeAndValidate(t.localDate) ?: return "Invalid transaction date"
                val catId = t.categoryId?.takeIf { categoryDao.getById(it) != null }
                val entity = TransactionEntity(
                    id = t.id.trim(),
                    kind = cleanKind,
                    amountMinor = t.amountMinor,
                    currency = cur,
                    categoryId = catId,
                    description = cleanDesc,
                    notes = cleanNotes,
                    localDate = validDate,
                    timezoneId = t.timezoneId.trim(),
                    createdAtMs = t.createdAtMs,
                )
                if (transactionDao.getById(entity.id) == null) transactionDao.insert(entity) else transactionDao.update(entity)
            }

            SyncEntityType.REWARD_EVENT -> {
                val r = dto.rewardEvent ?: return "Missing reward event payload"
                val validDate = IsoDateValidator.normalizeAndValidate(r.localDate)
                    ?: return "Invalid reward event date"
                if (r.id.isBlank() || r.kind.isBlank() || r.sourceType.isBlank() ||
                    r.sourceId.isBlank() || r.idempotencyKey.isBlank() ||
                    r.xp !in 0L..MAX_XP_EVENT ||
                    r.coins !in -MAX_COINS_EVENT..MAX_COINS_EVENT ||
                    r.createdAtMs < 0L
                ) {
                    return "Invalid reward event bounds or fields"
                }
                if (r.coins < 0L && !rewardLedgerDao.existsByIdempotencyKey(r.idempotencyKey.trim())) {
                    val currentCoins = rewardLedgerDao.getTotalCoins()
                    if (currentCoins + r.coins < 0L) {
                        return "Remote coin deduction would make balance negative"
                    }
                }
                rewardLedgerDao.insertRewardEvent(
                    RewardEventEntity(
                        id = r.id.trim(),
                        kind = r.kind.trim(),
                        xp = r.xp,
                        coins = r.coins,
                        sourceType = r.sourceType.trim(),
                        sourceId = r.sourceId.trim(),
                        localDate = validDate,
                        idempotencyKey = r.idempotencyKey.trim(),
                        createdAtMs = r.createdAtMs,
                    ),
                )
            }

            SyncEntityType.ACHIEVEMENT_UNLOCK -> {
                val a = dto.achievementUnlock ?: return "Missing achievement unlock payload"
                if (a.code.isBlank() || a.unlockedAtMs < 0L) {
                    return "Invalid achievement unlock payload"
                }
                achievementDao.insertIgnore(AchievementUnlockEntity(a.code.trim(), a.unlockedAtMs))
            }

            SyncEntityType.DAILY_CLAIM -> {
                val d = dto.dailyClaim ?: return "Missing daily claim payload"
                val validDate = IsoDateValidator.normalizeAndValidate(d.localDate)
                    ?: return "Invalid daily claim date"
                if (d.streakDay < 1 || d.rewardEventId.isBlank()) {
                    return "Invalid daily claim payload"
                }
                if (dailyClaimDao.getByDate(validDate) == null) {
                    dailyClaimDao.insert(DailyClaimEntity(validDate, d.streakDay, d.rewardEventId.trim()))
                }
            }

            SyncEntityType.STREAK_STATE -> {
                val s = dto.streakState ?: return "Missing streak state payload"
                if (s.current < 0 || s.longest < 0) return "Negative streak state rejected"
                val lastClaim = s.lastClaimDate?.takeIf { it.isNotBlank() }?.let {
                    IsoDateValidator.normalizeAndValidate(it) ?: return "Invalid streak claim date"
                }
                val refillOn = s.freezeRefilledOn?.takeIf { it.isNotBlank() }?.let {
                    IsoDateValidator.normalizeAndValidate(it) ?: return "Invalid streak refill date"
                }
                val existing = streakStateDao.get()
                if (existing == null || (lastClaim ?: "") >= (existing.lastClaimDate ?: "")) {
                    streakStateDao.upsert(
                        StreakStateEntity(
                            id = 1,
                            current = s.current,
                            longest = maxOf(s.longest, existing?.longest ?: 0, s.current),
                            lastClaimDate = lastClaim,
                            freezeAvailable = s.freezeAvailable,
                            freezeRefilledOn = refillOn,
                        ),
                    )
                }
            }

            SyncEntityType.SHOP_INVENTORY -> {
                val s = dto.shopInventory ?: return "Missing shop inventory payload"
                val cleanItemId = s.itemId.trim()
                val cleanRewardId = s.rewardEventId.trim()
                val catalogItem = MascotCatalog.shopItemOrNull(cleanItemId)
                    ?: return "Unknown coin shop item '$cleanItemId'"
                val expectedPrice = catalogItem.priceCoins ?: 0L
                if (cleanRewardId.isBlank() ||
                    s.priceCoins <= 0L ||
                    s.priceCoins != expectedPrice ||
                    s.purchasedAtMs < 0L
                ) {
                    return "Invalid shop inventory payload for '$cleanItemId'"
                }
                val matchingDebit = rewardLedgerDao.getAllEvents().firstOrNull { ev ->
                    ev.id == cleanRewardId &&
                        ev.idempotencyKey == "shop_purchase:${catalogItem.id}" &&
                        ev.coins == -expectedPrice
                } ?: return "Missing matching coin debit reward event '$cleanRewardId' for '$cleanItemId'"
                shopInventoryDao.insertIgnore(
                    ShopInventoryEntity(
                        itemId = catalogItem.id,
                        category = catalogItem.category.name,
                        priceCoins = expectedPrice,
                        rewardEventId = matchingDebit.id,
                        purchasedAtMs = s.purchasedAtMs,
                    ),
                )
            }

            SyncEntityType.MISSION_CLAIM -> {
                val mc = dto.missionClaim ?: return "Missing mission claim payload"
                val cleanClaimKey = mc.claimKey.trim()
                val cleanMissionId = mc.missionId.trim()
                val cleanCadence = mc.cadence.trim().uppercase(Locale.US)
                val cleanPeriod = mc.periodKey.trim()
                val cleanRewardId = mc.rewardEventId.trim()
                if (cleanClaimKey.isEmpty() || cleanClaimKey.length > 128 ||
                    cleanMissionId.isEmpty() || cleanMissionId.length > 64 ||
                    cleanCadence !in ALLOWED_MISSION_CADENCES ||
                    cleanPeriod.isEmpty() || cleanPeriod.length > 32 ||
                    mc.stepIndex < 0 || mc.claimedAtMs < 0L || cleanRewardId.isEmpty()
                ) {
                    return "Invalid mission claim payload for '$cleanClaimKey'"
                }
                val matchingReward = rewardLedgerDao.getAllEvents().firstOrNull { ev ->
                    ev.id == cleanRewardId &&
                        ev.idempotencyKey == "mission_claim:$cleanClaimKey" &&
                        ev.xp >= 0L &&
                        ev.coins >= 0L
                } ?: return "Missing matching reward event '$cleanRewardId' for mission claim '$cleanClaimKey'"
                missionClaimDao.insertIgnore(
                    MissionClaimEntity(
                        claimKey = cleanClaimKey,
                        missionId = cleanMissionId,
                        cadence = cleanCadence,
                        periodKey = cleanPeriod,
                        stepIndex = mc.stepIndex,
                        rewardEventId = matchingReward.id,
                        claimedAtMs = mc.claimedAtMs,
                    ),
                )
            }

            SyncEntityType.GAMIFICATION_ACTION -> {
                val act = dto.gamificationAction ?: return "Missing action payload"
                val cleanKey = act.actionKey.trim()
                val cleanType = act.actionType.trim().lowercase(Locale.US)
                val cleanTarget = act.targetId.trim()
                val cleanWeek = act.weekKey.trim()
                val validDate = IsoDateValidator.normalizeAndValidate(act.localDate)
                    ?: return "Invalid action date '${act.localDate}'"
                if (cleanKey.isEmpty() || cleanKey.length > 128 ||
                    cleanType !in ALLOWED_ACTION_TYPES ||
                    cleanTarget.isEmpty() || cleanTarget.length > 128 ||
                    !WEEK_KEY_REGEX.matches(cleanWeek) ||
                    act.createdAtMs < 0L
                ) {
                    return "Invalid gamification action payload for '$cleanKey'"
                }
                gamificationActionDao.insertIgnore(
                    GamificationActionEntity(
                        actionKey = cleanKey,
                        actionType = cleanType,
                        targetId = cleanTarget,
                        localDate = validDate,
                        weekKey = cleanWeek,
                        createdAtMs = act.createdAtMs,
                    ),
                )
            }

            SyncEntityType.COLLECTIBLE_UNLOCK -> {
                val col = dto.collectibleUnlock ?: return "Missing collectible unlock payload"
                val cleanCollectibleId = col.collectibleId.trim()
                val cleanCollectionId = col.collectionId?.trim()?.takeIf { it.isNotEmpty() }
                val cleanSourceType = col.sourceType.trim().lowercase(Locale.US)
                val cleanSourceId = col.sourceId.trim()
                val cleanRewardId = col.rewardEventId?.trim()?.takeIf { it.isNotEmpty() }
                if (cleanCollectibleId.isEmpty() || cleanCollectibleId.length > 64 ||
                    (cleanCollectionId != null && cleanCollectionId.length > 64) ||
                    cleanSourceType !in ALLOWED_COLLECTIBLE_SOURCE_TYPES ||
                    cleanSourceId.isEmpty() || cleanSourceId.length > 64 ||
                    col.unlockedAtMs < 0L
                ) {
                    return "Invalid collectible unlock payload for '$cleanCollectibleId'"
                }
                if (cleanRewardId != null) {
                    val matchingReward = rewardLedgerDao.getAllEvents().firstOrNull { ev ->
                        ev.id == cleanRewardId &&
                            ev.idempotencyKey == "collectible:$cleanCollectibleId" &&
                            ev.xp >= 0L &&
                            ev.coins >= 0L
                    } ?: return "Missing matching reward event '$cleanRewardId' for collectible '$cleanCollectibleId'"
                }
                collectibleUnlockDao.insertIgnore(
                    CollectibleUnlockEntity(
                        collectibleId = cleanCollectibleId,
                        collectionId = cleanCollectionId,
                        sourceType = cleanSourceType,
                        sourceId = cleanSourceId,
                        rewardEventId = cleanRewardId,
                        unlockedAtMs = col.unlockedAtMs,
                    ),
                )
            }
        }

        syncDao.upsertMetadata(
            SyncMetadataEntity(
                entityKey = "${type.storageKey}:${remote.entityId}",
                entityType = type.storageKey,
                entityId = remote.entityId,
                remoteVersion = remote.version,
                lastSyncedHash = remote.payloadHash,
                lastSyncedAtMs = nowMs,
                deletedTombstoneAtMs = null,
                accountUid = accountUid,
            ),
        )
        return null
    }

    private fun computeBackoffMs(attemptCount: Int): Long {
        val factor = 1L shl (attemptCount - 1).coerceIn(0, 6)
        return minOf(30_000L * factor, MAX_RETRY_BACKOFF_MS)
    }

    companion object {
        private const val MAX_RETRY_BACKOFF_MS = 30 * 60_000L
        private const val MAX_MONEY_MINOR = 999_999_999_999_999L
        private const val MAX_XP_EVENT = 100_000_000L
        private const val MAX_COINS_EVENT = 100_000_000L
        private const val MAX_TXN_DESCRIPTION_LEN = 200
        private const val MAX_TXN_NOTES_LEN = 500
        private val HEX_COLOR_REGEX = Regex("""^#[0-9a-fA-F]{6}$""")
        private val WEEK_KEY_REGEX = Regex("""^\d{4}-W\d{2}$""")
        private val ALLOWED_MISSION_CADENCES = setOf("INTRO", "DAILY", "WEEKLY", "CHALLENGE")
        private val ALLOWED_ACTION_TYPES = setOf("txn_organized", "goal_reviewed", "lesson_completed")
        private val ALLOWED_COLLECTIBLE_SOURCE_TYPES = setOf("collection", "level", "mission_challenge", "achievement")
    }
}
