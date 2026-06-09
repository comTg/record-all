package com.vetoer.recordall.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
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
        fun create(context: Context): RecordAllDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RecordAllDatabase::class.java,
                "record-all.db"
            ).build()
        }
    }
}
