package com.vetoer.recordall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.feature.calendar.CalendarRoute
import com.vetoer.recordall.feature.notes.NotesRoute
import com.vetoer.recordall.feature.records.RecordsRoute
import com.vetoer.recordall.feature.stats.StatsRoute
import com.vetoer.recordall.settings.SettingsRoute

private enum class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    Records("records", "记录", Icons.Filled.Checklist),
    Calendar("calendar", "日历", Icons.Filled.CalendarMonth),
    Stats("stats", "统计", Icons.Filled.BarChart),
    Notes("notes", "笔记", Icons.Filled.Description),
    Settings("settings", "设置", Icons.Filled.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordAllRoot(appContainer: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route
    val currentTab = AppDestination.entries.firstOrNull { it.route == currentRoute }

    Scaffold(
        containerColor = LocalRecordColors.current.SurfaceCanvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentTab?.label ?: "Record All",
                        fontWeight = FontWeight.Bold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalRecordColors.current.SurfaceBase,
                    titleContentColor = LocalRecordColors.current.InkPrimary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                AppDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.route == destination.route
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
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
        NavHost(
            navController = navController,
            startDestination = AppDestination.Records.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(AppDestination.Records.route) {
                RecordsRoute(
                    recordRepository = appContainer.recordRepository,
                    noteRepository = appContainer.noteRepository
                )
            }
            composable(AppDestination.Calendar.route) {
                CalendarRoute(recordRepository = appContainer.recordRepository)
            }
            composable(AppDestination.Stats.route) {
                StatsRoute(recordRepository = appContainer.recordRepository)
            }
            composable(AppDestination.Notes.route) {
                NotesRoute(
                    noteRepository = appContainer.noteRepository,
                    recordRepository = appContainer.recordRepository
                )
            }
            composable(AppDestination.Settings.route) {
                SettingsRoute(appContainer = appContainer)
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LocalRecordColors.current.SurfaceCanvas)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            color = LocalRecordColors.current.InkPrimary,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "该模块正在开发中",
            color = LocalRecordColors.current.InkSecondary,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
