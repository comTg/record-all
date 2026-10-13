package com.vetoer.recordall.core.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

/** 柱状图的一根柱子;[valueLabel] 为 null 时柱顶不标数值。 */
data class BarChartEntry(
    val label: String,
    val value: Float,
    val valueLabel: String? = null,
    val highlighted: Boolean = false
)

private val BarAreaHeight = 140.dp
private val MaxBarHeight = 110.dp

/**
 * 月度柱状图,统计页和用车页共用。
 * - [mutedBarColor] 与 [barColor] 不同时,只有 highlighted 的柱子用主色,其余用弱化色。
 * - [averageValue] 非空时画一条虚线表示平均值。
 * - [contentDescription] 非空时整张图合并为一个无障碍节点,读出这段文字摘要。
 */
@Composable
fun MonthlyBarChart(
    entries: List<BarChartEntry>,
    modifier: Modifier = Modifier,
    barColor: Color = LocalRecordColors.current.AccentPrimary,
    mutedBarColor: Color = barColor,
    averageValue: Float? = null,
    contentDescription: String? = null
) {
    val colors = LocalRecordColors.current
    val maxValue = entries.maxOfOrNull { it.value }?.takeIf { it > 0f } ?: 1f
    val averageLineColor = colors.InkSecondary
    val labelBackground = colors.SurfaceBase

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (contentDescription != null) {
                    Modifier.clearAndSetSemantics { this.contentDescription = contentDescription }
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(BarAreaHeight)
        ) {
            // 平均线画在柱子下层,避免压住柱顶数值。
            averageValue?.let { average ->
                Canvas(modifier = Modifier.matchParentSize()) {
                    val y = size.height - MaxBarHeight.toPx() * (average / maxValue).coerceIn(0f, 1f)
                    drawLine(
                        color = averageLineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                    )
                }
            }
            Row(
                modifier = Modifier.matchParentSize(),
                verticalAlignment = Alignment.Bottom
            ) {
                entries.forEach { entry ->
                    val fraction = (entry.value / maxValue).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = entry.valueLabel.orEmpty(),
                            color = if (entry.highlighted) colors.InkPrimary else colors.InkSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            softWrap = false,
                            modifier = Modifier
                                .wrapContentWidth(unbounded = true)
                                .then(
                                    // 有平均线时给数值垫一层卡片底色,线从数值后面穿过也不影响阅读。
                                    if (averageValue != null && entry.valueLabel != null) {
                                        Modifier
                                            .background(labelBackground, RoundedCornerShape(2.dp))
                                            .padding(horizontal = 2.dp)
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height((MaxBarHeight * fraction).coerceAtLeast(if (entry.value > 0f) 3.dp else 0.dp))
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(if (entry.highlighted) barColor else mutedBarColor)
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            entries.forEach { entry ->
                Text(
                    text = entry.label,
                    color = colors.InkTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Preview
@Composable
private fun MonthlyBarChartPreview() {
    RecordAllTheme {
        val values = listOf(15.1f, 14.0f, 17.2f, 16.8f, 14.9f, 13.6f, 12.5f, 13.1f, 13.8f, 14.2f, 13.9f, 14.7f)
        MonthlyBarChart(
            entries = values.mapIndexed { index, value ->
                BarChartEntry(
                    label = "${(index + 10) % 12 + 1}",
                    value = value,
                    valueLabel = if (index == 2 || index == 6 || index == 11) value.toString() else null,
                    highlighted = index == values.lastIndex
                )
            },
            mutedBarColor = LocalRecordColors.current.AccentPrimary.copy(alpha = 0.24f),
            averageValue = values.average().toFloat()
        )
    }
}
