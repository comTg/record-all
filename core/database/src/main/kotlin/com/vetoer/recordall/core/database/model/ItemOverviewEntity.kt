package com.vetoer.recordall.core.database.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import java.time.Instant

data class ItemOverviewEntity(
    @Embedded val item: TrackableItemEntity,
    @ColumnInfo(name = "last_occurred_at") val lastOccurredAt: Instant?,
    @ColumnInfo(name = "latest_note") val latestNote: String?,
    @ColumnInfo(name = "event_count") val eventCount: Int
)
