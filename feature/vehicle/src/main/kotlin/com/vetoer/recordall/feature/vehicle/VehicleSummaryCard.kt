package com.vetoer.recordall.feature.vehicle

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.data.time.currentDateFlow
import com.vetoer.recordall.core.domain.vehicle.ChargeSegmentCalculator
import com.vetoer.recordall.core.domain.vehicle.StatsPeriod
import com.vetoer.recordall.core.domain.vehicle.VehicleStatsCalculator
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import com.vetoer.recordall.core.ui.component.ItemOverviewRow
import com.vetoer.recordall.core.ui.theme.LocalRecordColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * 记录首页的用车卡片:没有未归档车辆时不显示任何内容。
 * 点卡片进入用车总览;点「充电」在首页直接弹出录入层,保存后把反馈文案交给 [onChargeSaved]。
 */
@Composable
fun VehicleSummaryCard(
    vehicleRepository: VehicleRepository,
    onOpenVehicle: () -> Unit,
    onChargeSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val viewModel: VehicleSummaryViewModel = viewModel(
        factory = VehicleSummaryViewModel.factory(vehicleRepository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showChargeEditor by remember { mutableStateOf(false) }
    val vehicle = uiState.vehicle ?: return

    ItemOverviewRow(
        name = vehicle.name,
        lastSummary = uiState.summary,
        daysSinceLast = uiState.daysSinceLastCharge,
        attentionRequired = false,
        accentColor = LocalRecordColors.current.AccentPrimary,
        icon = Icons.Filled.DirectionsCar,
        onClick = onOpenVehicle,
        onQuickRecord = { showChargeEditor = true },
        quickActionLabel = "充电",
        quickActionIcon = Icons.Filled.Bolt,
        modifier = modifier
    )

    if (showChargeEditor) {
        ChargeEditorDialog(
            vehicle = vehicle,
            records = uiState.records,
            editing = null,
            onDismiss = { showChargeEditor = false },
            onSave = { draft, feedback ->
                showChargeEditor = false
                viewModel.addCharge(vehicle.id, draft)
                onChargeSaved(feedback)
            }
        )
    }
}

class VehicleSummaryViewModel(
    private val vehicleRepository: VehicleRepository
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()

    val uiState: StateFlow<VehicleSummaryUiState> = combine(
        vehicleRepository.observeCurrentVehicleWithRecords(),
        currentDateFlow(zoneId)
    ) { current, today ->
        current?.let { buildVehicleSummaryUiState(it.vehicle, it.records, today, zoneId) }
            ?: VehicleSummaryUiState()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VehicleSummaryUiState()
    )

    fun addCharge(vehicleId: EntityId, draft: ChargeRecordDraft) {
        viewModelScope.launch { vehicleRepository.addChargeRecord(vehicleId, draft) }
    }

    companion object {
        fun factory(vehicleRepository: VehicleRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return VehicleSummaryViewModel(vehicleRepository) as T
                }
            }
        }
    }
}

data class VehicleSummaryUiState(
    /** null 表示没有未归档车辆,首页不显示卡片。 */
    val vehicle: Vehicle? = null,
    val records: List<ChargeRecord> = emptyList(),
    /** 两行:「上次充电 10月12日」「本月 926 km · 14.7 kWh/百公里」。 */
    val summary: String = "",
    /** 上次充电距今几天,口径与事项的「距今天数」一致。 */
    val daysSinceLastCharge: Long? = null
)

internal fun buildVehicleSummaryUiState(
    vehicle: Vehicle,
    records: List<ChargeRecord>,
    today: LocalDate,
    zoneId: ZoneId
): VehicleSummaryUiState {
    val segments = ChargeSegmentCalculator.calculate(records)
    val latest = segments.lastOrNull()?.record
        ?: return VehicleSummaryUiState(
            vehicle = vehicle,
            records = records,
            summary = "还没有充电记录\n点「充电」记第一次，作为里程起点"
        )
    val latestDate = latest.occurredAt.atZone(zoneId).toLocalDate()
    val month = VehicleStatsCalculator.periodStats(segments, StatsPeriod.MONTH, today)
    val monthLine = if (month.segmentCount == 0) {
        "本月还没有结算的里程"
    } else {
        val consumption = month.consumptionPercentPer100Km
            ?.let { " · ${consumptionText(it, vehicle.batteryCapacityKwh)}" }
            .orEmpty()
        "本月 ${VehicleFormats.wholeNumber(month.distanceKm)} km$consumption"
    }
    return VehicleSummaryUiState(
        vehicle = vehicle,
        records = records,
        summary = "上次充电 ${VehicleFormats.monthDay(latestDate)}\n$monthLine",
        daysSinceLastCharge = ChronoUnit.DAYS.between(latestDate, today).coerceAtLeast(0)
    )
}
