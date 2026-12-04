package com.lucy.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.core.money.CurrencyFormatter
import com.lucy.app.core.time.DateLabelFormatter
import com.lucy.app.data.local.GoalMilestoneEntity
import com.lucy.app.data.repository.GamificationCelebration
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucySemanticColors
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.RarityColors
import com.lucy.app.ui.theme.tabular
import uniffi.lucy_core.CurrencyInfo
import uniffi.lucy_core.LevelInfo
import uniffi.lucy_core.StreakEvaluation
import java.util.Locale

@Composable
fun XpProgressCard(
    levelInfo: LevelInfo,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val semantic = LocalLucySemanticColors.current
    val progress = (levelInfo.progressBps.toInt().coerceIn(0, 10_000)) / 10_000f
    LucyGroupedSection(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(if (compact) 12.dp else 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lv. ${levelInfo.level} · ${levelInfo.title}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                LucyStatusTag(
                    text = "${formatWholeNumber(levelInfo.totalXp)} XP",
                    containerColor = semantic.xp.copy(alpha = 0.14f),
                    contentColor = semantic.xp,
                )
            }
            LucyAnimatedProgressBar(
                progress = progress,
                color = semantic.xp,
                trackColor = semantic.xp.copy(alpha = 0.16f),
                height = 7.dp,
            )
            Text(
                text = if (levelInfo.isMaxLevel) {
                    "Max Level Reached · Financial Legend"
                } else {
                    "${formatWholeNumber(levelInfo.xpInLevel)} / ${formatWholeNumber(levelInfo.xpForNextLevel)} XP to Level ${levelInfo.level + 1u}"
                },
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun CoinBalanceChip(
    coins: Long,
    modifier: Modifier = Modifier,
) {
    val semantic = LocalLucySemanticColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(LucyDimens.TagRadius),
        color = semantic.coins.copy(alpha = 0.15f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = "🪙", fontSize = 13.sp)
            Text(
                text = "${formatWholeNumber(coins)} coins",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
fun StreakFlameBadge(
    streakDays: Int,
    freezeAvailable: Boolean,
    freezeRefillsOn: String? = null,
    showFreezeStatus: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val tier = streakFlameTier(streakDays)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(LucyDimens.TagRadius),
            color = tier.containerColor,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(text = tier.emoji, fontSize = 13.sp)
                Text(
                    text = if (streakDays == 1) "1 day streak" else "$streakDays day streak",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = tier.contentColor,
                )
            }
        }
        if (showFreezeStatus) {
            Surface(
                shape = RoundedCornerShape(LucyDimens.TagRadius),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
            ) {
                val freezeLabel = when {
                    freezeAvailable -> "❄️ Freeze ready"
                    !freezeRefillsOn.isNullOrBlank() -> "❄️ Refills $freezeRefillsOn"
                    else -> "❄️ Freeze used"
                }
                Text(
                    text = freezeLabel,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private data class StreakTierStyle(
    val emoji: String,
    val containerColor: Color,
    val contentColor: Color,
)

@Composable
private fun streakFlameTier(days: Int): StreakTierStyle {
    val semantic = LocalLucySemanticColors.current
    val scheme = MaterialTheme.colorScheme
    return when {
        days >= 100 -> StreakTierStyle("🔥", semantic.xp.copy(alpha = 0.18f), semantic.xp)
        days >= 30 -> StreakTierStyle("🔥", semantic.expense.copy(alpha = 0.18f), semantic.expense)
        days >= 14 -> StreakTierStyle("🔥", semantic.streak.copy(alpha = 0.18f), semantic.streak)
        days >= 7 -> StreakTierStyle("🔥", semantic.coins.copy(alpha = 0.20f), semantic.coins)
        days >= 3 -> StreakTierStyle("🔥", semantic.warning.copy(alpha = 0.18f), semantic.warning)
        else -> StreakTierStyle("✨", scheme.surfaceVariant, scheme.onSurfaceVariant)
    }
}

@Composable
fun DailyRewardDialog(
    evaluation: StreakEvaluation,
    isClaiming: Boolean,
    errorMessage: String?,
    onClaim: () -> Unit,
    onDismiss: () -> Unit,
) {
    val reducedMotion = LocalReducedMotion.current
    val pulseScale = if (reducedMotion || !evaluation.canClaimToday) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "dailyRewardPulse")
        val anim by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dailyRewardScale",
        )
        anim
    }

    val totalPreviewCoins = evaluation.previewCoins + evaluation.previewMilestoneCoins
    val totalPreviewXp = evaluation.previewXp + evaluation.previewMilestoneXp

    AlertDialog(
        onDismissRequest = { if (!isClaiming) onDismiss() },
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = if (evaluation.canClaimToday) {
                    "Daily Check-In · Day ${evaluation.previewStreakDay}"
                } else {
                    "Daily Reward Claimed"
                },
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .scale(pulseScale)
                        .background(
                            color = LocalLucySemanticColors.current.coins.copy(alpha = 0.18f),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (evaluation.canClaimToday) "🎁" else "✅",
                        fontSize = 30.sp,
                    )
                }

                StreakFlameBadge(
                    streakDays = evaluation.effectiveCurrentStreak.toInt(),
                    freezeAvailable = evaluation.effectiveFreezeAvailable,
                    freezeRefillsOn = evaluation.freezeRefillsOn,
                    showFreezeStatus = true,
                )

                if (evaluation.willConsumeFreeze) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "❄️ Streak Freeze active — yesterday's miss is protected and your streak continues!",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                if (evaluation.canClaimToday) {
                    Text(
                        text = "+${formatWholeNumber(totalPreviewCoins)} coins · +${formatWholeNumber(totalPreviewXp)} XP",
                        style = MaterialTheme.typography.titleMedium.tabular(),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (evaluation.previewMilestoneCoins > 0L || evaluation.previewMilestoneXp > 0L) {
                        Text(
                            text = "Includes Day ${evaluation.previewStreakDay} milestone bonus (+${formatWholeNumber(evaluation.previewMilestoneCoins)} coins · +${formatWholeNumber(evaluation.previewMilestoneXp)} XP)!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalLucySemanticColors.current.xp,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    Text(
                        text = "You already claimed today's reward (${evaluation.effectiveCurrentStreak}-day streak). Come back tomorrow to keep building!",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            if (evaluation.canClaimToday) {
                Button(
                    onClick = onClaim,
                    enabled = !isClaiming,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    if (isClaiming) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Claim Reward")
                    }
                }
            } else {
                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Done")
                }
            }
        },
        dismissButton = {
            if (evaluation.canClaimToday) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isClaiming,
                    modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
                ) {
                    Text("Later")
                }
            }
        },
    )
}

@Composable
fun DailyClaimSummaryDialog(
    celebration: GamificationCelebration.DailyClaim,
    themeId: String,
    onDismiss: () -> Unit,
) {
    val totalCoins = celebration.baseCoins + celebration.milestoneCoins
    val totalXp = celebration.baseXp + celebration.milestoneXp
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text("Day ${celebration.streakDay} Claimed!")
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucyCustomizedMascot(
                    expression = LucyExpression.CELEBRATING,
                    themeId = themeId,
                    size = 76.dp,
                    allowPreferredMoodOverride = false,
                )
                Text(
                    text = "+${formatWholeNumber(totalCoins)} coins · +${formatWholeNumber(totalXp)} XP",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                if (celebration.milestoneCoins > 0L || celebration.milestoneXp > 0L) {
                    Text(
                        text = "Milestone Bonus Unlocked (+${formatWholeNumber(celebration.milestoneCoins)} coins · +${formatWholeNumber(celebration.milestoneXp)} XP)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LocalLucySemanticColors.current.xp,
                        textAlign = TextAlign.Center,
                    )
                }
                if (celebration.consumedFreeze) {
                    Text(
                        text = "❄️ Streak Freeze used to protect your streak (refills in 7 days).",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Awesome!")
            }
        },
    )
}

@Composable
fun LevelUpCelebrationDialog(
    celebration: GamificationCelebration.LevelUp,
    themeId: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Level Up!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucyCustomizedMascot(
                    expression = LucyExpression.CELEBRATING,
                    themeId = themeId,
                    size = 84.dp,
                    allowPreferredMoodOverride = false,
                )
                Text(
                    text = "Level ${celebration.newLevel} · ${celebration.newTitle}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "You climbed from Level ${celebration.previousLevel} with ${formatWholeNumber(celebration.totalXp)} total XP!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (celebration.coinsAwarded > 0L) {
                    Text(
                        text = "+${formatWholeNumber(celebration.coinsAwarded)} coins level-up bonus",
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = LocalLucySemanticColors.current.coins,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Continue")
            }
        },
    )
}

@Composable
fun AchievementUnlockDialog(
    celebration: GamificationCelebration.AchievementUnlocked,
    onDismiss: () -> Unit,
) {
    val badge = celebration.achievement
    val palette = RarityColors.palette(badge.rarity, darkTheme = LocalDarkTheme.current)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Achievement Unlocked!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(palette.container, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = badge.icon, fontSize = 32.sp)
                }
                Surface(
                    shape = RoundedCornerShape(LucyDimens.TagRadius),
                    color = palette.container,
                ) {
                    Text(
                        text = palette.label,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = badge.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = badge.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "+${formatWholeNumber(badge.xpReward)} XP · +${formatWholeNumber(badge.coinReward)} coins",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                    color = LocalLucySemanticColors.current.xp,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Nice!")
            }
        },
    )
}

