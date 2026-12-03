package com.lucy.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.data.prefs.MascotPreferencesConfig
import androidx.compose.ui.graphics.graphicsLayer
import com.lucy.app.ui.mascot.MascotAnimationStyle
import com.lucy.app.ui.mascot.MascotCatalog
import com.lucy.app.ui.mascot.MascotCollarAccessoryStyle
import com.lucy.app.ui.mascot.MascotCosmeticCategory
import com.lucy.app.ui.mascot.MascotCosmeticItem
import com.lucy.app.ui.mascot.MascotEnvironmentStyle
import com.lucy.app.ui.mascot.MascotEyewearStyle
import com.lucy.app.ui.mascot.MascotHairStyle
import com.lucy.app.ui.mascot.MascotHatStyle
import com.lucy.app.ui.theme.LocalMascotConfig
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.ThemeSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders the user's customized mascot appearance (environment, hairstyle, outfit, hat, eyewear,
 * collar accessory, animation, and optional mood override) safely AROUND the untouched [LucyMascot]
 * component without modifying `LucyMascot.kt`.
 */
@Composable
fun LucyCustomizedMascot(
    expression: LucyExpression,
    themeId: String = LocalThemeSpec.current.id,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
    configOverride: MascotPreferencesConfig? = null,
    allowPreferredMoodOverride: Boolean = false,
) {
    val activeTheme = LocalThemeSpec.current
    val effectiveTheme = remember(themeId, activeTheme) {
        if (themeId == activeTheme.id) {
            activeTheme
        } else {
            com.lucy.app.ui.theme.ThemeCatalog.findOrDefault(themeId)
        }
    }
    val config = configOverride ?: LocalMascotConfig.current
    val resolved = remember(config, effectiveTheme, expression, allowPreferredMoodOverride) {
        MascotCatalog.resolveLook(
            config = config,
            activeTheme = effectiveTheme,
            contextualExpression = expression,
            allowPreferredMoodOverride = allowPreferredMoodOverride,
        )
    }

    val reducedMotion = LocalReducedMotion.current
    val animStyle = resolved.animationItem.animationStyle ?: MascotAnimationStyle.GENTLE_FLOAT
    val animPhase: Float = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "lucyCustomIdleMotion")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (animStyle) {
                        MascotAnimationStyle.GENTLE_FLOAT -> 1800
                        MascotAnimationStyle.CHEERFUL_BOUNCE -> 950
                        MascotAnimationStyle.ORBIT_SPARKLE -> 2600
                        MascotAnimationStyle.GOLDEN_SHIMMER -> 2200
                    },
                ),
                repeatMode = if (
                    animStyle == MascotAnimationStyle.GENTLE_FLOAT ||
                    animStyle == MascotAnimationStyle.CHEERFUL_BOUNCE
                ) {
                    RepeatMode.Reverse
                } else {
                    RepeatMode.Restart
                },
            ),
            label = "lucyCustomPhase",
        )
        anim
    }
    val bobOffsetFraction = when {
        reducedMotion -> 0f
        animStyle == MascotAnimationStyle.CHEERFUL_BOUNCE -> sin(animPhase * PI.toFloat())
        else -> (animPhase * 2f) - 1f
    }

    val hairstyleStyle = resolved.hairstyleItem.hairstyleStyle ?: MascotHairStyle.CLASSIC_BOB
    val hatStyle = resolved.hatItem.hatStyle ?: MascotHatStyle.NONE
    val innerSize = size * 0.88f
    val verticalShift = if (hatStyle != MascotHatStyle.NONE) size * 0.04f else 0.dp
    val envStyle = resolved.environmentItem.environmentStyle ?: MascotEnvironmentStyle.STUDIO_DEFAULT
    val fullDescription = remember(resolved, hatStyle, envStyle, hairstyleStyle, animStyle) {
        val expressionLabel = LucyDashboardAdvisor.accessibilityDescription(resolved.effectiveExpression)
        val customizationSummary = buildList {
            if (resolved.outfitItem.id != MascotPreferencesConfig.DEFAULT_OUTFIT_ID) {
                add(resolved.outfitItem.name)
            }
            if (hairstyleStyle != MascotHairStyle.CLASSIC_BOB) add(resolved.hairstyleItem.name)
            if (hatStyle != MascotHatStyle.NONE) add(resolved.hatItem.name)
            if (resolved.renderEyewearStyle != MascotEyewearStyle.NONE) add(resolved.eyewearItem.name)
            resolved.renderOverlayAccessory?.let { add(resolved.accessoryItem.name) }
            if (envStyle != MascotEnvironmentStyle.STUDIO_DEFAULT) add(resolved.environmentItem.name)
            if (animStyle != MascotAnimationStyle.GENTLE_FLOAT) add(resolved.animationItem.name)
        }.joinToString(", ")
        if (customizationSummary.isBlank()) {
            expressionLabel
        } else {
            "$expressionLabel ($customizationSummary)"
        }
    }
    val scratchPath = remember { Path() }
    val secondaryScratchPath = remember { Path() }

    Box(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = fullDescription },
        contentAlignment = Alignment.Center,
    ) {
        // Layer 1: Custom environment backdrop behind LucyMascot
        Canvas(modifier = Modifier.matchParentSize()) {
            drawEnvironmentStage(
                style = envStyle,
                primaryColor = resolved.environmentItem.primaryPreviewColor,
                secondaryColor = resolved.environmentItem.secondaryPreviewColor,
                themeAccent = resolved.primaryAccent,
                bobFraction = if (reducedMotion) 0f else bobOffsetFraction,
                scratchPath = scratchPath,
            )
        }

        // Layer 2 & 3: Back hair/cape/wings, untouched LucyMascot, and foreground cosmetics
        Box(
            modifier = Modifier
                .size(innerSize)
                .offset(y = verticalShift)
                .graphicsLayer {
                    if (!reducedMotion && animStyle == MascotAnimationStyle.CHEERFUL_BOUNCE) {
                        val bounceLift = -abs(sin(animPhase * PI.toFloat())) * (size.toPx() * 0.045f)
                        translationY = bounceLift
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = this.size.width
                val h = this.size.height
                val bobY = if (reducedMotion) 0f else bobOffsetFraction * (h * 0.025f)

                resolved.renderOverlayAccessory?.let { accStyle ->
                    drawBehindAccessory(
                        style = accStyle,
                        primary = resolved.accessoryItem.primaryPreviewColor,
                        secondary = resolved.accessoryItem.secondaryPreviewColor,
                        w = w,
                        h = h,
                        bobY = bobY,
                        scratchPath = scratchPath,
                        secondaryPath = secondaryScratchPath,
                    )
                }

                if (hairstyleStyle != MascotHairStyle.CLASSIC_BOB) {
                    drawHairBackOverlay(
                        style = hairstyleStyle,
                        primary = resolved.hairstyleItem.primaryPreviewColor,
                        secondary = resolved.hairstyleItem.secondaryPreviewColor,
                        w = w,
                        h = h,
                        bobY = bobY,
                    )
                }
            }

            LucyMascot(
                expression = resolved.effectiveExpression,
                themeId = resolved.baseThemeIdForLucyMascot,
                size = innerSize,
            )

            Canvas(modifier = Modifier.matchParentSize()) {
                val w = this.size.width
                val h = this.size.height
                val bobY = if (reducedMotion) 0f else bobOffsetFraction * (h * 0.025f)

                if (resolved.outfitItem.id == "outfit_goldleaf_collector") {
                    drawGoldleafCollectorTrim(w = w, h = h, bobY = bobY)
                }

                if (hairstyleStyle != MascotHairStyle.CLASSIC_BOB) {
                    drawHairFrontOverlay(
                        style = hairstyleStyle,
                        primary = resolved.hairstyleItem.primaryPreviewColor,
                        secondary = resolved.hairstyleItem.secondaryPreviewColor,
                        w = w,
                        h = h,
                        bobY = bobY,
                        scratchPath = scratchPath,
                    )
                }

                resolved.renderOverlayAccessory?.let { accStyle ->
                    drawOverlayAccessory(
                        style = accStyle,
                        primary = resolved.accessoryItem.primaryPreviewColor,
                        secondary = resolved.accessoryItem.secondaryPreviewColor,
                        themeAccent = resolved.primaryAccent,
                        hoodieColor = resolved.hoodieColor,
                        w = w,
                        h = h,
                        bobY = bobY,
                        scratchPath = scratchPath,
                        secondaryPath = secondaryScratchPath,
                    )
                }

                if (resolved.renderEyewearStyle != MascotEyewearStyle.NONE) {
                    drawEyewearOverlay(
                        style = resolved.renderEyewearStyle,
                        primary = resolved.eyewearItem.primaryPreviewColor,
                        secondary = resolved.eyewearItem.secondaryPreviewColor,
                        themePrimary = effectiveTheme.colorScheme.primary,
                        themeSecondary = effectiveTheme.colorScheme.secondary,
                        w = w,
                        h = h,
                        bobY = bobY,
                    )
                }

                if (hatStyle != MascotHatStyle.NONE) {
                    drawHatOverlay(
                        style = hatStyle,
                        primary = resolved.hatItem.primaryPreviewColor,
                        secondary = resolved.hatItem.secondaryPreviewColor,
                        w = w,
                        h = h,
                        bobY = bobY,
                        scratchPath = scratchPath,
                        secondaryPath = secondaryScratchPath,
                    )
                }

                if (!reducedMotion) {
                    drawAnimationEffectOverlay(
                        style = animStyle,
                        phase = animPhase,
                        primary = resolved.animationItem.primaryPreviewColor,
                        secondary = resolved.animationItem.secondaryPreviewColor,
                        w = w,
                        h = h,
                        scratchPath = scratchPath,
                    )
                }
            }
        }
    }
}

