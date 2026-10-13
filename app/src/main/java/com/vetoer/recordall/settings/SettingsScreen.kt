package com.vetoer.recordall.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.AppContainer
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import com.vetoer.recordall.feature.vehicle.VehicleEditorDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

private sealed interface VehicleEditorTarget {
    data object Add : VehicleEditorTarget
    data class Edit(val item: VehicleSettingsItem) : VehicleEditorTarget
}

@Composable
fun SettingsRoute(
    appContainer: AppContainer,
    modifier: Modifier = Modifier
) {
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.factory(
            themePreferenceRepository = appContainer.themePreferenceRepository,
            recordRepository = appContainer.recordRepository,
            noteRepository = appContainer.noteRepository,
            vehicleRepository = appContainer.vehicleRepository
        )
    )
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var vehicleEditorTarget by remember { mutableStateOf<VehicleEditorTarget?>(null) }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    val versionName = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "0.1.0"
    }

    fun writeToUri(uri: Uri, content: String, doneMessage: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { stream ->
                        stream.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("无法打开输出流")
                }.isSuccess
            }
            snackbarHostState.showSnackbar(if (ok) doneMessage else "导出失败")
        }
    }

    val jsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = viewModel.buildJsonExport()
                writeToUri(uri, content, "已导出 JSON 备份")
            }
        }
    }
    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = viewModel.buildCsvExport()
                writeToUri(uri, content, "已导出事件 CSV")
            }
        }
    }
    val chargeCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val content = viewModel.buildChargeCsvExport()
                writeToUri(uri, content, "已导出充电记录 CSV")
            }
        }
    }

    SettingsScreen(
        themeMode = themeMode,
        versionName = versionName,
        vehicles = vehicles,
        snackbarHostState = snackbarHostState,
        onThemeModeChange = viewModel::setThemeMode,
        onAddVehicle = { vehicleEditorTarget = VehicleEditorTarget.Add },
        onEditVehicle = { item -> vehicleEditorTarget = VehicleEditorTarget.Edit(item) },
        onExportJson = { jsonLauncher.launch("record-all-backup.json") },
        onExportCsv = { csvLauncher.launch("record-all-events.csv") },
        onExportChargeCsv = { chargeCsvLauncher.launch("record-all-charges.csv") },
        modifier = modifier
    )

    vehicleEditorTarget?.let { target ->
        val editing = (target as? VehicleEditorTarget.Edit)?.item
        VehicleEditorDialog(
            vehicle = editing?.vehicle,
            chargeRecordCount = editing?.chargeRecordCount ?: 0,
            onDismiss = { vehicleEditorTarget = null },
            onSave = { name, batteryCapacityKwh ->
                vehicleEditorTarget = null
                if (editing == null) {
                    viewModel.addVehicle(name, batteryCapacityKwh)
                    showMessage("已添加 $name，记录首页会显示用车卡片")
                } else {
                    viewModel.updateVehicle(editing.vehicle.id, name, batteryCapacityKwh)
                    showMessage("已更新 $name")
                }
            },
            onToggleArchive = editing?.let { item ->
                {
                    vehicleEditorTarget = null
                    val archive = item.vehicle.archivedAt == null
                    viewModel.setVehicleArchived(item.vehicle.id, archive)
                    showMessage(if (archive) "已归档 ${item.vehicle.name}" else "已恢复 ${item.vehicle.name}")
                }
            },
            onDelete = editing?.let { item ->
                {
                    vehicleEditorTarget = null
                    viewModel.deleteVehicle(item.vehicle.id)
                    showMessage("已删除 ${item.vehicle.name}")
                }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    versionName: String,
    vehicles: List<VehicleSettingsItem>,
    snackbarHostState: SnackbarHostState,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAddVehicle: () -> Unit,
    onEditVehicle: (VehicleSettingsItem) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onExportChargeCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = LocalRecordColors.current.SurfaceCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(LocalRecordColors.current.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                SettingsSection(title = "主题") {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onThemeModeChange(mode) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = mode == themeMode,
                                onClick = { onThemeModeChange(mode) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = mode.label(),
                                color = LocalRecordColors.current.InkPrimary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "用车") {
                    Text(
                        text = "记录电车的充电，自动算出里程、电耗和花费。记录首页显示最早添加、未归档的那辆车。",
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    vehicles.forEach { item ->
                        VehicleSettingsRow(item = item, onClick = { onEditVehicle(item) })
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onAddVehicle,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "添加车辆")
                    }
                    if (vehicles.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onExportChargeCsv,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "导出充电记录 CSV")
                        }
                    }
                }
            }

            item {
                SettingsSection(title = "数据导出") {
                    Text(
                        text = "导出全部数据用于备份。导出仅在本地完成,不会上传到任何服务器。",
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onExportJson,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "导出 JSON 备份")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = "导出事件 CSV")
                    }
                }
            }

            item {
                SettingsSection(title = "提醒") {
                    Text(
                        text = "为事项开启提醒后,超过设定天数未记录时会收到通知。" +
                            "如果没有收到通知,请在系统设置中允许 Record All 发送通知。",
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            item {
                SettingsSection(title = "关于") {
                    Text(
                        text = "Record All",
                        color = LocalRecordColors.current.InkPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "版本 $versionName · 本地优先的个人记录应用",
                        color = LocalRecordColors.current.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleSettingsRow(
    item: VehicleSettingsItem,
    onClick: () -> Unit
) {
    val colors = LocalRecordColors.current
    val vehicle = item.vehicle
    val archived = vehicle.archivedAt != null
    val detail = listOfNotNull(
        vehicle.batteryCapacityKwh
            ?.let { "${BigDecimal.valueOf(it).stripTrailingZeros().toPlainString()} kWh" }
            ?: "未填电池容量",
        "${item.chargeRecordCount} 条充电记录",
        "已归档".takeIf { archived }
    ).joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.DirectionsCar,
            contentDescription = null,
            tint = if (archived) colors.InkTertiary else colors.AccentPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = vehicle.name,
                color = if (archived) colors.InkSecondary else colors.InkPrimary,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = detail,
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text(
            text = "编辑",
            color = colors.AccentPrimary,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = LocalRecordColors.current.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                color = LocalRecordColors.current.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "跟随系统"
    ThemeMode.LIGHT -> "浅色"
    ThemeMode.DARK -> "深色"
}
