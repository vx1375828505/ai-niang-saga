package com.aitrainer.game.director

import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URI
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Loopback tests for the pinned production transports. Each test runs
 * a one-shot [ServerSocket] on an ephemeral port, captures the exact
 * request bytes, and replies with a canned raw response.
 */
class DirectorTransportsTest {

    private val loopback: InetAddress = InetAddress.getByName("127.0.0.1")

    private fun webConfig(maxBytes: Int = 64 * 1024) = WebFetchConfig(
        connectTimeoutMs = 2_000,
        readTimeoutMs = 2_000,
        maxBytes = maxBytes,
    )

    private fun apiConfig(maxResponseBytes: Int = 64 * 1024) = ApiClientConfig(
        apiBaseUrl = "http://127.0.0.1/v1",
        modelName = "test-model",
        connectTimeoutMs = 2_000,
        readTimeoutMs = 2_000,
        maxResponseBytes = maxResponseBytes,
    )

    private fun webRequest(port: Int, path: String = "/news?q=1"): WebRequest = WebRequest(
        uri = URI("http://127.0.0.1:$port$path"),
        validatedAddresses = listOf(loopback),
        headers = mapOf(
            "Accept" to "text/html, text/plain",
            "User-Agent" to "AiTrainerDirector/1.0",
        ),
    )

    // ---- Web channel ----

    @Test fun webSendsHostAndNoAuthorization() {
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 5\r\n\r\nhello",
        )
        val response = PinnedWebTransport().execute(webRequest(server.port), webConfig())
        server.await()

        assertEquals(200, response.statusCode)
        assertEquals("text/plain", response.header("Content-Type"))
        assertEquals("hello", String(response.body!!.readBytes(), Charsets.UTF_8))

