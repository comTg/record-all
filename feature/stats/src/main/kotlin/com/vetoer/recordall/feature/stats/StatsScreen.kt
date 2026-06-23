package com.vetoer.recordall.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.core.ui.theme.accentColorForKey

private val WeekdayLabels = listOf("一", "二", "三", "四", "五", "六", "日")

@Composable
fun StatsRoute(
    recordRepository: RecordRepository,
    modifier: Modifier = Modifier
) {
    val viewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.factory(recordRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(uiState = uiState, modifier = modifier)
}

@Composable
fun StatsScreen(
    uiState: StatsUiState,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = LocalRecordColors.current.SurfaceCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalRecordColors.current.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        value = uiState.totalEvents.toString(),
                        label = "累计事件",
                        accent = LocalRecordColors.current.AccentPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = uiState.trackedItems.toString(),
                        label = "跟踪事项",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatTile(
                        value = uiState.averageIntervalDays?.let { "${it.toInt()}天" } ?: "-",
                        label = "平均间隔",
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        value = uiState.mostActiveName ?: "-",
                        label = "最活跃",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                SectionCard(title = "近 12 个月趋势") {
                    if (uiState.monthlyBars.all { it.count == 0 }) {
                        EmptyHint("还没有足够的数据。")
                    } else {
                        MonthlyBarChart(bars = uiState.monthlyBars)
                    }
                }
            }

            item {
                SectionCard(title = "星期分布") {
                    if (uiState.weekdayCounts.all { it == 0 }) {
                        EmptyHint("还没有足够的数据。")
                    } else {
                        WeekdayHeatmap(counts = uiState.weekdayCounts)
                    }
                }
            }

            item {
                Text(
                    text = "事项统计",
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (uiState.itemStats.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = LocalRecordColors.current.SurfaceBase,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "还没有事项,先去记录页添加吧。",
                            modifier = Modifier.padding(16.dp),
                            color = LocalRecordColors.current.InkSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            } else {
                items(uiState.itemStats, key = { it.id }) { stat ->
                    ItemStatRow(stat = stat)
                }
            }
        }
    }
}

@Composable
private fun MonthlyBarChart(bars: List<MonthlyBar>) {
    val maxCount = bars.maxOf { it.count }.coerceAtLeast(1)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { bar ->
            val fraction = bar.count.toFloat() / maxCount
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom
            ) {
                Text(
                    text = if (bar.count > 0) bar.count.toString() else "",
                    color = LocalRecordColors.current.InkSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.55f)
                        .height((110f * fraction).dp.coerceAtLeast(if (bar.count > 0) 3.dp else 0.dp))
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(LocalRecordColors.current.AccentPrimary)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bar.label,
                    color = LocalRecordColors.current.InkTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun WeekdayHeatmap(counts: List<Int>) {
    val maxCount = counts.maxOrNull()?.coerceAtLeast(1) ?: 1
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        counts.forEachIndexed { index, count ->
            val intensity = if (count == 0) 0f else 0.25f + 0.75f * (count.toFloat() / maxCount)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (count == 0) {
                                LocalRecordColors.current.SurfaceSubtle
                            } else {
                                LocalRecordColors.current.AccentPrimary.copy(alpha = intensity)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (count > 0) count.toString() else "",
                        color = LocalRecordColors.current.SurfaceBase,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = WeekdayLabels.getOrElse(index) { "" },
                    color = LocalRecordColors.current.InkTertiary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun ItemStatRow(stat: ItemStatUi) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accentColorForKey(stat.colorKey))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stat.name,
                modifier = Modifier.weight(1f),
                color = LocalRecordColors.current.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${stat.count} 次",
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stat.averageIntervalDays?.let { "均 ${it.toInt()} 天" } ?: "—",
                    color = LocalRecordColors.current.InkSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalRecordColors.current.InkPrimary
) {
    Surface(
        modifier = modifier,
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = label,
                color = LocalRecordColors.current.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun SectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                color = LocalRecordColors.current.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Text(
        text = text,
        color = LocalRecordColors.current.InkSecondary,
        style = MaterialTheme.typography.bodyMedium
    )
}
