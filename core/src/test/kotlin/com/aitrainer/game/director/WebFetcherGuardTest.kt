package com.aitrainer.game.director

import java.io.ByteArrayInputStream
import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class WebFetcherGuardTest {

    private fun ipv4(a: Int, b: Int, c: Int, d: Int): InetAddress =
        InetAddress.getByAddress(byteArrayOf(a.toByte(), b.toByte(), c.toByte(), d.toByte()))

    private val publicAddress = ipv4(93, 184, 216, 34)
    private val publicResolver = HostResolver { listOf(publicAddress) }

    private fun assertBlocked(rawUrl: String, resolver: HostResolver = publicResolver) {
        val result = WebGuard.validate(rawUrl, resolver)
        assertTrue("expected block for $rawUrl, got $result", result is WebGuardResult.Blocked)
    }

    private fun assertAllowed(rawUrl: String, resolver: HostResolver = publicResolver) {
        val result = WebGuard.validate(rawUrl, resolver)
        assertTrue("expected allow for $rawUrl, got $result", result is WebGuardResult.Allowed)
    }

    @Test fun allowsPublicHttpAndHttps() {
        assertAllowed("https://example.com/news")
        assertAllowed("http://example.com/news")
        assertAllowed("https://example.com:443/news")
        assertAllowed("http://example.com:80/news")
        assertAllowed("https://93.184.216.34/news")
        assertAllowed("https://[2606:4700:4700::1111]/dns")
    }

    @Test fun blocksNonHttpSchemesAndCredentialUrls() {
        assertBlocked("ftp://example.com/file")
        assertBlocked("file:///etc/passwd")
        assertBlocked("javascript:alert(1)")
        assertBlocked("data:text/html,hi")
        assertBlocked("//example.com/protocol-relative")
        assertBlocked("https://user:secret@example.com/")
        assertBlocked("https://user@example.com/")
    }

    @Test fun blocksLocalHostnames() {
        assertBlocked("http://localhost/admin")
        assertBlocked("http://localhost:80/admin")
        assertBlocked("https://api.localhost/")
        assertBlocked("https://printer.local/")
        assertBlocked("https://metadata.internal/")
        assertBlocked("https://router.home.arpa/")
        assertBlocked("https://intranet/")
    }

    @Test fun blocksPrivateAndReservedIpv4() {
        for (host in listOf(
            "0.0.0.0", "10.0.0.1", "100.64.0.1", "100.127.255.255", "127.0.0.1",
            "127.1.2.3", "169.254.169.254", "172.16.0.1", "172.31.255.255",
            "192.0.0.1", "192.0.2.1", "192.168.1.1", "198.18.0.1",
            "198.51.100.1", "203.0.113.1", "224.0.0.1", "240.0.0.1",
            "255.255.255.255",
        )) {
            assertBlocked("https://$host/")
        }
        // Just outside the private ranges stays allowed.
        assertAllowed("https://172.32.0.1/")
        assertAllowed("https://100.128.0.1/")
        assertAllowed("https://192.169.0.1/")
    }

    @Test fun blocksObfuscatedIpv4() {
        assertBlocked("https://2130706433/") // 127.0.0.1 as one integer
        assertBlocked("https://0x7f000001/") // hex
        assertBlocked("https://0177.0.0.1/") // octal-looking
        assertBlocked("https://127.1/")
        assertBlocked("https://127.0.1/")
        assertBlocked("https://999.1.1.1/")
    }

    @Test fun blocksPrivateAndReservedIpv6() {
        for (host in listOf(
            "::", "::1", "fe80::1", "febf::1", "fc00::1", "fd12:3456::1",
            "ff02::1", "2001:db8::1", "::ffff:127.0.0.1", "::ffff:10.0.0.1",
            "64:ff9b::a9fe:a9fe", // NAT64 wrapping 169.254.169.254
            "2002:7f00:1::1", // 6to4 wrapping 127.0.0.1
        )) {
            assertBlocked("https://[$host]/")
        }
        assertAllowed("https://[::ffff:93.184.216.34]/")
    }

    @Test fun blocksNonDefaultPortsAndMalformedHosts() {
        assertBlocked("https://example.com:8443/")
        assertBlocked("http://example.com:8080/")
        assertBlocked("https://exa_mple.com/")
        assertBlocked("https:///no-host")
        assertBlocked("not a url")
        assertBlocked("")
    }

    @Test fun resolvedAddressesMustAllBePublic() {
        val mixed = HostResolver { listOf(publicAddress, ipv4(10, 0, 0, 5)) }
        assertBlocked("https://example.com/", mixed)

        val privateOnly = HostResolver { listOf(ipv4(192, 168, 0, 1)) }
        assertBlocked("https://example.com/", privateOnly)

        val empty = HostResolver { emptyList() }
        assertBlocked("https://example.com/", empty)

        val throwing = HostResolver { throw RuntimeException("nxdomain") }
        assertBlocked("https://example.com/", throwing)
    }

    @Test fun syntaxValidationNeedsNoDns() {
        // Hostname syntax passes with no addresses; resolution is a
        // separate stage, so unit tests never touch the network.
        val result = WebGuard.validateSyntax("https://example.com/news")
        assertTrue(result is WebGuardResult.Allowed)
        assertTrue((result as WebGuardResult.Allowed).addresses.isEmpty())
    }

    @Test fun redirectHopsAreRevalidated() {
        val config = WebFetchConfig()
        val current = java.net.URI("https://example.com/start")

        val toPrivate = WebGuard.validateRedirect(
            current, "https://127.0.0.1/admin", 0, config, publicResolver,
        )
        assertTrue(toPrivate is WebGuardResult.Blocked)

        val downgrade = WebGuard.validateRedirect(
            current, "http://example.com/next", 0, config, publicResolver,
        )
        assertTrue(downgrade is WebGuardResult.Blocked)

        val relative = WebGuard.validateRedirect(
            current, "/next", 0, config, publicResolver,
        )
        assertTrue(relative is WebGuardResult.Allowed)

        val tooMany = WebGuard.validateRedirect(
            current, "/next", config.maxRedirects, config, publicResolver,
        )
        assertTrue(tooMany is WebGuardResult.Blocked)
        assertEquals(
            WebBlockReason.TOO_MANY_REDIRECTS,
            (tooMany as WebGuardResult.Blocked).reason,
        )
    }

    @Test fun contentTypeAllowlist() {
        val config = WebFetchConfig()
        assertTrue(WebGuard.isAllowedContentType("text/html; charset=utf-8", config))
        assertTrue(WebGuard.isAllowedContentType("Application/JSON", config))
        assertFalse(WebGuard.isAllowedContentType("application/octet-stream", config))
        assertFalse(WebGuard.isAllowedContentType("image/png", config))
        assertFalse(WebGuard.isAllowedContentType(null, config))
    }

    @Test fun configCapsCannotBeLoosened() {
        for (build in listOf<() -> WebFetchConfig>(
            { WebFetchConfig(maxRedirects = 99) },
            { WebFetchConfig(connectTimeoutMs = 999_999) },
            { WebFetchConfig(maxBytes = 100 * 1024 * 1024) },
            { WebFetchConfig(allowedContentTypes = emptySet()) },
        )) {
            try {
                build()
                fail("config past the hard caps must be rejected")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
    }

    private fun fetcherWith(
        transport: WebTransport,
        config: WebFetchConfig = WebFetchConfig(),
    ) = WebFetcher(config, publicResolver, transport)

    @Test fun fetchSuccessSendsOnlyAcceptAndUserAgent() {
        var seenHeaders: Map<String, String>? = null
        val fetcher = fetcherWith(WebTransport { request, _ ->
            seenHeaders = request.headers
            WebRawResponse(
                200,
                mapOf("Content-Type" to "text/html; charset=utf-8"),
                ByteArrayInputStream("<html>market</html>".toByteArray()),
            )
        })
        val result = fetcher.fetch("https://example.com/news")
        assertTrue(result is WebFetchResult.Success)
        assertEquals("<html>market</html>", (result as WebFetchResult.Success).body)
        // Credential isolation: exactly these two headers, nothing else.
        assertEquals(setOf("Accept", "User-Agent"), seenHeaders!!.keys)
    }

    @Test fun fetchEnforcesRedirectContentTypeAndSizeLimits() {
        val redirectLoop = fetcherWith(WebTransport { _, _ ->
            WebRawResponse(302, mapOf("Location" to "/again"), null)
        })
        val loopResult = redirectLoop.fetch("https://example.com/start")
        assertTrue(loopResult is WebFetchResult.Failure)
        assertEquals(
            WebBlockReason.TOO_MANY_REDIRECTS,
            (loopResult as WebFetchResult.Failure).reason,
        )

        val wrongType = fetcherWith(WebTransport { _, _ ->
            WebRawResponse(
                200,
                mapOf("Content-Type" to "application/octet-stream"),
                ByteArrayInputStream(byteArrayOf(1, 2, 3)),
            )
        })
        assertEquals(
            WebBlockReason.UNSUPPORTED_CONTENT_TYPE,
            (wrongType.fetch("https://example.com/x") as WebFetchResult.Failure).reason,
        )

        val tooLarge = fetcherWith(
            WebTransport { _, _ ->
                WebRawResponse(
                    200,
                    mapOf("Content-Type" to "text/plain"),
                    ByteArrayInputStream(ByteArray(2048)),
                )
            },
            WebFetchConfig(maxBytes = 1024),
        )
        assertEquals(
            WebBlockReason.RESPONSE_TOO_LARGE,
            (tooLarge.fetch("https://example.com/x") as WebFetchResult.Failure).reason,
        )
    }

    @Test fun fetchFailuresAreResultsNotExceptions() {
        val throwing = fetcherWith(WebTransport { _, _ -> throw RuntimeException("boom") })
        assertTrue(throwing.fetch("https://example.com/") is WebFetchResult.Failure)

        val httpError = fetcherWith(WebTransport { _, _ -> WebRawResponse(503, emptyMap(), null) })
        val errorResult = httpError.fetch("https://example.com/")
        assertEquals(
            WebBlockReason.HTTP_ERROR,
            (errorResult as WebFetchResult.Failure).reason,
        )

        // Stage 1: no transport wired, still no throw and no I/O.
        val unwired = WebFetcher(WebFetchConfig(), publicResolver, null)
        assertEquals(
            WebBlockReason.TRANSPORT_NOT_WIRED,
            (unwired.fetch("https://example.com/") as WebFetchResult.Failure).reason,
        )

        // Blocked before any transport call.
        var transportCalled = false
        val guarded = fetcherWith(WebTransport { _, _ ->
            transportCalled = true
            WebRawResponse(200, mapOf("Content-Type" to "text/plain"), null)
        })
        assertTrue(guarded.fetch("https://127.0.0.1/admin") is WebFetchResult.Failure)
        assertFalse(transportCalled)
    }
}
