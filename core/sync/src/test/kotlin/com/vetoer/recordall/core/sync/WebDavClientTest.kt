package com.vetoer.recordall.core.sync

import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException

class WebDavClientTest {
    private val config = WebDavConfig(
        serverUrls = listOf("http://100.64.0.1:5005", "http://192.168.1.2:5005/"),
        username = "sync",
        password = "secret"
    )

    @Test
    fun getReturnsContentAndEtagWithBasicAuth() = runTest {
        val server = FakeServer { request -> request.respond(200, "{}", "ETag" to "\"v1\"") }
        val client = WebDavClient(config, server.httpClient())

        val file = client.get("apps/record-all/record-all-sync.json")

        assertEquals("{}", file?.content)
        assertEquals("\"v1\"", file?.etag)
        val request = server.requests.single()
        assertEquals("http://100.64.0.1:5005/apps/record-all/record-all-sync.json", request.url.toString())
        assertEquals("Basic c3luYzpzZWNyZXQ=", request.header("Authorization"))
    }

    @Test
    fun getReturnsNullWhenMissing() = runTest {
        val server = FakeServer { request -> request.respond(404) }

        assertNull(WebDavClient(config, server.httpClient()).get("a.json"))
    }

    @Test
    fun failsOverToBackupUrlAndRemembersIt() = runTest {
        val server = FakeServer { request ->
            if (request.url.host == "100.64.0.1") throw IOException("unreachable")
            request.respond(200, "ok")
        }
        val client = WebDavClient(config, server.httpClient())

        client.get("a.json")
        client.get("b.json")

        assertEquals(
            listOf(
                "http://100.64.0.1:5005/a.json",
                "http://192.168.1.2:5005/a.json",
                // 第二次直接用上次连通的地址。
                "http://192.168.1.2:5005/b.json"
            ),
            server.requests.map { it.url.toString() }
        )
    }

    @Test
    fun authFailureDoesNotTryBackupUrl() = runTest {
        val server = FakeServer { request -> request.respond(401) }
        val client = WebDavClient(config, server.httpClient())

        try {
            client.get("a.json")
            fail("expected WebDavException")
        } catch (e: WebDavException) {
            assertEquals(401, e.statusCode)
            assertEquals("用户名或密码错误", e.message)
        }
        assertEquals(1, server.requests.size)
    }

    @Test
    fun allUrlsUnreachableIsRetryable() = runTest {
        val server = FakeServer { throw IOException("unreachable") }

        try {
            WebDavClient(config, server.httpClient()).get("a.json")
            fail("expected WebDavException")
        } catch (e: WebDavException) {
            assertNull(e.statusCode)
            assertTrue(e.isRetryable)
        }
        assertEquals(2, server.requests.size)
    }

    @Test
    fun resolveKeepsBasePathAndEncodesSegments() {
        val base = okhttp3.HttpUrl.Builder().scheme("http").host("nas").port(5005).addPathSegments("dav/").build()

        assertEquals(
            "http://nas:5005/dav/my%20data/sync.json",
            WebDavClient.resolve(base, "/my data/sync.json", isDirectory = false).toString()
        )
        assertEquals(
            "http://nas:5005/dav/apps/",
            WebDavClient.resolve(base, "apps", isDirectory = true).toString()
        )
    }

    @Test
    fun remoteStoreFirstWriteUsesIfNoneMatchAndCreatesMissingDirectories() = runTest {
        val created = mutableSetOf<String>()
        val server = FakeServer { request ->
            when (request.method) {
                "PUT" -> if ("/apps/record-all/" in created) request.respond(201) else request.respond(409)
                "MKCOL" -> {
                    created += request.url.encodedPath
                    request.respond(if (request.url.encodedPath == "/apps/") 405 else 201)
                }
                else -> request.respond(500)
            }
        }
        val store = WebDavRemoteStore(WebDavClient(config, server.httpClient()), "/apps/record-all/")

        val result = store.write("{\"a\":1}", expected = null)

        assertEquals(WriteResult.Success, result)
        assertEquals(
            listOf("PUT", "MKCOL /apps/", "MKCOL /apps/record-all/", "PUT"),
            server.requests.map { if (it.method == "MKCOL") "MKCOL ${it.url.encodedPath}" else it.method }
        )
        val put = server.requests.last()
        assertEquals("/apps/record-all/record-all-sync.json", put.url.encodedPath)
        assertEquals("*", put.header("If-None-Match"))
        assertNull(put.header("If-Match"))
        assertEquals("{\"a\":1}", put.bodyText())
    }

    @Test
    fun remoteStoreWriteUsesIfMatchAndReportsConflict() = runTest {
        val server = FakeServer { request -> request.respond(412) }
        val store = WebDavRemoteStore(WebDavClient(config, server.httpClient()), "record-all")

        val result = store.write("{}", expected = RemoteSnapshot(content = "{}", etag = "\"v1\""))

        assertEquals(WriteResult.Conflict, result)
        val put = server.requests.single()
        assertEquals("\"v1\"", put.header("If-Match"))
        assertNull(put.header("If-None-Match"))
    }

    @Test
    fun remoteStoreSkipsWeakEtag() = runTest {
        val server = FakeServer { request -> request.respond(204) }
        val store = WebDavRemoteStore(WebDavClient(config, server.httpClient()), "record-all")

        store.write("{}", expected = RemoteSnapshot(content = "{}", etag = "W/\"v1\""))

        assertNull(server.requests.single().header("If-Match"))
    }

    @Test
    fun checkConnectionReportsMissingDirectory() = runTest {
        val server = FakeServer { request -> request.respond(404) }
        val store = WebDavRemoteStore(WebDavClient(config, server.httpClient()), "record-all")

        val check = store.checkConnection()

        assertEquals(WebDavRemoteStore.ConnectionCheck(directoryExists = false, snapshotExists = false), check)
        val propfind = server.requests.single()
        assertEquals("PROPFIND", propfind.method)
        assertEquals("0", propfind.header("Depth"))
        assertEquals("/record-all/", propfind.url.encodedPath)
    }

    private class FakeServer(
        private val handler: (Request) -> Response
    ) : Interceptor {
        val requests = mutableListOf<Request>()

        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            requests += request
            return handler(request)
        }

        fun httpClient(): OkHttpClient = OkHttpClient.Builder().addInterceptor(this).build()
    }

    private companion object {
        fun Request.respond(code: Int, body: String = "", vararg headers: Pair<String, String>): Response {
            return Response.Builder()
                .request(this)
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("HTTP $code")
                .body(body.toResponseBody())
                .apply { headers.forEach { (name, value) -> header(name, value) } }
                .build()
        }

        fun Request.bodyText(): String {
            val buffer = Buffer()
            body?.writeTo(buffer)
            return buffer.readUtf8()
        }
    }
}
