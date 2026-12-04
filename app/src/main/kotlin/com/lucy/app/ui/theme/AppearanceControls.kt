package com.lucy.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucy.app.data.prefs.AppearanceMode
import com.lucy.app.data.prefs.ThemeIntensityPreset
import com.lucy.app.data.prefs.ThemePreferencesConfig
import com.lucy.app.ui.components.LucyDimens
import com.lucy.app.ui.components.LucyGroupedSection
import com.lucy.app.ui.components.LucyHairlineDivider
import com.lucy.app.ui.components.lucyPillChipColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceModeSelectorCard(
    selectedMode: AppearanceMode,
    onSelectMode: (AppearanceMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    LucyGroupedSection(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Appearance Mode",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Automatically matches your chosen colour with Light, Dark, or device theme.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                AppearanceMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { onSelectMode(mode) },
                        shape = CircleShape,
                        colors = lucyPillChipColors(),
                        border = null,
                        label = { Text(mode.label) },
                        modifier = Modifier
                            .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                            .testTag("appearance_mode_${mode.storageValue}"),
                    )
                }
            }
        }
    }
}

private val CustomPresetHexes = listOf(
    "Soft pink" to "#E95D8D",
    "Cherry red" to "#D62839",
    "Baby blue" to "#2B9BC8",
    "Navy blue" to "#1E3A8A",
    "Lavender" to "#8B5CF6",
    "Sage green" to "#3A725E",
    "Mint green" to "#10B981",
    "Champagne" to "#B08942",
    "Charcoal" to "#334155",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomAccentPickerCard(
    customColorHex: String?,
    onSelectCustomColorHex: (String?) -> Unit,
    modifier: Modifier = Modifier,
    presets: List<Pair<String, String>> = CustomPresetHexes,
    collapsibleSliders: Boolean = false,
) {
    val activeColor = ThemeColorSearch.parseHexColorOrNull(customColorHex)
    val initialHsl = remember(customColorHex) {
        if (activeColor != null) {
            ThemeColorSearch.rgbToHsl(activeColor)
        } else {
            Triple(338f, 0.72f, 0.56f)
        }
    }
    var hue by remember(customColorHex) { mutableFloatStateOf(initialHsl.first) }
    var sat by remember(customColorHex) { mutableFloatStateOf(initialHsl.second.coerceIn(0.08f, 0.95f)) }

    val sliderColor = remember(hue, sat) {
        ThemePaletteBuilder.hsl(hue, sat, 0.52f)
    }
    val sliderHex = remember(sliderColor) {
        ThemeColorSearch.toHexString(sliderColor)
    }

    LucyGroupedSection(
        modifier = modifier
            .fillMaxWidth()
            .testTag("custom_color_card"),
        contentPadding = PaddingValues(LucyDimens.CardPadding),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Custom Accent Colour",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = if (customColorHex != null) {
                            "Active tint: $customColorHex"
                        } else {
                            "Optional—create your own shade or pick a preset"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = customColorHex != null,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            onSelectCustomColorHex(sliderHex)
                        } else {
                            onSelectCustomColorHex(null)
                        }
                    },
                    modifier = Modifier.testTag("custom_color_toggle"),
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                presets.forEach { (label, hex) ->
                    val swatch = ThemeColorSearch.parseHexColorOrNull(hex)
                        ?: MaterialTheme.colorScheme.outline
                    val selected = customColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { onSelectCustomColorHex(hex) }
                            .semantics { contentDescription = "Custom shade $label" }
                            .testTag("custom_preset_${label.lowercase().replace(' ', '_')}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(swatch)
                                .border(
                                    width = if (selected) 3.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }

            if (!collapsibleSliders || customColorHex != null) {
                LucyHairlineDivider()

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Blend Hue & Vibrancy",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            color = sliderColor,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = sliderHex,
                                    style = MaterialTheme.typography.labelSmall.tabular(),
                                    color = ThemePaletteBuilder.bestInkFor(sliderColor),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                    Slider(
                        value = hue,
                        onValueChange = { nextHue ->
                            hue = nextHue
                            onSelectCustomColorHex(
                                ThemeColorSearch.toHexString(
                                    ThemePaletteBuilder.hsl(nextHue, sat, 0.52f),
                                ),
                            )
                        },
                        valueRange = 0f..360f,
                    )
                    Slider(
                        value = sat,
                        onValueChange = { nextSat ->
                            sat = nextSat
                            onSelectCustomColorHex(
                                ThemeColorSearch.toHexString(
                                    ThemePaletteBuilder.hsl(hue, nextSat, 0.52f),
                                ),
                            )
                        },
                        valueRange = 0.08f..0.95f,
                    )
                }
            }

            if (customColorHex != null) {
                OutlinedButton(
                    onClick = { onSelectCustomColorHex(null) },
                    shape = RoundedCornerShape(LucyDimens.InputRadius),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("clear_custom_color_button"),
                ) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Use Theme Default Colours")
                }
            }
        }
    }
}