/**
 * Miniature vector preview rendered for each cosmetic item card in Mascot Studio.
 */
@Composable
fun MascotItemMiniPreviewCanvas(
    item: MascotCosmeticItem,
    activeTheme: ThemeSpec,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
) {
    val scratchPath = remember { Path() }
    val secondaryScratchPath = remember { Path() }
    val outfitTargetTheme = remember(item.category, item.outfitThemeId, activeTheme) {
        if (item.category == MascotCosmeticCategory.OUTFITS) {
            item.outfitThemeId?.let { com.lucy.app.ui.theme.ThemeCatalog.findOrDefault(it) } ?: activeTheme
        } else {
            activeTheme
        }
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        drawCircle(
            color = item.secondaryPreviewColor.copy(alpha = 0.22f),
            radius = w * 0.46f,
            center = Offset(w * 0.5f, h * 0.5f),
        )

        when (item.category) {
            MascotCosmeticCategory.OUTFITS -> {
                val isGoldleaf = item.id == "outfit_goldleaf_collector"
                drawRoundRect(
                    color = outfitTargetTheme.outfit.hoodie,
                    topLeft = Offset(w * 0.16f, h * 0.28f),
                    size = Size(w * 0.68f, h * 0.52f),
                    cornerRadius = CornerRadius(w * 0.22f, w * 0.22f),
                )
                drawArc(
                    color = if (isGoldleaf) item.primaryPreviewColor else outfitTargetTheme.outfit.hoodieTrim,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.30f, h * 0.22f),
                    size = Size(w * 0.40f, h * 0.22f),
                    style = Stroke(width = w * 0.07f, cap = StrokeCap.Round),
                )
                drawCircle(
                    color = if (isGoldleaf) item.secondaryPreviewColor else outfitTargetTheme.outfit.accent,
                    radius = w * 0.08f,
                    center = Offset(w * 0.66f, h * 0.60f),
                )
            }

            MascotCosmeticCategory.HAIRSTYLES -> {
                val hs = item.hairstyleStyle ?: MascotHairStyle.CLASSIC_BOB
                drawHairBackOverlay(
                    style = hs,
                    primary = item.primaryPreviewColor,
                    secondary = item.secondaryPreviewColor,
                    w = w,
                    h = h,
                    bobY = h * 0.08f,
                )
                drawCircle(
                    color = Color(0xFFFDE0C8),
                    radius = w * 0.22f,
                    center = Offset(w * 0.50f, h * 0.52f),
                )
                drawHairFrontOverlay(
                    style = hs,
                    primary = item.primaryPreviewColor,
                    secondary = item.secondaryPreviewColor,
                    w = w,
                    h = h,
                    bobY = h * 0.08f,
                    scratchPath = scratchPath,
                )
            }

            MascotCosmeticCategory.HEADWEAR -> {
                val hatStyle = item.hatStyle ?: MascotHatStyle.NONE
                if (hatStyle == MascotHatStyle.NONE) {
                    drawCircle(
                        color = Color(0xFF3E2723),
                        radius = w * 0.24f,
                        center = Offset(w * 0.5f, h * 0.52f),
                    )
                    drawCircle(
                        color = Color(0xFFFDE0C8),
                        radius = w * 0.17f,
                        center = Offset(w * 0.5f, h * 0.55f),
                    )
                } else {
                    drawHatOverlay(
                        style = hatStyle,
                        primary = item.primaryPreviewColor,
                        secondary = item.secondaryPreviewColor,
                        w = w * 1.15f,
                        h = h * 1.15f,
                        bobY = h * 0.28f,
                        xOffset = -w * 0.075f,
                        scratchPath = scratchPath,
                        secondaryPath = secondaryScratchPath,
                    )
                }
            }

            MascotCosmeticCategory.EYEWEAR -> {
                val ew = item.eyewearStyle ?: MascotEyewearStyle.NONE
                if (ew == MascotEyewearStyle.NONE) {
                    drawCircle(
                        color = Color(0xFF0F172A),
                        radius = w * 0.07f,
                        center = Offset(w * 0.36f, h * 0.5f),
                    )
                    drawCircle(
                        color = Color(0xFF0F172A),
                        radius = w * 0.07f,
                        center = Offset(w * 0.64f, h * 0.5f),
                    )
                } else {
                    drawEyewearOverlay(
                        style = ew,
                        primary = item.primaryPreviewColor,
                        secondary = item.secondaryPreviewColor,
                        themePrimary = activeTheme.colorScheme.primary,
                        themeSecondary = activeTheme.colorScheme.secondary,
                        w = w * 1.5f,
                        h = h * 1.5f,
                        bobY = -h * 0.13f,
                        xOffset = -w * 0.25f,
                    )
                }
            }

            MascotCosmeticCategory.ACCESSORIES -> {
                val accStyle = item.accessoryStyle ?: MascotCollarAccessoryStyle.MATCH_THEME
                when (accStyle) {
                    MascotCollarAccessoryStyle.NONE -> {
                        drawRoundRect(
                            color = activeTheme.outfit.hoodie.copy(alpha = 0.75f),
                            topLeft = Offset(w * 0.22f, h * 0.34f),
                            size = Size(w * 0.56f, h * 0.38f),
                            cornerRadius = CornerRadius(w * 0.18f, w * 0.18f),
                        )
                    }
                    MascotCollarAccessoryStyle.MATCH_THEME -> {
                        drawCircle(
                            color = activeTheme.colorScheme.primary,
                            radius = w * 0.22f,
                            center = Offset(w * 0.5f, h * 0.5f),
                        )
                        drawStar(
                            scratchPath = scratchPath,
                            color = activeTheme.colorScheme.onPrimary,
                            center = Offset(w * 0.5f, h * 0.5f),
                            outerRadius = w * 0.13f,
                        )
                    }
                    MascotCollarAccessoryStyle.STAR_PIN -> {
                        drawStar(
                            scratchPath = scratchPath,
                            color = item.primaryPreviewColor,
                            center = Offset(w * 0.5f, h * 0.5f),
                            outerRadius = w * 0.26f,
                        )
                    }
                    MascotCollarAccessoryStyle.LEAF_PIN -> {
                        drawLeaf(
                            scratchPath = scratchPath,
                            color = item.primaryPreviewColor,
                            center = Offset(w * 0.5f, h * 0.52f),
                            radius = w * 0.26f,
                        )
                    }
                    MascotCollarAccessoryStyle.COZY_SCARF -> {
                        drawRoundRect(
                            color = item.primaryPreviewColor,
                            topLeft = Offset(w * 0.18f, h * 0.36f),
                            size = Size(w * 0.64f, h * 0.20f),
                            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
                        )
                        drawRoundRect(
                            color = item.secondaryPreviewColor,
                            topLeft = Offset(w * 0.54f, h * 0.44f),
                            size = Size(w * 0.16f, h * 0.34f),
                            cornerRadius = CornerRadius(w * 0.06f, w * 0.06f),
                        )
                    }
                    MascotCollarAccessoryStyle.DAPPER_BOWTIE -> {
                        drawBowtie(
                            leftPath = scratchPath,
                            rightPath = secondaryScratchPath,
                            primary = item.primaryPreviewColor,
                            secondary = item.secondaryPreviewColor,
                            center = Offset(w * 0.5f, h * 0.5f),
                            width = w * 0.56f,
                            height = h * 0.28f,
                        )
                    }
                    MascotCollarAccessoryStyle.CYBER_HEADSET -> {
                        drawArc(
                            color = item.primaryPreviewColor,
                            startAngle = 180f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(w * 0.20f, h * 0.22f),
                            size = Size(w * 0.60f, h * 0.56f),
                            style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
                        )
                        drawCircle(
                            color = item.secondaryPreviewColor,
                            radius = w * 0.11f,
                            center = Offset(w * 0.21f, h * 0.54f),
                        )
                        drawCircle(
                            color = item.secondaryPreviewColor,
                            radius = w * 0.11f,
                            center = Offset(w * 0.79f, h * 0.54f),
                        )
                    }
                    MascotCollarAccessoryStyle.COIN_MEDALLION -> {
                        drawCircle(
                            color = item.primaryPreviewColor,
                            radius = w * 0.24f,
                            center = Offset(w * 0.5f, h * 0.5f),
                        )
                        drawCircle(
                            color = item.secondaryPreviewColor,
                            radius = w * 0.16f,
                            center = Offset(w * 0.5f, h * 0.5f),
                        )
                        drawStar(
                            scratchPath = scratchPath,
                            color = item.primaryPreviewColor,
                            center = Offset(w * 0.5f, h * 0.5f),
                            outerRadius = w * 0.10f,
                        )
                    }
                    MascotCollarAccessoryStyle.COLLECTOR_CAPE -> {
                        scratchPath.rewind()
                        scratchPath.moveTo(w * 0.30f, h * 0.30f)
                        scratchPath.lineTo(w * 0.70f, h * 0.30f)
                        scratchPath.lineTo(w * 0.80f, h * 0.78f)
                        scratchPath.lineTo(w * 0.20f, h * 0.78f)
                        scratchPath.close()
                        drawPath(scratchPath, color = item.primaryPreviewColor)
                        drawCircle(
                            color = item.secondaryPreviewColor,
                            radius = w * 0.08f,
                            center = Offset(w * 0.5f, h * 0.32f),
                        )
                    }
                    MascotCollarAccessoryStyle.SPARKLE_WINGS -> {
                        drawBehindAccessory(
                            style = MascotCollarAccessoryStyle.SPARKLE_WINGS,
                            primary = item.primaryPreviewColor,
                            secondary = item.secondaryPreviewColor,
                            w = w,
                            h = h,
                            bobY = 0f,
                            scratchPath = scratchPath,
                            secondaryPath = secondaryScratchPath,
                        )
                    }
                }
            }

            MascotCosmeticCategory.ENVIRONMENTS -> {
                drawEnvironmentStage(
                    style = item.environmentStyle ?: MascotEnvironmentStyle.STUDIO_DEFAULT,
                    primaryColor = item.primaryPreviewColor,
                    secondaryColor = item.secondaryPreviewColor,
                    themeAccent = activeTheme.colorScheme.primary,
                    bobFraction = 0f,
                    scratchPath = scratchPath,
                )
            }

            MascotCosmeticCategory.ANIMATIONS -> {
                val anim = item.animationStyle ?: MascotAnimationStyle.GENTLE_FLOAT
                when (anim) {
                    MascotAnimationStyle.GENTLE_FLOAT -> {
                        drawArc(
                            color = item.primaryPreviewColor,
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(w * 0.22f, h * 0.34f),
                            size = Size(w * 0.56f, h * 0.36f),
                            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round),
                        )
                    }
                    MascotAnimationStyle.CHEERFUL_BOUNCE -> {
                        drawArc(
                            color = item.primaryPreviewColor,
                            startAngle = 200f,
                            sweepAngle = 140f,
                            useCenter = false,
                            topLeft = Offset(w * 0.20f, h * 0.34f),
                            size = Size(w * 0.60f, h * 0.40f),
                            style = Stroke(width = w * 0.08f, cap = StrokeCap.Round),
                        )
                        drawCircle(
                            color = item.secondaryPreviewColor,
                            radius = w * 0.11f,
                            center = Offset(w * 0.50f, h * 0.28f),
                        )
                    }
                    MascotAnimationStyle.ORBIT_SPARKLE -> {
                        drawCircle(
                            color = item.primaryPreviewColor.copy(alpha = 0.45f),
                            radius = w * 0.32f,
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = Stroke(width = w * 0.05f),
                        )
                        drawStar(
                            scratchPath = scratchPath,
                            color = item.primaryPreviewColor,
                            center = Offset(w * 0.72f, h * 0.32f),
                            outerRadius = w * 0.14f,
                        )
                        drawStar(
                            scratchPath = scratchPath,
                            color = item.secondaryPreviewColor,
                            center = Offset(w * 0.28f, h * 0.66f),
                            outerRadius = w * 0.11f,
                        )
                    }
                    MascotAnimationStyle.GOLDEN_SHIMMER -> {
                        drawCircle(
                            brush = Brush.linearGradient(listOf(item.primaryPreviewColor, item.secondaryPreviewColor)),
                            radius = w * 0.24f,
                            center = Offset(w * 0.5f, h * 0.5f),
                        )
                        drawStar(
                            scratchPath = scratchPath,
                            color = Color.White.copy(alpha = 0.92f),
                            center = Offset(w * 0.5f, h * 0.5f),
                            outerRadius = w * 0.15f,
                        )
                    }
                }
            }

            MascotCosmeticCategory.EXPRESSIONS -> {
                drawCircle(
                    color = Color(0xFFFDE0C8),
                    radius = w * 0.30f,
                    center = Offset(w * 0.5f, h * 0.5f),
                )
                val expr = item.expression
                when (expr) {
                    null -> {
                        drawStar(
                            scratchPath = scratchPath,
                            color = activeTheme.colorScheme.primary,
                            center = Offset(w * 0.5f, h * 0.5f),
                            outerRadius = w * 0.19f,
                        )
                    }
                    LucyExpression.COOL -> {
                        drawRoundRect(
                            color = Color(0xFF0F172A),
                            topLeft = Offset(w * 0.28f, h * 0.41f),
                            size = Size(w * 0.19f, h * 0.11f),
                            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                        )
                        drawRoundRect(
                            color = Color(0xFF0F172A),
                            topLeft = Offset(w * 0.53f, h * 0.41f),
                            size = Size(w * 0.19f, h * 0.11f),
                            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                        )
                    }
                    LucyExpression.LOVING -> {
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = w * 0.07f,
                            center = Offset(w * 0.40f, h * 0.46f),
                        )
                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = w * 0.07f,
                            center = Offset(w * 0.60f, h * 0.46f),
                        )
                    }
                    else -> {
                        drawCircle(
                            color = Color(0xFF0F172A),
                            radius = w * 0.055f,
                            center = Offset(w * 0.40f, h * 0.45f),
                        )
                        drawCircle(
                            color = Color(0xFF0F172A),
                            radius = w * 0.055f,
                            center = Offset(w * 0.60f, h * 0.45f),
                        )
                        drawArc(
                            color = Color(0xFF0F172A),
                            startAngle = 15f,
                            sweepAngle = 150f,
                            useCenter = false,
                            topLeft = Offset(w * 0.38f, h * 0.50f),
                            size = Size(w * 0.24f, h * 0.14f),
                            style = Stroke(width = w * 0.055f, cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawEnvironmentStage(
    style: MascotEnvironmentStyle,
    primaryColor: Color,
    secondaryColor: Color,
    themeAccent: Color,
    bobFraction: Float,
    scratchPath: Path,
) {
    val w = size.width
    val h = size.height
    val center = Offset(w * 0.5f, h * 0.51f)

    when (style) {
        MascotEnvironmentStyle.STUDIO_DEFAULT -> {
            drawCircle(
                color = themeAccent.copy(alpha = 0.10f),
                radius = w * 0.485f,
                center = center,
            )
        }

        MascotEnvironmentStyle.BOTANICAL_GARDEN -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.34f),
                        primaryColor.copy(alpha = 0.16f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = w * 0.50f,
                ),
                radius = w * 0.495f,
                center = center,
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.38f),
                radius = w * 0.46f,
                center = center,
                style = Stroke(width = w * 0.035f),
            )
            val leafColor = primaryColor.copy(alpha = 0.85f)
            val leafR = w * 0.08f
            drawLeaf(scratchPath, leafColor, Offset(w * 0.13f, h * 0.22f + bobFraction * h * 0.01f), leafR)
            drawLeaf(scratchPath, leafColor, Offset(w * 0.87f, h * 0.24f - bobFraction * h * 0.01f), leafR)
            drawLeaf(scratchPath, leafColor, Offset(w * 0.11f, h * 0.78f - bobFraction * h * 0.01f), leafR)
            drawLeaf(scratchPath, leafColor, Offset(w * 0.89f, h * 0.76f + bobFraction * h * 0.01f), leafR)
        }

        MascotEnvironmentStyle.OCEAN_LAGUNA -> {
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.26f),
                        primaryColor.copy(alpha = 0.28f),
                    ),
                ),
                radius = w * 0.49f,
                center = center,
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.45f),
                radius = w * 0.465f,
                center = center,
                style = Stroke(width = w * 0.036f),
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.75f),
                radius = w * 0.042f,
                center = Offset(w * 0.14f, h * 0.22f - bobFraction * h * 0.015f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.75f),
                radius = w * 0.028f,
                center = Offset(w * 0.86f, h * 0.28f + bobFraction * h * 0.015f),
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.70f),
                radius = w * 0.032f,
                center = Offset(w * 0.84f, h * 0.82f - bobFraction * h * 0.01f),
            )
        }

        MascotEnvironmentStyle.STARLIGHT_NIGHT -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.40f),
                        primaryColor.copy(alpha = 0.16f),
                    ),
                    center = center,
                    radius = w * 0.50f,
                ),
                radius = w * 0.495f,
                center = center,
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.50f),
                radius = w * 0.47f,
                center = center,
                style = Stroke(width = w * 0.028f),
            )
            drawStar(
                scratchPath = scratchPath,
                color = secondaryColor,
                center = Offset(w * 0.14f, h * 0.18f + bobFraction * h * 0.012f),
                outerRadius = w * 0.055f,
            )
            drawStar(
                scratchPath = scratchPath,
                color = secondaryColor.copy(alpha = 0.88f),
                center = Offset(w * 0.87f, h * 0.20f - bobFraction * h * 0.012f),
                outerRadius = w * 0.048f,
            )
            drawStar(
                scratchPath = scratchPath,
                color = secondaryColor.copy(alpha = 0.78f),
                center = Offset(w * 0.86f, h * 0.84f),
                outerRadius = w * 0.042f,
            )
        }

        MascotEnvironmentStyle.GOLDEN_VAULT -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.46f),
                        primaryColor.copy(alpha = 0.22f),
                    ),
                    center = center,
                    radius = w * 0.50f,
                ),
                radius = w * 0.495f,
                center = center,
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.65f),
                radius = w * 0.468f,
                center = center,
                style = Stroke(width = w * 0.038f),
            )
            val coinOuter = w * 0.042f
            val coinInner = w * 0.024f
            val pt0 = Offset(w * 0.13f, h * 0.20f - bobFraction * h * 0.012f)
            val pt1 = Offset(w * 0.87f, h * 0.22f + bobFraction * h * 0.012f)
            val pt2 = Offset(w * 0.12f, h * 0.82f)
            val pt3 = Offset(w * 0.88f, h * 0.80f)
            drawCircle(color = primaryColor, radius = coinOuter, center = pt0)
            drawCircle(color = secondaryColor, radius = coinInner, center = pt0)
            drawCircle(color = primaryColor, radius = coinOuter, center = pt1)
            drawCircle(color = secondaryColor, radius = coinInner, center = pt1)
            drawCircle(color = primaryColor, radius = coinOuter, center = pt2)
            drawCircle(color = secondaryColor, radius = coinInner, center = pt2)
            drawCircle(color = primaryColor, radius = coinOuter, center = pt3)
            drawCircle(color = secondaryColor, radius = coinInner, center = pt3)
        }

        MascotEnvironmentStyle.AURORA_STAGE -> {
            drawCircle(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        primaryColor.copy(alpha = 0.36f),
                        secondaryColor.copy(alpha = 0.36f),
                        primaryColor.copy(alpha = 0.36f),
                    ),
                    center = center,
                ),
                radius = w * 0.495f,
                center = center,
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(primaryColor, secondaryColor)),
                radius = w * 0.468f,
                center = center,
                style = Stroke(width = w * 0.040f),
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.85f),
                radius = w * 0.036f,
                center = Offset(w * 0.15f, h * 0.19f + bobFraction * h * 0.015f),
            )
            drawCircle(
                color = primaryColor.copy(alpha = 0.85f),
                radius = w * 0.034f,
                center = Offset(w * 0.85f, h * 0.20f - bobFraction * h * 0.015f),
            )
        }

        MascotEnvironmentStyle.COIN_HALO -> {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondaryColor.copy(alpha = 0.42f),
                        primaryColor.copy(alpha = 0.22f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = w * 0.50f,
                ),
                radius = w * 0.495f,
                center = center,
            )
            drawCircle(
                brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, primaryColor)),
                radius = w * 0.472f,
                center = center,
                style = Stroke(width = w * 0.042f),
            )
            drawCircle(
                color = secondaryColor.copy(alpha = 0.75f),
                radius = w * 0.438f,
                center = center,
                style = Stroke(width = w * 0.014f),
            )
            val coinOffsets = listOf(
                Offset(w * 0.15f, h * 0.19f + bobFraction * h * 0.015f),
                Offset(w * 0.85f, h * 0.20f - bobFraction * h * 0.015f),
                Offset(w * 0.13f, h * 0.79f - bobFraction * h * 0.012f),
                Offset(w * 0.87f, h * 0.79f + bobFraction * h * 0.012f),
            )
            coinOffsets.forEach { pt ->
                drawCircle(color = primaryColor, radius = w * 0.048f, center = pt)
                drawCircle(color = secondaryColor, radius = w * 0.030f, center = pt)
            }
        }
    }
}

