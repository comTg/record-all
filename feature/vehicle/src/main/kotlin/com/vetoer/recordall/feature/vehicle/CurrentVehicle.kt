package com.vetoer.recordall.feature.vehicle

import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.Vehicle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

internal data class VehicleWithRecords(
    val vehicle: Vehicle,
    val records: List<ChargeRecord>
)

/** 当前车辆(最早创建的未归档车辆)和它的全部充电记录;没有车辆时发 null。 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun VehicleRepository.observeCurrentVehicleWithRecords(): Flow<VehicleWithRecords?> {
    return observeCurrentVehicle().flatMapLatest { vehicle ->
        if (vehicle == null) {
            flowOf(null)
        } else {
            observeChargeRecords(vehicle.id).map { records -> VehicleWithRecords(vehicle, records) }
        }
    }
}
