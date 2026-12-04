package com.lucy.app.ui.tutorial

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucy.app.data.prefs.UserPreferences
import com.lucy.app.ui.components.LucyAnimatedProgressBar
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.lucyAnimateSize
import com.lucy.app.ui.navigation.AnalyticsRoute
import com.lucy.app.ui.navigation.GoalsRoute
import com.lucy.app.ui.navigation.HomeRoute
import com.lucy.app.ui.navigation.RewardsRoute
import com.lucy.app.ui.navigation.TransactionsRoute
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.tabular

@Immutable
data class TutorialStepSpec(
    val index: Int,
    val title: String,
    val body: String,
    val highlightHint: String,
    val targetRoute: Any,
)

object LucyTutorialSteps {
    val steps: List<TutorialStepSpec> = listOf(
        TutorialStepSpec(
            index = 0,
            title = "Welcome to Your Dashboard",
            body = "View your time-aware greeting, active savings progress, and daily streak right here.",
            highlightHint = "Dashboard shown behind — scroll or tap widgets freely",
            targetRoute = HomeRoute,
        ),
        TutorialStepSpec(
            index = 1,
            title = "Main Navigation Tabs",
            body = "Switch tabs along the bottom bar or open Settings from the top-right gear.",
            highlightHint = "Bottom bar & Settings highlighted — tap them anytime",
            targetRoute = HomeRoute,
        ),
        TutorialStepSpec(
            index = 2,
            title = "Transactions & Quick + Add",
            body = "Review your ledger or tap the highlighted + button to log an income or expense.",
            highlightHint = "Floating + button highlighted below",
            targetRoute = TransactionsRoute,
        ),
        TutorialStepSpec(
            index = 3,
            title = "Multi-Currency Support",
            body = "Each entry keeps its exact native currency; change your default anytime in Settings.",
            highlightHint = "Decimal-safe multi-currency ledger",
            targetRoute = TransactionsRoute,
        ),
        TutorialStepSpec(
            index = 4,
            title = "Savings Goals & Milestones",
            body = "Track deposits, withdrawals, and milestones — tap + here to add a new savings goal.",
            highlightHint = "Live Goals screen — try + below or press Next",
            targetRoute = GoalsRoute,
        ),
        TutorialStepSpec(
            index = 5,
            title = "Insights & Analytics",
            body = "Explore category breakdowns and 7-day cashflow calculated strictly from your records.",
            highlightHint = "Live Insights charts above",
            targetRoute = AnalyticsRoute,
        ),
        TutorialStepSpec(
            index = 6,
            title = "Game World: Streaks, XP & Coins",
            body = "Check in daily to build streaks, earn XP levels, and collect virtual coins for Lucy.",
            highlightHint = "Virtual rewards stay separate from real money",
            targetRoute = RewardsRoute,
        ),
        TutorialStepSpec(
            index = 7,
            title = "Themes, Mascot & Replay Anytime",
            body = "Customize themes, light/dark mode, and Lucy's look — or replay this tour in Settings.",
            highlightHint = "Top Settings gear highlighted · Tap Done to finish",
            targetRoute = HomeRoute,
        ),
    )

    fun stepAt(index: Int): TutorialStepSpec =
        steps[index.coerceIn(0, UserPreferences.MAX_TUTORIAL_STEP)]
}

@Composable
fun LucyTutorialOverlay(
    currentStep: Int,
    onStepChange: (Int) -> Unit,
    onPause: (Int) -> Unit,
    onFinishOrSkip: () -> Unit,
    onComplete: () -> Unit = onFinishOrSkip,
    modifier: Modifier = Modifier,
) {
    val step = LucyTutorialSteps.stepAt(currentStep)
    val isFirst = step.index == 0
    val isLast = step.index >= LucyTutorialSteps.steps.lastIndex
    var dockAtTop by rememberSaveable(step.index) {
        mutableStateOf(step.index == 1 || step.index == 2)
    }

    // Outer container has no scrim or pointer-swallowing modifier so underlying tabs, FAB, and lists remain live.
    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 64.dp,
                bottom = 84.dp,
            ),
        contentAlignment = if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter,
    ) {
        val isDark = LocalDarkTheme.current
        val tonal = LocalLucyTonalColors.current
        Surface(
            shape = RoundedCornerShape(LucyDimens.HeroRadius),
            color = tonal.cardElevated,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = if (isDark) 3.dp else 0.dp,
            shadowElevation = if (isDark) 4.dp else 10.dp,
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .lucyAnimateSize()
                .testTag("tutorial_overlay_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.primary),
                )
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(28.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Explore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(15.dp),
                                    )
                                }
                            }
                            Text(
                                text = "App Tour · Step ${step.index + 1} of ${LucyTutorialSteps.steps.size}",
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        IconButton(
                            onClick = { dockAtTop = !dockAtTop },
                            modifier = Modifier
                                .sizeIn(minWidth = 40.dp, minHeight = LucyDimens.MinTouchTarget)
                                .testTag("tutorial_dock_toggle"),
                        ) {
                            Icon(
                                imageVector = if (dockAtTop) Icons.Filled.ArrowDownward else Icons.Filled.ArrowUpward,
                                contentDescription = if (dockAtTop) "Move guide to bottom" else "Move guide to top",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        TextButton(
                            onClick = onFinishOrSkip,
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("tutorial_skip_button"),
                        ) {
                            Text("Skip")
                        }
                    }

                    LucyAnimatedProgressBar(
                        progress = (step.index + 1) / LucyTutorialSteps.steps.size.toFloat(),
                        height = 5.dp,
                    )

                    Text(
                        text = step.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    Text(
                        text = step.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Surface(
                        shape = RoundedCornerShape(LucyDimens.InputRadius),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = step.highlightHint,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!isFirst) {
                            OutlinedButton(
                                onClick = { onStepChange(step.index - 1) },
                                shape = RoundedCornerShape(LucyDimens.InputRadius),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                    .testTag("tutorial_back_button"),
                            ) {
                                Text("Back", maxLines = 1)
                            }
                        }
                        OutlinedButton(
                            onClick = { onPause(step.index) },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("tutorial_pause_button"),
                        ) {
                            Text("Pause", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                if (isLast) {
                                    onComplete()
                                } else {
                                    onStepChange(step.index + 1)
                                }
                            },
                            shape = RoundedCornerShape(LucyDimens.InputRadius),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                                .testTag("tutorial_next_button"),
                        ) {
                            Text(if (isLast) "Done" else "Next", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
