package com.lucy.app.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lucy.app.core.analytics.LucyDashboardAdvisor
import com.lucy.app.core.analytics.LucyExpression
import com.lucy.app.ui.theme.LocalReducedMotion
import com.lucy.app.ui.theme.MascotAccessory
import com.lucy.app.ui.theme.ThemeCatalog

@Composable
fun LucyMascot(
    expression: LucyExpression,
    themeId: String,
    modifier: Modifier = Modifier,
    size: Dp = 68.dp,
) {
    val reducedMotion = LocalReducedMotion.current
    val bobOffsetFraction: Float = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "lucyIdleMotion")
        val anim by transition.animateFloat(
            initialValue = -1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1600),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "lucyBob",
        )
        anim
    }

    val themeSpec = ThemeCatalog.findOrDefault(themeId)
    val outfit = themeSpec.outfit
    val hairColor = Color(0xFF3E2723)
    val skinColor = Color(0xFFFDE0C8)
    val cheekColor = Color(0xFFFCA5A5)
    val eyeColor = Color(0xFF0F172A)
    val expressionLabel = LucyDashboardAdvisor.accessibilityDescription(expression)

    Canvas(
        modifier = modifier
            .size(size)
            .semantics { contentDescription = expressionLabel },
    ) {
        val w = this.size.width
        val h = this.size.height
        val bobY = if (reducedMotion) 0f else bobOffsetFraction * (h * 0.025f)

        // Soft backdrop circle
        drawCircle(
            color = outfit.backdrop,
            radius = w * 0.47f,
            center = Offset(w * 0.5f, h * 0.52f),
        )

        // Hoodie shoulders
        drawRoundRect(
            color = outfit.hoodie,
            topLeft = Offset(w * 0.2f, h * 0.63f + bobY),
            size = Size(w * 0.6f, h * 0.30f),
            cornerRadius = CornerRadius(w * 0.24f, w * 0.24f),
        )
        // Hoodie collar rim
        drawArc(
            color = outfit.hoodieTrim,
            startAngle = 15f,
            sweepAngle = 150f,
            useCenter = false,
            topLeft = Offset(w * 0.31f, h * 0.56f + bobY),
            size = Size(w * 0.38f, h * 0.16f),
            style = Stroke(width = w * 0.045f, cap = StrokeCap.Round),
        )

        // Theme-specific outfit accessory
        drawOutfitAccessory(
            accessory = outfit.accessory,
            accent = outfit.accent,
            hoodieTrim = outfit.hoodieTrim,
            w = w,
            h = h,
            bobY = bobY,
        )

        // Waving / celebrating / excited gestures & particles
        if (
            expression == LucyExpression.WAVING ||
            expression == LucyExpression.CELEBRATING ||
            expression == LucyExpression.EXCITED
        ) {
            drawCircle(
                color = skinColor,
                radius = w * 0.075f,
                center = Offset(w * 0.85f, h * 0.52f + bobY * 1.4f),
            )
            if (expression == LucyExpression.CELEBRATING || expression == LucyExpression.EXCITED) {
                drawCircle(
                    color = outfit.accent,
                    radius = w * 0.036f,
                    center = Offset(w * 0.16f, h * 0.22f - bobY),
                )
                drawCircle(
                    color = outfit.hoodieTrim,
                    radius = w * 0.036f,
                    center = Offset(w * 0.84f, h * 0.20f + bobY),
                )
            }
        }

        // Hair back
        drawCircle(
            color = hairColor,
            radius = w * 0.27f,
            center = Offset(w * 0.5f, h * 0.40f + bobY),
        )

        // Face
        drawCircle(
            color = skinColor,
            radius = w * 0.22f,
            center = Offset(w * 0.5f, h * 0.43f + bobY),
        )

        // Bangs
        val bangsPath = Path().apply {
            moveTo(w * 0.28f, h * 0.36f + bobY)
            quadraticTo(w * 0.42f, h * 0.20f + bobY, w * 0.54f, h * 0.31f + bobY)
            quadraticTo(w * 0.64f, h * 0.21f + bobY, w * 0.72f, h * 0.36f + bobY)
            quadraticTo(w * 0.5f, h * 0.28f + bobY, w * 0.28f, h * 0.36f + bobY)
            close()
        }
        drawPath(path = bangsPath, color = hairColor)

        // Cheeks
        if (expression != LucyExpression.CONCERNED && expression != LucyExpression.SAD) {
            val cheekAlpha = if (expression == LucyExpression.LOVING) 0.78f else 0.55f
            drawCircle(
                color = cheekColor.copy(alpha = cheekAlpha),
                radius = w * 0.042f,
                center = Offset(w * 0.37f, h * 0.48f + bobY),
            )
            drawCircle(
                color = cheekColor.copy(alpha = cheekAlpha),
                radius = w * 0.042f,
                center = Offset(w * 0.63f, h * 0.48f + bobY),
            )
        }

        // Eyes & brows by expression (15 distinct states)
        val eyeY = h * 0.42f + bobY
        when (expression) {
            LucyExpression.CELEBRATING, LucyExpression.PROUD, LucyExpression.EXCITED -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.36f, eyeY - h * 0.02f),
                    size = Size(w * 0.09f, h * 0.055f),
                    style = Stroke(width = w * 0.03f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.55f, eyeY - h * 0.02f),
                    size = Size(w * 0.09f, h * 0.055f),
                    style = Stroke(width = w * 0.03f, cap = StrokeCap.Round),
                )
            }
            LucyExpression.WINKING -> {
                drawCircle(color = eyeColor, radius = w * 0.03f, center = Offset(w * 0.41f, eyeY))
                drawArc(
                    color = eyeColor,
                    startAngle = 195f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.55f, eyeY - h * 0.02f),
                    size = Size(w * 0.09f, h * 0.055f),
                    style = Stroke(width = w * 0.03f, cap = StrokeCap.Round),
                )
            }
            LucyExpression.SLEEPY -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.36f, eyeY - h * 0.01f),
                    size = Size(w * 0.09f, h * 0.045f),
                    style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
                )
                drawArc(
                    color = eyeColor,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.55f, eyeY - h * 0.01f),
                    size = Size(w * 0.09f, h * 0.045f),
                    style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
                )
                // Sleepy floating bubble
                drawCircle(
                    color = outfit.accent.copy(alpha = 0.7f),
                    radius = w * 0.032f,
                    center = Offset(w * 0.78f, h * 0.25f - bobY * 0.5f),
                )
            }
            LucyExpression.COOL -> {
                // Dark sunglasses lenses + bridge
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(w * 0.33f, eyeY - h * 0.035f),
                    size = Size(w * 0.14f, h * 0.07f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                )
                drawRoundRect(
                    color = Color(0xFF0F172A),
                    topLeft = Offset(w * 0.53f, eyeY - h * 0.035f),
                    size = Size(w * 0.14f, h * 0.07f),
                    cornerRadius = CornerRadius(w * 0.03f, w * 0.03f),
                )
                drawLine(
                    color = Color(0xFF0F172A),
                    start = Offset(w * 0.47f, eyeY - h * 0.005f),
                    end = Offset(w * 0.53f, eyeY - h * 0.005f),
                    strokeWidth = w * 0.025f,
                )
            }
            LucyExpression.SURPRISED -> {
                drawCircle(color = Color.White, radius = w * 0.042f, center = Offset(w * 0.41f, eyeY))
                drawCircle(color = Color.White, radius = w * 0.042f, center = Offset(w * 0.59f, eyeY))
                drawCircle(color = eyeColor, radius = w * 0.024f, center = Offset(w * 0.41f, eyeY))
                drawCircle(color = eyeColor, radius = w * 0.024f, center = Offset(w * 0.59f, eyeY))
            }
            LucyExpression.LOVING -> {
                drawHeart(color = Color(0xFFEF4444), center = Offset(w * 0.41f, eyeY), size = w * 0.075f)
                drawHeart(color = Color(0xFFEF4444), center = Offset(w * 0.59f, eyeY), size = w * 0.075f)
            }
            LucyExpression.DETERMINED -> {
                drawCircle(color = eyeColor, radius = w * 0.03f, center = Offset(w * 0.41f, eyeY))
                drawCircle(color = eyeColor, radius = w * 0.03f, center = Offset(w * 0.59f, eyeY))
                drawLine(
                    color = hairColor,
                    start = Offset(w * 0.35f, eyeY - h * 0.055f),
                    end = Offset(w * 0.45f, eyeY - h * 0.035f),
                    strokeWidth = w * 0.024f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = hairColor,
                    start = Offset(w * 0.65f, eyeY - h * 0.055f),
                    end = Offset(w * 0.55f, eyeY - h * 0.035f),
                    strokeWidth = w * 0.024f,
                    cap = StrokeCap.Round,
                )
            }
            LucyExpression.CONCERNED, LucyExpression.SAD -> {
                drawCircle(color = eyeColor, radius = w * 0.028f, center = Offset(w * 0.41f, eyeY))
                drawCircle(color = eyeColor, radius = w * 0.028f, center = Offset(w * 0.59f, eyeY))
                drawLine(
                    color = hairColor,
                    start = Offset(w * 0.36f, eyeY - h * 0.042f),
                    end = Offset(w * 0.44f, eyeY - h * 0.058f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = hairColor,
                    start = Offset(w * 0.64f, eyeY - h * 0.042f),
                    end = Offset(w * 0.56f, eyeY - h * 0.058f),
                    strokeWidth = w * 0.022f,
                    cap = StrokeCap.Round,
                )
                if (expression == LucyExpression.SAD) {
                    drawCircle(
                        color = Color(0xFF38BDF8),
                        radius = w * 0.018f,
                        center = Offset(w * 0.38f, eyeY + h * 0.055f),
                    )
                }
            }
            LucyExpression.THINKING -> {
                drawCircle(color = eyeColor, radius = w * 0.028f, center = Offset(w * 0.41f, eyeY - h * 0.01f))
                drawCircle(color = eyeColor, radius = w * 0.028f, center = Offset(w * 0.59f, eyeY - h * 0.01f))
                drawCircle(
                    color = Color(0xFF94A3B8),
                    radius = w * 0.024f,
                    center = Offset(w * 0.80f, h * 0.24f - bobY),
                )
            }
            else -> {
                drawCircle(color = eyeColor, radius = w * 0.03f, center = Offset(w * 0.41f, eyeY))
                drawCircle(color = eyeColor, radius = w * 0.03f, center = Offset(w * 0.59f, eyeY))
            }
        }

        // Mouth by expression
        when (expression) {
            LucyExpression.CONCERNED, LucyExpression.SAD -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 200f,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(w * 0.44f, h * 0.52f + bobY),
                    size = Size(w * 0.12f, h * 0.05f),
                    style = Stroke(width = w * 0.026f, cap = StrokeCap.Round),
                )
            }
            LucyExpression.THINKING, LucyExpression.SLEEPY -> {
                drawLine(
                    color = eyeColor,
                    start = Offset(w * 0.45f, h * 0.53f + bobY),
                    end = Offset(w * 0.55f, h * 0.525f + bobY),
                    strokeWidth = w * 0.026f,
                    cap = StrokeCap.Round,
                )
            }
            LucyExpression.SURPRISED -> {
                drawOval(
                    color = eyeColor,
                    topLeft = Offset(w * 0.465f, h * 0.495f + bobY),
                    size = Size(w * 0.07f, h * 0.065f),
                )
            }
            LucyExpression.EXCITED, LucyExpression.CELEBRATING -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 0f,
                    sweepAngle = 180f,
                    useCenter = true,
                    topLeft = Offset(w * 0.42f, h * 0.485f + bobY),
                    size = Size(w * 0.16f, h * 0.08f),
                )
            }
            LucyExpression.DETERMINED -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 10f,
                    sweepAngle = 145f,
                    useCenter = false,
                    topLeft = Offset(w * 0.43f, h * 0.495f + bobY),
                    size = Size(w * 0.14f, h * 0.05f),
                    style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
                )
            }
            else -> {
                drawArc(
                    color = eyeColor,
                    startAngle = 15f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(w * 0.43f, h * 0.485f + bobY),
                    size = Size(w * 0.14f, h * 0.07f),
                    style = Stroke(width = w * 0.028f, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun DrawScope.drawOutfitAccessory(
    accessory: MascotAccessory,
    accent: Color,
    hoodieTrim: Color,
    w: Float,
    h: Float,
    bobY: Float,
) {
    when (accessory) {
        MascotAccessory.NONE -> Unit
        MascotAccessory.STAR_PIN -> {
            drawCircle(
                color = accent,
                radius = w * 0.036f,
                center = Offset(w * 0.33f, h * 0.74f + bobY),
            )
        }
        MascotAccessory.LEAF_PIN -> {
            drawOval(
                color = hoodieTrim,
                topLeft = Offset(w * 0.30f, h * 0.71f + bobY),
                size = Size(w * 0.07f, h * 0.045f),
            )
        }
        MascotAccessory.SCARF -> {
            drawRoundRect(
                color = accent,
                topLeft = Offset(w * 0.30f, h * 0.62f + bobY),
                size = Size(w * 0.40f, h * 0.085f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f),
            )
        }
        MascotAccessory.HEADSET -> {
            drawArc(
                color = accent,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = false,
                topLeft = Offset(w * 0.21f, h * 0.13f + bobY),
                size = Size(w * 0.58f, h * 0.52f),
                style = Stroke(width = w * 0.032f, cap = StrokeCap.Round),
            )
            drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.22f, h * 0.41f + bobY))
            drawCircle(color = accent, radius = w * 0.045f, center = Offset(w * 0.78f, h * 0.41f + bobY))
        }
        MascotAccessory.GLASSES -> {
            drawCircle(
                color = accent,
                radius = w * 0.032f,
                center = Offset(w * 0.66f, h * 0.75f + bobY),
            )
        }
    }
}

private fun DrawScope.drawHeart(
    color: Color,
    center: Offset,
    size: Float,
) {
    val half = size * 0.5f
    val path = Path().apply {
        moveTo(center.x, center.y + half * 0.75f)
        cubicTo(
            center.x - size * 0.85f,
            center.y + half * 0.15f,
            center.x - half * 0.9f,
            center.y - half * 0.8f,
            center.x,
            center.y - half * 0.25f,
        )
        cubicTo(
            center.x + half * 0.9f,
            center.y - half * 0.8f,
            center.x + size * 0.85f,
            center.y + half * 0.15f,
            center.x,
            center.y + half * 0.75f,
        )
        close()
    }
    drawPath(path, color = color)
}

@Composable
fun LucyAdvisorBanner(
    title: String?,
    message: String,
    expression: LucyExpression,
    themeId: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LucyMascot(
                expression = expression,
                themeId = themeId,
                size = 64.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