private fun DrawScope.drawGoldleafCollectorTrim(
    w: Float,
    h: Float,
    bobY: Float,
) {
    drawArc(
        color = Color(0xFFF59E0B),
        startAngle = 16f,
        sweepAngle = 148f,
        useCenter = false,
        topLeft = Offset(w * 0.30f, h * 0.57f + bobY),
        size = Size(w * 0.40f, h * 0.12f),
        style = Stroke(width = w * 0.030f, cap = StrokeCap.Round),
    )
    drawCircle(
        color = Color(0xFFFDE68A),
        radius = w * 0.022f,
        center = Offset(w * 0.65f, h * 0.74f + bobY),
    )
}

private fun DrawScope.drawHairBackOverlay(
    style: MascotHairStyle,
    primary: Color,
    secondary: Color,
    w: Float,
    h: Float,
    bobY: Float,
) {
    when (style) {
        MascotHairStyle.CLASSIC_BOB -> Unit
        MascotHairStyle.CHESTNUT_WAVE -> {
            drawCircle(
                color = primary,
                radius = w * 0.275f,
                center = Offset(w * 0.50f, h * 0.40f + bobY),
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.22f, h * 0.38f + bobY),
                size = Size(w * 0.56f, h * 0.26f),
                cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
            )
        }
        MascotHairStyle.GOLDEN_SPACE_BUNS -> {
            drawCircle(
                color = primary,
                radius = w * 0.265f,
                center = Offset(w * 0.50f, h * 0.40f + bobY),
            )
            drawCircle(
                color = primary,
                radius = w * 0.11f,
                center = Offset(w * 0.26f, h * 0.22f + bobY),
            )
            drawCircle(
                color = secondary.copy(alpha = 0.65f),
                radius = w * 0.055f,
                center = Offset(w * 0.25f, h * 0.20f + bobY),
            )
            drawCircle(
                color = primary,
                radius = w * 0.11f,
                center = Offset(w * 0.74f, h * 0.22f + bobY),
            )
            drawCircle(
                color = secondary.copy(alpha = 0.65f),
                radius = w * 0.055f,
                center = Offset(w * 0.73f, h * 0.20f + bobY),
            )
        }
        MascotHairStyle.ROSE_TWINTAILS -> {
            drawCircle(
                color = primary,
                radius = w * 0.265f,
                center = Offset(w * 0.50f, h * 0.40f + bobY),
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.14f, h * 0.35f + bobY),
                size = Size(w * 0.14f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.72f, h * 0.35f + bobY),
                size = Size(w * 0.14f, h * 0.38f),
                cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            )
        }
    }
}

