package com.vetoer.recordall.feature.vehicle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.domain.vehicle.ChargeSegmentCalculator
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

class ChargeRecordsViewModel(
    private val vehicleRepository: VehicleRepository
) : ViewModel() {
    private val filter = MutableStateFlow<ChargeType?>(null)

    val uiState: StateFlow<ChargeRecordsUiState> = combine(
        vehicleRepository.observeCurrentVehicleWithRecords(),
        filter
    ) { current, selectedFilter ->
        if (current == null) {
            ChargeRecordsUiState(isLoading = false, filter = selectedFilter)
        } else {
            buildChargeRecordsUiState(current.vehicle, current.records, selectedFilter)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChargeRecordsUiState()
    )

    fun setFilter(value: ChargeType?) {
        filter.value = value
    }

    fun saveCharge(vehicleId: EntityId, editingId: EntityId?, draft: ChargeRecordDraft) {
        viewModelScope.launch {
            if (editingId == null) {
                vehicleRepository.addChargeRecord(vehicleId, draft)
            } else {
                vehicleRepository.updateChargeRecord(editingId, draft)
            }
        }
    }

    fun deleteCharge(recordId: EntityId) {
        viewModelScope.launch { vehicleRepository.deleteChargeRecord(recordId) }
    }

    companion object {
        fun factory(vehicleRepository: VehicleRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ChargeRecordsViewModel(vehicleRepository) as T
                }
            }
        }
    }
}

data class ChargeMonthGroupUi(
    val month: YearMonth,
    val title: String,
    /** 「4 次 · 926 km · ¥74.59」;里程是本月结算的区间里程。 */
    val summary: String,
    val records: List<ChargeRecordUi>
)

data class ChargeRecordsUiState(
    val isLoading: Boolean = true,
    val vehicle: Vehicle? = null,
    /** 编辑弹层校验和预览用。 */
    val records: List<ChargeRecord> = emptyList(),
    val filter: ChargeType? = null,
    val groups: List<ChargeMonthGroupUi> = emptyList()
)

internal fun buildChargeRecordsUiState(
    vehicle: Vehicle,
    records: List<ChargeRecord>,
    filter: ChargeType?
): ChargeRecordsUiState {
    val capacity = vehicle.batteryCapacityKwh
    // 区间按全部记录计算,筛选只影响显示哪些行,不改变每行的区间里程和电耗。
    val visible = ChargeSegmentCalculator.calculate(records)
        .filter { filter == null || it.record.chargeType == filter }
    val groups = visible
        .groupBy { YearMonth.from(it.localDate) }
        .toSortedMap(compareByDescending { it })
        .map { (month, segments) ->
            ChargeMonthGroupUi(
                month = month,
                title = VehicleFormats.yearMonth(month),
                summary = "${segments.size} 次 · " +
                    "${VehicleFormats.kmWithUnit(segments.sumOf { it.countedDistanceKm })} · " +
                    VehicleFormats.yuan(segments.sumOf { it.record.costCents }),
                records = segments.asReversed().map { it.toUi(capacity) }
            )
        }
    return ChargeRecordsUiState(
        isLoading = false,
        vehicle = vehicle,
        records = records,
        filter = filter,
        groups = groups
    )
}
