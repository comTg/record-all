package com.vetoer.recordall.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import com.vetoer.recordall.core.database.entity.EventRecordEntity
import com.vetoer.recordall.core.database.entity.NoteEntity
import com.vetoer.recordall.core.database.entity.TrackableItemEntity

@Database(
    entities = [
        TrackableItemEntity::class,
        EventRecordEntity::class,
        NoteEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(InstantTypeConverters::class)
abstract class RecordAllDatabase : RoomDatabase() {
    abstract fun recordDao(): RecordDao

    companion object {
        /**
         * schema 演进策略:任何实体结构变更都必须
         * 1) 提升上面的 [Database.version];
         * 2) 在此追加一个 [Migration] (from 旧版本 to 新版本);
         * 3) 提交 `core/database/schemas/` 下新增的 schema JSON 以便迁移测试。
         *
         * 故意不使用 `fallbackToDestructiveMigration`:缺失迁移时直接抛错,
         * 避免悄无声息地清空本地数据(本地优先应用,数据即唯一副本)。
         */
        val MIGRATIONS: Array<Migration> = emptyArray()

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