val AccentSwatchOptions: List<Pair<String, String>> = CustomPresetHexes

val BackgroundSwatchOptions: List<Pair<String, String>> = listOf(
    "Crisp Frost" to "#F4F7FB",
    "Warm Linen" to "#FBF6EE",
    "Blush Mist" to "#FDF2F6",
    "Mint Whisper" to "#EFFAF5",
    "Lavender Veil" to "#F5F3FF",
    "Deep Obsidian" to "#0B101B",
    "Midnight Plum" to "#160F24",
    "Forest Shadow" to "#0B1914",
)

val SurfaceSwatchOptions: List<Pair<String, String>> = listOf(
    "Pure Snow" to "#FFFFFF",
    "Cream Card" to "#FFFBF4",
    "Soft Slate" to "#F1F5F9",
    "Rose Quartz" to "#FFF5F8",
    "Slate Card" to "#182234",
    "Velvet Indigo" to "#211738",
    "Pine Card" to "#122820",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeIntensityControl(
    intensity: Float,
    onIntensityChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activePreset = remember(intensity) { ThemeIntensityPreset.nearest(intensity) }
    val percent = (intensity * 100f).roundToInt()
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Colour Intensity",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "${activePreset.label} ($percent%)",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ThemeIntensityPreset.entries.forEach { preset ->
                val isSelected = kotlin.math.abs(intensity - preset.intensity) <= 0.08f
                FilterChip(
                    selected = isSelected,
                    onClick = { onIntensityChange(preset.intensity) },
                    shape = CircleShape,
                    colors = lucyPillChipColors(),
                    border = null,
                    label = { Text(preset.label) },
                    modifier = Modifier
                        .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                        .testTag("intensity_preset_${preset.name.lowercase()}"),
                )
            }
        }
        Slider(
            value = intensity.coerceIn(
                ThemePreferencesConfig.MIN_COLOR_INTENSITY,
                ThemePreferencesConfig.MAX_COLOR_INTENSITY,
            ),
            onValueChange = onIntensityChange,
            valueRange = ThemePreferencesConfig.MIN_COLOR_INTENSITY..ThemePreferencesConfig.MAX_COLOR_INTENSITY,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("color_intensity_slider"),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeRoleSwatchPicker(
    title: String,
    selectedHex: String?,
    options: List<Pair<String, String>>,
    roleTagPrefix: String,
    onSelectHex: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = selectedHex ?: "Auto",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            FilterChip(
                selected = selectedHex == null,
                onClick = { onSelectHex(null) },
                shape = CircleShape,
                colors = lucyPillChipColors(),
                border = null,
                label = { Text("Auto") },
                modifier = Modifier
                    .defaultMinSize(minHeight = LucyDimens.MinTouchTarget)
                    .testTag("${roleTagPrefix}_auto"),
            )
            options.forEach { (label, hex) ->
                val swatch = ThemeColorSearch.parseHexColorOrNull(hex)
                    ?: MaterialTheme.colorScheme.outline
                val selected = selectedHex.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onSelectHex(hex) }
                        .semantics { contentDescription = "$title $label" }
                        .testTag("${roleTagPrefix}_${label.lowercase().replace(' ', '_')}"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                },
                                shape = CircleShape,
                            ),
                    )
                }
            }
        }
    }
}


