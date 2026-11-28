package com.vetoer.recordall.sync

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vetoer.recordall.BuildConfig
import com.vetoer.recordall.core.sync.WebDavConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant

/** WebDAV 连接信息。 */
data class SyncConnection(
    val serverUrl: String,
    val backupUrl: String,
    val username: String,
    val password: String,
    val directory: String
) {
    val isConfigured: Boolean
        get() = serverUrl.isNotBlank()

    fun toWebDavConfig(): WebDavConfig = WebDavConfig(
        serverUrls = listOf(serverUrl, backupUrl).map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
        username = username.trim(),
        password = password
    )

    override fun toString(): String =
        "SyncConnection(serverUrl=$serverUrl, backupUrl=$backupUrl, username=$username, " +
            "password=***, directory=$directory)"

    companion object {
        const val DEFAULT_DIRECTORY = "record-all"

        /** 构建时从 webdav.properties 写入的默认连接信息;没有该文件时为空。 */
        val BuildDefault = SyncConnection(
            serverUrl = BuildConfig.WEBDAV_SERVER_URL,
            backupUrl = BuildConfig.WEBDAV_BACKUP_URL,
            username = BuildConfig.WEBDAV_USERNAME,
            password = BuildConfig.WEBDAV_PASSWORD,
            directory = BuildConfig.WEBDAV_DIRECTORY.ifBlank { DEFAULT_DIRECTORY }
        )
    }
}

/** 最近一次同步的结果,用于设置页展示。 */
data class SyncStatus(
    val lastAttemptAt: Instant? = null,
    val lastSuccessAt: Instant? = null,
    val lastSucceeded: Boolean? = null,
    val lastMessage: String? = null
)

data class SyncSettings(
    /** 打开/离开 App 时和后台定时自动同步。手动「立即同步」不受它影响。 */
    val autoSync: Boolean,
    val connection: SyncConnection,
    val status: SyncStatus
)

private val Context.syncDataStore by preferencesDataStore(name = "sync_settings")

/**
 * 同步设置。未保存过时使用 [defaults](构建时的默认连接信息),
 * 有默认连接信息时自动同步默认开启。
 */
class SyncSettingsRepository(
    private val context: Context,
    private val defaults: SyncConnection = SyncConnection.BuildDefault
) {
    val initialSettings: SyncSettings = SyncSettings(
        autoSync = defaults.isConfigured,
        connection = defaults,
        status = SyncStatus()
    )

    val settings: Flow<SyncSettings> = context.syncDataStore.data.map { it.toSettings() }

    suspend fun setAutoSync(enabled: Boolean) {
        context.syncDataStore.edit { it[Keys.autoSync] = enabled }
    }

    suspend fun saveConnection(connection: SyncConnection) {
        context.syncDataStore.edit { preferences ->
            preferences[Keys.serverUrl] = connection.serverUrl.trim()
            preferences[Keys.backupUrl] = connection.backupUrl.trim()
            preferences[Keys.username] = connection.username.trim()
            preferences[Keys.password] = connection.password
            preferences[Keys.directory] = connection.directory.trim().trim('/')
        }
    }

    suspend fun recordResult(at: Instant, succeeded: Boolean, message: String) {
        context.syncDataStore.edit { preferences ->
            preferences[Keys.lastAttemptAt] = at.toEpochMilli()
            if (succeeded) preferences[Keys.lastSuccessAt] = at.toEpochMilli()
            preferences[Keys.lastSucceeded] = succeeded
            preferences[Keys.lastMessage] = message
        }
    }

    private fun Preferences.toSettings(): SyncSettings = SyncSettings(
        autoSync = this[Keys.autoSync] ?: initialSettings.autoSync,
        connection = SyncConnection(
            serverUrl = this[Keys.serverUrl] ?: defaults.serverUrl,
            backupUrl = this[Keys.backupUrl] ?: defaults.backupUrl,
            username = this[Keys.username] ?: defaults.username,
            password = this[Keys.password] ?: defaults.password,
            directory = this[Keys.directory] ?: defaults.directory
        ),
        status = SyncStatus(
            lastAttemptAt = this[Keys.lastAttemptAt]?.let(Instant::ofEpochMilli),
            lastSuccessAt = this[Keys.lastSuccessAt]?.let(Instant::ofEpochMilli),
            lastSucceeded = this[Keys.lastSucceeded],
            lastMessage = this[Keys.lastMessage]
        )
    )

    private object Keys {
        val autoSync = booleanPreferencesKey("auto_sync")
        val serverUrl = stringPreferencesKey("server_url")
        val backupUrl = stringPreferencesKey("backup_url")
        val username = stringPreferencesKey("username")
        val password = stringPreferencesKey("password")
        val directory = stringPreferencesKey("directory")
        val lastAttemptAt = longPreferencesKey("last_attempt_at")
        val lastSuccessAt = longPreferencesKey("last_success_at")
        val lastSucceeded = booleanPreferencesKey("last_succeeded")
        val lastMessage = stringPreferencesKey("last_message")
    }
}
