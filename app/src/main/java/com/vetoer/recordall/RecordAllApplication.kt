package com.vetoer.recordall

import android.app.Application
import com.vetoer.recordall.core.data.OfflineFirstRecordRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.database.RecordAllDatabase

class RecordAllApplication : Application() {
    private val database: RecordAllDatabase by lazy {
        RecordAllDatabase.create(this)
    }

    val recordRepository: RecordRepository by lazy {
        OfflineFirstRecordRepository(database.recordDao())
    }
}
