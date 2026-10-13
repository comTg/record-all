package com.vetoer.recordall

import android.content.Context
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.OfflineFirstNoteRepository
import com.vetoer.recordall.core.data.OfflineFirstRecordRepository
import com.vetoer.recordall.core.data.OfflineFirstVehicleRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.database.RecordAllDatabase
import com.vetoer.recordall.settings.ThemePreferenceRepository

/**
 * 应用级依赖容器。集中构建数据库、Repository 等长生命周期依赖,
 * 取代此前散落在 [RecordAllApplication] 里的 `by lazy`。
 *
 * 后续接入 DataStore、WorkManager、sync 时,在这里追加对应的 provider 即可。
 * 暂以手写容器收敛依赖;若依赖图继续增长,可平滑迁移到 Hilt。
 */
interface AppContainer {
    val recordRepository: RecordRepository
    val noteRepository: NoteRepository
    val vehicleRepository: VehicleRepository
    val themePreferenceRepository: ThemePreferenceRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val appContext: Context = context.applicationContext

    private val database: RecordAllDatabase by lazy {
        RecordAllDatabase.create(appContext)
    }

    override val recordRepository: RecordRepository by lazy {
        OfflineFirstRecordRepository(database.recordDao())
    }

    override val noteRepository: NoteRepository by lazy {
        OfflineFirstNoteRepository(database.recordDao())
    }

    override val vehicleRepository: VehicleRepository by lazy {
        OfflineFirstVehicleRepository(database.vehicleDao())
    }

    override val themePreferenceRepository: ThemePreferenceRepository by lazy {
        ThemePreferenceRepository(appContext)
    }
}
