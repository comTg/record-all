package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.data.sync.SyncFormatException
import com.vetoer.recordall.core.data.sync.SyncLocalStore
import com.vetoer.recordall.core.data.sync.SyncMergeResult
import com.vetoer.recordall.core.data.sync.SyncMerger
import com.vetoer.recordall.core.data.sync.SyncSnapshot
import com.vetoer.recordall.core.data.sync.SyncSnapshotCodec
import com.vetoer.recordall.core.data.sync.SyncTestData.T0
import com.vetoer.recordall.core.data.sync.SyncTestData.at
import com.vetoer.recordall.core.data.sync.SyncTestData.item
import com.vetoer.recordall.core.sync.RemoteSnapshot
import com.vetoer.recordall.core.sync.RemoteSyncStore
import com.vetoer.recordall.core.sync.WriteResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.ZoneOffset

class SnapshotSyncManagerTest {
    private val clock = Clock.fixed(T0, ZoneOffset.UTC)

    @Test
    fun firstSyncUploadsLocalData() = runTest {
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"))))
        val remote = FakeRemoteStore()

        val report = SnapshotSyncManager(local, remote, clock).sync().getOrThrow()

        assertEquals(SyncReport(pulledCount = 0, uploaded = true), report)
        assertEquals(listOf("a"), remote.decoded().items.map { it.id })
        assertEquals(1, remote.writes)
    }

    @Test
    fun pullsRemoteChangesWithoutUploadingWhenNothingNewLocally() = runTest {
        val remote = FakeRemoteStore(SyncSnapshot(items = listOf(item("a", updatedAt = at(10), version = 2))))
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"))))

        val report = SnapshotSyncManager(local, remote, clock).sync().getOrThrow()

        assertEquals(SyncReport(pulledCount = 1, uploaded = false), report)
        assertEquals(at(10), local.snapshot.items.single().updatedAt)
        assertEquals(0, remote.writes)
    }

    @Test
    fun conflictTriggersRereadAndMerge() = runTest {
        val remote = FakeRemoteStore(SyncSnapshot(items = listOf(item("a"))))
        // 第一次写入前,另一台设备抢先写入了 b。
        remote.beforeNextWrite = {
            remote.content = SyncSnapshotCodec.encode(SyncSnapshot(items = listOf(item("a"), item("b"))), T0)
            remote.etag = "other-device"
        }
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"), item("c"))))

        val report = SnapshotSyncManager(local, remote, clock).sync().getOrThrow()

        assertTrue(report.uploaded)
        assertEquals(listOf("a", "b", "c"), remote.decoded().items.map { it.id })
        assertEquals(listOf("a", "b", "c"), local.snapshot.items.map { it.id }.sorted())
    }

    @Test
    fun corruptRemoteIsRebuiltFromLocal() = runTest {
        val remote = FakeRemoteStore().apply {
            content = "{\"format\":\"record-all-sy"
            etag = "broken"
        }
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"))))

        val report = SnapshotSyncManager(local, remote, clock).sync().getOrThrow()

        assertTrue(report.repairedRemote)
        assertEquals(listOf("a"), remote.decoded().items.map { it.id })
    }

    @Test
    fun newerRemoteSchemaFailsWithoutOverwriting() = runTest {
        val newer = """{"format":"record-all-sync","schemaVersion":${SyncSnapshotCodec.SCHEMA_VERSION + 1}}"""
        val remote = FakeRemoteStore().apply {
            content = newer
            etag = "v9"
        }
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"))))

        val result = SnapshotSyncManager(local, remote, clock).sync()

        assertTrue(result.exceptionOrNull() is SyncFormatException)
        assertEquals(newer, remote.content)
        assertEquals(0, remote.writes)
    }

    @Test
    fun givesUpAfterRepeatedConflicts() = runTest {
        val remote = FakeRemoteStore().apply { alwaysConflict = true }
        val local = FakeLocalStore(SyncSnapshot(items = listOf(item("a"))))

        val result = SnapshotSyncManager(local, remote, clock, maxAttempts = 2).sync()

        assertTrue(result.exceptionOrNull() is SyncConflictException)
        assertNull(remote.content)
    }

    private class FakeLocalStore(var snapshot: SyncSnapshot) : SyncLocalStore {
        override suspend fun mergeWith(remote: SyncSnapshot): SyncMergeResult {
            val result = SyncMerger.merge(snapshot, remote)
            val changes = result.localChanges
            snapshot = SyncSnapshot(
                items = (snapshot.items.associateBy { it.id } + changes.items.associateBy { it.id }).values.toList(),
                events = (snapshot.events.associateBy { it.id } + changes.events.associateBy { it.id }).values.toList(),
                notes = (snapshot.notes.associateBy { it.id } + changes.notes.associateBy { it.id }).values.toList(),
                vehicles = (snapshot.vehicles.associateBy { it.id } + changes.vehicles.associateBy { it.id }).values.toList(),
                chargeRecords = (snapshot.chargeRecords.associateBy { it.id } + changes.chargeRecords.associateBy { it.id })
                    .values.toList()
            )
            return result
        }
    }

    /** 模拟支持 If-Match 的服务端:写入时 ETag 与读取时不同就返回冲突。 */
    private class FakeRemoteStore(initial: SyncSnapshot? = null) : RemoteSyncStore {
        var content: String? = initial?.let { SyncSnapshotCodec.encode(it, T0) }
        var etag: String? = initial?.let { "v0" }
        var writes = 0
        var alwaysConflict = false
        var beforeNextWrite: (() -> Unit)? = null

        override suspend fun read(): RemoteSnapshot? = content?.let { RemoteSnapshot(it, etag) }

        override suspend fun write(content: String, expected: RemoteSnapshot?): WriteResult {
            beforeNextWrite?.also { beforeNextWrite = null }?.invoke()
            if (alwaysConflict || expected?.etag != etag) return WriteResult.Conflict
            writes++
            this.content = content
            etag = "v$writes"
            return WriteResult.Success
        }

        fun decoded(): SyncSnapshot = SyncSnapshotCodec.decode(content!!)
    }
}