private fun DrawScope.drawHairFrontOverlay(
    style: MascotHairStyle,
    primary: Color,
    secondary: Color,
    w: Float,
    h: Float,
    bobY: Float,
    scratchPath: Path,
) {
    when (style) {
        MascotHairStyle.CLASSIC_BOB -> Unit
        MascotHairStyle.CHESTNUT_WAVE,
        MascotHairStyle.GOLDEN_SPACE_BUNS,
        MascotHairStyle.ROSE_TWINTAILS,
        -> {
            scratchPath.rewind()
            scratchPath.moveTo(w * 0.28f, h * 0.35f + bobY)
            scratchPath.quadraticTo(w * 0.38f, h * 0.22f + bobY, w * 0.50f, h * 0.28f + bobY)
            scratchPath.quadraticTo(w * 0.62f, h * 0.22f + bobY, w * 0.72f, h * 0.35f + bobY)
            scratchPath.quadraticTo(w * 0.58f, h * 0.31f + bobY, w * 0.50f, h * 0.33f + bobY)
            scratchPath.quadraticTo(w * 0.40f, h * 0.31f + bobY, w * 0.28f, h * 0.35f + bobY)
            scratchPath.close()
            drawPath(scratchPath, color = primary)

            if (style == MascotHairStyle.ROSE_TWINTAILS) {
                drawCircle(
                    color = secondary,
                    radius = w * 0.042f,
                    center = Offset(w * 0.24f, h * 0.36f + bobY),
                )
                drawCircle(
                    color = secondary,
                    radius = w * 0.042f,
                    center = Offset(w * 0.76f, h * 0.36f + bobY),
                )
            }
        }
    }
}

