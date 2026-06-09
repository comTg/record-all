package com.vetoer.recordall.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

@Composable
fun ItemOverviewRow(
    name: String,
    lastSummary: String,
    daysSinceLast: Long?,
    attentionRequired: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    onQuickRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = RecordAllColors.SurfaceBase,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 8.dp, height = 36.dp)
                    .background(accentColor, RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = RecordAllColors.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = lastSummary,
                    color = if (attentionRequired) RecordAllColors.AccentCoral else RecordAllColors.InkSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = daysSinceLast?.toString() ?: "-",
                    color = RecordAllColors.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp
                )
                Text(
                    text = if (daysSinceLast == null) "未记录" else "天前",
                    color = RecordAllColors.InkSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onQuickRecord,
                    modifier = Modifier
                        .height(32.dp)
                        .widthIn(min = 64.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(text = "记录", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Preview
@Composable
private fun ItemOverviewRowPreview() {
    RecordAllTheme {
        ItemOverviewRow(
            name = "打网球",
            lastSummary = "上次 6月3日 · 有笔记",
            daysSinceLast = 5,
            attentionRequired = false,
            accentColor = RecordAllColors.AccentPrimary,
            onClick = {},
            onQuickRecord = {}
        )
    }
}
