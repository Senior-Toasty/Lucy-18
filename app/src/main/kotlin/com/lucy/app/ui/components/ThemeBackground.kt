package com.lucy.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.LocalThemeSpec
import com.lucy.app.ui.theme.ParticleStyle
import com.lucy.app.ui.theme.ParticleThemeConfig
import com.lucy.app.ui.theme.ThemeAnimationConfig
import com.lucy.app.ui.theme.ThemeAnimationStyle
import com.lucy.app.ui.theme.ThemeSpec
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class AmbientParticle(
    val id: Int,
    val baseXFraction: Float,
    val baseYFraction: Float,
    val radiusFraction: Float,
    val speedCycles: Float,
    val driftAmplitude: Float,
    val phaseOffset: Float,
    val useSecondaryColor: Boolean,
)

data class ParticlePosition(
    val xPx: Float,
    val yPx: Float,
    val radiusPx: Float,
    val rotationDeg: Float,
    val useSecondaryColor: Boolean,
)

private class ThemeCanvasCache(
    particleConfig: ParticleThemeConfig,
    animConfig: ThemeAnimationConfig,
    isDarkTheme: Boolean,
) {
    val baseAlpha = if (isDarkTheme) 0.16f else 0.14f
    val primaryParticleColor = particleConfig.primaryColor.copy(alpha = baseAlpha)
    val secondaryParticleColor = particleConfig.secondaryColor.copy(alpha = baseAlpha)
    val primaryRingColor = particleConfig.primaryColor.copy(alpha = baseAlpha * 1.3f)
    val secondaryRingColor = particleConfig.secondaryColor.copy(alpha = baseAlpha * 1.3f)
    val primaryBubbleColor = particleConfig.primaryColor.copy(alpha = baseAlpha * 0.5f)
    val secondaryBubbleColor = particleConfig.secondaryColor.copy(alpha = baseAlpha * 0.5f)
    val emberCoreColor = Color.White.copy(alpha = baseAlpha * 0.6f)

    val pColor = particleConfig.primaryColor
    val sColor = particleConfig.secondaryColor
    val tColor = animConfig.tertiaryColor ?: particleConfig.primaryColor
    val layerAlpha = if (isDarkTheme) 0.14f else 0.10f

    val pRadialColors = listOf(pColor.copy(alpha = layerAlpha), Color.Transparent)
    val sRadialColors = listOf(sColor.copy(alpha = layerAlpha), Color.Transparent)
    val pBokehColors = listOf(pColor.copy(alpha = layerAlpha * 1.15f), Color.Transparent)
    val sBokehColors = listOf(sColor.copy(alpha = layerAlpha * 1.15f), Color.Transparent)
    val tBokehColors = listOf(tColor.copy(alpha = layerAlpha * 1.15f), Color.Transparent)
    val starfieldColors = listOf(
        Color.Transparent,
        pColor.copy(alpha = layerAlpha * 0.8f),
        sColor.copy(alpha = layerAlpha * 0.6f),
        Color.Transparent,
    )
    val luxuryPrismColors = listOf(
        Color.Transparent,
        pColor.copy(alpha = layerAlpha * 1.1f),
        tColor.copy(alpha = layerAlpha * 0.8f),
        Color.Transparent,
    )
    val pRayColors = listOf(pColor.copy(alpha = layerAlpha * 1.3f), Color.Transparent)
    val sRayColors = listOf(sColor.copy(alpha = layerAlpha * 1.3f), Color.Transparent)

    val pRibbonColor = pColor.copy(alpha = layerAlpha * 0.9f)
    val sRibbonColor = sColor.copy(alpha = layerAlpha * 0.9f)
    val tRibbonColor = tColor.copy(alpha = layerAlpha * 0.9f)

    val pOrbitRingColor = pColor.copy(alpha = layerAlpha * 1.1f)
    val sOrbitRingColor = sColor.copy(alpha = layerAlpha * 1.1f)
    val tPlanetColor = tColor.copy(alpha = layerAlpha * 1.8f)

    val pGridColor = pColor.copy(alpha = layerAlpha * 0.85f)
    val sGridColor = sColor.copy(alpha = layerAlpha * 0.85f)

    val pCircuitVColor = pColor.copy(alpha = layerAlpha * 0.7f)
    val sCircuitPulseColor = sColor.copy(alpha = layerAlpha * 1.6f)
    val tCircuitHColor = tColor.copy(alpha = layerAlpha * 0.45f)

    val pPrecipColor = pColor.copy(alpha = layerAlpha * 1.2f)
    val sPrecipColor = sColor.copy(alpha = layerAlpha * 1.2f)

    val strokeCoin = Stroke(width = 1.5f)
    val strokeBubble = Stroke(width = 2f)
    val strokeTessellation = Stroke(width = 1.6f)
    val strokeCaustic = Stroke(width = 2.5f, cap = StrokeCap.Round)
    val strokeBotanical = Stroke(width = 2.2f, cap = StrokeCap.Round)
    val strokeRipple = Stroke(width = 2.2f)
}