private fun DrawScope.drawBehindAccessory(
    style: MascotCollarAccessoryStyle,
    primary: Color,
    secondary: Color,
    w: Float,
    h: Float,
    bobY: Float,
    scratchPath: Path,
    secondaryPath: Path,
) {
    when (style) {
        MascotCollarAccessoryStyle.COLLECTOR_CAPE -> {
            scratchPath.rewind()
            scratchPath.moveTo(w * 0.31f, h * 0.61f + bobY)
            scratchPath.lineTo(w * 0.69f, h * 0.61f + bobY)
            scratchPath.lineTo(w * 0.82f, h * 0.89f + bobY)
            scratchPath.lineTo(w * 0.18f, h * 0.89f + bobY)
            scratchPath.close()
            drawPath(scratchPath, color = primary)
        }
        MascotCollarAccessoryStyle.SPARKLE_WINGS -> {
            scratchPath.rewind()
            scratchPath.moveTo(w * 0.32f, h * 0.68f + bobY)
            scratchPath.quadraticTo(w * 0.08f, h * 0.42f + bobY, w * 0.14f, h * 0.74f + bobY)
            scratchPath.close()
            secondaryPath.rewind()
            secondaryPath.moveTo(w * 0.68f, h * 0.68f + bobY)
            secondaryPath.quadraticTo(w * 0.92f, h * 0.42f + bobY, w * 0.86f, h * 0.74f + bobY)
            secondaryPath.close()
            drawPath(scratchPath, color = primary.copy(alpha = 0.86f))
            drawPath(secondaryPath, color = primary.copy(alpha = 0.86f))
            drawCircle(
                color = secondary,
                radius = w * 0.032f,
                center = Offset(w * 0.19f, h * 0.62f + bobY),
            )
            drawCircle(
                color = secondary,
                radius = w * 0.032f,
                center = Offset(w * 0.81f, h * 0.62f + bobY),
            )
        }
        else -> Unit
    }
}

