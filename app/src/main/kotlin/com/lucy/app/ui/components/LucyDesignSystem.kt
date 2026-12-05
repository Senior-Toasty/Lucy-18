package com.lucy.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.ui.theme.LocalDarkTheme
import com.lucy.app.ui.theme.LocalLucyTonalColors
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.ThemePaletteBuilder
import com.lucy.app.ui.theme.tabular

/**
 * Shared layout rhythm & sizing constants for Lucy 2.0 Playful Minimalism.
 */
object LucyDimens {
    val ScreenHorizontal: Dp = 20.dp
    val ScreenVertical: Dp = 12.dp
    val SectionGap: Dp = 16.dp
    val CardPadding: Dp = 16.dp
    val CompactPadding: Dp = 8.dp
    val MinTouchTarget: Dp = 48.dp
    val HeroRadius: Dp = 20.dp
    val SectionRadius: Dp = 16.dp
    val InputRadius: Dp = 12.dp
    val TileRadius: Dp = 12.dp
    val TagRadius: Dp = 999.dp
}

/**
 * Motion timing tokens respecting [LocalReducedMotion].
 */
object LucyMotion {
    const val FAST_MS = 120
    const val MEDIUM_MS = 260
    const val EXIT_MS = 160
    const val PROGRESS_MS = 380

    @Composable
    fun duration(normalMs: Int = MEDIUM_MS): Int =
        if (LocalReducedMotion.current) 0 else normalMs
}

@Composable
fun Modifier.lucyAnimateSize(): Modifier {
    val durationMs = LucyMotion.duration(LucyMotion.MEDIUM_MS)
    return if (durationMs == 0) {
        this
    } else {
        this.animateContentSize(
            animationSpec = tween(durationMillis = durationMs, easing = FastOutSlowInEasing),
        )
    }
}

/**
 * Tier 1: Signature Hero Anchor Panel (Stitch elevated tonal card with subtle ambient depth).
 */
@Composable
fun LucyHeroSurface(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(LucyDimens.CardPadding),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    val resolvedContainer = containerColor ?: tonal.cardElevated
    val shadowDp = if (isDark) 0.dp else 1.dp

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.HeroRadius),
        color = resolvedContainer,
        shadowElevation = shadowDp,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, tonal.hairline),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(accentColor.copy(alpha = 0.82f)),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content,
            )
        }
    }
}

/**
 * Tier 2: Elevated Grouped Section Card (borderless tonal elevation per Stitch 2.0 Playful Minimalism,
 * supporting an optional highlight border only when explicitly passed for status or active focus).
 */
@Composable
fun LucyGroupedSection(
    modifier: Modifier = Modifier,
    containerColor: Color? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    val resolvedContainer = containerColor ?: tonal.cardElevated
    val borderStroke = borderColor?.let { BorderStroke(1.2.dp, it) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.SectionRadius),
        color = resolvedContainer,
        border = borderStroke ?: BorderStroke(1.dp, tonal.hairline),
        shadowElevation = 0.dp,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Concentric nested tonal well (surface-container-low) for secondary containers, KPI strips, and forms.
 */
@Composable
fun LucyTonalContainer(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalLucyTonalColors.current.containerLow,
    shape: Shape = RoundedCornerShape(LucyDimens.InputRadius),
    contentPadding: PaddingValues = PaddingValues(12.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content,
        )
    }
}

/**
 * Stitch 2.0 borderless tonal input field colors (surface-container-low fill with clean focus ring).
 */
@Composable
fun lucyTonalFieldColors(
    containerColor: Color = LocalLucyTonalColors.current.containerLow,
    focusColor: Color = MaterialTheme.colorScheme.primary,
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    disabledContainerColor = containerColor.copy(alpha = 0.6f),
    errorContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.28f),
    focusedBorderColor = focusColor,
    unfocusedBorderColor = Color.Transparent,
    disabledBorderColor = Color.Transparent,
)

/**
 * Pill-shaped Stitch filter chip color preset with WCAG-safe selected ink.
 */
@Composable
fun lucyPillChipColors(): SelectableChipColors {
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    val primaryInk = ThemePaletteBuilder.ensureContrast(
        candidateFg = MaterialTheme.colorScheme.primary,
        bg = tonal.containerHigh,
        preferLight = isDark,
        minRatio = 4.5,
    )
    return FilterChipDefaults.filterChipColors(
        containerColor = tonal.containerLow,
        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f),
        selectedLabelColor = primaryInk,
        selectedLeadingIconColor = primaryInk,
    )
}

@Composable
fun LucyHairlineDivider(
    modifier: Modifier = Modifier,
    insetStart: Dp = 0.dp,
) {
    HorizontalDivider(
        modifier = modifier.padding(start = insetStart),
        thickness = 0.65.dp,
        color = LocalLucyTonalColors.current.hairline,
    )
}

/**
 * Consistent screen/section header with optional right-aligned action.
 */
@Composable
fun LucySectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier),
            ) {
                Text(actionLabel)
            }
        }
    }
}

/**
 * Top screen editorial intro header so screens have an immediate, welcoming visual anchor.
 */
@Composable
fun LucyScreenHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    lineHeight = 30.sp,
                ),
                fontWeight = FontWeight.Bold,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Stitch tonal segmented option switcher with guaranteed >= 48dp touch height.
 */
