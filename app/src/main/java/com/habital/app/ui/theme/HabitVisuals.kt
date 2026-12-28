package com.habital.app.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

data class HabitColorSwatch(
    val hex: String,
    val label: String,
)

val HabitColorPalette: List<HabitColorSwatch> = listOf(
    HabitColorSwatch("#1A7F64", "Emerald"),
    HabitColorSwatch("#2B9E8F", "Teal"),
    HabitColorSwatch("#3B82A6", "Cerulean"),
    HabitColorSwatch("#536DFE", "Indigo"),
    HabitColorSwatch("#7B5EA7", "Violet"),
    HabitColorSwatch("#C87D1A", "Ochre"),
    HabitColorSwatch("#E08E45", "Amber"),
    HabitColorSwatch("#C94B43", "Ember"),
    HabitColorSwatch("#D9536F", "Rose"),
    HabitColorSwatch("#5D9E3F", "Moss"),
    HabitColorSwatch("#455A64", "Slate"),
    HabitColorSwatch("#B56576", "Berry"),
)

data class HabitIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector,
)

object HabitIconCatalog {
    val options: List<HabitIconOption> = listOf(
        HabitIconOption("leaf", "Leaf", Icons.Rounded.Eco),
        HabitIconOption("book", "Book", Icons.AutoMirrored.Rounded.MenuBook),
        HabitIconOption("fitness", "Fitness", Icons.Rounded.FitnessCenter),
        HabitIconOption("walk", "Walk", Icons.AutoMirrored.Rounded.DirectionsWalk),
        HabitIconOption("water", "Water", Icons.Rounded.WaterDrop),
        HabitIconOption("moon", "Sleep", Icons.Rounded.NightlightRound),
        HabitIconOption("code", "Code", Icons.Rounded.Code),
        HabitIconOption("heart", "Heart", Icons.Rounded.Favorite),
        HabitIconOption("pill", "Health", Icons.Rounded.Medication),
        HabitIconOption("flame", "Streak", Icons.Rounded.LocalFireDepartment),
        HabitIconOption("wallet", "Finance", Icons.Rounded.AccountBalanceWallet),
        HabitIconOption("music", "Music", Icons.Rounded.MusicNote),
        HabitIconOption("sun", "Morning", Icons.Rounded.WbSunny),
        HabitIconOption("shield", "Guard", Icons.Rounded.Shield),
        HabitIconOption("brain", "Focus", Icons.Rounded.Psychology),
        HabitIconOption("star", "Goal", Icons.Rounded.Star),
    )

    private val map: Map<String, ImageVector> = options.associate { it.key to it.icon }

    fun iconFor(key: String?): ImageVector = map[key] ?: Icons.Rounded.Eco
}

fun parseHabitColor(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: IllegalArgumentException) {
        fallback
    }
}