object ParticleEngine {
    const val DEFAULT_PARTICLE_COUNT = 18

    fun seedParticles(
        themeId: String,
        count: Int = DEFAULT_PARTICLE_COUNT,
    ): List<AmbientParticle> {
        val rng = Random(themeId.hashCode())
        return List(count.coerceAtLeast(0)) { index ->
            AmbientParticle(
                id = index,
                baseXFraction = rng.nextFloat(),
                baseYFraction = rng.nextFloat(),
                radiusFraction = 0.008f + rng.nextFloat() * 0.012f,
                speedCycles = 1f + rng.nextInt(3).toFloat(),
                driftAmplitude = 0.02f + rng.nextFloat() * 0.04f,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                useSecondaryColor = index % 3 == 0,
            )
        }
    }

    fun step(
        particles: List<AmbientParticle>,
        progressFraction: Float,
        widthPx: Float,
        heightPx: Float,
        style: ParticleStyle,
        reducedMotion: Boolean,
    ): List<ParticlePosition> {
        if (widthPx <= 0f || heightPx <= 0f) return emptyList()
        val effectiveProgress = if (reducedMotion) 0f else progressFraction.coerceIn(0f, 1f)
        val minDim = minOf(widthPx, heightPx)
        val upward = style == ParticleStyle.BUBBLES || style == ParticleStyle.EMBERS

        return particles.map { p ->
            val verticalShift = effectiveProgress * p.speedCycles
            val rawY = if (upward) {
                p.baseYFraction - verticalShift
            } else {
                p.baseYFraction + verticalShift
            }
            val wrappedY = ((rawY % 1f) + 1f) % 1f
            val sway = if (reducedMotion) {
                0f
            } else {
                sin((effectiveProgress * 2f * PI.toFloat()) + p.phaseOffset) * p.driftAmplitude
            }
            val wrappedX = (((p.baseXFraction + sway) % 1f) + 1f) % 1f
            val rotation = if (reducedMotion) {
                (p.phaseOffset * 180f / PI.toFloat()) % 360f
            } else {
                ((effectiveProgress * 360f) + (p.phaseOffset * 180f / PI.toFloat())) % 360f
            }
            ParticlePosition(
                xPx = wrappedX * widthPx,
                yPx = wrappedY * heightPx,
                radiusPx = (p.radiusFraction * minDim).coerceAtLeast(3f),
                rotationDeg = rotation,
                useSecondaryColor = p.useSecondaryColor,
            )
        }
    }