@Composable
fun <T> LucySegmentedSwitch(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tagForOption: ((T) -> String)? = null,
) {
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = tonal.containerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (option, label) ->
                val isSelected = option == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .clip(RoundedCornerShape(LucyDimens.TileRadius))
                        .semantics {
                            role = Role.Tab
                            this.selected = isSelected
                        }
                        .then(
                            if (tagForOption != null) Modifier.testTag(tagForOption(option)) else Modifier,
                        )
                        .clickable { onSelect(option) },
                    shape = RoundedCornerShape(LucyDimens.TileRadius),
                    color = if (isSelected) tonal.cardElevated else Color.Transparent,
                    shadowElevation = if (isSelected && !isDark) 1.5.dp else 0.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) {
                                ThemePaletteBuilder.ensureContrast(
                                    MaterialTheme.colorScheme.primary,
                                    tonal.cardElevated,
                                    preferLight = isDark,
                                    minRatio = 4.5,
                                )
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tier 3: Compact KPI / Metric Tile with tabular numeral precision.
 */
@Composable
fun LucyMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    containerColor: Color = LocalLucyTonalColors.current.containerLow,
    onClick: (() -> Unit)? = null,
) {
    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .clip(RoundedCornerShape(LucyDimens.TileRadius))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                },
            ),
        shape = RoundedCornerShape(LucyDimens.TileRadius),
        color = containerColor,
        border = BorderStroke(1.dp, tonal.hairline.copy(alpha = 0.7f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!supporting.isNullOrBlank()) {
                Text(
                    text = supporting,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Subtle micro status pill matching Stitch Playful Minimalism (`rounded-full`).
 */
@Composable
fun LucyStatusTag(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

/**
 * Unified inline feedback / warning / error banner.
 */
@Composable
fun LucyFeedbackBanner(
    message: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onDismiss: (() -> Unit)? = null,
    dismissTestTag: String? = null,
) {
    val containerColor = if (isError) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val contentColor = if (isError) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onPrimaryContainer
    }
    val icon = if (isError) Icons.Outlined.ErrorOutline else Icons.Filled.CheckCircle

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = if (onDismiss != null) 4.dp else 16.dp,
                    top = 8.dp,
                    bottom = 8.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = contentColor,
                modifier = Modifier.weight(1f),
            )
            if (onDismiss != null) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .defaultMinSize(minWidth = LucyDimens.MinTouchTarget, minHeight = LucyDimens.MinTouchTarget)
                        .then(if (dismissTestTag != null) Modifier.testTag(dismissTestTag) else Modifier),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss",
                        tint = contentColor,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

/**
 * Informational callout strip with subtle tonal fill.
 */
@Composable
fun LucyInfoNotice(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Outlined.Info,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.InputRadius),
        color = LocalLucyTonalColors.current.containerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Linear progress bar that smoothly animates transitions while respecting [LocalReducedMotion].
 */
@Composable
fun LucyAnimatedProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = LocalLucyTonalColors.current.containerMid,
    height: Dp = 8.dp,
) {
    val clamped = progress.coerceIn(0f, 1f)
    val reducedMotion = LocalReducedMotion.current
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (reducedMotion) {
            snap()
        } else {
            tween(durationMillis = LucyMotion.PROGRESS_MS, easing = FastOutSlowInEasing)
        },
        label = "lucy_progress",
    )

    LinearProgressIndicator(
        progress = { animated },
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape),
        color = color,
        trackColor = trackColor,
        strokeCap = StrokeCap.Round,
    )
}

/**
 * Friendly mascot companion callout panel wrapping the untouched [LucyMascot] component.
 */
@Composable
fun LucyCompanionPanel(
    title: String?,
    message: String,
    expression: LucyExpression,
    themeId: String = LocalThemeSpec.current.id,
    modifier: Modifier = Modifier,
    mascotSize: Dp = 52.dp,
    badgeText: String? = null,
) {
    val isDark = LocalDarkTheme.current
    val tonal = LocalLucyTonalColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(LucyDimens.SectionRadius),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = if (isDark) 0.36f else 0.48f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = tonal.cardElevated.copy(alpha = if (isDark) 0.72f else 0.88f),
            ) {
                Box(modifier = Modifier.padding(8.dp)) {
                    LucyCustomizedMascot(
                        expression = expression,
                        themeId = themeId,
                        size = mascotSize,
                        allowPreferredMoodOverride = true,
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!title.isNullOrBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    if (!badgeText.isNullOrBlank()) {
                        LucyStatusTag(
                            text = badgeText,
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                            contentColor = ThemePaletteBuilder.ensureContrast(
                                MaterialTheme.colorScheme.primary,
                                tonal.cardElevated,
                                preferLight = isDark,
                                minRatio = 4.5,
                            ),
                        )
                    }
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Clickable grouped list row for Settings / Navigation / Account sections with min 48dp touch height.
 */
@Composable
fun LucyGroupedActionRow(
    title: String,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    leadingTint: Color = MaterialTheme.colorScheme.primary,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tonal = LocalLucyTonalColors.current
    val isDark = LocalDarkTheme.current
    val safeTint = ThemePaletteBuilder.ensureContrast(
        candidateFg = leadingTint,
        bg = tonal.cardElevated,
        preferLight = isDark,
        minRatio = 4.5,
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Surface(
                shape = CircleShape,
                color = leadingTint.copy(alpha = if (isDark) 0.22f else 0.12f),
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = safeTint,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(modifier = Modifier.width(4.dp))
            trailing()
        } else if (onClick != null) {
            Icon(
                imageVector = Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
