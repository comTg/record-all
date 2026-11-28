package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity

/**
 * 一份完整的同步数据:每张表的全部行,包括软删除的墓碑。
 *
 * 直接复用 Room Entity:同步需要的正是数据库里的原始行(含 updatedAt / version / deletedAt),
 * 不经过 domain model 的过滤和派生。
 */
data class SyncSnapshot(
    val items: List<TrackableItemEntity> = emptyList(),
    val events: List<EventRecordEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val vehicles: List<VehicleEntity> = emptyList(),
    val chargeRecords: List<ChargeRecordEntity> = emptyList()
) {
    val rowCount: Int
        get() = items.size + events.size + notes.size + vehicles.size + chargeRecords.size

    companion object {
        val EMPTY = SyncSnapshot()
    }
}
