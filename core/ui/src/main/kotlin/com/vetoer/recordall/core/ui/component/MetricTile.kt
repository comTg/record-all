package com.vetoer.recordall.core.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

/**
 * 指标卡:大数字 + 指标名,可选单位、补充说明和右上角附件(例如口径说明按钮)。
 * 统计页和用车页共用。
 */
@Composable
fun MetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    accent: Color = LocalRecordColors.current.InkPrimary,
    unit: String? = null,
    caption: String? = null,
    captionColor: Color = LocalRecordColors.current.InkSecondary,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = LocalRecordColors.current

    Surface(
        modifier = modifier,
        color = colors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Row(modifier = Modifier.weight(1f)) {
                    Text(
                        text = value,
                        color = accent,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline()
                    )
                    unit?.let {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = it,
                            color = colors.InkSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline()
                        )
                    }
                }
                trailing?.invoke()
            }
            Text(
                text = label,
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            caption?.let {
                Text(
                    text = it,
                    color = captionColor,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Preview
@Composable
private fun MetricTilePreview() {
    RecordAllTheme {
        MetricTile(
            value = "14.7",
            unit = "kWh/百公里",
            label = "百公里电耗",
            caption = "较上月 +10%"
        )
    }
}
