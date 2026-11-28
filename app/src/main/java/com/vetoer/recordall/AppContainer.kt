package com.vetoer.recordall

import android.content.Context
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.OfflineFirstNoteRepository
import com.vetoer.recordall.core.data.OfflineFirstRecordRepository
import com.vetoer.recordall.core.data.OfflineFirstVehicleRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.data.sync.RoomSyncLocalStore
import com.vetoer.recordall.core.database.RecordAllDatabase
import com.vetoer.recordall.settings.ThemePreferenceRepository
import com.vetoer.recordall.sync.SyncCoordinator
import com.vetoer.recordall.sync.SyncSettingsRepository
import kotlinx.coroutines.CoroutineScope

/**
 * 应用级依赖容器。集中构建数据库、Repository 等长生命周期依赖,
 * 取代此前散落在 [RecordAllApplication] 里的 `by lazy`。
 *
 * 暂以手写容器收敛依赖;若依赖图继续增长,可平滑迁移到 Hilt。
 */
interface AppContainer {
    val recordRepository: RecordRepository
    val noteRepository: NoteRepository
    val vehicleRepository: VehicleRepository
    val themePreferenceRepository: ThemePreferenceRepository
    val syncSettingsRepository: SyncSettingsRepository
    val syncCoordinator: SyncCoordinator
}

class DefaultAppContainer(
    context: Context,
    private val applicationScope: CoroutineScope
) : AppContainer {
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

    override val syncSettingsRepository: SyncSettingsRepository by lazy {
        SyncSettingsRepository(appContext)
    }

    override val syncCoordinator: SyncCoordinator by lazy {
        SyncCoordinator(
            context = appContext,
            settingsRepository = syncSettingsRepository,
            localStore = RoomSyncLocalStore(database),
            applicationScope = applicationScope
        )
    }
}
