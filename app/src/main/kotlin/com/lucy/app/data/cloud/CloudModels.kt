package com.lucy.app.data.cloud

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.data.backup.BackupAchievementUnlock
import com.lucy.app.data.backup.BackupCategory
import com.lucy.app.data.backup.BackupCollectibleUnlock
import com.lucy.app.data.backup.BackupDailyClaim
import com.lucy.app.data.backup.BackupGamificationAction
import com.lucy.app.data.backup.BackupGoal
import com.lucy.app.data.backup.BackupGoalEntry
import com.lucy.app.data.backup.BackupGoalMilestone
import com.lucy.app.data.backup.BackupMissionClaim
import com.lucy.app.data.backup.BackupPreview
import com.lucy.app.data.backup.BackupProfile
import com.lucy.app.data.backup.BackupRewardEvent
import com.lucy.app.data.backup.BackupShopInventoryItem
import com.lucy.app.data.backup.BackupStreakState
import com.lucy.app.data.backup.BackupTransaction
import com.lucy.app.data.local.AchievementUnlockEntity
import com.lucy.app.data.local.CategoryEntity
import com.lucy.app.data.local.CollectibleUnlockEntity
import com.lucy.app.data.local.DailyClaimEntity
import com.lucy.app.data.local.GamificationActionEntity
import com.lucy.app.data.local.GoalEntity
import com.lucy.app.data.local.GoalEntryEntity
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.local.MissionClaimEntity
import com.lucy.app.data.local.ProfileEntity
import com.lucy.app.data.local.RewardEventEntity
import com.lucy.app.data.local.ShopInventoryEntity
import com.lucy.app.data.local.StreakStateEntity
import com.lucy.app.data.local.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest

enum class AuthProviderType(
    val providerId: String,
    val displayLabel: String,
) {
    EMAIL_PASSWORD("password", "Email & Password"),
    GOOGLE("google.com", "Google"),
    APPLE("apple.com", "Apple"),
    PHONE("phone", "Phone Number"),
    ;

    companion object {
        fun fromProviderId(raw: String): AuthProviderType? =
            entries.firstOrNull { it.providerId == raw }
    }
}

enum class EntitlementTier {
    STANDARD,
    FULL_UNLOCK,
}

enum class EntitlementSource {
    NONE,
    CUSTOM_CLAIMS,
    FIRESTORE_DOCUMENT,
    CACHED_UID_VERIFIED,
}

data class EntitlementState(
    val uid: String? = null,
    val tier: EntitlementTier = EntitlementTier.STANDARD,
    val isFullUnlock: Boolean = false,
    val source: EntitlementSource = EntitlementSource.NONE,
    val verifiedAtMs: Long? = null,
    val isRefreshing: Boolean = false,
    val statusNote: String? = null,
)

data class CloudEntitlementSnapshot(
    val active: Boolean = false,
    val tier: String = "standard",
    val source: EntitlementSource = EntitlementSource.NONE,
)

data class CloudAuthUser(
    val uid: String,
    val email: String?,
    val displayName: String? = null,
    val phoneNumber: String? = null,
    val providerIds: List<String> = emptyList(),
    val isNewUser: Boolean = false,
)

sealed interface CloudAuthState {
    data object Loading : CloudAuthState
    data object SignedOut : CloudAuthState
    data class SignedIn(val user: CloudAuthUser) : CloudAuthState
}

object AuthEmailValidator {
    private val EMAIL_REGEX = Regex("""^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$""")

    fun normalize(raw: String): String = raw.trim()

    fun isValid(raw: String): Boolean {
        val clean = normalize(raw)
        if (clean.length !in 5..254 || clean.contains("..")) return false
        if (!EMAIL_REGEX.matches(clean)) return false
        val atIndex = clean.indexOf('@')
        val local = clean.substring(0, atIndex)
        val domain = clean.substring(atIndex + 1)
        if (local.startsWith('.') || local.endsWith('.')) return false
        if (domain.startsWith('.') || domain.endsWith('.')) return false
        val domainLabels = domain.split('.')
        if (domainLabels.size < 2) return false
        if (domainLabels.any { it.isEmpty() || it.startsWith('-') || it.endsWith('-') }) return false
        val tld = domainLabels.last()
        return tld.length >= 2 && tld.all { it.isLetter() }
    }

