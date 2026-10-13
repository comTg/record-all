package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.model.ChargeRecord
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import kotlinx.coroutines.flow.Flow

interface VehicleRepository {
    /** 未删除的车辆(含已归档),按创建时间升序。 */
    fun observeVehicles(): Flow<List<Vehicle>>

    /** 当前车辆:最早创建的未归档车辆;P1 只显示这一辆。 */
    fun observeCurrentVehicle(): Flow<Vehicle?>

    /** 某辆车未删除的充电记录,按充电时间升序。 */
    fun observeChargeRecords(vehicleId: EntityId): Flow<List<ChargeRecord>>

    /** 所有车辆未删除的充电记录,按充电时间升序;用于导出。 */
    fun observeAllChargeRecords(): Flow<List<ChargeRecord>>

    suspend fun createVehicle(
        name: String,
        batteryCapacityKwh: Double?
    ): EntityId

    suspend fun updateVehicle(
        vehicleId: EntityId,
        name: String,
        batteryCapacityKwh: Double?
    )

    suspend fun setVehicleArchived(vehicleId: EntityId, archived: Boolean)

    /** 软删除车辆和它的全部充电记录。 */
    suspend fun deleteVehicle(vehicleId: EntityId)

    suspend fun addChargeRecord(
        vehicleId: EntityId,
        draft: ChargeRecordDraft
    ): EntityId

    suspend fun updateChargeRecord(
        recordId: EntityId,
        draft: ChargeRecordDraft
    )

    suspend fun deleteChargeRecord(recordId: EntityId)
}
