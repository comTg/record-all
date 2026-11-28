package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.data.sync.SyncTestData.at
import com.vetoer.recordall.core.data.sync.SyncTestData.charge
import com.vetoer.recordall.core.data.sync.SyncTestData.event
import com.vetoer.recordall.core.data.sync.SyncTestData.item
import com.vetoer.recordall.core.data.sync.SyncTestData.note
import com.vetoer.recordall.core.data.sync.SyncTestData.vehicle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergerTest {
    @Test
    fun firstSyncUploadsLocalRowsAndChangesNothingLocally() {
        val local = SyncSnapshot(items = listOf(item("a")), events = listOf(event("e1", itemId = "a")))

        val result = SyncMerger.merge(local, SyncSnapshot.EMPTY)

        assertTrue(result.remoteChanged)
        assertEquals(0, result.localChanges.rowCount)
        assertEquals(listOf("a"), result.merged.items.map { it.id })
        assertEquals(listOf("e1"), result.merged.events.map { it.id })
    }

    @Test
    fun remoteOnlyRowsArePulledAsSynced() {
        val remote = SyncSnapshot(items = listOf(item("b")), events = listOf(event("e2", itemId = "b")))

        val result = SyncMerger.merge(SyncSnapshot.EMPTY, remote)

        assertFalse(result.remoteChanged)
        assertEquals(listOf("b"), result.localChanges.items.map { it.id })
        assertEquals(listOf("e2"), result.localChanges.events.map { it.id })
        assertTrue(result.localChanges.items.all { it.syncState == "SYNCED" })
    }

    @Test
    fun newerUpdateWinsOnEitherSide() {
        val local = SyncSnapshot(
            items = listOf(
                item("a", name = "本机新", updatedAt = at(10), version = 2),
                item("b", name = "本机旧", updatedAt = at(1))
            )
        )
        val remote = SyncSnapshot(
            items = listOf(
                item("a", name = "云端旧", updatedAt = at(5), version = 2),
                item("b", name = "云端新", updatedAt = at(20), version = 3)
            )
        )

        val result = SyncMerger.merge(local, remote)

        assertEquals(listOf("本机新", "云端新"), result.merged.items.map { it.name })
        assertEquals(listOf("云端新"), result.localChanges.items.map { it.name })
        assertTrue(result.remoteChanged)
    }

    @Test
    fun deletionPropagatesAsTombstone() {
        val local = SyncSnapshot(items = listOf(item("a")), events = listOf(event("e1", itemId = "a")))
        val remote = SyncSnapshot(
            items = listOf(item("a", updatedAt = at(30), version = 2, deletedAt = at(30))),
            events = listOf(event("e1", itemId = "a", updatedAt = at(30), version = 2, deletedAt = at(30)))
        )

        val result = SyncMerger.merge(local, remote)

        assertEquals(at(30), result.localChanges.items.single().deletedAt)
        assertEquals(at(30), result.localChanges.events.single().deletedAt)
        assertFalse(result.remoteChanged)
    }

    @Test
    fun identicalDataIgnoringSyncStateNeedsNoChanges() {
        val local = SyncSnapshot(items = listOf(item("a", syncState = "PENDING_UPDATE")))
        val remote = SyncSnapshot(items = listOf(item("a", syncState = "SYNCED")))

        val result = SyncMerger.merge(local, remote)

        assertFalse(result.remoteChanged)
        assertEquals(0, result.localChanges.rowCount)
    }

    @Test
    fun tieIsResolvedTheSameWayOnBothDevices() {
        val deviceA = SyncSnapshot(items = listOf(item("a", name = "甲", updatedAt = at(5))))
        val deviceB = SyncSnapshot(items = listOf(item("a", name = "乙", updatedAt = at(5))))

        val onA = SyncMerger.merge(local = deviceA, remote = deviceB)
        val onB = SyncMerger.merge(local = deviceB, remote = deviceA)

        assertEquals(onA.merged, onB.merged)
    }

    @Test
    fun mergingTwiceConverges() {
        val local = SyncSnapshot(items = listOf(item("a", updatedAt = at(10)), item("c")))
        val remote = SyncSnapshot(items = listOf(item("a", updatedAt = at(5)), item("b")))

        val first = SyncMerger.merge(local, remote)
        val localAfterApply = SyncSnapshot(
            items = (local.items.associateBy { it.id } + first.localChanges.items.associateBy { it.id }).values.toList()
        )
        val second = SyncMerger.merge(localAfterApply, first.merged)

        assertFalse(second.remoteChanged)
        assertEquals(0, second.localChanges.rowCount)
    }

    @Test
    fun danglingRemoteReferencesAreDroppedButValidOnesKept() {
        val local = SyncSnapshot(items = listOf(item("a")), vehicles = listOf(vehicle("v1")))
        val remote = SyncSnapshot(
            events = listOf(event("ok", itemId = "a"), event("orphan", itemId = "missing")),
            notes = listOf(note("n1", linkedItemId = "missing", linkedEventId = "ok")),
            chargeRecords = listOf(charge("c1", vehicleId = "v1"), charge("c2", vehicleId = "gone"))
        )

        val result = SyncMerger.merge(local, remote)

        assertEquals(listOf("ok"), result.localChanges.events.map { it.id })
        assertEquals(listOf("c1"), result.localChanges.chargeRecords.map { it.id })
        val pulledNote = result.localChanges.notes.single()
        assertNull(pulledNote.linkedItemId)
        assertEquals("ok", pulledNote.linkedEventId)
        // 清理过的内容与远端不同,需要上传修正后的版本。
        assertTrue(result.remoteChanged)
    }
}
