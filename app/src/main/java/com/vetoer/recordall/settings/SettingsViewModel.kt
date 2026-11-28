package com.vetoer.recordall.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.vetoer.recordall.core.data.NoteRepository
import com.vetoer.recordall.core.data.RecordRepository
import com.vetoer.recordall.core.data.VehicleRepository
import com.vetoer.recordall.core.model.EntityId
import com.vetoer.recordall.core.model.Vehicle
import com.vetoer.recordall.sync.SyncConnection
import com.vetoer.recordall.sync.SyncCoordinator
import com.vetoer.recordall.sync.SyncStatus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class SettingsViewModel(
    private val themePreferenceRepository: ThemePreferenceRepository,
    private val recordRepository: RecordRepository,
    private val noteRepository: NoteRepository,
    private val vehicleRepository: VehicleRepository,
    private val syncCoordinator: SyncCoordinator
) : ViewModel() {
    private val zoneId: ZoneId = ZoneId.systemDefault()

    val themeMode: StateFlow<ThemeMode> = themePreferenceRepository.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeMode.SYSTEM
    )

    val vehicles: StateFlow<List<VehicleSettingsItem>> = combine(
        vehicleRepository.observeVehicles(),
        vehicleRepository.observeAllChargeRecords()
    ) { vehicles, records ->
        val countByVehicle = records.groupingBy { it.vehicleId }.eachCount()
        vehicles.map { vehicle ->
            VehicleSettingsItem(
                vehicle = vehicle,
                chargeRecordCount = countByVehicle[vehicle.id] ?: 0
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val sync: StateFlow<SyncUiState> = combine(
        syncCoordinator.settings,
        syncCoordinator.running
    ) { settings, running ->
        SyncUiState(
            autoSync = settings.autoSync,
            connection = settings.connection,
            status = settings.status,
            running = running
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = syncCoordinator.initialSettings.let { settings ->
            SyncUiState(
                autoSync = settings.autoSync,
                connection = settings.connection,
                status = settings.status,
                running = false
            )
        }
    )

    private val _connectionTest = MutableStateFlow<ConnectionTestState>(ConnectionTestState.Idle)
    val connectionTest: StateFlow<ConnectionTestState> = _connectionTest.asStateFlow()

    /** 同步完成后的一次性提示,由页面用 snackbar 展示。 */
    private val _syncMessages = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val syncMessages: SharedFlow<String> = _syncMessages.asSharedFlow()

    fun setAutoSync(enabled: Boolean) {
        viewModelScope.launch { syncCoordinator.setAutoSync(enabled) }
    }

    fun syncNow() {
        viewModelScope.launch {
            _syncMessages.emit(syncCoordinator.syncNow().message)
        }
    }

    fun saveSyncConnection(connection: SyncConnection) {
        viewModelScope.launch {
            syncCoordinator.saveConnection(connection)
            _syncMessages.emit(syncCoordinator.syncNow().message)
        }
    }

    fun testSyncConnection(connection: SyncConnection) {
        viewModelScope.launch {
            _connectionTest.value = ConnectionTestState.Testing
            val result = syncCoordinator.testConnection(connection)
            _connectionTest.value = ConnectionTestState.Done(
                succeeded = result.isSuccess,
                message = result.getOrNull() ?: result.exceptionOrNull()?.message ?: "连接失败"
            )
        }
    }

    fun resetConnectionTest() {
        _connectionTest.value = ConnectionTestState.Idle
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferenceRepository.setThemeMode(mode)
        }
    }

    fun addVehicle(name: String, batteryCapacityKwh: Double?) {
        viewModelScope.launch { vehicleRepository.createVehicle(name, batteryCapacityKwh) }
    }

    fun updateVehicle(vehicleId: EntityId, name: String, batteryCapacityKwh: Double?) {
        viewModelScope.launch { vehicleRepository.updateVehicle(vehicleId, name, batteryCapacityKwh) }
    }

    fun setVehicleArchived(vehicleId: EntityId, archived: Boolean) {
        viewModelScope.launch { vehicleRepository.setVehicleArchived(vehicleId, archived) }
    }

    fun deleteVehicle(vehicleId: EntityId) {
        viewModelScope.launch { vehicleRepository.deleteVehicle(vehicleId) }
    }

    suspend fun buildJsonExport(): String {
        val today = LocalDate.now(zoneId)
        val active = recordRepository.observeItemOverviews(today, zoneId).first()
        val archived = recordRepository.observeArchivedItemOverviews(today, zoneId).first()
        val items = (active + archived).map { it.item }
        val events = recordRepository.observeAllEvents().first()
        val notes = noteRepository.observeNotes().first()
        val vehicles = vehicleRepository.observeVehicles().first()
        val chargeRecords = vehicleRepository.observeAllChargeRecords().first()
        return DataExporter.buildJson(
            items = items,
            events = events,
            notes = notes,
            vehicles = vehicles,
            chargeRecords = chargeRecords,
            exportedAtIso = Instant.now().toString()
        )
    }

    suspend fun buildCsvExport(): String {
        val today = LocalDate.now(zoneId)
        val active = recordRepository.observeItemOverviews(today, zoneId).first()
        val archived = recordRepository.observeArchivedItemOverviews(today, zoneId).first()
        val items = (active + archived).map { it.item }
        val events = recordRepository.observeAllEvents().first()
        return DataExporter.buildEventsCsv(items, events)
    }

    suspend fun buildChargeCsvExport(): String {
        return DataExporter.buildChargeRecordsCsv(
            vehicles = vehicleRepository.observeVehicles().first(),
            chargeRecords = vehicleRepository.observeAllChargeRecords().first()
        )
    }

    companion object {
        fun factory(
            themePreferenceRepository: ThemePreferenceRepository,
            recordRepository: RecordRepository,
            noteRepository: NoteRepository,
            vehicleRepository: VehicleRepository,
            syncCoordinator: SyncCoordinator
        ): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SettingsViewModel(
                        themePreferenceRepository,
                        recordRepository,
                        noteRepository,
                        vehicleRepository,
                        syncCoordinator
                    ) as T
                }
            }
        }
    }
}

data class VehicleSettingsItem(
    val vehicle: Vehicle,
    val chargeRecordCount: Int
)

data class SyncUiState(
    val autoSync: Boolean,
    val connection: SyncConnection,
    val status: SyncStatus,
    val running: Boolean
)
