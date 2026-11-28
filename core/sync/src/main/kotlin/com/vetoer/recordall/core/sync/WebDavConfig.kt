package com.vetoer.recordall.core.sync

/**
 * WebDAV 连接参数。
 *
 * @param serverUrls 服务器地址,按顺序尝试。例如先填 Tailscale 地址、再填局域网地址:
 *   连不上前一个时自动换下一个。地址可以带路径(`http://nas:5005/dav`)。
 * @param username 为空时不发送认证信息。
 */
data class WebDavConfig(
    val serverUrls: List<String>,
    val username: String,
    val password: String
) {
    override fun toString(): String =
        "WebDavConfig(serverUrls=$serverUrls, username=$username, password=***)"
}

/**
 * WebDAV 请求失败。[statusCode] 为 null 表示根本没连上服务器(所有地址都失败)。
 */
class WebDavException(
    message: String,
    val statusCode: Int? = null,
    cause: Throwable? = null
) : Exception(message, cause) {
    /** 连不上或服务端 5xx:稍后重试可能成功;401/403 等配置问题重试也没用。 */
    val isRetryable: Boolean
        get() = statusCode == null || statusCode >= 500
}
