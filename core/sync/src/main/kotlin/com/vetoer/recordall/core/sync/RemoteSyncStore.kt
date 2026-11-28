package com.vetoer.recordall.core.sync

/**
 * 远端快照存储。同步引擎只依赖这个接口,不关心背后是 WebDAV 还是别的服务。
 *
 * 远端只保存一份完整快照;读写都以整份内容为单位。
 */
interface RemoteSyncStore {
    /** 读取远端快照;远端还没有快照时返回 null。 */
    suspend fun read(): RemoteSnapshot?

    /**
     * 写入快照。[expected] 是本轮读取到的远端版本,null 表示读取时远端还不存在。
     *
     * 服务端支持条件请求(If-Match / If-None-Match)时,远端在读写之间被其他设备改过会返回
     * [WriteResult.Conflict];不支持时直接覆盖,由各设备下一次同步时把本地数据重新合并上去。
     */
    suspend fun write(content: String, expected: RemoteSnapshot?): WriteResult
}

class RemoteSnapshot(
    val content: String,
    /** 服务端返回的 ETag,用于写入时做条件请求;服务端不提供时为 null。 */
    val etag: String?
)

sealed interface WriteResult {
    data object Success : WriteResult

    /** 远端在读写之间被其他设备更新,需要重新读取并合并。 */
    data object Conflict : WriteResult
}
