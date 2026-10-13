package com.vetoer.recordall

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.feature.calendar.CalendarRoute
import com.vetoer.recordall.feature.notes.NotesRoute
import com.vetoer.recordall.feature.records.RecordsRoute
import com.vetoer.recordall.feature.stats.StatsRoute
import com.vetoer.recordall.feature.vehicle.ChargeRecordsRoute
import com.vetoer.recordall.feature.vehicle.VehicleHomeRoute
import com.vetoer.recordall.feature.vehicle.VehicleRoutes
import com.vetoer.recordall.feature.vehicle.VehicleSummaryCard
import com.vetoer.recordall.settings.SettingsRoute

/** 「记录」Tab 是嵌套导航图:记录首页 + 挂在它下面的用车页面,底部导航保持「记录」高亮。 */
private const val RECORDS_GRAPH_ROUTE = "records_graph"
private const val RECORDS_HOME_ROUTE = "records"

private enum class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector,
    /** Tab 的首页;在当前 Tab 内再点一次时回到这里。 */
    val homeRoute: String = route
) {
    Records(RECORDS_GRAPH_ROUTE, "记录", Icons.Filled.Checklist, homeRoute = RECORDS_HOME_ROUTE),
    Calendar("calendar", "日历", Icons.Filled.CalendarMonth),
    Stats("stats", "统计", Icons.Filled.BarChart),
    Notes("notes", "笔记", Icons.Filled.Description),
    Settings("settings", "设置", Icons.Filled.Settings)
}

/** 非 Tab 页面的标题;这些页面在 TopAppBar 上显示返回箭头。 */
private val SecondaryTitles = mapOf(
    VehicleRoutes.HOME to "用车",
    VehicleRoutes.CHARGE_RECORDS to "充电记录"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordAllRoot(appContainer: AppContainer) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val currentRoute = currentDestination?.route
    val currentTab = AppDestination.entries.firstOrNull { it.homeRoute == currentRoute }
    val secondaryTitle = SecondaryTitles[currentRoute]
    // 车辆设置入口在 TopAppBar 上,弹层在用车页里显示,所以显隐状态放在这里。
    var vehicleEditorOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = LocalRecordColors.current.SurfaceCanvas,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = secondaryTitle ?: currentTab?.label ?: "Record All",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (secondaryTitle != null) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "返回"
                            )
                        }
                    }
                },
                actions = {
                    if (currentRoute == VehicleRoutes.HOME) {
                        IconButton(onClick = { vehicleEditorOpen = true }) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "车辆设置"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = LocalRecordColors.current.SurfaceBase,
                    titleContentColor = LocalRecordColors.current.InkPrimary,
                    navigationIconContentColor = LocalRecordColors.current.InkPrimary,
                    actionIconContentColor = LocalRecordColors.current.InkSecondary
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = LocalRecordColors.current.SurfaceBase) {
                AppDestination.entries.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any {
                        it.route == destination.route
                    } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (selected) {
                                // 在当前 Tab 内再点一次:回到该 Tab 的首页,例如从用车页回到记录首页。
                                navController.popBackStack(destination.homeRoute, inclusive = false)
                            } else {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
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
            startDestination = RECORDS_GRAPH_ROUTE,
            modifier = Modifier.padding(padding)
        ) {
            navigation(startDestination = RECORDS_HOME_ROUTE, route = RECORDS_GRAPH_ROUTE) {
                composable(RECORDS_HOME_ROUTE) {
                    RecordsRoute(
                        recordRepository = appContainer.recordRepository,
                        noteRepository = appContainer.noteRepository,
                        header = { showMessage ->
                            VehicleSummaryCard(
                                vehicleRepository = appContainer.vehicleRepository,
                                onOpenVehicle = {
                                    navController.navigate(VehicleRoutes.HOME) { launchSingleTop = true }
                                },
                                onChargeSaved = showMessage,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                        }
                    )
                }
                composable(VehicleRoutes.HOME) {
                    VehicleHomeRoute(
                        vehicleRepository = appContainer.vehicleRepository,
                        showVehicleEditor = vehicleEditorOpen,
                        onShowVehicleEditor = { vehicleEditorOpen = true },
                        onDismissVehicleEditor = { vehicleEditorOpen = false },
                        onOpenChargeRecords = {
                            navController.navigate(VehicleRoutes.CHARGE_RECORDS) { launchSingleTop = true }
                        },
                        onNoVehicle = { navController.popBackStack(RECORDS_HOME_ROUTE, inclusive = false) }
                    )
                }
                composable(VehicleRoutes.CHARGE_RECORDS) {
                    ChargeRecordsRoute(
                        vehicleRepository = appContainer.vehicleRepository,
                        onNoVehicle = { navController.popBackStack(RECORDS_HOME_ROUTE, inclusive = false) }
                    )
                }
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
