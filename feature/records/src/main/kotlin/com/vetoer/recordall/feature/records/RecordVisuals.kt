package com.vetoer.recordall.feature.records

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.SportsTennis
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.vetoer.recordall.core.ui.theme.RecordAllColors

internal data class AccentColorChoice(
    val key: String,
    val color: Color
)

internal val AccentColorChoices = listOf(
    AccentColorChoice("leaf", RecordAllColors.AccentPrimary),
    AccentColorChoice("blue", RecordAllColors.AccentBlue),
    AccentColorChoice("coral", RecordAllColors.AccentCoral),
    AccentColorChoice("amber", RecordAllColors.AccentAmber),
    AccentColorChoice("violet", RecordAllColors.AccentViolet)
)

internal fun colorForKey(colorKey: String?): Color {
    return AccentColorChoices.firstOrNull { it.key == colorKey }?.color
        ?: RecordAllColors.AccentPrimary
}

internal data class IconChoice(
    val key: String,
    val icon: ImageVector,
    val label: String
)

internal val IconChoices = listOf(
    IconChoice("star", Icons.Filled.Star, "通用"),
    IconChoice("content_cut", Icons.Filled.ContentCut, "理发"),
    IconChoice("sports_tennis", Icons.Filled.SportsTennis, "运动"),
    IconChoice("fitness_center", Icons.Filled.FitnessCenter, "健身"),
    IconChoice("medical_services", Icons.Filled.MedicalServices, "体检"),
    IconChoice("cleaning_services", Icons.Filled.CleaningServices, "清洁"),
    IconChoice("restaurant", Icons.Filled.Restaurant, "饮食"),
    IconChoice("directions_car", Icons.Filled.DirectionsCar, "出行"),
    IconChoice("pets", Icons.Filled.Pets, "宠物"),
    IconChoice("spa", Icons.Filled.Spa, "保养"),
    IconChoice("favorite", Icons.Filled.Favorite, "喜欢")
)

internal fun iconForKey(iconKey: String?): ImageVector? {
    return IconChoices.firstOrNull { it.key == iconKey }?.icon
}
