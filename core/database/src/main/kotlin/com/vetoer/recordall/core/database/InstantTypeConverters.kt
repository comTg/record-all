package com.vetoer.recordall.core.database

import androidx.room.TypeConverter
import java.time.Instant

class InstantTypeConverters {
    @TypeConverter
    fun instantToEpochMillis(value: Instant?): Long? {
        return value?.toEpochMilli()
    }

    @TypeConverter
    fun epochMillisToInstant(value: Long?): Instant? {
        return value?.let(Instant::ofEpochMilli)
    }
}
