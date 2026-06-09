package com.vetoer.recordall.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(
            entity = TrackableItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_item_id"],
            onDelete = ForeignKey.NO_ACTION
        ),
        ForeignKey(
            entity = EventRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["linked_event_id"],
            onDelete = ForeignKey.NO_ACTION
        )
    ],
    indices = [
        Index(value = ["linked_item_id"]),
        Index(value = ["linked_event_id"]),
        Index(value = ["updated_at"])
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    @ColumnInfo(name = "linked_item_id") val linkedItemId: String?,
    @ColumnInfo(name = "linked_event_id") val linkedEventId: String?,
    val pinned: Boolean,
    @ColumnInfo(name = "archived_at") val archivedAt: Instant?,
    @ColumnInfo(name = "created_at") val createdAt: Instant,
    @ColumnInfo(name = "updated_at") val updatedAt: Instant,
    @ColumnInfo(name = "deleted_at") val deletedAt: Instant?,
    val version: Long,
    @ColumnInfo(name = "sync_state") val syncState: String
)
