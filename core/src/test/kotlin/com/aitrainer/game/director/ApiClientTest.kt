package com.aitrainer.game.director

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientTest {

    private val secret = "sk-test-secret-value"

    private fun client(
        base: String = "https://api.example.com/v1",
        model: String = "test-model",
        credential: String? = secret,
        transport: ApiTransport? = null,
        maxResponseBytes: Int = ApiClientConfig.DEFAULT_MAX_RESPONSE_BYTES,
    ) = ApiClient(
        ApiClientConfig(base, model, maxResponseBytes = maxResponseBytes),
        { credential },
        transport,
    )

    private fun ready(client: ApiClient): ApiHttpRequest {
        val built = client.buildRequest(listOf(ChatMessage("user", "hello")))
        assertTrue("expected Ready, got $built", built is ApiBuildResult.Ready)
        return (built as ApiBuildResult.Ready).request
    }

    private fun failed(client: ApiClient): ApiResult.Failure {
        val built = client.buildRequest(listOf(ChatMessage("user", "hello")))
        assertTrue("expected Failed, got $built", built is ApiBuildResult.Failed)
        return (built as ApiBuildResult.Failed).failure
    }

    @Test fun buildsChatCompletionsRequestOnlyToConfiguredBase() {
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            ready(client()).url.toString(),
        )
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            ready(client(base = "https://api.example.com/v1/")).url.toString(),
        )
        assertEquals(
            "https://api.example.com/v1/chat/completions",
            ready(client(base = "https://api.example.com/v1/chat/completions")).url.toString(),
        )
        // A player-chosen LAN/local model endpoint is the player's own
        // base URL; the web guard's public-address rule does not apply
        // to this channel, the credential still goes only there.
        assertEquals(
            "http://127.0.0.1:11434/v1/chat/completions",
            ready(client(base = "http://127.0.0.1:11434/v1")).url.toString(),
        )
    }

    @Test fun credentialAppearsOnlyInAuthorizationHeader() {
        val request = ready(client())
        assertEquals("Bearer $secret", request.headers["Authorization"])
        assertFalse(request.body.contains(secret))
        assertFalse(request.url.toString().contains(secret))
        assertFalse(request.toString().contains(secret))
    }

    @Test fun requestBodyIsEscapedJson() {
        val built = client().buildRequest(
            listOf(
                ChatMessage("system", "say \"hi\"\nnow"),
                ChatMessage("user", "back\\slash and \u0001 control"),
            ),
        )
        val body = (built as ApiBuildResult.Ready).request.body
        assertTrue(body.contains("\\\"hi\\\""))
        assertTrue(body.contains("\\n"))
        assertTrue(body.contains("back\\\\slash"))
        assertTrue(body.contains("\"model\":\"test-model\""))
        assertTrue(body.contains("\"stream\":false"))
    }

    @Test fun invalidConfigAndCredentialAreFailuresNotExceptions() {
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            failed(client(base = "ftp://api.example.com/v1")).reason,
        )
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            failed(client(base = "https://user:pass@api.example.com/v1")).reason,
        )
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            failed(client(base = "https://api.example.com/v1?key=abc")).reason,
        )
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            failed(client(model = "  ")).reason,
        )
        assertEquals(
            ApiFailureReason.MISSING_CREDENTIAL,
            failed(client(credential = null)).reason,
        )
        assertEquals(
            ApiFailureReason.MISSING_CREDENTIAL,
            failed(client(credential = "   ")).reason,
        )
        // Header injection through a stored credential is refused.
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            failed(client(credential = "abc\r\nInjected: 1")).reason,
        )
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            client().buildRequest(emptyList()).let { (it as ApiBuildResult.Failed).failure.reason },
        )
        assertEquals(
            ApiFailureReason.INVALID_CONFIG,
            client().buildRequest(listOf(ChatMessage("root", "hi")))
                .let { (it as ApiBuildResult.Failed).failure.reason },
        )
    }

    @Test fun plaintextHttpWarningFlag() {
        assertTrue(
            ApiClientConfig("http://192.168.1.10:8080/v1", "m")
                .isPlaintextHttpToRemoteHost,
        )
        assertFalse(
            ApiClientConfig("http://127.0.0.1:11434/v1", "m")
                .isPlaintextHttpToRemoteHost,
        )
        assertFalse(
            ApiClientConfig("https://api.example.com/v1", "m")
                .isPlaintextHttpToRemoteHost,
        )
    }

    @Test fun plaintextRemoteRequiresExplicitConsentBeforeReadingCredential() {
        var credentialReads = 0
        val denied = ApiClient(
            ApiClientConfig("http://192.168.1.10:8080/v1", "m"),
            credentialProvider = { credentialReads++; secret },
            transport = ApiTransport { _, _ -> throw AssertionError("transport must not run") },
        )
        val failure = failed(denied)
        assertEquals(ApiFailureReason.PLAINTEXT_HTTP_NOT_CONSENTED, failure.reason)
        assertFalse(failure.message.contains(secret))
        assertEquals(0, credentialReads)

        val consented = ApiClient(
            ApiClientConfig(
                "http://192.168.1.10:8080/v1", "m",
                allowPlaintextHttpCredential = true,
            ),
            credentialProvider = { credentialReads++; secret },
        )
        assertEquals(
            "http://192.168.1.10:8080/v1/chat/completions",
            ready(consented).url.toString(),
        )
        assertEquals(1, credentialReads)

        // Loopback forms need no consent and never leave the device.
        for (base in listOf(
            "http://localhost:11434/v1",
            "http://model.localhost:11434/v1",
            "http://127.0.0.2:11434/v1",
            "http://[::1]:11434/v1",
        )) {
            assertFalse(base, ApiClientConfig(base, "m").isPlaintextHttpToRemoteHost)
            ready(client(base = base))
        }
        // Emulator host alias is not loopback from the app's view.
        assertTrue(
            ApiClientConfig("http://10.0.2.2:8765/v1", "m")
                .isPlaintextHttpToRemoteHost
        )
    }

    @Test fun parsesSuccessfulResponse() {
        val body = """
            {"model":"test-model","choices":[
              {"message":{"role":"assistant","content":"{\"ok\":true}"},
               "finish_reason":"stop"}
            ]}
        """.trimIndent()
        val result = client().parseResponse(200, body)
        assertTrue(result is ApiResult.Success)
        result as ApiResult.Success
        assertEquals("{\"ok\":true}", result.content)
        assertEquals("test-model", result.model)
        assertEquals("stop", result.finishReason)
    }

    @Test fun parsesArrayContentParts() {
        val body = """{"choices":[{"message":{"content":[
            {"type":"text","text":"part1 "},{"type":"text","text":"part2"}
        ]}}]}"""
        val result = client().parseResponse(200, body)
        assertEquals("part1 part2", (result as ApiResult.Success).content)
    }

    @Test fun parseFailuresAreResultsNotExceptions() {
        val c = client()
        assertEquals(
            ApiFailureReason.PARSE_ERROR,
            (c.parseResponse(200, "not json at all") as ApiResult.Failure).reason,
        )
        assertEquals(
            ApiFailureReason.PARSE_ERROR,
            (c.parseResponse(200, "[1,2,3]") as ApiResult.Failure).reason,
        )
        assertEquals(
            ApiFailureReason.EMPTY_RESPONSE,
            (c.parseResponse(200, "") as ApiResult.Failure).reason,
        )
        assertEquals(
            ApiFailureReason.EMPTY_RESPONSE,
            (c.parseResponse(200, """{"choices":[]}""") as ApiResult.Failure).reason,
        )
        assertEquals(
            ApiFailureReason.EMPTY_RESPONSE,
            (c.parseResponse(200, """{"choices":[{"message":{"content":""}}]}""")
                as ApiResult.Failure).reason,
        )
        // HTTP errors never echo the provider body back.
        val httpError = c.parseResponse(401, """{"error":"bad key $secret"}""")
        assertEquals(ApiFailureReason.HTTP_ERROR, (httpError as ApiResult.Failure).reason)
        assertFalse(httpError.message.contains(secret))

        val small = client(maxResponseBytes = 16)
        assertEquals(
            ApiFailureReason.RESPONSE_TOO_LARGE,
            (small.parseResponse(200, """{"choices":[{"message":{"content":"0123456789abcdef"}}]}""")
                as ApiResult.Failure).reason,
        )
    }

    @Test fun completeWithoutTransportReportsNotWired() {
        val result = client().complete(listOf(ChatMessage("user", "hi")))
        assertEquals(
            ApiFailureReason.TRANSPORT_NOT_WIRED,
            (result as ApiResult.Failure).reason,
        )
    }

    @Test fun completeWithTransportAndTransportFailure() {
        val ok = client(transport = ApiTransport { request, _ ->
            assertEquals("https://api.example.com/v1/chat/completions", request.url.toString())
            ApiRawResponse(
                200,
                """{"choices":[{"message":{"content":"done"}}]}""",
            )
        })
        assertEquals(
            "done",
            (ok.complete(listOf(ChatMessage("user", "hi"))) as ApiResult.Success).content,
        )

        val throwing = client(transport = ApiTransport { _, _ ->
            throw RuntimeException("connection reset")
        })
        assertEquals(
            ApiFailureReason.TRANSPORT_FAILURE,
            (throwing.complete(listOf(ChatMessage("user", "hi"))) as ApiResult.Failure).reason,
        )
    }
}
