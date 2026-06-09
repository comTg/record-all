package com.vetoer.recordall

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.vetoer.recordall.core.ui.theme.RecordAllColors
import com.vetoer.recordall.feature.records.RecordsRoute

@Composable
fun RecordAllRoot() {
    Scaffold(
        containerColor = RecordAllColors.SurfaceCanvas,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                listOf("记录", "日历", "统计", "笔记", "设置").forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = index == 0,
                        onClick = {},
                        icon = { Text(text = label.take(1)) },
                        label = { Text(text = label) }
                    )
                }
            }
        }
    ) { padding ->
        RecordsRoute(modifier = Modifier.padding(padding))
    }
}
