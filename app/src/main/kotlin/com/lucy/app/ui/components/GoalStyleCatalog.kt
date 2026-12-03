package com.lucy.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LaptopMac
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class GoalIconOption(
    val id: String,
    val label: String,
    val icon: ImageVector,
)

data class ColorSwatchOption(
    val hex: String,
    val label: String,
    val color: Color,
)

object GoalStyleCatalog {
    // 12 goal icons (X-08)
    val ICONS: List<GoalIconOption> = listOf(
        GoalIconOption("target", "Target", Icons.Outlined.TrackChanges),
        GoalIconOption("savings", "Savings", Icons.Outlined.Savings),
        GoalIconOption("emergency", "Emergency", Icons.Outlined.HealthAndSafety),
        GoalIconOption("travel", "Travel", Icons.Outlined.Flight),
        GoalIconOption("home", "Home", Icons.Outlined.Home),
        GoalIconOption("car", "Car", Icons.Outlined.DirectionsCar),
        GoalIconOption("tech", "Tech", Icons.Outlined.LaptopMac),
        GoalIconOption("education", "Education", Icons.Outlined.School),
        GoalIconOption("health", "Wellness", Icons.Outlined.FavoriteBorder),
        GoalIconOption("gift", "Gift", Icons.Outlined.CardGiftcard),
        GoalIconOption("shopping", "Purchase", Icons.Outlined.ShoppingBag),
        GoalIconOption("dream", "Dream", Icons.Outlined.AutoAwesome),
    )

    // 6 goal colors (X-08)
    val GOAL_COLORS: List<ColorSwatchOption> = listOf(
        ColorSwatchOption("#f59e0b", "Amber", Color(0xFFF59E0B)),
        ColorSwatchOption("#10b981", "Emerald", Color(0xFF10B981)),
        ColorSwatchOption("#3b82f6", "Ocean", Color(0xFF3B82F6)),
        ColorSwatchOption("#8b5cf6", "Violet", Color(0xFF8B5CF6)),
        ColorSwatchOption("#ec4899", "Rose", Color(0xFFEC4899)),
        ColorSwatchOption("#f97316", "Coral", Color(0xFFF97316)),
    )

    val CATEGORY_COLORS: List<ColorSwatchOption> = GOAL_COLORS + listOf(
        ColorSwatchOption("#06b6d4", "Cyan", Color(0xFF06B6D4)),
        ColorSwatchOption("#ef4444", "Crimson", Color(0xFFEF4444)),
        ColorSwatchOption("#14b8a6", "Teal", Color(0xFF14B8A6)),
        ColorSwatchOption("#64748b", "Slate", Color(0xFF64748B)),
    )

    val CATEGORY_EMOJI_PRESETS: List<String> = listOf(
        "🍔", "🛒", "🚗", "🎬", "🛍️", "⚡", "🏥", "📚",
        "💼", "💻", "📈", "🎁", "☕", "🐾", "🏠", "✈️",
    )

    fun iconFor(id: String): GoalIconOption =
        ICONS.firstOrNull { it.id == id } ?: ICONS.first()

    fun parseHexColor(hex: String, fallback: Color = Color(0xFFF59E0B)): Color {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return fallback
        val rgb = clean.toLongOrNull(16) ?: return fallback
        return Color((0xFF000000L or rgb).toInt())
    }
}