    fun stepInto(
        particles: List<AmbientParticle>,
        progressFraction: Float,
        widthPx: Float,
        heightPx: Float,
        style: ParticleStyle,
        reducedMotion: Boolean,
        outX: FloatArray,
        outY: FloatArray,
        outRadius: FloatArray,
        outRotation: FloatArray,
    ): Int {
        if (widthPx <= 0f || heightPx <= 0f) return 0
        val count = minOf(particles.size, outX.size, outY.size, outRadius.size, outRotation.size)
        val effectiveProgress = if (reducedMotion) 0f else progressFraction.coerceIn(0f, 1f)
        val minDim = minOf(widthPx, heightPx)
        val upward = style == ParticleStyle.BUBBLES || style == ParticleStyle.EMBERS
        val twoPi = 2f * PI.toFloat()

        for (i in 0 until count) {
            val p = particles[i]
            val verticalShift = effectiveProgress * p.speedCycles
            val rawY = if (upward) p.baseYFraction - verticalShift else p.baseYFraction + verticalShift
            val wrappedY = ((rawY % 1f) + 1f) % 1f
            val sway = if (reducedMotion) {
                0f
            } else {
                sin((effectiveProgress * twoPi) + p.phaseOffset) * p.driftAmplitude
            }
            val wrappedX = (((p.baseXFraction + sway) % 1f) + 1f) % 1f
            val rotation = if (reducedMotion) {
                (p.phaseOffset * 180f / PI.toFloat()) % 360f
            } else {
                ((effectiveProgress * 360f) + (p.phaseOffset * 180f / PI.toFloat())) % 360f
            }
            outX[i] = wrappedX * widthPx
            outY[i] = wrappedY * heightPx
            outRadius[i] = (p.radiusFraction * minDim).coerceAtLeast(3f)
            outRotation[i] = rotation
        }
        return count
    }
}

@Composable
fun ThemeBackground(
    particlesEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    themeOverride: ThemeSpec? = null,
) {
    val theme = themeOverride ?: LocalThemeSpec.current
    val reducedMotion = LocalReducedMotion.current
    val particleConfig = theme.particles
    val animConfig = theme.animation

    if (!particlesEnabled) return

    val particles = remember(theme.id, animConfig.motifCount) {
        ParticleEngine.seedParticles(theme.id, count = animConfig.motifCount.coerceIn(8, 24))
    }
    val canvasCache = remember(particleConfig, animConfig, theme.isDark) {
        ThemeCanvasCache(particleConfig, animConfig, theme.isDark)
    }

    val durationMs = (16_000f / animConfig.speedFactor.coerceIn(0.4f, 1.8f)).toInt().coerceIn(7_000, 28_000)

    val cycleFraction: Float = if (reducedMotion) {
        0.18f
    } else {
        val transition = rememberInfiniteTransition(label = "themeParticleMotion")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "particleCycle",
        )
        anim
    }

    val scratchPath = remember { Path() }
    val secondaryPath = remember { Path() }
    val xBuf = remember(particles.size) { FloatArray(particles.size) }
    val yBuf = remember(particles.size) { FloatArray(particles.size) }
    val radiusBuf = remember(particles.size) { FloatArray(particles.size) }
    val rotationBuf = remember(particles.size) { FloatArray(particles.size) }
    val descText = remember(theme.name, particleConfig.style) {
        "${theme.name} ambient ${particleConfig.style.label}"
    }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                contentDescription = descText
            },
    ) {
        val count = ParticleEngine.stepInto(
            particles = particles,
            progressFraction = cycleFraction,
            widthPx = size.width,
            heightPx = size.height,
            style = particleConfig.style,
            reducedMotion = reducedMotion,
            outX = xBuf,
            outY = yBuf,
            outRadius = radiusBuf,
            outRotation = rotationBuf,
        )

        drawProceduralThemeBackdrop(
            animConfig = animConfig,
            cache = canvasCache,
            progress = cycleFraction,
            scratchPath = scratchPath,
            secondaryPath = secondaryPath,
        )

        drawAmbientParticles(
            particles = particles,
            count = count,
            xBuf = xBuf,
            yBuf = yBuf,
            radiusBuf = radiusBuf,
            rotationBuf = rotationBuf,
            starPath = scratchPath,
            style = particleConfig.style,
            cache = canvasCache,
        )
    }
}

/**
 * Static miniature preview canvas used inside theme grid cards (zero active animation loop overhead).
 */