private fun DrawScope.drawOverlayAccessory(
    style: MascotCollarAccessoryStyle,
    primary: Color,
    secondary: Color,
    themeAccent: Color,
    hoodieColor: Color,
    w: Float,
    h: Float,
    bobY: Float,
    scratchPath: Path,
    secondaryPath: Path,
) {
    when (style) {
        MascotCollarAccessoryStyle.MATCH_THEME,
        MascotCollarAccessoryStyle.NONE,
        -> Unit

        MascotCollarAccessoryStyle.STAR_PIN -> {
            val pinCenter = Offset(w * 0.33f, h * 0.74f + bobY)
            drawCircle(
                color = hoodieColor.copy(alpha = 0.9f),
                radius = w * 0.052f,
                center = pinCenter,
            )
            drawStar(
                scratchPath = scratchPath,
                color = primary,
                center = pinCenter,
                outerRadius = w * 0.046f,
            )
        }

        MascotCollarAccessoryStyle.LEAF_PIN -> {
            drawLeaf(
                scratchPath = scratchPath,
                color = primary,
                center = Offset(w * 0.335f, h * 0.735f + bobY),
                radius = w * 0.052f,
            )
        }

        MascotCollarAccessoryStyle.COZY_SCARF -> {
            drawRoundRect(
                color = primary,
                topLeft = Offset(w * 0.28f, h * 0.605f + bobY),
                size = Size(w * 0.44f, h * 0.095f),
                cornerRadius = CornerRadius(w * 0.045f, w * 0.045f),
            )
            drawRoundRect(
                color = secondary.copy(alpha = 0.85f),
                topLeft = Offset(w * 0.56f, h * 0.65f + bobY),
                size = Size(w * 0.11f, h * 0.19f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )
            drawLine(
                color = primary,
                start = Offset(w * 0.56f, h * 0.76f + bobY),
                end = Offset(w * 0.67f, h * 0.76f + bobY),
                strokeWidth = w * 0.022f,
            )
        }

        MascotCollarAccessoryStyle.DAPPER_BOWTIE -> {
            drawBowtie(
                leftPath = scratchPath,
                rightPath = secondaryPath,
                primary = primary,
                secondary = secondary,
                center = Offset(w * 0.50f, h * 0.645f + bobY),
                width = w * 0.22f,
                height = h * 0.11f,
            )
        }

        MascotCollarAccessoryStyle.CYBER_HEADSET -> {
            val bandColor = if (primary == Color.Unspecified) themeAccent else primary
            drawArc(
                color = bandColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.20f, h * 0.11f + bobY),
                size = Size(w * 0.60f, h * 0.54f),
                style = Stroke(width = w * 0.036f, cap = StrokeCap.Round),
            )
            drawCircle(
                color = bandColor,
                radius = w * 0.052f,
                center = Offset(w * 0.21f, h * 0.41f + bobY),
            )
            drawCircle(
                color = secondary,
                radius = w * 0.024f,
                center = Offset(w * 0.21f, h * 0.41f + bobY),
            )
            drawCircle(
                color = bandColor,
                radius = w * 0.052f,
                center = Offset(w * 0.79f, h * 0.41f + bobY),
            )
            drawCircle(
                color = secondary,
                radius = w * 0.024f,
                center = Offset(w * 0.79f, h * 0.41f + bobY),
            )
            drawLine(
                color = bandColor,
                start = Offset(w * 0.22f, h * 0.45f + bobY),
                end = Offset(w * 0.36f, h * 0.53f + bobY),
                strokeWidth = w * 0.018f,
                cap = StrokeCap.Round,
            )
        }

        MascotCollarAccessoryStyle.COIN_MEDALLION -> {
            val coinCenter = Offset(w * 0.50f, h * 0.70f + bobY)
            drawLine(
                color = secondary,
                start = Offset(w * 0.38f, h * 0.61f + bobY),
                end = coinCenter,
                strokeWidth = w * 0.014f,
            )
            drawLine(
                color = secondary,
                start = Offset(w * 0.62f, h * 0.61f + bobY),
                end = coinCenter,
                strokeWidth = w * 0.014f,
            )
            drawCircle(
                color = primary,
                radius = w * 0.054f,
                center = coinCenter,
            )
            drawCircle(
                color = secondary,
                radius = w * 0.034f,
                center = coinCenter,
            )
        }

        MascotCollarAccessoryStyle.COLLECTOR_CAPE -> {
            drawCircle(
                color = secondary,
                radius = w * 0.032f,
                center = Offset(w * 0.36f, h * 0.62f + bobY),
            )
            drawCircle(
                color = secondary,
                radius = w * 0.032f,
                center = Offset(w * 0.64f, h * 0.62f + bobY),
            )
        }

        MascotCollarAccessoryStyle.SPARKLE_WINGS -> Unit
    }
}

