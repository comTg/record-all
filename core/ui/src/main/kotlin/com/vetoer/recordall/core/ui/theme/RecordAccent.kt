package com.vetoer.recordall.core.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * 事项颜色 key 到实际颜色的共享解析。
 * 各 feature(记录、日历、统计等)对同一 colorKey 必须呈现一致颜色,故收敛到此处。
 *
 * 读取 [LocalRecordColors].current,因此浅色/深色主题下各自使用对应的强调色,
 * 保证事项色在深色模式也有正确对比度。
 */
@Composable
fun accentColorForKey(colorKey: String?): Color {
    val colors = LocalRecordColors.current
    return when (colorKey) {
        "leaf" -> colors.AccentPrimary
        "blue" -> colors.AccentBlue
        "coral" -> colors.AccentCoral
        "amber" -> colors.AccentAmber
        "violet" -> colors.AccentViolet
        else -> colors.AccentPrimary
    }
}