@Composable
fun GoalMilestoneCelebrationDialog(
    celebration: GamificationCelebration.GoalMilestoneReached,
    themeId: String,
    currencies: List<CurrencyInfo>,
    onDismiss: () -> Unit,
) {
    val balanceFormatted = CurrencyFormatter.formatMinor(
        celebration.balanceMinor,
        celebration.goalCurrency,
        currencies,
    )
    val targetFormatted = CurrencyFormatter.formatMinor(
        celebration.targetMinor,
        celebration.goalCurrency,
        currencies,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("${celebration.milestonePercent}% Goal Milestone!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucyCustomizedMascot(
                    expression = LucyExpression.CELEBRATING,
                    themeId = themeId,
                    size = 80.dp,
                    allowPreferredMoodOverride = false,
                )
                Text(
                    text = celebration.goalName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "$balanceFormatted saved of $targetFormatted",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalLucySemanticColors.current.income,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
                if (celebration.crossedPercents.size > 1) {
                    Text(
                        text = "Milestones reached: ${celebration.crossedPercents.joinToString { "$it%" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = when (celebration.milestonePercent) {
                            100 -> "You reached 100% of your savings goal!"
                            75 -> "Three-quarters of the way there — final stretch!"
                            50 -> "Halfway to your target — steady progress!"
                            else -> "Quarter-way milestone unlocked!"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Keep Saving!")
            }
        },
    )
}

@Composable
fun MissionClaimCelebrationDialog(
    celebration: GamificationCelebration.MissionClaimed,
    themeId: String,
    onDismiss: () -> Unit,
) {
    val semantic = LocalLucySemanticColors.current
    val cadenceLabel = when (celebration.cadenceCode.uppercase()) {
        "INTRO" -> "Beginner Mission"
        "DAILY" -> "Daily Mission"
        "WEEKLY" -> "Weekly Mission"
        "CHALLENGE" -> if (celebration.totalSteps > 1) {
            "Challenge · Step ${celebration.stepNumber} of ${celebration.totalSteps}"
        } else {
            "Challenge"
        }
        else -> "Mission Reward"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Mission Complete!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucyCustomizedMascot(
                    expression = LucyExpression.CELEBRATING,
                    themeId = themeId,
                    size = 80.dp,
                    allowPreferredMoodOverride = false,
                )
                LucyStatusTag(
                    text = cadenceLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                    text = celebration.missionTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                val rewardParts = buildList {
                    if (celebration.xpAwarded > 0L) add("+${formatWholeNumber(celebration.xpAwarded)} XP")
                    if (celebration.coinsAwarded > 0L) add("+${formatWholeNumber(celebration.coinsAwarded)} coins")
                }.joinToString(" · ")
                Text(
                    text = rewardParts,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = semantic.xp,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Awesome!")
            }
        },
    )
}

@Composable
fun LessonCompletedCelebrationDialog(
    celebration: GamificationCelebration.LessonCompleted,
    themeId: String,
    onDismiss: () -> Unit,
) {
    val semantic = LocalLucySemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Concept Mastered!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LucyCustomizedMascot(
                    expression = LucyExpression.PROUD,
                    themeId = themeId,
                    size = 78.dp,
                    allowPreferredMoodOverride = false,
                )
                LucyStatusTag(
                    text = celebration.topic,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = celebration.lessonTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "+${formatWholeNumber(celebration.xpAwarded)} XP · +${formatWholeNumber(celebration.coinsAwarded)} coins",
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = semantic.xp,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Nice!")
            }
        },
    )
}