private fun DrawScope.drawEyewearOverlay(
    style: MascotEyewearStyle,
    primary: Color,
    secondary: Color,
    themePrimary: Color,
    themeSecondary: Color,
    w: Float,
    h: Float,
    bobY: Float,
    xOffset: Float = 0f,
) {
    val eyeY = h * 0.42f + bobY
    val leftX = xOffset + w * 0.41f
    val rightX = xOffset + w * 0.59f

    when (style) {
        MascotEyewearStyle.NONE -> Unit

        MascotEyewearStyle.ROUND_GLASSES -> {
            val lensRadius = w * 0.068f
            drawCircle(
                color = secondary.copy(alpha = 0.24f),
                radius = lensRadius,
                center = Offset(leftX, eyeY),
            )
            drawCircle(
                color = secondary.copy(alpha = 0.24f),
                radius = lensRadius,
                center = Offset(rightX, eyeY),
            )
            drawCircle(
                color = primary,
                radius = lensRadius,
                center = Offset(leftX, eyeY),
                style = Stroke(width = w * 0.022f),
            )
            drawCircle(
                color = primary,
                radius = lensRadius,
                center = Offset(rightX, eyeY),
                style = Stroke(width = w * 0.022f),
            )
            drawLine(
                color = primary,
                start = Offset(leftX + lensRadius, eyeY - h * 0.004f),
                end = Offset(rightX - lensRadius, eyeY - h * 0.004f),
                strokeWidth = w * 0.020f,
            )
        }

        MascotEyewearStyle.STARLIGHT_SHADES -> {
            drawRoundRect(
                color = primary,
                topLeft = Offset(xOffset + w * 0.325f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.088f),
                cornerRadius = CornerRadius(w * 0.032f, w * 0.032f),
            )
            drawRoundRect(
                color = primary,
                topLeft = Offset(xOffset + w * 0.525f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.088f),
                cornerRadius = CornerRadius(w * 0.032f, w * 0.032f),
            )
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(xOffset + w * 0.475f, eyeY - h * 0.01f),
                end = Offset(xOffset + w * 0.525f, eyeY - h * 0.01f),
                strokeWidth = w * 0.024f,
            )
            drawLine(
                color = secondary.copy(alpha = 0.85f),
                start = Offset(xOffset + w * 0.355f, eyeY - h * 0.02f),
                end = Offset(xOffset + w * 0.415f, eyeY + h * 0.02f),
                strokeWidth = w * 0.015f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = secondary.copy(alpha = 0.85f),
                start = Offset(xOffset + w * 0.555f, eyeY - h * 0.02f),
                end = Offset(xOffset + w * 0.615f, eyeY + h * 0.02f),
                strokeWidth = w * 0.015f,
                cap = StrokeCap.Round,
            )
        }

        MascotEyewearStyle.THEME_PRISM_GLASSES -> {
            val frameBrush = Brush.linearGradient(listOf(themePrimary, themeSecondary))
            drawRoundRect(
                color = themePrimary.copy(alpha = 0.24f),
                topLeft = Offset(xOffset + w * 0.33f, eyeY - h * 0.042f),
                size = Size(w * 0.145f, h * 0.082f),
                cornerRadius = CornerRadius(w * 0.024f, w * 0.024f),
            )
            drawRoundRect(
                color = themeSecondary.copy(alpha = 0.24f),
                topLeft = Offset(xOffset + w * 0.525f, eyeY - h * 0.042f),
                size = Size(w * 0.145f, h * 0.082f),
                cornerRadius = CornerRadius(w * 0.024f, w * 0.024f),
            )
            drawRoundRect(
                brush = frameBrush,
                topLeft = Offset(xOffset + w * 0.33f, eyeY - h * 0.042f),
                size = Size(w * 0.145f, h * 0.082f),
                cornerRadius = CornerRadius(w * 0.024f, w * 0.024f),
                style = Stroke(width = w * 0.024f),
            )
            drawRoundRect(
                brush = frameBrush,
                topLeft = Offset(xOffset + w * 0.525f, eyeY - h * 0.042f),
                size = Size(w * 0.145f, h * 0.082f),
                cornerRadius = CornerRadius(w * 0.024f, w * 0.024f),
                style = Stroke(width = w * 0.024f),
            )
            drawLine(
                brush = frameBrush,
                start = Offset(xOffset + w * 0.475f, eyeY - h * 0.008f),
                end = Offset(xOffset + w * 0.525f, eyeY - h * 0.008f),
                strokeWidth = w * 0.022f,
            )
        }

        MascotEyewearStyle.RUBY_CAT_EYE -> {
            drawOval(
                color = secondary.copy(alpha = 0.28f),
                topLeft = Offset(xOffset + w * 0.325f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.085f),
            )
            drawOval(
                color = secondary.copy(alpha = 0.28f),
                topLeft = Offset(xOffset + w * 0.525f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.085f),
            )
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.325f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.085f),
                style = Stroke(width = w * 0.024f),
            )
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.525f, eyeY - h * 0.045f),
                size = Size(w * 0.15f, h * 0.085f),
                style = Stroke(width = w * 0.024f),
            )
            drawLine(
                color = primary,
                start = Offset(xOffset + w * 0.31f, eyeY - h * 0.052f),
                end = Offset(xOffset + w * 0.365f, eyeY - h * 0.028f),
                strokeWidth = w * 0.024f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = primary,
                start = Offset(xOffset + w * 0.69f, eyeY - h * 0.052f),
                end = Offset(xOffset + w * 0.635f, eyeY - h * 0.028f),
                strokeWidth = w * 0.024f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = primary,
                start = Offset(xOffset + w * 0.475f, eyeY - h * 0.008f),
                end = Offset(xOffset + w * 0.525f, eyeY - h * 0.008f),
                strokeWidth = w * 0.022f,
            )
        }
    }
}

