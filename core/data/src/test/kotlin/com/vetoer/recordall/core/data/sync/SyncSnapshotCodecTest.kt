package com.vetoer.recordall.core.data.sync

import com.vetoer.recordall.core.data.sync.SyncTestData.T0
import com.vetoer.recordall.core.data.sync.SyncTestData.at
import com.vetoer.recordall.core.data.sync.SyncTestData.charge
import com.vetoer.recordall.core.data.sync.SyncTestData.event
import com.vetoer.recordall.core.data.sync.SyncTestData.item
import com.vetoer.recordall.core.data.sync.SyncTestData.note
import com.vetoer.recordall.core.data.sync.SyncTestData.vehicle
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test

class SyncSnapshotCodecTest {
    @Test
    fun roundTripKeepsEveryFieldAndMarksRowsSynced() {
        val snapshot = SyncSnapshot(
            items = listOf(
                item("b").copy(description = "描述", iconKey = "cut", archivedAt = at(3), reminderEnabled = true, reminderThresholdDays = 30),
                item("a", deletedAt = at(9), updatedAt = at(9), version = 4)
            ),
            events = listOf(event("e1", itemId = "a", note = "备注 \"引号\"\n换行")),
            notes = listOf(note("n1", linkedItemId = "a", linkedEventId = "e1")),
            vehicles = listOf(vehicle("v1"), vehicle("v2", batteryCapacityKwh = null)),
            chargeRecords = listOf(charge("c1", vehicleId = "v1", odometerKm = 12000.0), charge("c2", vehicleId = "v1"))
        )

        val decoded = SyncSnapshotCodec.decode(SyncSnapshotCodec.encode(snapshot, generatedAt = T0))

        fun SyncSnapshot.synced() = SyncSnapshot(
            items = items.map { it.copy(syncState = "SYNCED") }.sortedBy { it.id },
            events = events.map { it.copy(syncState = "SYNCED") },
            notes = notes.map { it.copy(syncState = "SYNCED") },
            vehicles = vehicles.map { it.copy(syncState = "SYNCED") },
            chargeRecords = chargeRecords.map { it.copy(syncState = "SYNCED") }
        )
        assertEquals(snapshot.synced(), decoded)
    }

    @Test
    fun localSyncStateIsNotWritten() {
        val json = JSONObject(SyncSnapshotCodec.encode(SyncSnapshot(items = listOf(item("a"))), generatedAt = T0))

        val row = json.getJSONArray("trackableItems").getJSONObject(0)
        assertFalse(row.has("syncState"))
        assertEquals("record-all-sync", json.getString("format"))
        assertEquals(SyncSnapshotCodec.SCHEMA_VERSION, json.getInt("schemaVersion"))
    }

    @Test
    fun newerSchemaIsRejectedAsUnsupported() {
        val content = """{"format":"record-all-sync","schemaVersion":${SyncSnapshotCodec.SCHEMA_VERSION + 1}}"""

        assertReason(SyncFormatException.Reason.UNSUPPORTED_VERSION) { SyncSnapshotCodec.decode(content) }
    }

    @Test
    fun brokenContentIsCorrupt() {
        assertReason(SyncFormatException.Reason.CORRUPT) { SyncSnapshotCodec.decode("{\"format\":\"record-all-sy") }
        assertReason(SyncFormatException.Reason.CORRUPT) { SyncSnapshotCodec.decode("") }
        assertReason(SyncFormatException.Reason.CORRUPT) { SyncSnapshotCodec.decode("""{"format":"other","schemaVersion":1}""") }
        assertReason(SyncFormatException.Reason.CORRUPT) {
            SyncSnapshotCodec.decode("""{"format":"record-all-sync","schemaVersion":1,"trackableItems":[{"id":"a"}]}""")
        }
    }

    @Test
    fun missingTablesDecodeAsEmpty() {
        val decoded = SyncSnapshotCodec.decode("""{"format":"record-all-sync","schemaVersion":1}""")

        assertEquals(SyncSnapshot.EMPTY, decoded)
    }

    private fun assertReason(expected: SyncFormatException.Reason, block: () -> Unit) {
        try {
            block()
            fail("expected SyncFormatException")
        } catch (e: SyncFormatException) {
            assertEquals(expected, e.reason)
        }
    }
}
