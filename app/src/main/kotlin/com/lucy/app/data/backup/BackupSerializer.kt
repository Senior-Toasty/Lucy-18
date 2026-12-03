package com.lucy.app.data.backup

import com.lucy.app.core.error.AppError
import com.lucy.app.core.error.AppResult
import com.lucy.app.core.time.IsoDateValidator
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
import com.lucy.app.data.prefs.MotionPreference
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.theme.ThemeCatalog
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.math.BigInteger
import java.util.Locale
import java.util.TimeZone

/**
 * Pure serializer & untrusted-input validator for Lucy local JSON backups.
 * Validates schema version, string lengths, exact integer minor units, ISO 4217 currency codes,
 * strict calendar dates, foreign-key references, idempotency uniqueness, and non-negative goal ledgers
 * before any Room write transaction runs.
 */
object BackupSerializer {
    const val MAX_BACKUP_BYTES = 10 * 1024 * 1024 // 10 MB safety ceiling
    private const val MAX_MINOR_UNITS = 999_999_999_999_999L
    private const val MAX_COINS_EVENT = 100_000_000L
    private const val MAX_XP_EVENT = 100_000_000L

    private val jsonCodec = Json {
        prettyPrint = true
        encodeDefaults = true
        isLenient = false
        ignoreUnknownKeys = true
    }

    fun encode(document: LucyBackupDocument): String =
        jsonCodec.encodeToString(LucyBackupDocument.serializer(), document)

    fun validateAndPrepareRestore(
        rawJson: String,
        supportedCurrencies: Set<String>,
    ): AppResult<ValidatedBackup> {
        if (rawJson.isBlank()) {
            return AppResult.Failure(AppError.Validation("Selected backup file is empty."))
        }
        val byteLen = rawJson.toByteArray(Charsets.UTF_8).size
        if (byteLen > MAX_BACKUP_BYTES) {
            return AppResult.Failure(AppError.Validation("Backup file exceeds maximum supported size (10 MB)."))
        }

        val doc = try {
            jsonCodec.decodeFromString(LucyBackupDocument.serializer(), rawJson)
        } catch (e: SerializationException) {
            return AppResult.Failure(
                AppError.Validation("Invalid backup JSON format: ${e.message ?: "unable to parse"}"),
            )
        } catch (e: IllegalArgumentException) {
            return AppResult.Failure(
                AppError.Validation("Malformed backup data: ${e.message ?: "invalid value"}"),
            )
        }

        if (doc.format != LucyBackupDocument.SUPPORTED_FORMAT) {
            return AppResult.Failure(
                AppError.Validation("Unrecognized backup format '${doc.format}'."),
            )
        }
        if (doc.schemaVersion != LucyBackupDocument.CURRENT_SCHEMA_VERSION) {
            return AppResult.Failure(
                AppError.Validation("Unsupported backup schema version ${doc.schemaVersion}."),
            )
        }
        if (doc.exportedAtMs < 0L || !isValidTimezoneId(doc.timezoneId)) {
            return AppResult.Failure(AppError.Validation("Backup metadata is incomplete or invalid."))
        }

        val normalizedCurrencies = supportedCurrencies.map { it.trim().uppercase(Locale.US) }.toSet()

        val validatedProfile = doc.profile?.let { profile ->
            val name = profile.displayName.trim()
            if (name.isEmpty() || name.length > 50) {
                return AppResult.Failure(AppError.Validation("Backup profile name is invalid."))
            }
            val currency = normalizeCurrency(profile.currency, normalizedCurrencies)
                ?: return AppResult.Failure(
                    AppError.Validation("Backup profile uses unsupported currency '${profile.currency}'."),
                )
            if (!isValidTimezoneId(profile.timezoneId) || profile.createdAtMs < 0L) {
                return AppResult.Failure(AppError.Validation("Backup profile timestamps or timezone are invalid."))
            }
            ProfileEntity(
                id = 1,
                displayName = name,
                currency = currency,
                timezoneId = profile.timezoneId.trim(),
                themeId = ThemeCatalog.findOrDefault(profile.themeId.trim()).id,
                createdAtMs = profile.createdAtMs,
            )
        }

        val categoryIds = HashSet<String>(doc.categories.size)
        val categoryNamesLower = HashSet<String>(doc.categories.size)
        val validatedCategories = ArrayList<CategoryEntity>(doc.categories.size)
        for (cat in doc.categories) {
            val id = cat.id.trim()
            val name = cat.name.trim()
            val icon = cat.icon.trim()
            val color = cat.color.trim()
            if (id.isEmpty() || name.isEmpty() || name.length > 40 || icon.isEmpty() || icon.length > 32 || !HEX_COLOR_REGEX.matches(color)) {
                return AppResult.Failure(AppError.Validation("Backup contains an invalid category record."))
            }
            if (!categoryIds.add(id)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate category id '$id'."))
            }
            if (!categoryNamesLower.add(name.lowercase(Locale.US))) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate category name '$name'."))
            }
            if (cat.sortOrder < 0) {
                return AppResult.Failure(AppError.Validation("Backup category '$name' has invalid sort order."))
            }
            validatedCategories += CategoryEntity(
                id = id,
                name = name,
                icon = icon,
                color = color,
                isDefault = cat.isDefault,
                sortOrder = cat.sortOrder,
            )
        }

