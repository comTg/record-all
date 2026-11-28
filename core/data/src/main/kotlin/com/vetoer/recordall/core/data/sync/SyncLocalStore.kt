package com.vetoer.recordall.core.data.sync

import androidx.room.withTransaction
import com.vetoer.recordall.core.database.RecordAllDatabase

/** 同步引擎看到的本地数据库。 */
interface SyncLocalStore {
    /**
     * 在同一个数据库事务里:读出本地全部行(含软删除)→ 与 [remote] 合并 → 把远端更新的行写回本地。
     *
     * 放在一个事务里,是为了不覆盖用户在同步过程中刚做的修改:
     * 合并时看到的本地数据就是写回时的数据库状态。
     */
    suspend fun mergeWith(remote: SyncSnapshot): SyncMergeResult
}

class RoomSyncLocalStore(
    private val database: RecordAllDatabase
) : SyncLocalStore {
    override suspend fun mergeWith(remote: SyncSnapshot): SyncMergeResult {
        val dao = database.syncDao()
        return database.withTransaction {
            val local = SyncSnapshot(
                items = dao.getAllItems(),
                events = dao.getAllEvents(),
                notes = dao.getAllNotes(),
                vehicles = dao.getAllVehicles(),
                chargeRecords = dao.getAllChargeRecords()
            )
            val result = SyncMerger.merge(local, remote)
            val changes = result.localChanges
            // 先父表后子表,满足外键约束:事项 → 事件 → 笔记(关联事项/事件),车辆 → 充电记录。
            if (changes.items.isNotEmpty()) dao.upsertItems(changes.items)
            if (changes.events.isNotEmpty()) dao.upsertEvents(changes.events)
            if (changes.notes.isNotEmpty()) dao.upsertNotes(changes.notes)
            if (changes.vehicles.isNotEmpty()) dao.upsertVehicles(changes.vehicles)
            if (changes.chargeRecords.isNotEmpty()) dao.upsertChargeRecords(changes.chargeRecords)
            result
        }
    }
}
