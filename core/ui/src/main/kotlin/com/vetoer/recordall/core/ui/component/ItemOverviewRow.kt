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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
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
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    showQuickRecord: Boolean = true,
    quickActionLabel: String = "记录",
    quickActionIcon: ImageVector? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = LocalRecordColors.current.SurfaceBase,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(width = 8.dp, height = 36.dp)
                        .background(accentColor, RoundedCornerShape(8.dp))
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    color = LocalRecordColors.current.InkPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = lastSummary,
                    color = if (attentionRequired) LocalRecordColors.current.AccentCoral else LocalRecordColors.current.InkSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = daysSinceLast?.toString() ?: "-",
                    color = LocalRecordColors.current.InkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 28.sp
                )
                Text(
                    text = if (daysSinceLast == null) "未记录" else "天前",
                    color = LocalRecordColors.current.InkSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                if (showQuickRecord) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FilledTonalButton(
                        onClick = onQuickRecord,
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 64.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp)
                    ) {
                        quickActionIcon?.let {
                            Icon(
                                imageVector = it,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(text = quickActionLabel, style = MaterialTheme.typography.labelMedium)
                    }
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
            accentColor = LocalRecordColors.current.AccentPrimary,
            onClick = {},
            onQuickRecord = {}
        )
    }
}
