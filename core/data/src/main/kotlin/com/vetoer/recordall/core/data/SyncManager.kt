package com.vetoer.recordall.core.data

import com.vetoer.recordall.core.data.sync.SyncFormatException
import com.vetoer.recordall.core.data.sync.SyncLocalStore
import com.vetoer.recordall.core.data.sync.SyncSnapshot
import com.vetoer.recordall.core.data.sync.SyncSnapshotCodec
import com.vetoer.recordall.core.sync.RemoteSnapshot
import com.vetoer.recordall.core.sync.RemoteSyncStore
import com.vetoer.recordall.core.sync.WriteResult
import kotlinx.coroutines.CancellationException
import java.time.Clock

/**
 * 云同步边界。UI 与 Repository 不感知同步:Repository 照常写 Room,
 * 同步在后台把本地数据库与远端快照双向合并。
 */
interface SyncManager {
    suspend fun sync(): Result<SyncReport>
}

/**
 * @property pulledCount 从远端写回本地的行数(新增、修改、删除都算)。
 * @property uploaded 是否把合并结果上传到了远端。
 * @property repairedRemote 远端文件已损坏,本次用本地数据重建了它。
 */
data class SyncReport(
    val pulledCount: Int,
    val uploaded: Boolean,
    val repairedRemote: Boolean = false
)

/** 远端在读写之间被反复修改,多次重试仍未写入成功。 */
class SyncConflictException : Exception("云端数据在同步过程中被其他设备修改，请稍后重试")

/**
 * 整份快照同步:下载远端快照 → 与本地按行合并并写回本地 → 合并结果与远端不同时上传。
 *
 * 远端写入返回冲突(其他设备刚写过)时重新读取再合并,最多 [maxAttempts] 次。
 * 合并只会扩大数据并集,所以即使服务端不支持条件写入、偶尔被并发覆盖,
 * 各设备在之后的同步里也会把自己的数据补回去。
 */
class SnapshotSyncManager(
    private val localStore: SyncLocalStore,
    private val remoteStore: RemoteSyncStore,
    private val clock: Clock = Clock.systemUTC(),
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS
) : SyncManager {
    override suspend fun sync(): Result<SyncReport> {
        return try {
            Result.success(syncOrThrow())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun syncOrThrow(): SyncReport {
        var pulledCount = 0
        repeat(maxAttempts) {
            val remote = remoteStore.read()
            val decoded = decode(remote)
            val result = localStore.mergeWith(decoded.snapshot)
            pulledCount += result.localChanges.rowCount

            if (!result.remoteChanged && !decoded.corrupt) {
                return SyncReport(pulledCount = pulledCount, uploaded = false)
            }
            val content = SyncSnapshotCodec.encode(result.merged, clock.instant())
            when (remoteStore.write(content, expected = remote)) {
                WriteResult.Success -> return SyncReport(
                    pulledCount = pulledCount,
                    uploaded = true,
                    repairedRemote = decoded.corrupt
                )
                // 其他设备在本轮读写之间写过远端:重新读取,把它的改动合并进来再写。
                WriteResult.Conflict -> Unit
            }
        }
        throw SyncConflictException()
    }

    private class DecodedRemote(val snapshot: SyncSnapshot, val corrupt: Boolean)

    private fun decode(remote: RemoteSnapshot?): DecodedRemote {
        if (remote == null) return DecodedRemote(SyncSnapshot.EMPTY, corrupt = false)
        return try {
            DecodedRemote(SyncSnapshotCodec.decode(remote.content), corrupt = false)
        } catch (e: SyncFormatException) {
            // 文件损坏(例如上传中断留下半个文件)时用本地数据重建;来自新版本的数据不能覆盖。
            if (e.reason != SyncFormatException.Reason.CORRUPT) throw e
            DecodedRemote(SyncSnapshot.EMPTY, corrupt = true)
        }
    }

    companion object {
        const val DEFAULT_MAX_ATTEMPTS = 3
    }
}
