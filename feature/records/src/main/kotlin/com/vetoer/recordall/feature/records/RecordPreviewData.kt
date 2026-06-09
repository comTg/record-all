package com.vetoer.recordall.feature.records

import androidx.compose.ui.graphics.Color
import com.vetoer.recordall.core.ui.theme.RecordAllColors

data class RecordItemPreview(
    val name: String,
    val lastSummary: String,
    val daysSinceLast: Long?,
    val attentionRequired: Boolean,
    val accentColor: Color
)

object RecordPreviewData {
    val items = listOf(
        RecordItemPreview(
            name = "理发",
            lastSummary = "上次 5月3日 · 30天提醒",
            daysSinceLast = 36,
            attentionRequired = true,
            accentColor = RecordAllColors.AccentCoral
        ),
        RecordItemPreview(
            name = "打网球",
            lastSummary = "上次 6月3日 · 有笔记",
            daysSinceLast = 5,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentPrimary
        ),
        RecordItemPreview(
            name = "体检",
            lastSummary = "上次 3月18日",
            daysSinceLast = 82,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentBlue
        ),
        RecordItemPreview(
            name = "换牙刷",
            lastSummary = "上次 5月24日",
            daysSinceLast = 15,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentAmber
        )
    )
}
