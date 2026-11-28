package com.vetoer.recordall.core.sync

/**
 * 用 WebDAV 上的一个 JSON 文件保存同步快照:`<服务器>/<directory>/<fileName>`。
 *
 * 写入时尽量带上条件请求头,服务端支持时可以避免覆盖其他设备刚写入的内容;
 * 不支持(例如 dufs 会忽略 If-Match)也没关系:合并是按行取并集的,被覆盖的设备
 * 本地仍保留着自己的数据,下一次同步时会重新合并上去。
 */
class WebDavRemoteStore(
    private val client: WebDavClient,
    directory: String,
    fileName: String = DEFAULT_FILE_NAME
) : RemoteSyncStore {
    private val directory: String = directory.trim().trim('/')
    private val filePath: String = listOf(this.directory, fileName)
        .filter { it.isNotEmpty() }
        .joinToString("/")

    override suspend fun read(): RemoteSnapshot? {
        return client.get(filePath)?.let { RemoteSnapshot(content = it.content, etag = it.etag) }
    }

    override suspend fun write(content: String, expected: RemoteSnapshot?): WriteResult {
        val bytes = content.toByteArray(Charsets.UTF_8)
        // 弱 ETag(W/"...")按规范不能用于 If-Match,带上只会导致每次都 412。
        val ifMatch = expected?.etag?.takeUnless { it.startsWith("W/") }
        val ifNoneMatchAny = expected == null

        suspend fun put() = client.put(filePath, bytes, JSON_CONTENT_TYPE, ifMatch, ifNoneMatchAny)

        var result = put()
        if (result == PutResult.PARENT_MISSING && directory.isNotEmpty()) {
            client.ensureDirectory(directory)
            result = put()
        }
        return when (result) {
            PutResult.SUCCESS -> WriteResult.Success
            PutResult.PRECONDITION_FAILED -> WriteResult.Conflict
            PutResult.PARENT_MISSING -> throw WebDavException("无法创建同步目录：/$directory")
        }
    }

    /**
     * 测试连接:检查同步目录和快照文件是否存在。
     * 连不上、认证失败、没有权限时抛出 [WebDavException]。
     */
    suspend fun checkConnection(): ConnectionCheck {
        val directoryExists = directory.isEmpty() || client.exists(directory, isDirectory = true)
        val snapshotExists = directoryExists && client.exists(filePath, isDirectory = false)
        return ConnectionCheck(directoryExists = directoryExists, snapshotExists = snapshotExists)
    }

    data class ConnectionCheck(
        val directoryExists: Boolean,
        val snapshotExists: Boolean
    )

    companion object {
        const val DEFAULT_FILE_NAME = "record-all-sync.json"
        private const val JSON_CONTENT_TYPE = "application/json; charset=utf-8"
    }
}