    fun validationErrorOrNull(raw: String): String? {
        val clean = normalize(raw)
        return when {
            clean.isEmpty() -> "Enter an email address."
            clean.contains(" ") -> "Email address cannot contain spaces."
            !isValid(clean) -> "Enter a valid email address (for example, name@example.com)."
            else -> null
        }
    }
}

enum class AccountTransitionKind {
    GUEST_DATA_ON_EXISTING_ACCOUNT_SIGN_IN,
    CROSS_ACCOUNT_SWITCH_REQUIRED,
}

data class PendingAccountTransition(
    val kind: AccountTransitionKind,
    val targetUid: String,
    val targetEmail: String?,
    val previousOwnerUid: String?,
    val localTransactionCount: Int,
    val localGoalCount: Int,
    val isNewAccount: Boolean,
)

interface AuthSessionService {
    val authState: StateFlow<CloudAuthState>
    val pendingAccountTransition: StateFlow<PendingAccountTransition?>
    fun currentUser(): CloudAuthUser?
    suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser>
    suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser>
    suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser>
    suspend fun sendPasswordReset(email: String): AppResult<Unit>
    suspend fun signOut(): AppResult<Unit>
    suspend fun confirmKeepLocalDataForSignedInAccount(): AppResult<Unit>
    suspend fun confirmSwitchToCleanAccountLedger(): AppResult<Unit>
    suspend fun cancelAccountSwitchAndSignOut(): AppResult<Unit>
}

