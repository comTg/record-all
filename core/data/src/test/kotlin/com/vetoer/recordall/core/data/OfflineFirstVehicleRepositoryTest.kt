package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.model.ChargeRecordDraft
import com.vetoer.recordall.core.model.ChargeType
import com.vetoer.recordall.core.model.EntityId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class OfflineFirstVehicleRepositoryTest {
    private val clock = Clock.fixed(
        Instant.parse("2026-10-13T12:00:00Z"),
        ZoneId.of("Asia/Shanghai")
    )

    @Test
    fun createVehicleWritesDefaults() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "car-1" }
        )

        val id = repository.createVehicle(name = "我的电车", batteryCapacityKwh = 75.0)

        val vehicle = dao.vehicles.single()
        assertEquals(EntityId("car-1"), id)
        assertEquals("我的电车", vehicle.name)
        assertEquals(75.0, vehicle.batteryCapacityKwh!!, 0.0)
        assertNull(vehicle.archivedAt)
        assertEquals(clock.instant(), vehicle.createdAt)
        assertEquals(1, vehicle.version)
        assertEquals("LOCAL_ONLY", vehicle.syncState)
    }

    @Test
    fun currentVehicleIsEarliestCreatedUnarchived() = runTest {
        val dao = FakeVehicleDao()
        val tickingClock = TickingClock(Instant.parse("2026-10-01T00:00:00Z"))
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = tickingClock,
            idGenerator = sequentialIds("car")
        )
        val first = repository.createVehicle(name = "旧车", batteryCapacityKwh = null)
        val second = repository.createVehicle(name = "新车", batteryCapacityKwh = 60.0)

        assertEquals(first, repository.observeCurrentVehicle().first()?.id)

        repository.setVehicleArchived(first, archived = true)
        assertEquals(second, repository.observeCurrentVehicle().first()?.id)
        assertEquals(2, repository.observeVehicles().first().size)

        repository.setVehicleArchived(first, archived = false)
        assertEquals(first, repository.observeCurrentVehicle().first()?.id)
        assertNull(dao.vehicles.first { it.id == first.value }.archivedAt)
    }

    @Test
    fun currentVehicleIsNullWhenAllArchived() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "car-1" }
        )
        repository.createVehicle(name = "我的电车", batteryCapacityKwh = null)

        repository.setVehicleArchived(EntityId("car-1"), archived = true)

        assertNull(repository.observeCurrentVehicle().first())
        assertNotNull(dao.vehicles.single().archivedAt)
        assertEquals("PENDING_UPDATE", dao.vehicles.single().syncState)
    }

    @Test
    fun updateVehicleChangesFieldsAndMarksPendingUpdate() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "car-1" }
        )
        repository.createVehicle(name = "我的电车", batteryCapacityKwh = null)

        repository.updateVehicle(EntityId("car-1"), name = "小白", batteryCapacityKwh = 78.4)

        val vehicle = dao.vehicles.single()
        assertEquals("小白", vehicle.name)
        assertEquals(78.4, vehicle.batteryCapacityKwh!!, 0.0)
        assertEquals(2, vehicle.version)
        assertEquals("PENDING_UPDATE", vehicle.syncState)
    }

    @Test
    fun addChargeRecordWritesDraftFields() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "charge-1" }
        )
        val draft = draft(odometerKm = 37_798.0, socBefore = 17, socAfter = 80, costCents = 7_459)
            .copy(chargeType = ChargeType.PUBLIC_DC, location = "高速服务区", note = "国庆出行")

        val id = repository.addChargeRecord(EntityId("car-1"), draft)

        val stored = dao.records.single()
        assertEquals(EntityId("charge-1"), id)
        assertEquals("car-1", stored.vehicleId)
        assertEquals("PUBLIC_DC", stored.chargeType)
        assertEquals("LOCAL_ONLY", stored.syncState)
        assertEquals(clock.instant(), stored.createdAt)

        val record = repository.observeChargeRecords(EntityId("car-1")).first().single()
        assertEquals(draft.occurredAt, record.occurredAt)
        assertEquals("Asia/Shanghai", record.timeZoneId)
        assertEquals(37_798.0, record.odometerKm, 0.0)
        assertEquals(17, record.socBefore)
        assertEquals(80, record.socAfter)
        assertEquals(7_459, record.costCents)
        assertEquals(ChargeType.PUBLIC_DC, record.chargeType)
        assertFalse(record.missedPrevious)
        assertEquals("高速服务区", record.location)
        assertEquals("国庆出行", record.note)
    }

    @Test
    fun updateChargeRecordWritesFieldsAndMarksPendingUpdate() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "charge-1" }
        )
        repository.addChargeRecord(EntityId("car-1"), draft(odometerKm = 38_400.0))

        repository.updateChargeRecord(
            EntityId("charge-1"),
            draft(odometerKm = 38_412.0, socBefore = 64, socAfter = 90).copy(missedPrevious = true)
        )

        val stored = dao.records.single()
        assertEquals(38_412.0, stored.odometerKm, 0.0)
        assertEquals(64, stored.socBefore)
        assertTrue(stored.missedPrevious)
        assertEquals(2, stored.version)
        assertEquals("PENDING_UPDATE", stored.syncState)
    }

    @Test
    fun deleteChargeRecordSoftDeletesAndHides() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = { "charge-1" }
        )
        repository.addChargeRecord(EntityId("car-1"), draft(odometerKm = 38_412.0))

        repository.deleteChargeRecord(EntityId("charge-1"))

        val stored = dao.records.single()
        assertNotNull(stored.deletedAt)
        assertEquals(2, stored.version)
        assertEquals("PENDING_DELETE", stored.syncState)
        assertTrue(repository.observeChargeRecords(EntityId("car-1")).first().isEmpty())
        assertTrue(repository.observeAllChargeRecords().first().isEmpty())
    }

    @Test
    fun deleteVehicleSoftDeletesVehicleAndOnlyItsChargeRecords() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(
            vehicleDao = dao,
            clock = clock,
            idGenerator = sequentialIds("id")
        )
        val car = repository.createVehicle(name = "我的电车", batteryCapacityKwh = 75.0)
        val other = repository.createVehicle(name = "另一辆", batteryCapacityKwh = null)
        repository.addChargeRecord(car, draft(odometerKm = 100.0))
        repository.addChargeRecord(car, draft(odometerKm = 200.0))
        repository.addChargeRecord(other, draft(odometerKm = 300.0))

        repository.deleteVehicle(car)

        val deletedVehicle = dao.vehicles.first { it.id == car.value }
        assertNotNull(deletedVehicle.deletedAt)
        assertEquals("PENDING_DELETE", deletedVehicle.syncState)
        assertTrue(dao.records.filter { it.vehicleId == car.value }.all { it.deletedAt != null })
        assertNull(dao.records.single { it.vehicleId == other.value }.deletedAt)
        assertEquals(listOf(other), repository.observeVehicles().first().map { it.id })
        assertEquals(1, repository.observeAllChargeRecords().first().size)
    }

    @Test
    fun unknownChargeTypeFallsBackToOther() = runTest {
        val dao = FakeVehicleDao()
        val repository = OfflineFirstVehicleRepository(vehicleDao = dao, clock = clock)
        dao.insertChargeRecord(
            ChargeRecordEntity(
                id = "charge-1",
                vehicleId = "car-1",
                occurredAt = clock.instant(),
                timeZoneId = "Asia/Shanghai",
                odometerKm = 100.0,
                socBefore = 20,
                socAfter = 80,
                costCents = 0,
                chargeType = "BATTERY_SWAP",
                missedPrevious = false,
                location = null,
                note = null,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
                deletedAt = null,
                version = 1,
                syncState = "LOCAL_ONLY"
            )
        )

        val record = repository.observeChargeRecords(EntityId("car-1")).first().single()

        assertEquals(ChargeType.OTHER, record.chargeType)
    }

    private fun draft(
        odometerKm: Double,
        socBefore: Int = 30,
        socAfter: Int = 90,
        costCents: Long = 0
    ): ChargeRecordDraft {
        return ChargeRecordDraft(
            occurredAt = Instant.parse("2026-10-12T13:50:00Z"),
            timeZoneId = "Asia/Shanghai",
            odometerKm = odometerKm,
            socBefore = socBefore,
            socAfter = socAfter,
            costCents = costCents,
            chargeType = ChargeType.HOME
        )
    }
}

/** 每次读取前进一秒,让先后创建的实体拥有不同的 createdAt。 */
private class TickingClock(private var current: Instant) : Clock() {
    override fun getZone(): ZoneId = ZoneOffset.UTC

    override fun withZone(zone: ZoneId?): Clock = this

    override fun instant(): Instant {
        current = current.plus(Duration.ofSeconds(1))
        return current
    }
}

private fun sequentialIds(prefix: String): () -> String {
    var index = 0
    return { "$prefix-${index++}" }
}
