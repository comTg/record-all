package com.vetoer.recordall

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // 应用恒为浅色主题，强制状态栏使用深色图标，避免在浅色背景上看不清。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        val recordRepository = (application as RecordAllApplication).recordRepository
        setContent {
            RecordAllTheme {
                RecordAllRoot(recordRepository = recordRepository)
            }
        }
    }
}
