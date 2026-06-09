package com.vetoer.recordall

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.vetoer.recordall.core.ui.theme.RecordAllTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val recordRepository = (application as RecordAllApplication).recordRepository
        setContent {
            RecordAllTheme {
                RecordAllRoot(recordRepository = recordRepository)
            }
        }
    }
}
