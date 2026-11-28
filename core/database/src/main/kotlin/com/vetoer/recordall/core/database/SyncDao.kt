package com.vetoer.recordall.core.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity

/**
 * 同步专用 DAO:读取全部行(包括软删除的墓碑,删除也要同步出去),并按主键写回远端更新的行。
 *
 * 写入用 [Upsert](先插入、主键冲突时改为 UPDATE),不用 REPLACE:
 * REPLACE 会先删后插父行,而事项、车辆都有子表外键。
 * 调用方需在同一个事务里按「父表 → 子表」的顺序写入。
 */
@Dao
interface SyncDao {
    @Query("SELECT * FROM trackable_items")
    suspend fun getAllItems(): List<TrackableItemEntity>

    @Query("SELECT * FROM event_records")
    suspend fun getAllEvents(): List<EventRecordEntity>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM vehicles")
    suspend fun getAllVehicles(): List<VehicleEntity>

    @Query("SELECT * FROM charge_records")
    suspend fun getAllChargeRecords(): List<ChargeRecordEntity>

    @Upsert
    suspend fun upsertItems(items: List<TrackableItemEntity>)

    @Upsert
    suspend fun upsertEvents(events: List<EventRecordEntity>)

    @Upsert
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Upsert
    suspend fun upsertVehicles(vehicles: List<VehicleEntity>)

    @Upsert
    suspend fun upsertChargeRecords(records: List<ChargeRecordEntity>)
}
