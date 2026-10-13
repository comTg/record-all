package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.domain.vehicle.StatsPeriod
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.ui.component.BarChartEntry
import com.vetoer.recordall.core.ui.component.MetricTile
import com.vetoer.recordall.core.ui.component.MonthlyBarChart
import com.vetoer.recordall.core.ui.component.SectionCard
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import kotlinx.coroutines.launch

/** 充电录入弹层的打开方式。 */
internal sealed interface ChargeEditorTarget {
    data object Add : ChargeEditorTarget
    data class Edit(val record: ChargeRecord) : ChargeEditorTarget
}

/**
 * 用车总览。右上角的车辆设置入口在根 TopAppBar 上,所以车辆设置弹层的显隐由调用方持有:
 * [showVehicleEditor] / [onShowVehicleEditor] / [onDismissVehicleEditor]。
 * 当前车辆被归档或删除后(没有车辆可显示)调用 [onNoVehicle]。
 */
@Composable
fun VehicleHomeRoute(
    vehicleRepository: VehicleRepository,
    showVehicleEditor: Boolean,
    onShowVehicleEditor: () -> Unit,
    onDismissVehicleEditor: () -> Unit,
    onOpenChargeRecords: () -> Unit,
    onNoVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: VehicleHomeViewModel = viewModel(
        factory = VehicleHomeViewModel.factory(vehicleRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var chargeEditor by remember { mutableStateOf<ChargeEditorTarget?>(null) }
    var showConsumptionInfo by remember { mutableStateOf(false) }
    val vehicle = uiState.vehicle

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(uiState.isLoading, vehicle == null) {
        if (!uiState.isLoading && vehicle == null) {
            onDismissVehicleEditor()
            onNoVehicle()
        }
    }

    VehicleHomeScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onPeriodChange = viewModel::setPeriod,
        onTrendMetricChange = viewModel::setTrendMetric,
        onAddCharge = { chargeEditor = ChargeEditorTarget.Add },
        onOpenCharge = { id ->
            uiState.records.firstOrNull { it.id.value == id }?.let { chargeEditor = ChargeEditorTarget.Edit(it) }
        },
        onOpenChargeRecords = onOpenChargeRecords,
        onShowConsumptionInfo = { showConsumptionInfo = true },
        onEditVehicle = onShowVehicleEditor,
        modifier = modifier
    )

    if (vehicle != null) {
        chargeEditor?.let { target ->
            val editing = (target as? ChargeEditorTarget.Edit)?.record
            ChargeEditorDialog(
                vehicle = vehicle,
                records = uiState.records,
                editing = editing,
                onDismiss = { chargeEditor = null },
                onSave = { draft, feedback ->
                    chargeEditor = null
                    viewModel.saveCharge(vehicle.id, editing?.id, draft)
                    showMessage(feedback)
                },
                onDelete = editing?.let { record ->
                    {
                        chargeEditor = null
                        viewModel.deleteCharge(record.id)
                        showMessage("已删除 ${VehicleFormats.monthDay(record.localDateTime().toLocalDate())} 的充电")
                    }
                }
            )
        }

        if (showVehicleEditor) {
            VehicleEditorDialog(
                vehicle = vehicle,
                chargeRecordCount = uiState.records.size,
                onDismiss = onDismissVehicleEditor,
                onSave = { name, capacity ->
                    onDismissVehicleEditor()
                    viewModel.updateVehicle(vehicle.id, name, capacity)
                    showMessage("已更新 $name")
                },
                onToggleArchive = {
                    onDismissVehicleEditor()
                    viewModel.setVehicleArchived(vehicle.id, archived = true)
                },
                onDelete = {
                    onDismissVehicleEditor()
                    viewModel.deleteVehicle(vehicle.id)
                }
            )
        }
    }

    if (showConsumptionInfo) {
        ConsumptionInfoDialog(onDismiss = { showConsumptionInfo = false })
    }
}

@Composable
fun VehicleHomeScreen(
    uiState: VehicleHomeUiState,
    snackbarHostState: SnackbarHostState,
    onPeriodChange: (StatsPeriod) -> Unit,
    onTrendMetricChange: (TrendMetric) -> Unit,
    onAddCharge: () -> Unit,
    onOpenCharge: (String) -> Unit,
    onOpenChargeRecords: () -> Unit,
    onShowConsumptionInfo: () -> Unit,
    onEditVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRecordColors.current
    val vehicle = uiState.vehicle

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = colors.SurfaceCanvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.SurfaceCanvas)
                .padding(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            when {
                uiState.isLoading -> item { MessageCard(title = "正在载入", body = "本地记录马上就来。") }

                vehicle == null -> item {
                    MessageCard(title = "还没有车辆", body = "到「设置 → 用车」添加车辆后，这里会显示里程、电耗和花费。")
                }

                else -> {
                    item {
                        VehicleHeader(
                            name = vehicle.name,
                            subtitle = uiState.subtitle,
                            period = uiState.period,
                            onPeriodChange = onPeriodChange,
                            showPeriods = uiState.recentCharges.isNotEmpty()
                        )
                    }

                    if (uiState.recentCharges.isEmpty()) {
                        item { FirstChargeCard(onAddCharge = onAddCharge) }
                    } else {
                        item {
                            MetricsGrid(
                                uiState = uiState,
                                onShowConsumptionInfo = onShowConsumptionInfo
                            )
                        }
                        uiState.consumptionHint?.let { hint ->
                            item { NoticeStrip(text = hint, tint = colors.InkSecondary, background = colors.SurfaceSubtle) }
                        }
                        uiState.rangeHint?.let { hint ->
                            item {
                                NoticeStrip(
                                    text = hint,
                                    tint = colors.AccentBlue,
                                    background = colors.AccentBlue.copy(alpha = 0.12f),
                                    leadingIcon = true
                                )
                            }
                        }
                        if (uiState.capacityMissing) {
                            item { CapacityHint(onEditVehicle = onEditVehicle) }
                        }
                        item { AddChargeButton(onClick = onAddCharge) }
                        uiState.trend?.let { trend ->
                            item {
                                TrendCard(
                                    trend = trend,
                                    metric = uiState.trendMetric,
                                    onMetricChange = onTrendMetricChange
                                )
                            }
                        }
                        uiState.composition?.let { composition ->
                            item { CompositionCard(composition = composition) }
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "最近充电",
                                    color = colors.InkPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onOpenChargeRecords) {
                                    Text(text = "全部记录 ›", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        items(uiState.recentCharges, key = { it.id }) { record ->
                            ChargeRecordRow(record = record, onClick = { onOpenCharge(record.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VehicleHeader(
    name: String,
    subtitle: String,
    period: StatsPeriod,
    onPeriodChange: (StatsPeriod) -> Unit,
    showPeriods: Boolean
) {
    val colors = LocalRecordColors.current
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = name,
                color = colors.InkPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (showPeriods) {
                PillToggle(
                    options = StatsPeriod.entries,
                    selected = period,
                    label = { it.title },
                    onSelect = onPeriodChange
                )
            }
        }
        if (subtitle.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun MetricsGrid(
    uiState: VehicleHomeUiState,
    onShowConsumptionInfo: () -> Unit
) {
    val tiles = listOfNotNull(uiState.distance, uiState.consumption, uiState.cost, uiState.costPerKm)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        tiles.chunked(2).forEach { rowTiles ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowTiles.forEach { metric ->
                    VehicleMetricTile(
                        metric = metric,
                        onShowInfo = onShowConsumptionInfo.takeIf { metric === uiState.consumption },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun VehicleMetricTile(
    metric: MetricUi,
    onShowInfo: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val colors = LocalRecordColors.current
    MetricTile(
        value = metric.value,
        unit = metric.unit,
        label = metric.label,
        caption = metric.caption,
        captionColor = when (metric.captionTone) {
            CaptionTone.NEUTRAL -> colors.InkSecondary
            CaptionTone.WORSE -> colors.AccentCoral
            CaptionTone.BETTER -> colors.AccentBlue
        },
        trailing = onShowInfo?.let { showInfo ->
            {
                // 不用 IconButton:它的 48dp 最小触控尺寸会把数值行撑高,同排两张卡的数字就对不齐了。
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable(onClickLabel = "查看电耗口径", role = Role.Button, onClick = showInfo),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "电耗怎么算",
                        tint = colors.InkTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        },
        modifier = modifier
    )
}

@Composable
private fun NoticeStrip(
    text: String,
    tint: Color,
    background: Color,
    leadingIcon: Boolean = false
) {
    val colors = LocalRecordColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = background,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon) {
                Icon(
                    imageVector = Icons.Filled.BatteryChargingFull,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = colors.InkPrimary,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun CapacityHint(onEditVehicle: () -> Unit) {
    val colors = LocalRecordColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "没填电池容量，电耗按 %/百公里 显示",
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onEditVehicle) {
                Text(text = "去填写", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun AddChargeButton(onClick: () -> Unit) {
    val colors = LocalRecordColors.current
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colors.AccentPrimary,
            contentColor = colors.SurfaceBase
        )
    ) {
        Icon(imageVector = Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text(text = "记一次充电", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun TrendCard(
    trend: TrendUi,
    metric: TrendMetric,
    onMetricChange: (TrendMetric) -> Unit
) {
    val colors = LocalRecordColors.current
    SectionCard(
        title = "月度趋势",
        action = {
            PillToggle(
                options = TrendMetric.entries,
                selected = metric,
                label = { it.label },
                onSelect = onMetricChange
            )
        }
    ) {
        if (trend.hasData) {
            MonthlyBarChart(
                entries = trend.bars.map { bar ->
                    BarChartEntry(
                        label = bar.label,
                        value = bar.value,
                        valueLabel = bar.valueLabel,
                        highlighted = bar.highlighted
                    )
                },
                mutedBarColor = colors.AccentPrimary.copy(alpha = 0.24f),
                averageValue = trend.average,
                contentDescription = trend.summary
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = trend.summary,
            color = colors.InkSecondary,
            style = MaterialTheme.typography.bodySmall,
            // 图表已用同一段摘要作为无障碍描述,这里不再重复朗读。
            modifier = if (trend.hasData) Modifier.clearAndSetSemantics { } else Modifier
        )
    }
}

@Composable
private fun CompositionCard(composition: CompositionUi) {
    val colors = LocalRecordColors.current
    SectionCard(
        title = composition.title,
        action = {
            Text(
                text = "按充入电量",
                color = colors.InkTertiary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp)),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            composition.rows.filter { it.share > 0f }.forEach { row ->
                Box(
                    modifier = Modifier
                        .weight(row.share)
                        .fillMaxHeight()
                        .background(row.chargeType.color())
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        composition.rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider(color = colors.LineSubtle)
            }
            Row(
                modifier = Modifier.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(row.chargeType.color())
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = row.chargeType.label,
                        color = colors.InkPrimary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = row.detail,
                        color = colors.InkSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    text = row.cost,
                    color = colors.InkPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        NoticeStrip(
            text = composition.conclusion,
            tint = colors.AccentAmber,
            background = colors.AccentAmber.copy(alpha = 0.14f)
        )
    }
}

@Composable
private fun FirstChargeCard(onAddCharge: () -> Unit) {
    val colors = LocalRecordColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "还没有充电记录",
                color = colors.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "记录第一次充电。它会作为里程起点，从第二次开始算电耗。",
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            AddChargeButton(onClick = onAddCharge)
        }
    }
}

@Composable
internal fun MessageCard(title: String, body: String) {
    val colors = LocalRecordColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.SurfaceBase,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                color = colors.InkPrimary,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = body,
                color = colors.InkSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/** 胶囊样式的单选切换,用于周期和趋势指标。 */
@Composable
private fun <T> PillToggle(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit
) {
    val colors = LocalRecordColors.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(colors.SurfaceSubtle)
            .padding(3.dp)
            .selectableGroup()
    ) {
        options.forEach { option ->
            val isSelected = option == selected
            Text(
                text = label(option),
                color = if (isSelected) colors.InkPrimary else colors.InkSecondary,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .clip(shape)
                    .background(if (isSelected) colors.SurfaceBase else Color.Transparent)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(option) })
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun ConsumptionInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "电耗怎么算") },
        text = {
            Text(
                text = "• 相邻两次充电之间算一个区间：区间里程 = 本次表显里程 − 上次表显里程，区间用电 = 上次充后% − 本次充前%。\n" +
                    "• 百公里电耗 = 有效区间用电之和 ÷ 有效区间里程之和 × 100；填了电池容量时再换算成 kWh。\n" +
                    "• 这是电池侧电耗，接近车机显示，不含充电损耗（约 5%~15%）；损耗的钱已经包含在你记的金额里。\n" +
                    "• 漏记的区间只算里程；电量不降反升、或折算满电续航不在 100~1,500 km 的区间判为异常，不计入电耗。\n" +
                    "• 用电不足 5% 的区间误差较大，列表显示「—」，但仍计入汇总。\n" +
                    "• 区间归属到后一次充电所在的月份，所以本月里程在充电时才更新。"
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = "知道了") }
        }
    )
}
