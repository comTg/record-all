package com.vetoer.recordall.core.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 极简 WebDAV 客户端,只实现同步需要的 GET / PUT / MKCOL / PROPFIND。
 *
 * 配置了多个服务器地址时按顺序尝试:只有连不上(网络异常)才换下一个地址;
 * HTTP 层面的错误(例如 401)说明已经连到服务器,直接报错,不再换地址。
 * 最近一次连通的地址会被优先使用,所以同一个实例可以跨多次同步复用。
 *
 * 所有路径都是相对服务器地址的,用 `/` 分隔,每一段会单独做 URL 编码。
 */
class WebDavClient(
    private val config: WebDavConfig,
    private val httpClient: OkHttpClient = defaultHttpClient()
) {
    private val authorization: String? =
        if (config.username.isEmpty() && config.password.isEmpty()) {
            null
        } else {
            Credentials.basic(config.username, config.password, Charsets.UTF_8)
        }

    @Volatile
    private var preferredIndex = 0

    /** 读取文件;不存在时返回 null。 */
    suspend fun get(path: String): WebDavFile? {
        return execute(path, isDirectory = false, configure = { get() }) { response ->
            when {
                response.code == 404 -> null
                response.isSuccessful -> WebDavFile(
                    content = response.body?.bytes()?.toString(Charsets.UTF_8).orEmpty(),
                    etag = response.header("ETag")
                )
                else -> throw response.toException()
            }
        }
    }

    /**
     * 上传文件。
     *
     * @param ifMatch 只有远端 ETag 等于它时才写入(防止覆盖别的设备刚写的内容)。
     * @param ifNoneMatchAny 只有远端还不存在该文件时才写入。
     */
    suspend fun put(
        path: String,
        content: ByteArray,
        contentType: String,
        ifMatch: String? = null,
        ifNoneMatchAny: Boolean = false
    ): PutResult {
        val body = content.toRequestBody(contentType.toMediaType())
        return execute(
            path,
            isDirectory = false,
            configure = {
                put(body)
                ifMatch?.let { header("If-Match", it) }
                if (ifNoneMatchAny) header("If-None-Match", "*")
            }
        ) { response ->
            when {
                response.isSuccessful -> PutResult.SUCCESS
                response.code == 412 -> PutResult.PRECONDITION_FAILED
                // RFC 4918:父目录不存在时 PUT 返回 409;部分服务端返回 404。
                response.code == 409 || response.code == 404 -> PutResult.PARENT_MISSING
                else -> throw response.toException()
            }
        }
    }

    /** 创建目录;已存在视为成功。 */
    suspend fun mkcol(path: String) {
        execute(path, isDirectory = true, configure = { method("MKCOL", null) }) { response ->
            // 405 Method Not Allowed:目录已存在。
            if (!response.isSuccessful && response.code != 405) {
                throw response.toException()
            }
        }
    }

    /** 逐级创建目录,例如 `apps/record-all` 会依次创建 `apps/`、`apps/record-all/`。 */
    suspend fun ensureDirectory(path: String) {
        val segments = path.split('/').filter { it.isNotBlank() }
        for (depth in 1..segments.size) {
            mkcol(segments.take(depth).joinToString("/"))
        }
    }

    /** 用 PROPFIND (Depth: 0) 判断资源是否存在;认证失败等情况会抛出 [WebDavException]。 */
    suspend fun exists(path: String, isDirectory: Boolean): Boolean {
        val body = PROPFIND_BODY.toRequestBody(XML_CONTENT_TYPE.toMediaType())
        return execute(
            path,
            isDirectory,
            configure = {
                method("PROPFIND", body)
                header("Depth", "0")
            }
        ) { response ->
            when {
                response.code == 404 -> false
                response.isSuccessful -> true
                else -> throw response.toException()
            }
        }
    }

    /**
     * 发送请求并在 IO 线程上处理响应,处理完自动关闭。
     *
     * 读取响应体同样是网络 IO,所以 [handle] 必须在 [withContext] 里执行;
     * 把 [Response] 返回给调用方再读会回到调用方线程(例如主线程),触发 NetworkOnMainThreadException。
     */
    private suspend fun <T> execute(
        path: String,
        isDirectory: Boolean,
        configure: Request.Builder.() -> Unit,
        handle: (Response) -> T
    ): T = withContext(Dispatchers.IO) {
        connect(path, isDirectory, configure).use(handle)
    }

    private fun connect(
        path: String,
        isDirectory: Boolean,
        configure: Request.Builder.() -> Unit
    ): Response {
        val baseUrls = parseBaseUrls()
        val start = preferredIndex.coerceIn(baseUrls.indices)
        var lastError: IOException? = null
        for (offset in baseUrls.indices) {
            val index = (start + offset) % baseUrls.size
            val request = Request.Builder()
                .url(resolve(baseUrls[index], path, isDirectory))
                .apply { authorization?.let { header("Authorization", it) } }
                .apply(configure)
                .build()
            try {
                val response = httpClient.newCall(request).execute()
                preferredIndex = index
                return response
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw WebDavException(
            message = if (baseUrls.size > 1) {
                "无法连接服务器（已尝试 ${baseUrls.size} 个地址）"
            } else {
                "无法连接服务器"
            },
            cause = lastError
        )
    }

    private fun parseBaseUrls(): List<HttpUrl> {
        val urls = config.serverUrls
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { raw -> raw.toHttpUrlOrNull() ?: throw WebDavException("服务器地址无效：$raw") }
        if (urls.isEmpty()) throw WebDavException("未配置服务器地址")
        return urls
    }

    private fun Response.toException(): WebDavException {
        val message = when (code) {
            401 -> "用户名或密码错误"
            403 -> "没有访问权限"
            404 -> "路径不存在"
            507 -> "服务器存储空间不足"
            in 500..599 -> "服务器错误（HTTP $code）"
            else -> "请求失败（HTTP $code）"
        }
        return WebDavException(message, statusCode = code)
    }

    companion object {
        private const val XML_CONTENT_TYPE = "application/xml; charset=utf-8"
        private const val PROPFIND_BODY =
            "<?xml version=\"1.0\" encoding=\"utf-8\"?>" +
                "<D:propfind xmlns:D=\"DAV:\"><D:prop><D:resourcetype/></D:prop></D:propfind>"

        /**
         * 连接超时设得较短:多个地址里总有连不上的(例如没开 Tailscale、不在家),
         * 不能让每次同步都卡很久才切到可用地址。
         */
        fun defaultHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()

        internal fun resolve(base: HttpUrl, path: String, isDirectory: Boolean): HttpUrl {
            val builder = base.newBuilder()
            path.split('/').filter { it.isNotEmpty() }.forEach { builder.addPathSegment(it) }
            // 目录以 `/` 结尾;base 本身以 `/` 结尾时 addPathSegment 会替换掉末尾的空段,不会出现 `//`。
            if (isDirectory) builder.addPathSegment("")
            return builder.build()
        }
    }
}

class WebDavFile(
    val content: String,
    val etag: String?
)

enum class PutResult {
    SUCCESS,

    /** If-Match / If-None-Match 条件不满足:远端已被其他设备改过。 */
    PRECONDITION_FAILED,

    /** 父目录不存在,需要先 MKCOL。 */
    PARENT_MISSING
}
