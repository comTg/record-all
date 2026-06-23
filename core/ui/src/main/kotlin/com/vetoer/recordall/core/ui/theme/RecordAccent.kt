package com.vetoer.recordall.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 事项颜色 key 到实际颜色的共享解析。
 * 各 feature(记录、日历、统计等)对同一 colorKey 必须呈现一致颜色,故收敛到此处。
 */
fun accentColorForKey(colorKey: String?): Color = when (colorKey) {
    "leaf" -> RecordAllColors.AccentPrimary
    "blue" -> RecordAllColors.AccentBlue
    "coral" -> RecordAllColors.AccentCoral
    "amber" -> RecordAllColors.AccentAmber
    "violet" -> RecordAllColors.AccentViolet
    else -> RecordAllColors.AccentPrimary
}
