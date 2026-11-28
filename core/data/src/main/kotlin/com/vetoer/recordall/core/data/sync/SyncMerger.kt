package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.model.SyncState
import java.time.Instant

/**
 * 合并结果。
 *
 * @property merged 合并后的完整数据,需要时上传到远端。
 * @property localChanges 远端比本地新(或本地没有)的行,需要写回本地数据库。
 * @property remoteChanged [merged] 与远端内容不同,需要上传。
 */
data class SyncMergeResult(
    val merged: SyncSnapshot,
    val localChanges: SyncSnapshot,
    val remoteChanged: Boolean
)

/**
 * 按行合并本地与远端数据:同一 id 取较新的一行(last-write-wins),其余取并集。
 *
 * - 「较新」依次比较 updatedAt、version;两者都相同但内容不同时按内容字符串比较,
 *   保证任意两台设备得到同一个赢家,不会来回覆盖。
 * - 删除是带 deletedAt 的墓碑行,和普通修改一样参与比较,所以删除也会同步。
 * - 合并从不丢弃行:即使远端快照被别的设备覆盖丢了数据,本机的行也会在下一次同步时重新补上。
 * - 比较时忽略 sync_state(本机状态);写回本地的行标记为 [SyncState.SYNCED]。
 * - 远端行引用了两边都不存在的事项/事件/车辆时(只会出现在被手工改坏的文件里),
 *   丢弃该子行或清空笔记的关联,避免写入本地时违反外键约束。
 */
object SyncMerger {
    fun merge(local: SyncSnapshot, remote: SyncSnapshot): SyncMergeResult {
        val normalizedLocal = local.normalized()
        val normalizedRemote = remote.normalized()
        val cleanRemote = normalizedRemote.withoutDanglingReferences(normalizedLocal)

        val items = mergeTable(
            local = normalizedLocal.items,
            remote = cleanRemote.items,
            originalRemote = normalizedRemote.items,
            id = { it.id },
            newerFirst = newestWins({ it.updatedAt }, { it.version })
        )
        val events = mergeTable(
            local = normalizedLocal.events,
            remote = cleanRemote.events,
            originalRemote = normalizedRemote.events,
            id = { it.id },
            newerFirst = newestWins({ it.updatedAt }, { it.version })
        )
        val notes = mergeTable(
            local = normalizedLocal.notes,
            remote = cleanRemote.notes,
            originalRemote = normalizedRemote.notes,
            id = { it.id },
            newerFirst = newestWins({ it.updatedAt }, { it.version })
        )
        val vehicles = mergeTable(
            local = normalizedLocal.vehicles,
            remote = cleanRemote.vehicles,
            originalRemote = normalizedRemote.vehicles,
            id = { it.id },
            newerFirst = newestWins({ it.updatedAt }, { it.version })
        )
        val chargeRecords = mergeTable(
            local = normalizedLocal.chargeRecords,
            remote = cleanRemote.chargeRecords,
            originalRemote = normalizedRemote.chargeRecords,
            id = { it.id },
            newerFirst = newestWins({ it.updatedAt }, { it.version })
        )

        return SyncMergeResult(
            merged = SyncSnapshot(
                items = items.merged,
                events = events.merged,
                notes = notes.merged,
                vehicles = vehicles.merged,
                chargeRecords = chargeRecords.merged
            ),
            localChanges = SyncSnapshot(
                items = items.toLocal,
                events = events.toLocal,
                notes = notes.toLocal,
                vehicles = vehicles.toLocal,
                chargeRecords = chargeRecords.toLocal
            ),
            remoteChanged = items.remoteChanged ||
                events.remoteChanged ||
                notes.remoteChanged ||
                vehicles.remoteChanged ||
                chargeRecords.remoteChanged
        )
    }

    private class MergedTable<T>(
        val merged: List<T>,
        val toLocal: List<T>,
        val remoteChanged: Boolean
    )

    private fun <T : Any> mergeTable(
        local: List<T>,
        remote: List<T>,
        originalRemote: List<T>,
        id: (T) -> String,
        newerFirst: Comparator<T>
    ): MergedTable<T> {
        val localById = local.associateBy(id)
        val remoteById = remote.associateBy(id)
        val ids = (localById.keys + remoteById.keys).sorted()

        val merged = ArrayList<T>(ids.size)
        val toLocal = ArrayList<T>()
        for (rowId in ids) {
            val localRow = localById[rowId]
            val remoteRow = remoteById[rowId]
            val winner = when {
                localRow == null -> remoteRow!!
                remoteRow == null -> localRow
                newerFirst.compare(remoteRow, localRow) > 0 -> remoteRow
                else -> localRow
            }
            merged += winner
            if (winner != localRow) toLocal += winner
        }

        val originalRemoteById = originalRemote.associateBy(id)
        val remoteChanged = merged.size != originalRemoteById.size ||
            merged.any { row -> originalRemoteById[id(row)] != row }
        return MergedTable(merged = merged, toLocal = toLocal, remoteChanged = remoteChanged)
    }

    private fun <T : Any> newestWins(
        updatedAt: (T) -> Instant,
        version: (T) -> Long
    ): Comparator<T> = compareBy<T>(updatedAt)
        .thenBy(version)
        .thenBy { it.toString() }

    private val SYNCED = SyncState.SYNCED.name

    private fun SyncSnapshot.normalized() = SyncSnapshot(
        items = items.map { if (it.syncState == SYNCED) it else it.copy(syncState = SYNCED) },
        events = events.map { if (it.syncState == SYNCED) it else it.copy(syncState = SYNCED) },
        notes = notes.map { if (it.syncState == SYNCED) it else it.copy(syncState = SYNCED) },
        vehicles = vehicles.map { if (it.syncState == SYNCED) it else it.copy(syncState = SYNCED) },
        chargeRecords = chargeRecords.map { if (it.syncState == SYNCED) it else it.copy(syncState = SYNCED) }
    )

    private fun SyncSnapshot.withoutDanglingReferences(local: SyncSnapshot): SyncSnapshot {
        val itemIds = (local.items.asSequence() + items.asSequence()).mapTo(HashSet()) { it.id }
        val validEvents = events.filter { it.itemId in itemIds }
        val eventIds = (local.events.asSequence() + validEvents.asSequence()).mapTo(HashSet()) { it.id }
        val vehicleIds = (local.vehicles.asSequence() + vehicles.asSequence()).mapTo(HashSet()) { it.id }
        return copy(
            events = validEvents,
            notes = notes.map { note -> note.withValidLinks(itemIds, eventIds) },
            chargeRecords = chargeRecords.filter { it.vehicleId in vehicleIds }
        )
    }

    private fun NoteEntity.withValidLinks(itemIds: Set<String>, eventIds: Set<String>): NoteEntity {
        val validItemId = linkedItemId?.takeIf { it in itemIds }
        val validEventId = linkedEventId?.takeIf { it in eventIds }
        return if (validItemId == linkedItemId && validEventId == linkedEventId) {
            this
        } else {
            copy(linkedItemId = validItemId, linkedEventId = validEventId)
        }
    }
}
