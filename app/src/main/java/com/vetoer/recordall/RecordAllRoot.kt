package com.vetoer.recordall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.feature.records.RecordsRoute

private enum class AppDestination(
    val label: String,
    val icon: ImageVector
) {
    Records("记录", Icons.Filled.Checklist),
    Calendar("日历", Icons.Filled.CalendarMonth),
    Stats("统计", Icons.Filled.BarChart),
    Notes("笔记", Icons.Filled.Description),
    Settings("设置", Icons.Filled.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordAllRoot(recordRepository: RecordRepository) {
    var selectedDestination by remember { mutableStateOf(AppDestination.Records) }

    Scaffold(
        containerColor = RecordAllColors.SurfaceCanvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = selectedDestination.label,
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = RecordAllColors.SurfaceBase,
                    titleContentColor = RecordAllColors.InkPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AppDestination.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = destination == selectedDestination,
                        onClick = { selectedDestination = destination },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label
                            )
                        },
                        label = { Text(text = destination.label) }
                    )
                }
            }
        }
    ) { padding ->
        when (selectedDestination) {
            AppDestination.Records -> RecordsRoute(
                recordRepository = recordRepository,
                modifier = Modifier.padding(padding)
            )

            AppDestination.Calendar -> ModulePreviewScreen(
                title = "日历",
                primaryMetric = "6月",
                primaryLabel = "当前月份",
                secondaryMetric = "5",
                secondaryLabel = "示例记录日",
                rows = listOf("6月3日 · 打网球", "6月9日 · 今天", "5月24日 · 换牙刷"),
                modifier = Modifier.padding(padding)
            )

            AppDestination.Stats -> ModulePreviewScreen(
                title = "统计",
                primaryMetric = "16",
                primaryLabel = "累计事件",
                secondaryMetric = "18天",
                secondaryLabel = "平均间隔",
                rows = listOf("打网球 · 3 次", "理发 · 2 次", "体检 · 1 次"),
                modifier = Modifier.padding(padding)
            )

            AppDestination.Notes -> ModulePreviewScreen(
                title = "笔记",
                primaryMetric = "2",
                primaryLabel = "关联笔记",
                secondaryMetric = "1",
                secondaryLabel = "置顶",
                rows = listOf("网球反手练习", "理发店备选", "体检报告待整理"),
                modifier = Modifier.padding(padding)
            )

            AppDestination.Settings -> ModulePreviewScreen(
                title = "设置",
                primaryMetric = "离线",
                primaryLabel = "当前模式",
                secondaryMetric = "JSON",
                secondaryLabel = "导出格式",
                rows = listOf("提醒配置", "数据导出", "关于 Record All"),
                modifier = Modifier.padding(padding)
            )
        }
    }
}

@Composable
private fun ModulePreviewScreen(
    title: String,
    primaryMetric: String,
    primaryLabel: String,
    secondaryMetric: String,
    secondaryLabel: String,
    rows: List<String>,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(RecordAllColors.SurfaceCanvas)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Column {
                Text(
                    text = title,
                    color = RecordAllColors.InkPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.headlineMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PreviewMetricTile(
                        value = primaryMetric,
                        label = primaryLabel,
                        modifier = Modifier.weight(1f)
                    )
                    PreviewMetricTile(
                        value = secondaryMetric,
                        label = secondaryLabel,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        items(rows.size) { index ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = RecordAllColors.SurfaceBase,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = rows[index],
                    modifier = Modifier.padding(14.dp),
                    color = RecordAllColors.InkPrimary,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

@Composable
private fun PreviewMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = RecordAllColors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = value,
                color = RecordAllColors.AccentPrimary,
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