@Composable
fun ThemePreviewMiniCanvas(
    theme: ThemeSpec,
    modifier: Modifier = Modifier,
) {
    val particles = remember(theme.id) {
        ParticleEngine.seedParticles(theme.id, count = 10)
    }
    val canvasCache = remember(theme.particles, theme.animation, theme.isDark) {
        ThemeCanvasCache(theme.particles, theme.animation, theme.isDark)
    }
    val scratchPath = remember { Path() }
    val secondaryPath = remember { Path() }
    val xBuf = remember(particles.size) { FloatArray(particles.size) }
    val yBuf = remember(particles.size) { FloatArray(particles.size) }
    val radiusBuf = remember(particles.size) { FloatArray(particles.size) }
    val rotationBuf = remember(particles.size) { FloatArray(particles.size) }

    Canvas(modifier = modifier) {
        drawRect(color = theme.colorScheme.background)
        val count = ParticleEngine.stepInto(
            particles = particles,
            progressFraction = 0.24f,
            widthPx = size.width,
            heightPx = size.height,
            style = theme.particles.style,
            reducedMotion = false,
            outX = xBuf,
            outY = yBuf,
            outRadius = radiusBuf,
            outRotation = rotationBuf,
        )
        drawProceduralThemeBackdrop(
            animConfig = theme.animation,
            cache = canvasCache,
            progress = 0.24f,
            scratchPath = scratchPath,
            secondaryPath = secondaryPath,
        )
        drawAmbientParticles(
            particles = particles,
            count = count,
            xBuf = xBuf,
            yBuf = yBuf,
            radiusBuf = radiusBuf,
            rotationBuf = rotationBuf,
            starPath = scratchPath,
            style = theme.particles.style,
            cache = canvasCache,
        )
    }
}

