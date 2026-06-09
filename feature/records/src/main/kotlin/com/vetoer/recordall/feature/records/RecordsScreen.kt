package com.vetoer.recordall.feature.records

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.ui.component.ItemOverviewRow
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

@Composable
fun RecordsRoute(modifier: Modifier = Modifier) {
    RecordsScreen(
        items = RecordPreviewData.items,
        modifier = modifier
    )
}

@Composable
fun RecordsScreen(
    items: List<RecordItemPreview>,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {},
                containerColor = RecordAllColors.AccentPrimary,
                contentColor = RecordAllColors.SurfaceBase
            ) {
                Text(text = "+", style = MaterialTheme.typography.headlineSmall)
            }
        },
        containerColor = RecordAllColors.SurfaceCanvas
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(RecordAllColors.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "6月9日 周二",
                        color = RecordAllColors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        text = "记录",
                        color = RecordAllColors.InkPrimary,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SummaryTile(
                            label = "本月记录",
                            value = "12",
                            modifier = Modifier.weight(1f)
                        )
                        SummaryTile(
                            label = "需要关注",
                            value = "3",
                            accent = RecordAllColors.AccentCoral,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = {}, modifier = Modifier.fillMaxWidth()) {
                        Text(text = "快速记录一次")
                    }
                }
            }

            items(items) { item ->
                ItemOverviewRow(
                    name = item.name,
                    lastSummary = item.lastSummary,
                    daysSinceLast = item.daysSinceLast,
                    attentionRequired = item.attentionRequired,
                    accentColor = item.accentColor,
                    onClick = {}
                )
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    accent: Color = RecordAllColors.InkPrimary
) {
    Surface(
        modifier = modifier,
        color = RecordAllColors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                color = accent,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                color = RecordAllColors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Preview
@Composable
private fun RecordsScreenPreview() {
    RecordAllTheme {
        RecordsScreen(items = RecordPreviewData.items)
    }
}
