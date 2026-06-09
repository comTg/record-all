package com.vetoer.recordall.feature.records

import androidx.compose.ui.graphics.Color
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import java.time.LocalDate
import java.time.temporal.ChronoUnit

data class RecordEventPreview(
    val occurredDate: LocalDate,
    val note: String? = null
)

data class RecordItemPreview(
    val id: String,
    val name: String,
    val accentColor: Color,
    val reminderThresholdDays: Int? = null,
    val events: List<RecordEventPreview> = emptyList()
) {
    fun latestEvent(): RecordEventPreview? = events.maxByOrNull { it.occurredDate }

    fun daysSinceLast(today: LocalDate): Long? {
        val latestDate = latestEvent()?.occurredDate ?: return null
        return ChronoUnit.DAYS.between(latestDate, today).coerceAtLeast(0)
    }

    fun attentionRequired(today: LocalDate): Boolean {
        val threshold = reminderThresholdDays ?: return false
        val elapsedDays = daysSinceLast(today) ?: return false
        return elapsedDays >= threshold
    }

    fun lastSummary(today: LocalDate): String {
        val latest = latestEvent() ?: return "尚未记录"
        val base = "上次 ${latest.occurredDate.monthValue}月${latest.occurredDate.dayOfMonth}日"
        return when {
            reminderThresholdDays != null -> "$base · ${reminderThresholdDays}天提醒"
            latest.note != null -> "$base · 有笔记"
            daysSinceLast(today) == 0L -> "今天已记录"
            else -> base
        }
    }
}

object RecordPreviewData {
    val items = listOf(
        RecordItemPreview(
            id = "haircut",
            name = "理发",
            accentColor = RecordAllColors.AccentCoral,
            reminderThresholdDays = 30,
            events = listOf(
                RecordEventPreview(LocalDate.of(2026, 5, 3), "修短一点，下一次可以试试新的店"),
                RecordEventPreview(LocalDate.of(2026, 3, 28))
            )
        ),
        RecordItemPreview(
            id = "tennis",
            name = "打网球",
            accentColor = RecordAllColors.AccentPrimary,
            events = listOf(
                RecordEventPreview(LocalDate.of(2026, 6, 3), "反手还要练，晚上场地更舒服"),
                RecordEventPreview(LocalDate.of(2026, 5, 24)),
                RecordEventPreview(LocalDate.of(2026, 5, 11))
            )
        ),
        RecordItemPreview(
            id = "checkup",
            name = "体检",
            accentColor = RecordAllColors.AccentBlue,
            events = listOf(
                RecordEventPreview(LocalDate.of(2026, 3, 18))
            )
        ),
        RecordItemPreview(
            id = "toothbrush",
            name = "换牙刷",
            accentColor = RecordAllColors.AccentAmber,
            reminderThresholdDays = 45,
            events = listOf(
                RecordEventPreview(LocalDate.of(2026, 5, 24))
            )
        )
    )
}