private fun DrawScope.drawProceduralThemeBackdrop(
    animConfig: ThemeAnimationConfig,
    cache: ThemeCanvasCache,
    progress: Float,
    scratchPath: Path,
    secondaryPath: Path,
) {
    if (size.width <= 0f || size.height <= 0f) return
    val twoPi = 2f * PI.toFloat()
    val phase = progress * twoPi
    val layerAlpha = cache.layerAlpha

    when (animConfig.style) {
        ThemeAnimationStyle.COINS_TUMBLE -> {
            val bandY = size.height * (0.25f + 0.08f * sin(phase) * animConfig.amplitude)
            val cx = Offset(size.width * 0.82f, bandY)
            val rad = size.minDimension * 0.55f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = cache.pRadialColors,
                    center = cx,
                    radius = rad,
                ),
                radius = rad,
                center = cx,
            )
        }

        ThemeAnimationStyle.STARFIELD_PARALLAX -> {
            rotate(degrees = animConfig.angleDeg, pivot = center) {
                val bandOffset = size.height * (0.35f + 0.05f * cos(phase))
                drawRect(
                    brush = Brush.linearGradient(
                        colors = cache.starfieldColors,
                        start = Offset(0f, bandOffset - size.height * 0.2f),
                        end = Offset(size.width, bandOffset + size.height * 0.2f),
                    ),
                )
            }
        }

        ThemeAnimationStyle.AURORA_RIBBONS -> {
            val stroke = Stroke(width = size.minDimension * 0.055f, cap = StrokeCap.Round)
            val ribbons = 3
            for (r in 0 until ribbons) {
                scratchPath.rewind()
                val baseY = size.height * (0.22f + r * 0.22f)
                val amp = size.height * 0.07f * animConfig.amplitude
                val freq = animConfig.frequency * (1.5f + r * 0.4f)
                val steps = 16
                for (s in 0..steps) {
                    val x = (s.toFloat() / steps) * size.width
                    val y = baseY + sin((s.toFloat() / steps) * twoPi * freq + phase + r * 1.4f) * amp
                    if (s == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
                }
                val ribbonColor = when (r % 3) {
                    0 -> cache.pRibbonColor
                    1 -> cache.sRibbonColor
                    else -> cache.tRibbonColor
                }
                drawPath(
                    path = scratchPath,
                    color = ribbonColor,
                    style = stroke,
                )
            }
        }

        ThemeAnimationStyle.CELESTIAL_ORBITS -> {
            val orbitCenter = Offset(size.width * 0.78f, size.height * 0.24f)
            val baseR = size.minDimension * 0.22f
            for (ring in 1..3) {
                val radius = baseR * ring * 0.72f
                drawCircle(
                    color = if (ring % 2 == 0) cache.sOrbitRingColor else cache.pOrbitRingColor,
                    radius = radius,
                    center = orbitCenter,
                    style = cache.strokeBubble,
                )
                val planetAngle = phase * (4 - ring) * 0.5f + ring * 1.2f
                val px = orbitCenter.x + cos(planetAngle) * radius
                val py = orbitCenter.y + sin(planetAngle) * radius
                drawCircle(
                    color = cache.tPlanetColor,
                    radius = 5f + ring * 1.5f,
                    center = Offset(px, py),
                )
            }
        }

        ThemeAnimationStyle.FLUID_BOKEH -> {
            val blobs = 5
            for (b in 0 until blobs) {
                val bx = size.width * ((0.18f + b * 0.19f + 0.06f * sin(phase + b * 1.3f)) % 1f)
                val by = size.height * ((0.2f + (b * 0.27f % 0.65f) + 0.07f * cos(phase * 0.8f + b)) % 1f)
                val r = size.minDimension * (0.16f + (b % 3) * 0.06f) * animConfig.amplitude
                val cx = Offset(bx, by)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = if (b % 2 == 0) cache.pBokehColors else cache.sBokehColors,
                        center = cx,
                        radius = r,
                    ),
                    radius = r,
                    center = cx,
                )
            }
        }

        ThemeAnimationStyle.GEOMETRIC_TESSELLATION -> {
            val step = (size.minDimension * 0.24f).coerceAtLeast(36f)
            val cols = (size.width / step).toInt().coerceIn(2, 8)
            val rows = (size.height / step).toInt().coerceIn(2, 10)
            val rotOffset = progress * 90f + animConfig.angleDeg
            for (r in 0..rows) {
                for (c in 0..cols) {
                    if ((r + c) % 2 == 0) {
                        val cx = c * step
                        val cy = r * step
                        val half = step * 0.26f
                        rotate(degrees = rotOffset, pivot = Offset(cx, cy)) {
                            scratchPath.rewind()
                            scratchPath.moveTo(cx, cy - half)
                            scratchPath.lineTo(cx + half, cy)
                            scratchPath.lineTo(cx, cy + half)
                            scratchPath.lineTo(cx - half, cy)
                            scratchPath.close()
                            drawPath(
                                path = scratchPath,
                                color = if (r % 2 == 0) cache.pGridColor else cache.sGridColor,
                                style = cache.strokeTessellation,
                            )
                        }
                    }
                }
            }
        }

        ThemeAnimationStyle.OCEAN_CAUSTICS -> {
            for (w in 0..3) {
                scratchPath.rewind()
                val baseY = size.height * (0.28f + w * 0.16f)
                val steps = 14
                for (i in 0..steps) {
                    val x = (i.toFloat() / steps) * size.width
                    val y = baseY +
                        sin((i.toFloat() / steps) * twoPi * 2f * animConfig.frequency + phase + w) *
                        size.height * 0.03f * animConfig.amplitude
                    if (i == 0) scratchPath.moveTo(x, y) else scratchPath.lineTo(x, y)
                }
                drawPath(
                    path = scratchPath,
                    color = if (w % 2 == 0) cache.pOrbitRingColor else cache.sOrbitRingColor,
                    style = cache.strokeCaustic,
                )
            }
        }

        ThemeAnimationStyle.CYBER_CIRCUIT -> {
            val gridStep = (size.minDimension * 0.2f).coerceAtLeast(32f)
            val pulsePos = progress * size.height
            var x = gridStep * 0.5f
            while (x < size.width) {
                drawLine(
                    color = cache.pCircuitVColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1.2f,
                )
                drawCircle(
                    color = cache.sCircuitPulseColor,
                    radius = 3.5f,
                    center = Offset(x, (pulsePos + x) % size.height),
                )
                x += gridStep
            }
            var y = gridStep * 0.5f
            while (y < size.height) {
                drawLine(
                    color = cache.tCircuitHColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.0f,
                )
                y += gridStep
            }
        }

        ThemeAnimationStyle.BOTANICAL_DRIFT -> {
            val arcs = 4
            for (a in 0 until arcs) {
                val sway = sin(phase + a * 1.1f) * size.width * 0.04f
                val startX = size.width * (0.15f + a * 0.24f)
                secondaryPath.rewind()
                secondaryPath.moveTo(startX, size.height)
                secondaryPath.quadraticTo(
                    startX + sway,
                    size.height * 0.55f,
                    startX + sway * 1.4f,
                    size.height * 0.15f,
                )
                drawPath(
                    path = secondaryPath,
                    color = if (a % 2 == 0) cache.pGridColor else cache.sGridColor,
                    style = cache.strokeBotanical,
                )
            }
        }

        ThemeAnimationStyle.PRECIPITATION_RAIN_SNOW -> {
            val streaks = 10
            val angleRad = animConfig.angleDeg * (PI.toFloat() / 180f)
            val dx = sin(angleRad) * size.minDimension * 0.12f
            val dy = cos(angleRad) * size.minDimension * 0.12f
            for (i in 0 until streaks) {
                val fracX = ((i * 0.137f + progress * 0.35f) % 1f)
                val fracY = ((i * 0.211f + progress * 1.3f) % 1f)
                val sx = fracX * size.width
                val sy = fracY * size.height
                drawLine(
                    color = if (i % 2 == 0) cache.pPrecipColor else cache.sPrecipColor,
                    start = Offset(sx, sy),
                    end = Offset(sx + dx, sy + dy),
                    strokeWidth = 2f,
                    cap = StrokeCap.Round,
                )
            }
        }

        ThemeAnimationStyle.VOLUMETRIC_RAYS -> {
            val origin = Offset(size.width * 0.15f, -size.height * 0.1f)
            val rayLen = size.maxDimension * 1.3f
            val strokeW = size.minDimension * 0.10f
            for (ray in 0 until 4) {
                val sweep = (ray * 14f + sin(phase + ray) * 4f + animConfig.angleDeg) * (PI.toFloat() / 180f)
                val ex = origin.x + cos(sweep + 0.65f) * rayLen
                val ey = origin.y + sin(sweep + 0.65f) * rayLen
                val endPt = Offset(ex, ey)
                drawLine(
                    brush = Brush.linearGradient(
                        colors = if (ray % 2 == 0) cache.pRayColors else cache.sRayColors,
                        start = origin,
                        end = endPt,
                    ),
                    start = origin,
                    end = endPt,
                    strokeWidth = strokeW,
                )
            }
        }

        ThemeAnimationStyle.WATERCOLOR_WASH -> {
            val c0 = Offset(size.width * (0.25f + 0.05f * sin(phase)), size.height * 0.28f)
            val c1 = Offset(size.width * (0.75f + 0.05f * cos(phase)), size.height * 0.42f)
            val c2 = Offset(size.width * 0.45f, size.height * (0.76f + 0.04f * sin(phase)))

            val r0 = size.minDimension * 0.36f
            drawCircle(
                brush = Brush.radialGradient(colors = cache.pBokehColors, center = c0, radius = r0),
                radius = r0,
                center = c0,
            )
            val r1 = size.minDimension * 0.42f
            drawCircle(
                brush = Brush.radialGradient(colors = cache.sBokehColors, center = c1, radius = r1),
                radius = r1,
                center = c1,
            )
            val r2 = size.minDimension * 0.48f
            drawCircle(
                brush = Brush.radialGradient(colors = cache.tBokehColors, center = c2, radius = r2),
                radius = r2,
                center = c2,
            )
        }

        ThemeAnimationStyle.MINIMAL_RIPPLES -> {
            val rippleCenter = Offset(size.width * 0.5f, size.height * 0.42f)
            val maxR = size.minDimension * 0.52f
            for (ring in 0 until 3) {
                val rFrac = (progress + ring / 3f) % 1f
                val alpha = (1f - rFrac) * layerAlpha * 1.4f
                val baseColor = if (ring % 2 == 0) cache.pColor else cache.sColor
                drawCircle(
                    color = baseColor.copy(alpha = alpha),
                    radius = (rFrac * maxR).coerceAtLeast(8f),
                    center = rippleCenter,
                    style = cache.strokeRipple,
                )
            }
        }

        ThemeAnimationStyle.LUXURY_PRISM -> {
            val sweepCenter = size.width * ((progress * 1.5f) - 0.25f)
            rotate(degrees = animConfig.angleDeg, pivot = center) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = cache.luxuryPrismColors,
                        start = Offset(sweepCenter - size.width * 0.25f, 0f),
                        end = Offset(sweepCenter + size.width * 0.25f, size.height),
                    ),
                )
            }
        }
    }
}

