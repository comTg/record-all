package com.vetoer.recordall.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 用 Room 自己的校验跑 1 → 2 迁移(需要设备或模拟器)。
 * 不需要设备的等价检查见 JVM 测试 `Migration1To2Test`。
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        RecordAllDatabase::class.java
    )

    @Test
    fun migrate1To2KeepsExistingDataAndAddsVehicleTables() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db.execSQL(
                "INSERT INTO trackable_items VALUES ('haircut', '理发', NULL, 'content_cut', 'coral', 0, " +
                    "NULL, 1, 30, 1, 1, NULL, 1, 'LOCAL_ONLY')"
            )
            db.execSQL(
                "INSERT INTO event_records VALUES ('event-1', 'haircut', 1746230400000, 'Asia/Shanghai', " +
                    "'修短一点', 1, 1, NULL, 1, 'LOCAL_ONLY')"
            )
            db.execSQL(
                "INSERT INTO notes VALUES ('note-1', '换店', '试试新的店', 'haircut', 'event-1', 0, NULL, " +
                    "1, 1, NULL, 1, 'LOCAL_ONLY')"
            )
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 2, true, RecordAllDatabase.MIGRATION_1_2)

        db.query("SELECT name FROM trackable_items WHERE id = 'haircut'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("理发", cursor.getString(0))
        }
        db.query("SELECT note FROM event_records WHERE id = 'event-1'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("修短一点", cursor.getString(0))
        }
        db.query("SELECT COUNT(*) FROM notes").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }

        db.execSQL(
            "INSERT INTO vehicles VALUES ('car-1', '我的电车', 75.0, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
        db.execSQL(
            "INSERT INTO charge_records VALUES ('charge-1', 'car-1', 1760277000000, 'Asia/Shanghai', " +
                "38412.0, 64, 90, 0, 'HOME', 0, NULL, NULL, 1, 1, NULL, 1, 'LOCAL_ONLY')"
        )
        db.query("SELECT COUNT(*) FROM charge_records").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        db.close()
    }

    @Test
    fun roomOpensDatabaseMigratedFromVersion1() {
        helper.createDatabase(TEST_DB, 1).close()

        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.databaseBuilder(context, RecordAllDatabase::class.java, TEST_DB)
            .addMigrations(*RecordAllDatabase.MIGRATIONS)
            .build()
        try {
            // 首次取连接时 Room 执行迁移并按 v2 schema 校验,结构不符会直接抛错。
            database.openHelper.writableDatabase
        } finally {
            database.close()
        }
    }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
