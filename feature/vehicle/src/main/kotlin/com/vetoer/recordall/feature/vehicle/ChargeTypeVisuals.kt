package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.ui.theme.LocalRecordColors

/** 充电方式配色:家充 Blue、公共慢充 Violet、公共快充 Amber、其他 InkTertiary;颜色之外都配文字。 */
@Composable
internal fun ChargeType.color(): Color {
    val colors = LocalRecordColors.current
    return when (this) {
        ChargeType.HOME -> colors.AccentBlue
        ChargeType.PUBLIC_AC -> colors.AccentViolet
        ChargeType.PUBLIC_DC -> colors.AccentAmber
        ChargeType.OTHER -> colors.InkTertiary
    }
}

internal val ChargeType.icon: ImageVector
    get() = when (this) {
        ChargeType.HOME -> Icons.Filled.Home
        ChargeType.PUBLIC_AC -> Icons.Filled.EvStation
        ChargeType.PUBLIC_DC -> Icons.Filled.Bolt
        ChargeType.OTHER -> Icons.Filled.MoreHoriz
    }

@Composable
internal fun ChargeTypeTag(
    chargeType: ChargeType,
    modifier: Modifier = Modifier
) {
    val color = chargeType.color()
    Text(
        text = chargeType.label,
        color = color,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(color.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    )
}
