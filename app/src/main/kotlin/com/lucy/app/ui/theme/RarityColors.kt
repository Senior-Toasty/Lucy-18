package com.lucy.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import uniffi.lucy_core.AchievementRarity

@Immutable
data class RarityPalette(
    val label: String,
    val accent: Color,
    val container: Color,
    val onContainer: Color,
)

object RarityColors {
    fun palette(rarity: AchievementRarity, darkTheme: Boolean = false): RarityPalette =
        when (rarity) {
            AchievementRarity.COMMON -> if (darkTheme) {
                RarityPalette("Common", Color(0xFF94A3B8), Color(0xFF334155), Color(0xFFE2E8F0))
            } else {
                RarityPalette("Common", Color(0xFF64748B), Color(0xFFF1F5F9), Color(0xFF334155))
            }

            AchievementRarity.UNCOMMON -> if (darkTheme) {
                RarityPalette("Uncommon", Color(0xFF34D399), Color(0xFF064E3B), Color(0xFFA7F3D0))
            } else {
                RarityPalette("Uncommon", Color(0xFF10B981), Color(0xFFD1FAE5), Color(0xFF065F46))
            }

            AchievementRarity.RARE -> if (darkTheme) {
                RarityPalette("Rare", Color(0xFF60A5FA), Color(0xFF1E3A8A), Color(0xFFBFDBFE))
            } else {
                RarityPalette("Rare", Color(0xFF3B82F6), Color(0xFFDBEAFE), Color(0xFF1E40AF))
            }

            AchievementRarity.EPIC -> if (darkTheme) {
                RarityPalette("Epic", Color(0xFFA78BFA), Color(0xFF4C1D95), Color(0xFFEDE9FE))
            } else {
                RarityPalette("Epic", Color(0xFF8B5CF6), Color(0xFFEDE9FE), Color(0xFF5B21B6))
            }

            AchievementRarity.LEGENDARY -> if (darkTheme) {
                RarityPalette("Legendary", Color(0xFFFBBF24), Color(0xFF78350F), Color(0xFFFEF3C7))
            } else {
                RarityPalette("Legendary", Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFF92400E))
            }
        }
}
