package com.vetoer.recordall.feature.vehicle

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import kotlinx.coroutines.launch

/** 充电记录列表;当前车辆被归档或删除后调用 [onNoVehicle]。 */
@Composable
fun ChargeRecordsRoute(
    vehicleRepository: VehicleRepository,
    onNoVehicle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: ChargeRecordsViewModel = viewModel(
        factory = ChargeRecordsViewModel.factory(vehicleRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var editingId by remember { mutableStateOf<String?>(null) }
    val vehicle = uiState.vehicle

    LaunchedEffect(uiState.isLoading, vehicle == null) {
        if (!uiState.isLoading && vehicle == null) onNoVehicle()
    }

    ChargeRecordsScreen(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onFilterChange = viewModel::setFilter,
        onOpenCharge = { id -> editingId = id },
        modifier = modifier
    )

    val editing = editingId?.let { id -> uiState.records.firstOrNull { it.id.value == id } }
    if (vehicle != null && editing != null) {
        ChargeEditorDialog(
            vehicle = vehicle,
            records = uiState.records,
            editing = editing,
            onDismiss = { editingId = null },
            onSave = { draft, feedback ->
                editingId = null
                viewModel.saveCharge(vehicle.id, editing.id, draft)
                scope.launch { snackbarHostState.showSnackbar(feedback) }
            },
            onDelete = {
                editingId = null
                viewModel.deleteCharge(editing.id)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        "已删除 ${VehicleFormats.monthDay(editing.localDateTime().toLocalDate())} 的充电"
                    )
                }
            }
        )
    }
}

@Composable
fun ChargeRecordsScreen(
    uiState: ChargeRecordsUiState,
    snackbarHostState: SnackbarHostState,
    onFilterChange: (ChargeType?) -> Unit,
    onOpenCharge: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalRecordColors.current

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
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            item {
                FilterRow(selected = uiState.filter, onSelect = onFilterChange)
            }

            when {
                uiState.isLoading -> item { MessageCard(title = "正在载入", body = "本地记录马上就来。") }

                uiState.records.isEmpty() -> item {
                    MessageCard(
                        title = "还没有充电记录",
                        body = "在用车页点「记一次充电」，第一条记录会作为里程起点。"
                    )
                }

                uiState.groups.isEmpty() -> item {
                    MessageCard(
                        title = "没有${uiState.filter?.label.orEmpty()}的记录",
                        body = "换个充电方式看看，或选「全部」。"
                    )
                }

                else -> {
                    uiState.groups.forEach { group ->
                        item(key = "month-${group.month}") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = group.title,
                                    color = colors.InkPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = group.summary,
                                    color = colors.InkSecondary,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        items(group.records, key = { it.id }) { record ->
                            ChargeRecordRow(record = record, onClick = { onOpenCharge(record.id) })
                        }
                    }
                    item {
                        Text(
                            text = "⚠ 异常：未计入平均 · 漏记：只算里程 · —：本段用电不足 5%",
                            color = colors.InkTertiary,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterRow(
    selected: ChargeType?,
    onSelect: (ChargeType?) -> Unit
) {
    val colors = LocalRecordColors.current
    val options: List<ChargeType?> = listOf(null) + ChargeType.entries
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(text = option?.label ?: "全部") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = colors.SurfaceBase,
                    labelColor = colors.InkSecondary,
                    selectedContainerColor = colors.InkPrimary,
                    selectedLabelColor = colors.SurfaceBase
                )
            )
        }
    }
}