@Composable
fun CollectibleUnlockDialog(
    celebration: GamificationCelebration.CollectibleUnlocked,
    onDismiss: () -> Unit,
) {
    val item = celebration.collectible
    val badgeRarity = when (item.rarity) {
        uniffi.lucy_core.CollectibleRarity.COMMON -> uniffi.lucy_core.AchievementRarity.COMMON
        uniffi.lucy_core.CollectibleRarity.UNCOMMON -> uniffi.lucy_core.AchievementRarity.UNCOMMON
        uniffi.lucy_core.CollectibleRarity.RARE -> uniffi.lucy_core.AchievementRarity.RARE
        uniffi.lucy_core.CollectibleRarity.EPIC -> uniffi.lucy_core.AchievementRarity.EPIC
        uniffi.lucy_core.CollectibleRarity.LEGENDARY -> uniffi.lucy_core.AchievementRarity.LEGENDARY
    }
    val palette = RarityColors.palette(badgeRarity, darkTheme = LocalDarkTheme.current)
    val cosmetic = MascotCatalog.findItemOrNull(item.cosmeticItemId)
    val semantic = LocalLucySemanticColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LocalLucyTonalColors.current.cardElevated,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Collectible Unlocked!") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(palette.container, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = item.icon, fontSize = 32.sp)
                }
                Surface(
                    shape = RoundedCornerShape(LucyDimens.TagRadius),
                    color = palette.container,
                ) {
                    Text(
                        text = palette.label,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.onContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (item.xpReward > 0L || item.coinReward > 0L) {
                    Text(
                        text = "+${formatWholeNumber(item.xpReward)} XP · +${formatWholeNumber(item.coinReward)} coins",
                        style = MaterialTheme.typography.labelMedium.tabular(),
                        fontWeight = FontWeight.SemiBold,
                        color = semantic.xp,
                    )
                }
                if (cosmetic != null) {
                    LucyStatusTag(
                        text = "Mascot Wardrobe: ${cosmetic.name}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                val areaName = item.worldAreaName
                if (!areaName.isNullOrBlank()) {
                    LucyStatusTag(
                        text = "Lucy World Ready: $areaName",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(LucyDimens.InputRadius),
                modifier = Modifier.defaultMinSize(minHeight = LucyDimens.MinTouchTarget),
            ) {
                Text("Awesome!")
            }
        },
    )
}

@Composable
fun GoalMilestonesStrip(
    milestones: List<GoalMilestoneEntity>,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val byPercent = milestones.associateBy { it.percent }
    val semantic = LocalLucySemanticColors.current
    val percents = listOf(25, 50, 75, 100)

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        percents.forEach { pct ->
            val entity = byPercent[pct]
            val reached = entity?.currentlyReached == true
            val previouslyReached = !reached && (entity?.rewardGranted == true)
            val fillColor = when {
                reached && pct == 100 -> semantic.income.copy(alpha = 0.16f)
                reached -> accentColor.copy(alpha = 0.14f)
                previouslyReached -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                else -> com.lucy.app.ui.theme.LocalLucyTonalColors.current.containerLow
            }
            val borderColor = when {
                reached && pct == 100 -> semantic.income.copy(alpha = 0.55f)
                reached -> accentColor.copy(alpha = 0.55f)
                previouslyReached -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                else -> null
            }
            val textColor = when {
                reached && pct == 100 -> semantic.income
                reached -> accentColor
                previouslyReached -> MaterialTheme.colorScheme.onSecondaryContainer
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val statusDesc = when {
                reached -> "reached"
                previouslyReached -> "previously reached"
                else -> "locked"
            }
            val labelPrefix = when {
                reached -> "✓ "
                previouslyReached -> "↺ "
                else -> ""
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .semantics {
                        contentDescription = "$pct% milestone $statusDesc"
                    },
                shape = CircleShape,
                color = fillColor,
                border = borderColor?.let { BorderStroke(1.dp, it) },
            ) {
                Text(
                    text = "$labelPrefix$pct%",
                    modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = if (reached || previouslyReached) FontWeight.Bold else FontWeight.Medium,
                    color = textColor,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
fun GoalMilestonesDetailCard(
    milestones: List<GoalMilestoneEntity>,
    accentColor: Color,
    progressBps: Int,
    timezoneId: String,
    modifier: Modifier = Modifier,
) {
    val byPercent = milestones.associateBy { it.percent }
    val percents = listOf(25, 50, 75, 100)
    val reachedCount = percents.count { byPercent[it]?.currentlyReached == true }
    val semantic = LocalLucySemanticColors.current

    LucyGroupedSection(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Goal Milestones",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$reachedCount / 4 reached (${progressBps.coerceIn(0, 10_000) / 100}%)",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            GoalMilestonesStrip(
                milestones = milestones,
                accentColor = accentColor,
            )

            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                percents.forEachIndexed { idx, pct ->
                    val entity = byPercent[pct]
                    val reached = entity?.currentlyReached == true
                    val previouslyReached = !reached && (entity?.rewardGranted == true)
                    val title = when (pct) {
                        25 -> "25% · Quarter Way"
                        50 -> "50% · Halfway"
                        75 -> "75% · Final Stretch"
                        else -> "100% · Target Complete"
                    }
                    val icon = when {
                        reached -> Icons.Outlined.CheckCircle
                        previouslyReached -> Icons.Outlined.History
                        else -> Icons.Outlined.Lock
                    }
                    val tint = when {
                        reached && pct == 100 -> semantic.income
                        reached -> accentColor
                        previouslyReached -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusLabel = when {
                        reached -> "Reached"
                        previouslyReached -> "Previously reached"
                        else -> "Locked"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = statusLabel,
                                tint = tint,
                                modifier = Modifier.size(18.dp),
                            )
                            val rewardMeta = when (pct) {
                                25 -> "+35 XP · +15 coins"
                                50 -> "+60 XP · +30 coins"
                                75 -> "+90 XP · +45 coins"
                                else -> "+50 XP · +25 coins"
                            }
                            Column {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (reached) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                val firstAt = entity?.firstReachedAtMs
                                Text(
                                    text = if (firstAt != null) {
                                        "$rewardMeta · First reached ${DateLabelFormatter.formatTimestamp(firstAt, timezoneId)}"
                                    } else {
                                        "Reward: $rewardMeta"
                                    },
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = tint,
                            fontWeight = if (reached || previouslyReached) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    }
                    if (idx < percents.lastIndex) {
                        LucyHairlineDivider()
                    }
                }
            }
        }
    }
}

fun formatWholeNumber(value: Long): String =
    String.format(Locale.US, "%,d", value)