private fun DrawScope.drawAmbientParticles(
    particles: List<AmbientParticle>,
    count: Int,
    xBuf: FloatArray,
    yBuf: FloatArray,
    radiusBuf: FloatArray,
    rotationBuf: FloatArray,
    starPath: Path,
    style: ParticleStyle,
    cache: ThemeCanvasCache,
) {
    for (i in 0 until count) {
        val useSecondary = particles[i].useSecondaryColor
        val color = if (useSecondary) cache.secondaryParticleColor else cache.primaryParticleColor
        val x = xBuf[i]
        val y = yBuf[i]
        val radius = radiusBuf[i]
        val rotationDeg = rotationBuf[i]
        val center = Offset(x, y)

        when (style) {
            ParticleStyle.COINS -> {
                drawCircle(color = color, radius = radius, center = center)
                drawCircle(
                    color = if (useSecondary) cache.secondaryRingColor else cache.primaryRingColor,
                    radius = radius * 0.55f,
                    center = center,
                    style = cache.strokeCoin,
                )
            }
            ParticleStyle.STARS, ParticleStyle.SPARKLES -> {
                rotate(degrees = rotationDeg, pivot = center) {
                    fillFourPointStarPath(starPath, center, radius * 1.25f)
                    drawPath(starPath, color = color)
                }
            }
            ParticleStyle.SAKURA -> {
                rotate(degrees = rotationDeg, pivot = center) {
                    drawOval(
                        color = color,
                        topLeft = Offset(x - radius, y - radius * 0.6f),
                        size = Size(radius * 2f, radius * 1.2f),
                    )
                }
            }
            ParticleStyle.BUBBLES -> {
                drawCircle(
                    color = color,
                    radius = radius,
                    center = center,
                    style = cache.strokeBubble,
                )
                drawCircle(
                    color = if (useSecondary) cache.secondaryBubbleColor else cache.primaryBubbleColor,
                    radius = radius * 0.35f,
                    center = Offset(x - radius * 0.3f, y - radius * 0.3f),
                )
            }
            ParticleStyle.SNOW -> {
                drawCircle(color = color, radius = radius * 0.75f, center = center)
            }
            ParticleStyle.EMBERS -> {
                drawCircle(color = color, radius = radius * 0.65f, center = center)
                drawCircle(
                    color = cache.emberCoreColor,
                    radius = radius * 0.25f,
                    center = center,
                )
            }
        }
    }
}

private fun fillFourPointStarPath(path: Path, center: Offset, outerRadius: Float) {
    path.rewind()
    val innerRadius = outerRadius * 0.36f
    for (i in 0 until 8) {
        val angle = (i * PI / 4.0).toFloat()
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + r * cos(angle)
        val y = center.y + r * sin(angle)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
}
