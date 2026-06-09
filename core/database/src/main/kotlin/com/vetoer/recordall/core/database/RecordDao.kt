package com.vetoer.recordall.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.model.ItemOverviewEntity
import kotlinx.coroutines.flow.Flow
import java.time.Instant

@Dao
interface RecordDao {
    @Transaction
    @Query(
        """
        SELECT
            trackable_items.*,
            latest.occurred_at AS last_occurred_at,
            latest.note AS latest_note,
            COUNT(events.id) AS event_count
        FROM trackable_items
        LEFT JOIN event_records AS latest
            ON latest.id = (
                SELECT id
                FROM event_records
                WHERE item_id = trackable_items.id
                    AND deleted_at IS NULL
                ORDER BY occurred_at DESC
                LIMIT 1
            )
        LEFT JOIN event_records AS events
            ON events.item_id = trackable_items.id
                AND events.deleted_at IS NULL
        WHERE trackable_items.deleted_at IS NULL
            AND trackable_items.archived_at IS NULL
        GROUP BY trackable_items.id
        ORDER BY
            CASE WHEN latest.occurred_at IS NULL THEN 1 ELSE 0 END,
            latest.occurred_at DESC,
            trackable_items.sort_order ASC,
            trackable_items.name ASC
        """
    )
    fun observeItemOverviews(): Flow<List<ItemOverviewEntity>>

    @Query(
        """
        SELECT *
        FROM event_records
        WHERE item_id = :itemId
            AND deleted_at IS NULL
        ORDER BY occurred_at DESC
        """
    )
    fun observeEventsForItem(itemId: String): Flow<List<EventRecordEntity>>

    @Query(
        """
        SELECT COUNT(*)
        FROM event_records
        WHERE deleted_at IS NULL
            AND occurred_at >= :startInclusive
            AND occurred_at < :endExclusive
        """
    )
    fun observeEventCountBetween(
        startInclusive: Instant,
        endExclusive: Instant
    ): Flow<Int>

    @Query(
        """
        SELECT COUNT(*)
        FROM trackable_items
        WHERE deleted_at IS NULL
        """
    )
    suspend fun itemCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItem(item: TrackableItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<TrackableItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvent(event: EventRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvents(events: List<EventRecordEntity>)

    @Query(
        """
        UPDATE event_records
        SET
            deleted_at = :deletedAt,
            updated_at = :deletedAt,
            version = version + 1,
            sync_state = :syncState
        WHERE id = :eventId
            AND deleted_at IS NULL
        """
    )
    suspend fun softDeleteEvent(
        eventId: String,
        deletedAt: Instant,
        syncState: String
    )

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Transaction
    suspend fun upsertSeedData(
        items: List<TrackableItemEntity>,
        events: List<EventRecordEntity>
    ) {
        upsertItems(items)
        upsertEvents(events)
    }
}
