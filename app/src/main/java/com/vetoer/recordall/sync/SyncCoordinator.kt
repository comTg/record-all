package com.vetoer.recordall.sync

import android.content.Context
import com.vetoer.recordall.core.data.SnapshotSyncManager
import com.vetoer.recordall.core.data.SyncConflictException
import com.vetoer.recordall.core.data.SyncReport
import com.vetoer.recordall.core.data.sync.SyncFormatException
import com.vetoer.recordall.core.data.sync.SyncLocalStore
import com.vetoer.recordall.core.sync.WebDavClient
import com.vetoer.recordall.core.sync.WebDavConfig
import com.vetoer.recordall.core.sync.WebDavException
import com.vetoer.recordall.core.sync.WebDavRemoteStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.IOException
import java.time.Clock

sealed interface SyncOutcome {
    val message: String

    data class Success(val report: SyncReport, override val message: String) : SyncOutcome

    data class Failure(override val message: String, val retryable: Boolean) : SyncOutcome

    data object NotConfigured : SyncOutcome {
        override val message: String = "还没有配置 WebDAV 服务器"
    }

    data object AutoSyncDisabled : SyncOutcome {
        override val message: String = "自动同步已关闭"
    }
}

/**
 * 应用内同步的唯一入口:设置页手动同步、[SyncWorker] 后台同步都经过这里。
 *
 * - 用互斥锁保证同一时间只有一次同步在跑;
 * - 每次同步都读取最新的连接设置,并把结果记到 [SyncSettingsRepository] 供设置页展示;
 * - 复用 [WebDavClient],让它记住上次连通的地址,避免每次都先等不可达地址超时。
 */
class SyncCoordinator(
    context: Context,
    private val settingsRepository: SyncSettingsRepository,
    private val localStore: SyncLocalStore,
    private val applicationScope: CoroutineScope,
    private val httpClient: OkHttpClient = WebDavClient.defaultHttpClient(),
    private val clock: Clock = Clock.systemUTC()
) {
    private val appContext: Context = context.applicationContext
    private val mutex = Mutex()
    private var cachedClient: Pair<WebDavConfig, WebDavClient>? = null

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    val settings: Flow<SyncSettings> = settingsRepository.settings
    val initialSettings: SyncSettings = settingsRepository.initialSettings

    /** 手动同步:不受「自动同步」开关影响。 */
    suspend fun syncNow(): SyncOutcome = runSync(requireAutoSync = false)

    /** 后台同步:「自动同步」关闭时直接跳过。 */
    suspend fun syncInBackground(): SyncOutcome = runSync(requireAutoSync = true)

    /** 打开、离开 App 时调用:自动同步开启时安排一次后台同步(有网络时执行)。 */
    fun requestBackgroundSync() {
        applicationScope.launch {
            val current = settingsRepository.settings.first()
            if (current.autoSync && current.connection.isConfigured) {
                SyncWorker.requestSync(appContext)
            }
        }
    }

    /** 应用启动时按当前设置安排或取消定时同步。 */
    fun refreshSchedule() {
        applicationScope.launch {
            val current = settingsRepository.settings.first()
            SyncWorker.updatePeriodicSync(appContext, current.autoSync && current.connection.isConfigured)
        }
    }

    suspend fun setAutoSync(enabled: Boolean) {
        settingsRepository.setAutoSync(enabled)
        val configured = settingsRepository.settings.first().connection.isConfigured
        SyncWorker.updatePeriodicSync(appContext, enabled && configured)
    }

    suspend fun saveConnection(connection: SyncConnection) {
        settingsRepository.saveConnection(connection)
        val current = settingsRepository.settings.first()
        SyncWorker.updatePeriodicSync(appContext, current.autoSync && current.connection.isConfigured)
    }

    /** 测试连接,返回给用户看的结果说明。 */
    suspend fun testConnection(connection: SyncConnection): Result<String> {
        if (!connection.isConfigured) return Result.failure(IllegalArgumentException("请填写服务器地址"))
        val store = WebDavRemoteStore(WebDavClient(connection.toWebDavConfig(), httpClient), connection.directory)
        return try {
            val check = store.checkConnection()
            val directory = "/" + connection.directory.trim().trim('/')
            Result.success(
                when {
                    check.snapshotExists -> "连接成功，云端已有同步数据"
                    check.directoryExists -> "连接成功，同步目录 $directory 已存在"
                    else -> "连接成功，首次同步时会创建目录 $directory"
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.toSyncMessage(), e))
        }
    }

    private suspend fun runSync(requireAutoSync: Boolean): SyncOutcome = mutex.withLock {
        val current = settingsRepository.settings.first()
        if (!current.connection.isConfigured) return SyncOutcome.NotConfigured
        if (requireAutoSync && !current.autoSync) return SyncOutcome.AutoSyncDisabled

        _running.value = true
        try {
            val remoteStore = WebDavRemoteStore(clientFor(current.connection), current.connection.directory)
            // 整份快照的 JSON 编解码与合并都是 CPU 计算,不放在调用方(可能是主线程)上跑。
            val result = withContext(Dispatchers.Default) {
                SnapshotSyncManager(localStore, remoteStore, clock).sync()
            }
            val outcome = result.fold(
                onSuccess = { report -> SyncOutcome.Success(report, report.toMessage()) },
                onFailure = { error ->
                    SyncOutcome.Failure(message = error.toSyncMessage(), retryable = error.isRetryable())
                }
            )
            settingsRepository.recordResult(
                at = clock.instant(),
                succeeded = outcome is SyncOutcome.Success,
                message = outcome.message
            )
            outcome
        } finally {
            _running.value = false
        }
    }

    private fun clientFor(connection: SyncConnection): WebDavClient {
        val config = connection.toWebDavConfig()
        cachedClient?.let { (cachedConfig, client) -> if (cachedConfig == config) return client }
        return WebDavClient(config, httpClient).also { cachedClient = config to it }
    }

    private fun SyncReport.toMessage(): String = when {
        repairedRemote -> "云端同步文件已损坏，已用本机数据重建"
        pulledCount > 0 && uploaded -> "已从云端更新 $pulledCount 条，并上传本机改动"
        pulledCount > 0 -> "已从云端更新 $pulledCount 条"
        uploaded -> "已上传本机改动"
        else -> "数据已是最新"
    }

    private fun Throwable.toSyncMessage(): String = when (this) {
        is WebDavException -> message.orEmpty()
        is SyncFormatException -> message.orEmpty()
        is SyncConflictException -> message.orEmpty()
        is IOException -> "网络错误：${message ?: javaClass.simpleName}"
        else -> "同步失败：${message ?: javaClass.simpleName}"
    }

    private fun Throwable.isRetryable(): Boolean = when (this) {
        is WebDavException -> isRetryable
        is SyncConflictException -> true
        is IOException -> true
        else -> false
    }
}