        assertEquals("GET /news?q=1 HTTP/1.1", server.requestLine)
        assertEquals("127.0.0.1:${server.port}", server.headers["host"])
        assertEquals("text/html, text/plain", server.headers["accept"])
        assertEquals("AiTrainerDirector/1.0", server.headers["user-agent"])
        assertEquals("close", server.headers["connection"])
        assertEquals("identity", server.headers["accept-encoding"])
        // The browsing channel must never carry credentials.
        assertFalse(server.headers.containsKey("authorization"))
        assertFalse(server.headers.containsKey("cookie"))
        assertFalse(server.rawHead.contains("Authorization", ignoreCase = true))
    }

    @Test fun webParsesChunkedResponse() {
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\n" +
                "Content-Type: text/plain\r\n" +
                "Transfer-Encoding: chunked\r\n" +
                "\r\n" +
                "5;ext=1\r\nhello\r\n" +
                "6\r\n world\r\n" +
                "0\r\nX-Trailer: ignored\r\n\r\n",
        )
        val response = PinnedWebTransport().execute(webRequest(server.port), webConfig())
        server.await()

        assertEquals(200, response.statusCode)
        assertEquals("hello world", String(response.body!!.readBytes(), Charsets.UTF_8))
    }

    @Test fun webBodyReadCappedAtMaxBytesPlusOne() {
        val payload = "x".repeat(100)
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\nContent-Type: text/plain\r\nContent-Length: 100\r\n\r\n$payload",
        )
        val response = PinnedWebTransport().execute(webRequest(server.port), webConfig(maxBytes = 8))
        server.await()

        assertEquals(200, response.statusCode)
        // Exactly cap+1 bytes: enough for the fetcher to reject as too
        // large, never the whole 100-byte body.
        assertEquals(9, response.body!!.readBytes().size)
    }

    @Test fun webEmptyValidatedAddressesThrowsWithoutConnecting() {
        val listening = ServerSocket(0, 1, loopback)
        try {
            val request = WebRequest(
                uri = URI("http://127.0.0.1:${listening.localPort}/news"),
                validatedAddresses = emptyList(),
                headers = mapOf("Accept" to "text/plain"),
            )
            try {
                PinnedWebTransport().execute(request, webConfig())
                fail("expected IllegalArgumentException for empty validatedAddresses")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
            // Nothing connected: accept must time out.
            listening.soTimeout = 300
            try {
                listening.accept().close()
                fail("transport connected despite empty validatedAddresses")
            } catch (expected: SocketTimeoutException) {
                // expected
            }
        } finally {
            listening.close()
        }
    }

    @Test fun webRedirectReturnedNotFollowed() {
        val server = OneShotServer(
            "HTTP/1.1 302 Found\r\nLocation: /elsewhere\r\nContent-Length: 0\r\n\r\n",
            watchForSecondConnection = true,
        )
        val response = PinnedWebTransport().execute(webRequest(server.port), webConfig())
        server.await()

        assertEquals(302, response.statusCode)
        assertEquals("/elsewhere", response.header("Location"))
        assertEquals(1, server.connections)
    }

    @Test fun webRejectsAuthorizationHeaderBeforeConnecting() {
        val listening = ServerSocket(0, 1, loopback)
        try {
            val request = WebRequest(
                uri = URI("http://127.0.0.1:${listening.localPort}/news"),
                validatedAddresses = listOf(loopback),
                headers = mapOf("Authorization" to "Bearer secret"),
            )
            try {
                PinnedWebTransport().execute(request, webConfig())
                fail("expected IllegalArgumentException for Authorization on web channel")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
            listening.soTimeout = 300
            try {
                listening.accept().close()
                fail("transport connected despite forbidden header")
            } catch (expected: SocketTimeoutException) {
                // expected
            }
        } finally {
            listening.close()
        }
    }

    @Test fun webRejectsHeaderInjection() {
        val request = WebRequest(
            uri = URI("http://127.0.0.1:9/news"),
            validatedAddresses = listOf(loopback),
            headers = mapOf("User-Agent" to "x\r\nAuthorization: Bearer secret"),
        )
        try {
            PinnedWebTransport().execute(request, webConfig())
            fail("expected IllegalArgumentException for CR/LF in header value")
        } catch (expected: IllegalArgumentException) {
            // expected
        }
    }

    // ---- API channel ----

    @Test fun apiPostSendsAuthorizationAndBodyToConfiguredUrl() {
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 2\r\n\r\n{}",
        )
        // IP-literal URL: the resolver must not be consulted at all.
        val transport = PinnedApiTransport(HostResolver { fail("resolver called for IP literal"); emptyList() })
        val body = "{\"model\":\"test-model\",\"messages\":[]}"
        val request = ApiHttpRequest(
            url = URI("http://127.0.0.1:${server.port}/v1/chat/completions"),
            headers = mapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json",
                "Authorization" to "Bearer test-credential",
            ),
            body = body,
        )
        val response = transport.execute(request, apiConfig())
        server.await()

        assertEquals(200, response.statusCode)
        assertEquals("{}", response.body)
        assertEquals("POST /v1/chat/completions HTTP/1.1", server.requestLine)
        assertEquals("127.0.0.1:${server.port}", server.headers["host"])
        assertEquals("Bearer test-credential", server.headers["authorization"])
        assertEquals("application/json", server.headers["content-type"])
        assertEquals(body.toByteArray(Charsets.UTF_8).size.toString(), server.headers["content-length"])
        assertEquals("close", server.headers["connection"])
        assertEquals("identity", server.headers["accept-encoding"])
        assertEquals(body, String(server.requestBody, Charsets.UTF_8))
    }

    @Test fun apiResolvesHostnameOnceAndPinsToResolvedAddress() {
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\nContent-Length: 2\r\n\r\n{}",
        )
        val resolvedHosts = mutableListOf<String>()
        val transport = PinnedApiTransport(HostResolver { host ->
            resolvedHosts.add(host)
            listOf(loopback)
        })
        val request = ApiHttpRequest(
            url = URI("http://api.example.test:${server.port}/v1/chat/completions"),
            headers = mapOf("Authorization" to "Bearer test-credential"),
            body = "{}",
        )
        val response = transport.execute(
            request,
            apiConfig().copy(allowPlaintextHttpCredential = true)
        )
        server.await()

        assertEquals(200, response.statusCode)
        assertEquals(listOf("api.example.test"), resolvedHosts)
        // Host header keeps the configured name even though the socket
        // went to the pinned loopback address.
        assertEquals("api.example.test:${server.port}", server.headers["host"])
        assertEquals("Bearer test-credential", server.headers["authorization"])
    }

    @Test fun apiPlaintextRemoteWithoutConsentBlockedBeforeDnsOrConnect() {
        var resolverCalls = 0
        val transport = PinnedApiTransport(HostResolver {
            resolverCalls++
            listOf(loopback)
        })
        val request = ApiHttpRequest(
            url = URI("http://api.example.test:8765/v1/chat/completions"),
            headers = mapOf("Authorization" to "Bearer <redacted>"),
            body = "{}",
        )
        try {
            transport.execute(request, apiConfig())
            fail("expected plaintext consent refusal")
        } catch (expected: IllegalArgumentException) {
            assertFalse(expected.message.orEmpty().contains("<redacted>"))
        }
        assertEquals(0, resolverCalls)
    }

    @Test fun apiRedirectReturnedNotFollowed() {
        val server = OneShotServer(
            "HTTP/1.1 302 Found\r\nLocation: http://127.0.0.1/elsewhere\r\nContent-Length: 5\r\n\r\nmoved",
            watchForSecondConnection = true,
        )
        val request = ApiHttpRequest(
            url = URI("http://127.0.0.1:${server.port}/v1/chat/completions"),
            headers = mapOf("Authorization" to "Bearer test-credential"),
            body = "{}",
        )
        val response = PinnedApiTransport().execute(request, apiConfig())
        server.await()

        // 3xx comes back as-is; the credential is never re-sent to the
        // redirect target (no second connection at all).
        assertEquals(302, response.statusCode)
        assertEquals("moved", response.body)
        assertEquals(1, server.connections)
    }

    @Test fun apiResponseCappedAtMaxResponseBytesPlusOne() {
        val payload = "y".repeat(100)
        val server = OneShotServer(
            "HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: 100\r\n\r\n$payload",
        )
        val request = ApiHttpRequest(
            url = URI("http://127.0.0.1:${server.port}/v1/chat/completions"),
            headers = mapOf("Authorization" to "Bearer test-credential"),
            body = "{}",
        )
        val response = PinnedApiTransport().execute(request, apiConfig(maxResponseBytes = 8))
        server.await()

        assertEquals(200, response.statusCode)
        assertEquals(9, response.body!!.length)
        assertTrue(response.body!!.all { it == 'y' })
    }

    /**
     * Accepts one connection, captures the request head (and body, per
     * Content-Length), writes the canned response, and closes. With
     * [watchForSecondConnection], briefly waits afterwards to prove no
     * follow-up connection (e.g. a followed redirect) arrives.
     */
    private class OneShotServer(
        response: String,
        private val watchForSecondConnection: Boolean = false,
    ) {
        private val serverSocket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        val port: Int get() = serverSocket.localPort

        @Volatile var connections = 0
        @Volatile var rawHead: String = ""
        @Volatile var requestBody: ByteArray = ByteArray(0)
        @Volatile private var failure: Throwable? = null

        val requestLine: String get() = rawHead.lineSequence().firstOrNull() ?: ""

        /** Request headers by lowercase name. */
        val headers: Map<String, String>
            get() = rawHead.lineSequence().drop(1)
                .filter { it.contains(':') }
                .associate {
                    it.substringBefore(':').trim().lowercase() to it.substringAfter(':').trim()
                }

        private val thread = Thread {
            try {
                serverSocket.soTimeout = 5_000
                serveOne(serverSocket.accept())
                if (watchForSecondConnection) {
                    serverSocket.soTimeout = 400
                    try {
                        serveOne(serverSocket.accept())
                    } catch (expected: SocketTimeoutException) {
                        // No second connection: the expected outcome.
                    }
                }
            } catch (t: Throwable) {
                failure = t
            } finally {
                try {
                    serverSocket.close()
                } catch (ignored: Exception) {
                    // Already closed.
                }
            }
        }.apply {
            isDaemon = true
            start()
        }

        private val responseBytes = response.toByteArray(Charsets.ISO_8859_1)

        private fun serveOne(client: Socket) {
            connections++
            client.use { socket ->
                socket.soTimeout = 5_000
                val input = socket.getInputStream()
                val head = ByteArrayOutputStream()
                // Read until the blank line ending the header block.
                var matched = 0
                val terminator = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
                while (matched < terminator.size) {
                    val b = input.read()
                    if (b < 0) break
                    head.write(b)
                    matched = if (b.toByte() == terminator[matched]) matched + 1 else 0
                }
                rawHead = String(head.toByteArray(), Charsets.ISO_8859_1)
                val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                if (contentLength > 0) {
                    requestBody = input.readNBytes(contentLength)
                }
                val out = socket.getOutputStream()
                out.write(responseBytes)
                out.flush()
            }
        }

        fun await() {
            thread.join(10_000)
            assertFalse("server thread still running", thread.isAlive)
            failure?.let { throw AssertionError("server failed", it) }
        }
    }
}
