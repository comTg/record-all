package com.vetoer.recordall.core.data

/**
 * 云同步边界占位。当前为 no-op 实现:第一版仅本地存储,不做任何网络同步。
 *
 * 未来接入云端时:
 * - 在此基础上实现真正的上传/下载,并依赖各 Entity 的 sync_state / version / deleted_at;
 * - Repository 层在写入后将待同步项标记为 PENDING_*,由 SyncManager 推送并回写为 SYNCED;
 * - 通过依赖注入替换为远程实现,UI 与 Repository 接口保持不变。
 */
interface SyncManager {
    suspend fun sync(): Result<Unit>
}

class NoOpSyncManager : SyncManager {
    override suspend fun sync(): Result<Unit> = Result.success(Unit)
}