object NoOpAuthSessionService : AuthSessionService {
    private val _authState = MutableStateFlow<CloudAuthState>(CloudAuthState.SignedOut)
    private val _pendingTransition = MutableStateFlow<PendingAccountTransition?>(null)
    override val authState: StateFlow<CloudAuthState> = _authState
    override val pendingAccountTransition: StateFlow<PendingAccountTransition?> = _pendingTransition
    override fun currentUser(): CloudAuthUser? = null
    override suspend fun signUp(email: String, password: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Account service unavailable."))
    override suspend fun signIn(email: String, password: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Account service unavailable."))
    override suspend fun signInWithGoogleIdToken(idToken: String): AppResult<CloudAuthUser> =
        AppResult.Failure(AppError.Unexpected("Account service unavailable."))
    override suspend fun sendPasswordReset(email: String): AppResult<Unit> =
        AppResult.Failure(AppError.Unexpected("Account service unavailable."))
    override suspend fun signOut(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun confirmKeepLocalDataForSignedInAccount(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun confirmSwitchToCleanAccountLedger(): AppResult<Unit> = AppResult.Success(Unit)
    override suspend fun cancelAccountSwitchAndSignOut(): AppResult<Unit> = AppResult.Success(Unit)
}

enum class SyncOperation(val storageValue: String) {
    UPSERT("UPSERT"),
    DELETE("DELETE"),
    ;

    companion object {
        fun fromStorage(raw: String): SyncOperation =
            entries.firstOrNull { it.storageValue == raw } ?: UPSERT
    }
}

enum class SyncOutboxStatus(val storageValue: String) {
    PENDING("PENDING"),
    IN_FLIGHT("IN_FLIGHT"),
    CONFLICT("CONFLICT"),
    FAILED("FAILED"),
}

enum class SyncEntityType(
    val storageKey: String,
    val dependencyOrder: Int,
) {
    PROFILE("profile", 1),
    CATEGORY("category", 2),
    GOAL("goal", 3),
    GOAL_ENTRY("goal_entry", 4),
    GOAL_MILESTONE("goal_milestone", 5),
    TRANSACTION("txn", 6),
    REWARD_EVENT("reward_event", 7),
    ACHIEVEMENT_UNLOCK("achievement_unlock", 8),
    DAILY_CLAIM("daily_claim", 9),
    STREAK_STATE("streak_state", 10),
    SHOP_INVENTORY("shop_inventory", 11),
    MISSION_CLAIM("mission_claim", 12),
    GAMIFICATION_ACTION("gamification_action", 13),
    COLLECTIBLE_UNLOCK("collectible_unlock", 14),
    ;

    companion object {
        fun fromStorageKey(raw: String): SyncEntityType? =
            entries.firstOrNull { it.storageKey == raw }

        fun entityKey(type: SyncEntityType, id: String): String = "${type.storageKey}:$id"
    }
}

enum class ConflictResolutionChoice {
    KEEP_LOCAL,
    USE_CLOUD,
}

@Serializable
data class SyncPayloadDto(
    @SerialName("entity_type") val entityType: String,
    @SerialName("entity_id") val entityId: String,
    val operation: String,
    @SerialName("updated_at_ms") val updatedAtMs: Long,
    @SerialName("display_label") val displayLabel: String,
    val profile: BackupProfile? = null,
    val category: BackupCategory? = null,
    val goal: BackupGoal? = null,
    @SerialName("goal_entry") val goalEntry: BackupGoalEntry? = null,
    @SerialName("goal_milestone") val goalMilestone: BackupGoalMilestone? = null,
    val transaction: BackupTransaction? = null,
    @SerialName("reward_event") val rewardEvent: BackupRewardEvent? = null,
    @SerialName("achievement_unlock") val achievementUnlock: BackupAchievementUnlock? = null,
    @SerialName("daily_claim") val dailyClaim: BackupDailyClaim? = null,
    @SerialName("streak_state") val streakState: BackupStreakState? = null,
    @SerialName("shop_inventory") val shopInventory: BackupShopInventoryItem? = null,
    @SerialName("mission_claim") val missionClaim: BackupMissionClaim? = null,
    @SerialName("gamification_action") val gamificationAction: BackupGamificationAction? = null,
    @SerialName("collectible_unlock") val collectibleUnlock: BackupCollectibleUnlock? = null,
)

@Serializable
data class EncryptedBackupEnvelope(
    val version: Int = SUPPORTED_ENVELOPE_VERSION,
    @SerialName("backup_id") val backupId: String,
    val uid: String,
    val status: String = STATUS_STAGING,
    @SerialName("key_mode") val keyMode: String = KEY_MODE_PASSPHRASE,
    @SerialName("salt_b64") val saltB64: String,
    @SerialName("kdf_iterations") val kdfIterations: Int,
    @SerialName("iv_b64") val ivB64: String,
    @SerialName("ciphertext_b64") val ciphertextB64: String,
    @SerialName("wrapped_key_b64") val wrappedKeyB64: String? = null,
    @SerialName("wrapped_key_iv_b64") val wrappedKeyIvB64: String? = null,
    val aad: String,
    @SerialName("plaintext_sha256") val plaintextSha256: String,
    @SerialName("created_at_ms") val createdAtMs: Long,
    @SerialName("app_version") val appVersion: String,
    @SerialName("schema_version") val schemaVersion: Int,
    @SerialName("summary_goal_count") val summaryGoalCount: Int,
    @SerialName("summary_txn_count") val summaryTxnCount: Int,
    @SerialName("summary_size_bytes") val summarySizeBytes: Int,
) {
    companion object {
        const val SUPPORTED_ENVELOPE_VERSION = 1
        const val STATUS_STAGING = "staging"
        const val STATUS_COMPLETE = "complete"
        const val KEY_MODE_PASSPHRASE = "PASSPHRASE"
        const val KEY_MODE_PASSPHRASE_AND_DEVICE = "PASSPHRASE_AND_DEVICE"
    }
}

data class CloudBackupSummary(
    val backupId: String,
    val createdAtMs: Long,
    val appVersion: String,
    val schemaVersion: Int,
    val goalCount: Int,
    val txnCount: Int,
    val ciphertextSizeBytes: Int,
    val keyMode: String,
)

data class CloudBackupRestorePreview(
    val summary: CloudBackupSummary,
    val preview: BackupPreview,
    val rawJson: String,
)

data class RemoteSyncDocument(
    val entityKey: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String,
    val payloadHash: String,
    val version: Long,
    val updatedAtMs: Long,
)

data class SyncRunResult(
    val pushedCount: Int,
    val pulledCount: Int,
    val conflictCount: Int,
    val failedCount: Int,
    val skippedReason: String? = null,
)

object SyncCodec {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = false
    }

    fun encodePayload(dto: SyncPayloadDto): String =
        json.encodeToString(SyncPayloadDto.serializer(), dto)

    fun decodePayload(raw: String): SyncPayloadDto =
        json.decodeFromString(SyncPayloadDto.serializer(), raw)

    /**
     * Canonical SHA-256 hash excluding `updatedAtMs` so duplicate identical writes or
     * metadata timestamps alone do not create spurious conflicts.
     */
    fun contentHash(dto: SyncPayloadDto): String {
        val normalized = dto.copy(updatedAtMs = 0L)
        val encoded = encodePayload(normalized)
        return sha256Hex(encoded.toByteArray(Charsets.UTF_8))
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { b -> "%02x".format(b.toInt() and 0xFF) }
    }

    fun profilePayload(entity: ProfileEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.PROFILE.storageKey,
            entityId = "1",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Profile (${entity.displayName})",
            profile = BackupProfile(
                displayName = entity.displayName,
                currency = entity.currency,
                timezoneId = entity.timezoneId,
                themeId = entity.themeId,
                createdAtMs = entity.createdAtMs,
            ),
        )

    fun categoryPayload(entity: CategoryEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.CATEGORY.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Category: ${entity.name}",
            category = BackupCategory(
                id = entity.id,
                name = entity.name,
                icon = entity.icon,
                color = entity.color,
                isDefault = entity.isDefault,
                sortOrder = entity.sortOrder,
            ),
        )

    fun goalPayload(entity: GoalEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.GOAL.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Goal: ${entity.name}",
            goal = BackupGoal(
                id = entity.id,
                name = entity.name,
                description = entity.description,
                targetMinor = entity.targetMinor,
                currency = entity.currency,
                deadlineDate = entity.deadlineDate,
                icon = entity.icon,
                color = entity.color,
                archivedAtMs = entity.archivedAtMs,
                completedAtMs = entity.completedAtMs,
                rewardGranted = entity.rewardGranted,
                createdAtMs = entity.createdAtMs,
            ),
        )

    fun goalEntryPayload(entity: GoalEntryEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.GOAL_ENTRY.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Goal entry (${entity.kind})",
            goalEntry = BackupGoalEntry(
                id = entity.id,
                goalId = entity.goalId,
                kind = entity.kind,
                amountMinor = entity.amountMinor,
                note = entity.note,
                occurredAtMs = entity.occurredAtMs,
                deletedAtMs = entity.deletedAtMs,
            ),
        )

    fun goalMilestonePayload(entity: GoalMilestoneEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.GOAL_MILESTONE.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Goal milestone ${entity.percent}%",
            goalMilestone = BackupGoalMilestone(
                id = entity.id,
                goalId = entity.goalId,
                percent = entity.percent,
                currentlyReached = entity.currentlyReached,
                rewardGranted = entity.rewardGranted,
                firstReachedAtMs = entity.firstReachedAtMs,
                lastReachedAtMs = entity.lastReachedAtMs,
                rewardEventId = entity.rewardEventId,
                updatedAtMs = entity.updatedAtMs,
            ),
        )

    fun transactionPayload(entity: TransactionEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.TRANSACTION.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "${entity.kind.replaceFirstChar { it.uppercase() }}: ${entity.description}",
            transaction = BackupTransaction(
                id = entity.id,
                kind = entity.kind,
                amountMinor = entity.amountMinor,
                currency = entity.currency,
                categoryId = entity.categoryId,
                description = entity.description,
                notes = entity.notes,
                localDate = entity.localDate,
                timezoneId = entity.timezoneId,
                createdAtMs = entity.createdAtMs,
            ),
        )

    fun rewardEventPayload(entity: RewardEventEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.REWARD_EVENT.storageKey,
            entityId = entity.id,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Reward: ${entity.kind}",
            rewardEvent = BackupRewardEvent(
                id = entity.id,
                kind = entity.kind,
                xp = entity.xp,
                coins = entity.coins,
                sourceType = entity.sourceType,
                sourceId = entity.sourceId,
                localDate = entity.localDate,
                idempotencyKey = entity.idempotencyKey,
                createdAtMs = entity.createdAtMs,
            ),
        )

    fun achievementUnlockPayload(entity: AchievementUnlockEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.ACHIEVEMENT_UNLOCK.storageKey,
            entityId = entity.code,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Achievement: ${entity.code}",
            achievementUnlock = BackupAchievementUnlock(
                code = entity.code,
                unlockedAtMs = entity.unlockedAtMs,
            ),
        )

    fun dailyClaimPayload(entity: DailyClaimEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.DAILY_CLAIM.storageKey,
            entityId = entity.localDate,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Daily claim: ${entity.localDate}",
            dailyClaim = BackupDailyClaim(
                localDate = entity.localDate,
                streakDay = entity.streakDay,
                rewardEventId = entity.rewardEventId,
            ),
        )

    fun streakStatePayload(entity: StreakStateEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.STREAK_STATE.storageKey,
            entityId = "1",
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Streak state",
            streakState = BackupStreakState(
                current = entity.current,
                longest = entity.longest,
                lastClaimDate = entity.lastClaimDate,
                freezeAvailable = entity.freezeAvailable,
                freezeRefilledOn = entity.freezeRefilledOn,
            ),
        )

    fun shopInventoryPayload(entity: ShopInventoryEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.SHOP_INVENTORY.storageKey,
            entityId = entity.itemId,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Shop item: ${entity.itemId}",
            shopInventory = BackupShopInventoryItem(
                itemId = entity.itemId,
                category = entity.category,
                priceCoins = entity.priceCoins,
                rewardEventId = entity.rewardEventId,
                purchasedAtMs = entity.purchasedAtMs,
            ),
        )

    fun missionClaimPayload(entity: MissionClaimEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.MISSION_CLAIM.storageKey,
            entityId = entity.claimKey,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Mission claim: ${entity.missionId}",
            missionClaim = BackupMissionClaim(
                claimKey = entity.claimKey,
                missionId = entity.missionId,
                cadence = entity.cadence,
                periodKey = entity.periodKey,
                stepIndex = entity.stepIndex,
                rewardEventId = entity.rewardEventId,
                claimedAtMs = entity.claimedAtMs,
            ),
        )

    fun gamificationActionPayload(entity: GamificationActionEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.GAMIFICATION_ACTION.storageKey,
            entityId = entity.actionKey,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Action: ${entity.actionType}",
            gamificationAction = BackupGamificationAction(
                actionKey = entity.actionKey,
                actionType = entity.actionType,
                targetId = entity.targetId,
                localDate = entity.localDate,
                weekKey = entity.weekKey,
                createdAtMs = entity.createdAtMs,
            ),
        )

    fun collectibleUnlockPayload(entity: CollectibleUnlockEntity, nowMs: Long): SyncPayloadDto =
        SyncPayloadDto(
            entityType = SyncEntityType.COLLECTIBLE_UNLOCK.storageKey,
            entityId = entity.collectibleId,
            operation = SyncOperation.UPSERT.storageValue,
            updatedAtMs = nowMs,
            displayLabel = "Collectible: ${entity.collectibleId}",
            collectibleUnlock = BackupCollectibleUnlock(
                collectibleId = entity.collectibleId,
                collectionId = entity.collectionId,
                sourceType = entity.sourceType,
                sourceId = entity.sourceId,
                rewardEventId = entity.rewardEventId,
                unlockedAtMs = entity.unlockedAtMs,
            ),
        )

    fun deletePayload(
        type: SyncEntityType,
        entityId: String,
        displayLabel: String,
        nowMs: Long,
    ): SyncPayloadDto =
        SyncPayloadDto(
            entityType = type.storageKey,
            entityId = entityId,
            operation = SyncOperation.DELETE.storageValue,
            updatedAtMs = nowMs,
            displayLabel = displayLabel,
        )
}