private fun DrawScope.drawHatOverlay(
    style: MascotHatStyle,
    primary: Color,
    secondary: Color,
    w: Float,
    h: Float,
    bobY: Float,
    xOffset: Float = 0f,
    scratchPath: Path,
    secondaryPath: Path,
) {
    when (style) {
        MascotHatStyle.NONE -> Unit

        MascotHatStyle.COZY_BEANIE -> {
            drawCircle(
                color = secondary,
                radius = w * 0.055f,
                center = Offset(xOffset + w * 0.50f, h * 0.075f + bobY),
            )
            drawArc(
                color = primary,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(xOffset + w * 0.25f, h * 0.09f + bobY),
                size = Size(w * 0.50f, h * 0.28f),
            )
            drawRoundRect(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.23f, h * 0.21f + bobY),
                size = Size(w * 0.54f, h * 0.068f),
                cornerRadius = CornerRadius(w * 0.032f, w * 0.032f),
            )
        }

        MascotHatStyle.EXPLORER_CAP -> {
            drawArc(
                color = primary,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(xOffset + w * 0.24f, h * 0.11f + bobY),
                size = Size(w * 0.52f, h * 0.26f),
            )
            drawRoundRect(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.22f, h * 0.225f + bobY),
                size = Size(w * 0.62f, h * 0.052f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.85f),
                radius = w * 0.028f,
                center = Offset(xOffset + w * 0.50f, h * 0.165f + bobY),
            )
        }

        MascotHatStyle.STAR_HEADBAND -> {
            drawArc(
                color = primary,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(xOffset + w * 0.24f, h * 0.13f + bobY),
                size = Size(w * 0.52f, h * 0.34f),
                style = Stroke(width = w * 0.036f, cap = StrokeCap.Round),
            )
            drawStar(
                scratchPath = scratchPath,
                color = secondary,
                center = Offset(xOffset + w * 0.69f, h * 0.135f + bobY),
                outerRadius = w * 0.065f,
            )
        }

        MascotHatStyle.WIZARD_HAT -> {
            secondaryPath.rewind()
            secondaryPath.moveTo(xOffset + w * 0.32f, h * 0.22f + bobY)
            secondaryPath.lineTo(xOffset + w * 0.52f, -h * 0.015f + bobY)
            secondaryPath.lineTo(xOffset + w * 0.68f, h * 0.22f + bobY)
            secondaryPath.close()
            drawPath(path = secondaryPath, color = primary)
            drawRoundRect(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.335f, h * 0.18f + bobY),
                size = Size(w * 0.33f, h * 0.036f),
                cornerRadius = CornerRadius(w * 0.015f, w * 0.015f),
            )
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.18f, h * 0.205f + bobY),
                size = Size(w * 0.64f, h * 0.065f),
            )
            drawStar(
                scratchPath = scratchPath,
                color = secondary,
                center = Offset(xOffset + w * 0.51f, h * 0.115f + bobY),
                outerRadius = w * 0.038f,
            )
        }

        MascotHatStyle.GOLD_CROWN -> {
            scratchPath.rewind()
            scratchPath.moveTo(xOffset + w * 0.32f, h * 0.225f + bobY)
            scratchPath.lineTo(xOffset + w * 0.34f, h * 0.085f + bobY)
            scratchPath.lineTo(xOffset + w * 0.43f, h * 0.155f + bobY)
            scratchPath.lineTo(xOffset + w * 0.50f, h * 0.055f + bobY)
            scratchPath.lineTo(xOffset + w * 0.57f, h * 0.155f + bobY)
            scratchPath.lineTo(xOffset + w * 0.66f, h * 0.085f + bobY)
            scratchPath.lineTo(xOffset + w * 0.68f, h * 0.225f + bobY)
            scratchPath.close()
            drawPath(path = scratchPath, color = primary)
            drawPath(
                path = scratchPath,
                color = primary.copy(alpha = 0.85f),
                style = Stroke(width = w * 0.016f, join = StrokeJoin.Round),
            )
            drawCircle(
                color = secondary,
                radius = w * 0.030f,
                center = Offset(xOffset + w * 0.50f, h * 0.165f + bobY),
            )
        }

        MascotHatStyle.ARTIST_BERET -> {
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.24f, h * 0.10f + bobY),
                size = Size(w * 0.56f, h * 0.17f),
            )
            drawRoundRect(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.29f, h * 0.225f + bobY),
                size = Size(w * 0.42f, h * 0.034f),
                cornerRadius = CornerRadius(w * 0.018f, w * 0.018f),
            )
            drawLine(
                color = primary,
                start = Offset(xOffset + w * 0.51f, h * 0.065f + bobY),
                end = Offset(xOffset + w * 0.52f, h * 0.11f + bobY),
                strokeWidth = w * 0.025f,
                cap = StrokeCap.Round,
            )
        }

        MascotHatStyle.BUNNY_EARS -> {
            drawArc(
                color = secondary,
                startAngle = 195f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(xOffset + w * 0.24f, h * 0.14f + bobY),
                size = Size(w * 0.52f, h * 0.30f),
                style = Stroke(width = w * 0.034f, cap = StrokeCap.Round),
            )
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.32f, h * 0.015f + bobY),
                size = Size(w * 0.11f, h * 0.21f),
            )
            drawOval(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.345f, h * 0.045f + bobY),
                size = Size(w * 0.06f, h * 0.15f),
            )
            drawOval(
                color = primary,
                topLeft = Offset(xOffset + w * 0.57f, h * 0.015f + bobY),
                size = Size(w * 0.11f, h * 0.21f),
            )
            drawOval(
                color = secondary,
                topLeft = Offset(xOffset + w * 0.595f, h * 0.045f + bobY),
                size = Size(w * 0.06f, h * 0.15f),
            )
        }
    }
}

private fun DrawScope.drawAnimationEffectOverlay(
    style: MascotAnimationStyle,
    phase: Float,
    primary: Color,
    secondary: Color,
    w: Float,
    h: Float,
    scratchPath: Path,
) {
    when (style) {
        MascotAnimationStyle.GENTLE_FLOAT,
        MascotAnimationStyle.CHEERFUL_BOUNCE,
        -> Unit

        MascotAnimationStyle.ORBIT_SPARKLE -> {
            val angle = phase * (2f * PI.toFloat())
            val orbitRx = w * 0.44f
            val orbitRy = h * 0.40f
            val pt0 = Offset(w * 0.50f + cos(angle) * orbitRx, h * 0.50f + sin(angle) * orbitRy)
            val pt1 = Offset(w * 0.50f + cos(angle + PI.toFloat()) * orbitRx, h * 0.50f + sin(angle + PI.toFloat()) * orbitRy)
            drawStar(scratchPath = scratchPath, color = primary, center = pt0, outerRadius = w * 0.046f)
            drawStar(scratchPath = scratchPath, color = secondary, center = pt1, outerRadius = w * 0.036f)
        }

        MascotAnimationStyle.GOLDEN_SHIMMER -> {
            val sweepX = w * (-0.10f + phase * 1.20f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, secondary.copy(alpha = 0.55f), Color.Transparent),
                    start = Offset(sweepX - w * 0.12f, h * 0.15f),
                    end = Offset(sweepX + w * 0.12f, h * 0.85f),
                ),
                start = Offset(sweepX - w * 0.08f, h * 0.12f),
                end = Offset(sweepX + w * 0.08f, h * 0.88f),
                strokeWidth = w * 0.08f,
                cap = StrokeCap.Round,
            )
            drawStar(
                scratchPath = scratchPath,
                color = primary.copy(alpha = 0.72f),
                center = Offset(w * 0.82f, h * 0.24f),
                outerRadius = w * (0.025f + 0.02f * abs(sin(phase * PI.toFloat()))),
            )
        }
    }
}

private fun DrawScope.drawStar(
    scratchPath: Path,
    color: Color,
    center: Offset,
    outerRadius: Float,
    innerRadius: Float = outerRadius * 0.45f,
    points: Int = 5,
) {
    scratchPath.rewind()
    val angleStep = (Math.PI / points).toFloat()
    var angle = (-Math.PI / 2.0).toFloat()
    for (i in 0 until points * 2) {
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + cos(angle) * r
        val y = center.y + sin(angle) * r
        if (i == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
        angle += angleStep
    }
    scratchPath.close()
    drawPath(path = scratchPath, color = color)
}

private fun DrawScope.drawLeaf(
    scratchPath: Path,
    color: Color,
    center: Offset,
    radius: Float,
) {
    scratchPath.rewind()
    scratchPath.moveTo(center.x - radius * 0.85f, center.y + radius * 0.25f)
    scratchPath.quadraticTo(center.x - radius * 0.1f, center.y - radius * 0.95f, center.x + radius * 0.85f, center.y - radius * 0.35f)
    scratchPath.quadraticTo(center.x + radius * 0.1f, center.y + radius * 0.85f, center.x - radius * 0.85f, center.y + radius * 0.25f)
    scratchPath.close()
    drawPath(path = scratchPath, color = color)
}

private fun DrawScope.drawBowtie(
    leftPath: Path,
    rightPath: Path,
    primary: Color,
    secondary: Color,
    center: Offset,
    width: Float,
    height: Float,
) {
    val halfW = width * 0.5f
    val halfH = height * 0.5f
    leftPath.rewind()
    leftPath.moveTo(center.x, center.y)
    leftPath.lineTo(center.x - halfW, center.y - halfH)
    leftPath.lineTo(center.x - halfW, center.y + halfH)
    leftPath.close()

    rightPath.rewind()
    rightPath.moveTo(center.x, center.y)
    rightPath.lineTo(center.x + halfW, center.y - halfH)
    rightPath.lineTo(center.x + halfW, center.y + halfH)
    rightPath.close()

    drawPath(leftPath, color = primary)
    drawPath(rightPath, color = primary)
    drawCircle(
        color = secondary,
        radius = height * 0.28f,
        center = center,
    )
}