        val goalIds = HashSet<String>(doc.goals.size)
        val validatedGoals = ArrayList<GoalEntity>(doc.goals.size)
        for (goal in doc.goals) {
            val id = goal.id.trim()
            val name = goal.name.trim()
            if (id.isEmpty() || name.isEmpty() || name.length > 80) {
                return AppResult.Failure(AppError.Validation("Backup contains a goal with invalid name or id."))
            }
            if (!goalIds.add(id)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate goal id '$id'."))
            }
            if (goal.targetMinor <= 0L || goal.targetMinor > MAX_MINOR_UNITS) {
                return AppResult.Failure(AppError.Validation("Goal '$name' has an invalid target amount."))
            }
            val currency = normalizeCurrency(goal.currency, normalizedCurrencies)
                ?: return AppResult.Failure(
                    AppError.Validation("Goal '$name' uses unsupported currency '${goal.currency}'."),
                )
            val deadline = goal.deadlineDate?.takeIf { it.isNotBlank() }?.let { rawDate ->
                IsoDateValidator.normalizeAndValidate(rawDate)
                    ?: return AppResult.Failure(
                        AppError.Validation("Goal '$name' has invalid deadline date '$rawDate'."),
                    )
            }
            val cleanDesc = goal.description?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanDesc != null && cleanDesc.length > 300) {
                return AppResult.Failure(AppError.Validation("Goal '$name' description exceeds 300 characters."))
            }
            if (goal.createdAtMs < 0L ||
                (goal.archivedAtMs != null && goal.archivedAtMs < 0L) ||
                (goal.completedAtMs != null && goal.completedAtMs < 0L)
            ) {
                return AppResult.Failure(AppError.Validation("Goal '$name' has invalid timestamps."))
            }
            val goalColor = goal.color.trim().ifEmpty { "#f59e0b" }
            if (!HEX_COLOR_REGEX.matches(goalColor)) {
                return AppResult.Failure(AppError.Validation("Goal '$name' has an invalid color."))
            }
            validatedGoals += GoalEntity(
                id = id,
                name = name,
                description = cleanDesc,
                targetMinor = goal.targetMinor,
                currency = currency,
                deadlineDate = deadline,
                icon = goal.icon.trim().ifEmpty { "target" },
                color = goalColor,
                archivedAtMs = goal.archivedAtMs,
                completedAtMs = goal.completedAtMs,
                rewardGranted = goal.rewardGranted,
                createdAtMs = goal.createdAtMs,
            )
        }

        val entryIds = HashSet<String>(doc.goalEntries.size)
        val validatedEntries = ArrayList<GoalEntryEntity>(doc.goalEntries.size)
        for (entry in doc.goalEntries) {
            val id = entry.id.trim()
            val goalId = entry.goalId.trim()
            if (id.isEmpty() || !entryIds.add(id)) {
                return AppResult.Failure(AppError.Validation("Backup contains invalid or duplicate goal entry id."))
            }
            if (!goalIds.contains(goalId)) {
                return AppResult.Failure(
                    AppError.Validation("Goal entry '$id' references missing goal '$goalId'."),
                )
            }
            val kind = entry.kind.trim().lowercase(Locale.US)
            if (kind != "contribution" && kind != "withdrawal") {
                return AppResult.Failure(
                    AppError.Validation("Goal entry '$id' has invalid kind '${entry.kind}'."),
                )
            }
            if (entry.amountMinor <= 0L || entry.amountMinor > MAX_MINOR_UNITS) {
                return AppResult.Failure(AppError.Validation("Goal entry '$id' has invalid amount."))
            }
            if (entry.occurredAtMs < 0L || (entry.deletedAtMs != null && entry.deletedAtMs < 0L)) {
                return AppResult.Failure(AppError.Validation("Goal entry '$id' has invalid timestamp."))
            }
            val note = entry.note?.trim()?.takeIf { it.isNotEmpty() }
            if (note != null && note.length > 200) {
                return AppResult.Failure(AppError.Validation("Goal entry note exceeds 200 characters."))
            }
            validatedEntries += GoalEntryEntity(
                id = id,
                goalId = goalId,
                kind = kind,
                amountMinor = entry.amountMinor,
                note = note,
                occurredAtMs = entry.occurredAtMs,
                deletedAtMs = entry.deletedAtMs,
            )
        }

        // Enforce non-negative running balance invariant across every goal's chronological active ledger
        val entriesByGoal = validatedEntries.groupBy { it.goalId }
        val balancesByGoal = HashMap<String, Long>(validatedGoals.size)
        for ((goalId, entries) in entriesByGoal) {
            var runningBalance = 0L
            val activeOrdered = entries
                .asSequence()
                .filter { it.deletedAtMs == null }
                .sortedWith(compareBy<GoalEntryEntity> { it.occurredAtMs }.thenBy { it.id })
            for (entry in activeOrdered) {
                runningBalance = try {
                    if (entry.kind == "contribution") {
                        Math.addExact(runningBalance, entry.amountMinor)
                    } else {
                        Math.subtractExact(runningBalance, entry.amountMinor)
                    }
                } catch (_: ArithmeticException) {
                    return AppResult.Failure(
                        AppError.FinancialRule("Goal '$goalId' ledger exceeds safe arithmetic range."),
                    )
                }
                if (runningBalance < 0L) {
                    return AppResult.Failure(
                        AppError.FinancialRule("Goal '$goalId' ledger has a negative running balance."),
                    )
                }
            }
            balancesByGoal[goalId] = runningBalance
        }

        val milestoneKeys = HashSet<String>(doc.goalMilestones.size)
        val milestonePairKeys = HashSet<Pair<String, Int>>(doc.goalMilestones.size)
        val validatedMilestones = ArrayList<GoalMilestoneEntity>(doc.goalMilestones.size)
        if (doc.goalMilestones.isNotEmpty()) {
            for (m in doc.goalMilestones) {
                val id = m.id.trim()
                val goalId = m.goalId.trim()
                if (id.isEmpty() || !milestoneKeys.add(id)) {
                    return AppResult.Failure(AppError.Validation("Backup contains duplicate or empty goal milestone id."))
                }
                if (!goalIds.contains(goalId)) {
                    return AppResult.Failure(AppError.Validation("Goal milestone '$id' references missing goal '$goalId'."))
                }
                if (m.percent !in ALLOWED_MILESTONE_PERCENTS) {
                    return AppResult.Failure(AppError.Validation("Goal milestone '$id' has invalid percent ${m.percent}."))
                }
                if (!milestonePairKeys.add(goalId to m.percent)) {
                    return AppResult.Failure(AppError.Validation("Duplicate ${m.percent}% milestone for goal '$goalId'."))
                }
                if (m.updatedAtMs < 0L ||
                    (m.firstReachedAtMs != null && m.firstReachedAtMs < 0L) ||
                    (m.lastReachedAtMs != null && m.lastReachedAtMs < 0L) ||
                    (m.firstReachedAtMs != null && m.lastReachedAtMs != null && m.firstReachedAtMs > m.lastReachedAtMs)
                ) {
                    return AppResult.Failure(AppError.Validation("Goal milestone '$id' has invalid timestamps."))
                }
                validatedMilestones += GoalMilestoneEntity(
                    id = id,
                    goalId = goalId,
                    percent = m.percent,
                    currentlyReached = m.currentlyReached,
                    rewardGranted = m.rewardGranted,
                    firstReachedAtMs = m.firstReachedAtMs,
                    lastReachedAtMs = m.lastReachedAtMs,
                    rewardEventId = m.rewardEventId?.trim()?.takeIf { it.isNotEmpty() },
                    updatedAtMs = m.updatedAtMs,
                )
            }
        } else {
            for (goal in validatedGoals) {
                val balance = balancesByGoal[goal.id] ?: 0L
                val lhs = BigInteger.valueOf(balance).multiply(BigInteger.valueOf(100L))
                val ts = goal.completedAtMs ?: goal.createdAtMs
                for (pct in ALLOWED_MILESTONE_PERCENTS) {
                    val reached = goal.archivedAtMs == null &&
                        lhs >= BigInteger.valueOf(goal.targetMinor).multiply(BigInteger.valueOf(pct.toLong()))
                    validatedMilestones += GoalMilestoneEntity(
                        id = "${goal.id}:$pct",
                        goalId = goal.id,
                        percent = pct,
                        currentlyReached = reached,
                        rewardGranted = reached,
                        firstReachedAtMs = if (reached) ts else null,
                        lastReachedAtMs = if (reached) ts else null,
                        rewardEventId = null,
                        updatedAtMs = ts,
                    )
                }
            }
        }

        val txnIds = HashSet<String>(doc.transactions.size)
        val validatedTransactions = ArrayList<TransactionEntity>(doc.transactions.size)
        for (txn in doc.transactions) {
            val id = txn.id.trim()
            if (id.isEmpty() || !txnIds.add(id)) {
                return AppResult.Failure(AppError.Validation("Backup contains invalid or duplicate transaction id."))
            }
            val kind = txn.kind.trim().lowercase(Locale.US)
            if (kind != "income" && kind != "expense") {
                return AppResult.Failure(
                    AppError.Validation("Transaction '$id' has invalid kind '${txn.kind}'."),
                )
            }
            if (txn.amountMinor <= 0L || txn.amountMinor > MAX_MINOR_UNITS) {
                return AppResult.Failure(AppError.Validation("Transaction '$id' has invalid amount."))
            }
            val currency = normalizeCurrency(txn.currency, normalizedCurrencies)
                ?: return AppResult.Failure(
                    AppError.Validation("Transaction '$id' uses unsupported currency '${txn.currency}'."),
                )
            val catId = txn.categoryId?.trim()?.takeIf { it.isNotEmpty() }
            if (catId != null && !categoryIds.contains(catId)) {
                return AppResult.Failure(
                    AppError.Validation("Transaction '$id' references missing category '$catId'."),
                )
            }
            val description = txn.description.trim()
            if (description.isEmpty() || description.length > MAX_TXN_DESCRIPTION_LEN) {
                return AppResult.Failure(
                    AppError.Validation("Transaction '$id' has invalid description."),
                )
            }
            val localDate = IsoDateValidator.normalizeAndValidate(txn.localDate)
                ?: return AppResult.Failure(
                    AppError.Validation("Transaction '$id' has invalid date '${txn.localDate}'."),
                )
            if (!isValidTimezoneId(txn.timezoneId) || txn.createdAtMs < 0L) {
                return AppResult.Failure(
                    AppError.Validation("Transaction '$id' has invalid timezone or timestamp."),
                )
            }
            val notes = txn.notes?.trim()?.takeIf { it.isNotEmpty() }
            if (notes != null && notes.length > 500) {
                return AppResult.Failure(AppError.Validation("Transaction notes exceed 500 characters."))
            }
            validatedTransactions += TransactionEntity(
                id = id,
                kind = kind,
                amountMinor = txn.amountMinor,
                currency = currency,
                categoryId = catId,
                description = description,
                notes = notes,
                localDate = localDate,
                timezoneId = txn.timezoneId.trim(),
                createdAtMs = txn.createdAtMs,
            )
        }

        val rewardIds = HashSet<String>(doc.rewardEvents.size)
        val idempotencyKeys = HashSet<String>(doc.rewardEvents.size)
        val validatedRewards = ArrayList<RewardEventEntity>(doc.rewardEvents.size)
        var totalXp = 0L
        var totalCoins = 0L
        for (ev in doc.rewardEvents) {
            val id = ev.id.trim()
            val key = ev.idempotencyKey.trim()
            if (id.isEmpty() || !rewardIds.add(id)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate or empty reward event id."))
            }
            if (key.isEmpty() || !idempotencyKeys.add(key)) {
                return AppResult.Failure(
                    AppError.Validation("Backup contains duplicate or empty reward idempotency key."),
                )
            }
            if (ev.kind.isBlank() || ev.sourceType.isBlank() || ev.sourceId.isBlank()) {
                return AppResult.Failure(AppError.Validation("Backup reward event '$id' is incomplete."))
            }
            if (ev.xp < 0L || ev.xp > MAX_XP_EVENT || ev.coins < -MAX_COINS_EVENT || ev.coins > MAX_COINS_EVENT) {
                return AppResult.Failure(AppError.Validation("Backup reward event '$id' has out-of-range XP or coins."))
            }
            val localDate = IsoDateValidator.normalizeAndValidate(ev.localDate)
                ?: return AppResult.Failure(
                    AppError.Validation("Backup reward event '$id' has invalid date '${ev.localDate}'."),
                )
            if (ev.createdAtMs < 0L) {
                return AppResult.Failure(AppError.Validation("Backup reward event '$id' has negative timestamp."))
            }
            try {
                totalXp = Math.addExact(totalXp, ev.xp)
                totalCoins = Math.addExact(totalCoins, ev.coins)
            } catch (_: ArithmeticException) {
                return AppResult.Failure(
                    AppError.FinancialRule("Backup reward ledger exceeds safe arithmetic range."),
                )
            }
            validatedRewards += RewardEventEntity(
                id = id,
                kind = ev.kind.trim(),
                xp = ev.xp,
                coins = ev.coins,
                sourceType = ev.sourceType.trim(),
                sourceId = ev.sourceId.trim(),
                localDate = localDate,
                idempotencyKey = key,
                createdAtMs = ev.createdAtMs,
            )
        }
        if (totalXp < 0L || totalCoins < 0L) {
            return AppResult.Failure(
                AppError.FinancialRule("Backup reward ledger produces a negative total XP or coin balance."),
            )
        }

        val rewardsById = validatedRewards.associateBy { it.id }
        val shopItemIds = HashSet<String>(doc.shopInventory.size)
        val shopRewardIds = HashSet<String>(doc.shopInventory.size)
        val validatedShopInventory = ArrayList<ShopInventoryEntity>(doc.shopInventory.size)
        for (shop in doc.shopInventory) {
            val itemId = shop.itemId.trim()
            val category = shop.category.trim()
            val rewardEventId = shop.rewardEventId.trim()
            if (itemId.isEmpty() || !shopItemIds.add(itemId)) {
                return AppResult.Failure(
                    AppError.Validation("Backup contains duplicate or empty shop inventory item id."),
                )
            }
            if (rewardEventId.isEmpty() || !shopRewardIds.add(rewardEventId)) {
                return AppResult.Failure(
                    AppError.Validation("Backup shop item '$itemId' has missing or duplicate reward event id."),
                )
            }
            val catalogItem = MascotCatalog.shopItemOrNull(itemId)
                ?: return AppResult.Failure(
                    AppError.Validation("Backup shop item '$itemId' is not a recognized coin shop item."),
                )
            val expectedPrice = catalogItem.priceCoins ?: 0L
            if (shop.priceCoins <= 0L || shop.priceCoins != expectedPrice) {
                return AppResult.Failure(
                    AppError.FinancialRule("Backup shop item '$itemId' price does not match catalog."),
                )
            }
            if (category.isEmpty() || shop.purchasedAtMs < 0L) {
                return AppResult.Failure(
                    AppError.Validation("Backup shop item '$itemId' has invalid metadata or timestamp."),
                )
            }
            val linkedReward = rewardsById[rewardEventId]
                ?: return AppResult.Failure(
                    AppError.FinancialRule("Backup shop item '$itemId' is missing its coin ledger debit."),
                )
            if (linkedReward.coins != -expectedPrice ||
                linkedReward.idempotencyKey != "shop_purchase:$itemId"
            ) {
                return AppResult.Failure(
                    AppError.FinancialRule("Backup shop item '$itemId' ledger debit does not match purchase."),
                )
            }
            validatedShopInventory += ShopInventoryEntity(
                itemId = catalogItem.id,
                category = catalogItem.category.name,
                priceCoins = expectedPrice,
                rewardEventId = rewardEventId,
                purchasedAtMs = shop.purchasedAtMs,
            )
        }

        val missionClaimKeys = HashSet<String>(doc.missionClaims.size)
        val missionRewardIds = HashSet<String>(doc.missionClaims.size)
        val validatedMissionClaims = ArrayList<MissionClaimEntity>(doc.missionClaims.size)
        for (mc in doc.missionClaims) {
            val claimKey = mc.claimKey.trim()
            val missionId = mc.missionId.trim()
            val cadence = mc.cadence.trim().uppercase(Locale.US)
            val periodKey = mc.periodKey.trim()
            val rewardEventId = mc.rewardEventId.trim()
            if (claimKey.isEmpty() || claimKey.length > 128 || !missionClaimKeys.add(claimKey)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate or invalid mission claim key."))
            }
            if (missionId.isEmpty() || missionId.length > 64 ||
                cadence !in ALLOWED_MISSION_CADENCES ||
                periodKey.isEmpty() || periodKey.length > 32 ||
                mc.stepIndex < 0 || mc.claimedAtMs < 0L
            ) {
                return AppResult.Failure(AppError.Validation("Backup mission claim '$claimKey' is invalid."))
            }
            if (rewardEventId.isEmpty() || !missionRewardIds.add(rewardEventId)) {
                return AppResult.Failure(AppError.Validation("Backup mission claim '$claimKey' has invalid reward reference."))
            }
            val linkedReward = rewardsById[rewardEventId]
                ?: return AppResult.Failure(
                    AppError.FinancialRule("Backup mission claim '$claimKey' is missing its reward ledger entry."),
                )
            if (linkedReward.idempotencyKey != "mission_claim:$claimKey" || linkedReward.xp < 0L || linkedReward.coins < 0L) {
                return AppResult.Failure(
                    AppError.FinancialRule("Backup mission claim '$claimKey' does not match reward ledger."),
                )
            }
            validatedMissionClaims += MissionClaimEntity(
                claimKey = claimKey,
                missionId = missionId,
                cadence = cadence,
                periodKey = periodKey,
                stepIndex = mc.stepIndex,
                rewardEventId = rewardEventId,
                claimedAtMs = mc.claimedAtMs,
            )
        }

        val actionKeys = HashSet<String>(doc.gamificationActions.size)
        val validatedActions = ArrayList<GamificationActionEntity>(doc.gamificationActions.size)
        for (act in doc.gamificationActions) {
            val actionKey = act.actionKey.trim()
            val actionType = act.actionType.trim().lowercase(Locale.US)
            val targetId = act.targetId.trim()
            val weekKey = act.weekKey.trim()
            if (actionKey.isEmpty() || actionKey.length > 128 || !actionKeys.add(actionKey)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate or invalid action key."))
            }
            val localDate = IsoDateValidator.normalizeAndValidate(act.localDate)
                ?: return AppResult.Failure(AppError.Validation("Backup action '$actionKey' has invalid date '${act.localDate}'."))
            if (actionType !in ALLOWED_ACTION_TYPES ||
                targetId.isEmpty() || targetId.length > 128 ||
                !WEEK_KEY_REGEX.matches(weekKey) ||
                act.createdAtMs < 0L
            ) {
                return AppResult.Failure(AppError.Validation("Backup action '$actionKey' has invalid metadata or timestamps."))
            }
            validatedActions += GamificationActionEntity(
                actionKey = actionKey,
                actionType = actionType,
                targetId = targetId,
                localDate = localDate,
                weekKey = weekKey,
                createdAtMs = act.createdAtMs,
            )
        }

        val collectibleIds = HashSet<String>(doc.collectibleUnlocks.size)
        val collectibleRewardIds = HashSet<String>(doc.collectibleUnlocks.size)
        val validatedCollectibles = ArrayList<CollectibleUnlockEntity>(doc.collectibleUnlocks.size)
        for (col in doc.collectibleUnlocks) {
            val collectibleId = col.collectibleId.trim()
            val collectionId = col.collectionId?.trim()?.takeIf { it.isNotEmpty() }
            val sourceType = col.sourceType.trim().lowercase(Locale.US)
            val sourceId = col.sourceId.trim()
            val rewardEventId = col.rewardEventId?.trim()?.takeIf { it.isNotEmpty() }
            if (collectibleId.isEmpty() || collectibleId.length > 64 || !collectibleIds.add(collectibleId)) {
                return AppResult.Failure(AppError.Validation("Backup contains duplicate or invalid collectible id."))
            }
            if ((collectionId != null && collectionId.length > 64) ||
                sourceType !in ALLOWED_COLLECTIBLE_SOURCE_TYPES ||
                sourceId.isEmpty() || sourceId.length > 64 ||
                col.unlockedAtMs < 0L
            ) {
                return AppResult.Failure(AppError.Validation("Backup collectible '$collectibleId' is invalid."))
            }
            if (rewardEventId != null) {
                if (!collectibleRewardIds.add(rewardEventId)) {
                    return AppResult.Failure(AppError.Validation("Backup collectible '$collectibleId' has duplicate reward id."))
                }
                val linkedReward = rewardsById[rewardEventId]
                    ?: return AppResult.Failure(
                        AppError.FinancialRule("Backup collectible '$collectibleId' is missing its reward ledger entry."),
                    )
                if (linkedReward.idempotencyKey != "collectible:$collectibleId" || linkedReward.xp < 0L || linkedReward.coins < 0L) {
                    return AppResult.Failure(
                        AppError.FinancialRule("Backup collectible '$collectibleId' does not match reward ledger."),
                    )
                }
            }
            validatedCollectibles += CollectibleUnlockEntity(
                collectibleId = collectibleId,
                collectionId = collectionId,
                sourceType = sourceType,
                sourceId = sourceId,
                rewardEventId = rewardEventId,
                unlockedAtMs = col.unlockedAtMs,
            )
        }

        val unlockCodes = HashSet<String>(doc.achievementUnlocks.size)
        val validatedUnlocks = ArrayList<AchievementUnlockEntity>(doc.achievementUnlocks.size)
        for (unlock in doc.achievementUnlocks) {
            val code = unlock.code.trim()
            if (code.isEmpty() || !unlockCodes.add(code) || unlock.unlockedAtMs < 0L) {
                return AppResult.Failure(AppError.Validation("Backup contains an invalid achievement unlock."))
            }
            validatedUnlocks += AchievementUnlockEntity(
                code = code,
                unlockedAtMs = unlock.unlockedAtMs,
            )
        }

        val claimDates = HashSet<String>(doc.dailyClaims.size)
        val validatedClaims = ArrayList<DailyClaimEntity>(doc.dailyClaims.size)
        for (claim in doc.dailyClaims) {
            val date = IsoDateValidator.normalizeAndValidate(claim.localDate)
                ?: return AppResult.Failure(
                    AppError.Validation("Backup daily claim has invalid date '${claim.localDate}'."),
                )
            if (!claimDates.add(date) || claim.streakDay < 1 || claim.rewardEventId.isBlank()) {
                return AppResult.Failure(AppError.Validation("Backup contains invalid daily claim on '$date'."))
            }
            validatedClaims += DailyClaimEntity(
                localDate = date,
                streakDay = claim.streakDay,
                rewardEventId = claim.rewardEventId.trim(),
            )
        }

        val validatedStreak = doc.streakState?.let { streak ->
            if (streak.current < 0 || streak.longest < 0) {
                return AppResult.Failure(AppError.Validation("Backup streak counts cannot be negative."))
            }
            val lastClaim = streak.lastClaimDate?.takeIf { it.isNotBlank() }?.let { raw ->
                IsoDateValidator.normalizeAndValidate(raw)
                    ?: return AppResult.Failure(
                        AppError.Validation("Backup streak last claim date '$raw' is invalid."),
                    )
            }
            val refillOn = streak.freezeRefilledOn?.takeIf { it.isNotBlank() }?.let { raw ->
                IsoDateValidator.normalizeAndValidate(raw)
                    ?: return AppResult.Failure(
                        AppError.Validation("Backup streak freeze refill date '$raw' is invalid."),
                    )
            }
            StreakStateEntity(
                id = 1,
                current = streak.current,
                longest = maxOf(streak.longest, streak.current),
                lastClaimDate = lastClaim,
                freezeAvailable = streak.freezeAvailable,
                freezeRefilledOn = refillOn,
            )
        }

        val validatedPrefs = doc.preferences?.let { prefs ->
            UserPreferences(
                onboardingDone = validatedProfile != null,
                themeId = ThemeCatalog.findOrDefault(prefs.themeId.trim()).id,
                appearanceMode = com.lucy.app.data.prefs.AppearanceMode.fromStorage(prefs.appearanceMode.trim()),
                customThemeColorHex = UserPreferences.normalizeHexOrNull(prefs.customThemeColorHex),
                tutorialDone = prefs.tutorialDone,
                motionPreference = MotionPreference.fromStorage(prefs.motionPreference.trim()),
                soundEnabled = prefs.soundEnabled,
                hapticsEnabled = prefs.hapticsEnabled,
                particlesEnabled = prefs.particlesEnabled,
                dailyReminderEnabled = prefs.dailyReminderEnabled,
                dailyReminderHour = prefs.dailyReminderHour.coerceIn(0, 23),
                goalReminderEnabled = prefs.goalReminderEnabled,
            )
        }

        val txnDates = validatedTransactions.map { it.localDate }
        val preview = BackupPreview(
            schemaVersion = doc.schemaVersion,
            exportedAtMs = doc.exportedAtMs,
            profileName = validatedProfile?.displayName,
            profileCurrency = validatedProfile?.currency,
            categoryCount = validatedCategories.size,
            goalCount = validatedGoals.size,
            goalEntryCount = validatedEntries.size,
            transactionCount = validatedTransactions.size,
            rewardEventCount = validatedRewards.size,
            achievementCount = validatedUnlocks.size,
            dailyClaimCount = validatedClaims.size,
            earliestTransactionDate = txnDates.minOrNull(),
            latestTransactionDate = txnDates.maxOrNull(),
            shopInventoryCount = validatedShopInventory.size,
            missionClaimCount = validatedMissionClaims.size,
            collectibleCount = validatedCollectibles.size,
        )

        return AppResult.Success(
            ValidatedBackup(
                preview = preview,
                preferences = validatedPrefs,
                profile = validatedProfile,
                categories = validatedCategories,
                goals = validatedGoals,
                goalEntries = validatedEntries,
                goalMilestones = validatedMilestones,
                transactions = validatedTransactions,
                rewardEvents = validatedRewards,
                achievementUnlocks = validatedUnlocks,
                dailyClaims = validatedClaims,
                streakState = validatedStreak,
                shopInventory = validatedShopInventory,
                missionClaims = validatedMissionClaims,
                gamificationActions = validatedActions,
                collectibleUnlocks = validatedCollectibles,
            ),
        )
    }

    fun isValidTimezoneId(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > MAX_TIMEZONE_LEN) return false
        return trimmed == "UTC" || trimmed == "GMT" || availableTimezoneIds.contains(trimmed)
    }

    private fun normalizeCurrency(raw: String, supported: Set<String>): String? {
        val norm = raw.trim().uppercase(Locale.US)
        return if (norm.isNotEmpty() && supported.contains(norm)) norm else null
    }

    private const val MAX_TXN_DESCRIPTION_LEN = 200
    private const val MAX_TIMEZONE_LEN = 64
    private val HEX_COLOR_REGEX = Regex("""^#[0-9a-fA-F]{6}$""")
    private val WEEK_KEY_REGEX = Regex("""^\d{4}-W\d{2}$""")
    private val ALLOWED_MISSION_CADENCES = setOf("INTRO", "DAILY", "WEEKLY", "CHALLENGE")
    private val ALLOWED_ACTION_TYPES = setOf("txn_organized", "goal_reviewed", "lesson_completed")
    private val ALLOWED_COLLECTIBLE_SOURCE_TYPES = setOf("collection", "level", "mission_challenge", "achievement")
    private val availableTimezoneIds: Set<String> by lazy { TimeZone.getAvailableIDs().toHashSet() }
    private val ALLOWED_MILESTONE_PERCENTS = listOf(25, 50, 75, 100)
}
