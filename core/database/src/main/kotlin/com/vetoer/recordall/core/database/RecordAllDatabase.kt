package com.vetoer.recordall.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.vetoer.recordall.core.database.entity.ChargeRecordEntity
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity
import com.vetoer.recordall.core.database.entity.VehicleEntity

@Database(
    entities = [
        TrackableItemEntity::class,
        EventRecordEntity::class,
        NoteEntity::class,
        VehicleEntity::class,
        ChargeRecordEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(InstantTypeConverters::class)
abstract class RecordAllDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao

    abstract fun vehicleDao(): VehicleDao

    abstract fun syncDao(): SyncDao

    companion object {
        /**
         * v1 → v2:新增用车模块的 `vehicles`、`charge_records` 两张表和索引,不改动已有表。
         * 语句必须与 `schemas/.../2.json` 中 Room 生成的 createSql 逐字一致,
         * 由 `Migration1To2Test`(JVM)和 `MigrationTest`(androidTest)校验。
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `vehicles` (" +
                        "`id` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`battery_capacity_kwh` REAL, " +
                        "`archived_at` INTEGER, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL, " +
                        "`deleted_at` INTEGER, " +
                        "`version` INTEGER NOT NULL, " +
                        "`sync_state` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `charge_records` (" +
                        "`id` TEXT NOT NULL, " +
                        "`vehicle_id` TEXT NOT NULL, " +
                        "`occurred_at` INTEGER NOT NULL, " +
                        "`time_zone_id` TEXT NOT NULL, " +
                        "`odometer_km` REAL NOT NULL, " +
                        "`soc_before` INTEGER NOT NULL, " +
                        "`soc_after` INTEGER NOT NULL, " +
                        "`cost_cents` INTEGER NOT NULL, " +
                        "`charge_type` TEXT NOT NULL, " +
                        "`missed_previous` INTEGER NOT NULL, " +
                        "`location` TEXT, " +
                        "`note` TEXT, " +
                        "`created_at` INTEGER NOT NULL, " +
                        "`updated_at` INTEGER NOT NULL, " +
                        "`deleted_at` INTEGER, " +
                        "`version` INTEGER NOT NULL, " +
                        "`sync_state` TEXT NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`vehicle_id`) REFERENCES `vehicles`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE NO ACTION )"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_charge_records_vehicle_id_occurred_at` " +
                        "ON `charge_records` (`vehicle_id`, `occurred_at`)"
                )
            }
        }

        /**
         * schema 演进策略:任何实体结构变更都必须
         * 1) 提升上面的 [Database.version];
         * 2) 在此追加一个 [Migration] (from 旧版本 to 新版本);
         * 3) 提交 `core/database/schemas/` 下新增的 schema JSON 以便迁移测试。
         *
         * 故意不使用 `fallbackToDestructiveMigration`:缺失迁移时直接抛错,
         * 避免悄无声息地清空本地数据(本地优先应用,数据即唯一副本)。
         */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)

        fun create(context: Context): RecordAllDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RecordAllDatabase::class.java,
                "record-all.db"
            )
                .addMigrations(*MIGRATIONS)
                .build()
        }
    }
}
