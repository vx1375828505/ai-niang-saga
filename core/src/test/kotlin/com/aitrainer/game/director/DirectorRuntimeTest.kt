package com.aitrainer.game.director

import com.aitrainer.game.battle.EnemyDirectorParams
import java.io.ByteArrayInputStream
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/** Stage 4: settings validation, runtime assembly, dialogue isolation. */
class DirectorRuntimeTest {

    private val now = 3_000_000L
    private lateinit var storageDir: File

    private val publicResolver = HostResolver {
        listOf(InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)))
    }

    @Before fun setUp() {
        storageDir = Files.createTempDirectory("director-runtime-test").toFile()
    }

    @After fun tearDown() {
        storageDir.deleteRecursively()
    }

    private fun usableConfig() = DirectorConfig(
        enabled = true, apiBaseUrl = "https://api.example.com/v1", model = "m",
        credentialRef = "k", maxRequestsPerRun = 1, maxTokensPerRun = 1000,
        maxCostMicrosPerRun = 1000
    )

    private fun jsonString(s: String): String = buildString {
        append('"')
        for (ch in s) {
            when {
                ch == '"' -> append("\\\"")
                ch == '\\' -> append("\\\\")
                ch == '\n' -> append("\\n")
                ch == '\r' -> append("\\r")
                ch == '\t' -> append("\\t")
                ch.code < 0x20 -> append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun chatResponse(content: String) =
        """{"choices":[{"message":{"content":${jsonString(content)}}}]}"""

    private fun webTransport(
        body: String?,
        status: Int = 200,
        calls: AtomicInteger? = null
    ) = WebTransport { _, _ ->
        calls?.incrementAndGet()
        WebRawResponse(
            status, mapOf("Content-Type" to "text/html"),
            body?.let { ByteArrayInputStream(it.toByteArray()) }
        )
    }

    private fun apiTransport(
        content: String,
        status: Int = 200,
        calls: AtomicInteger? = null,
        capture: ((ApiHttpRequest) -> Unit)? = null
    ) = ApiTransport { request, _ ->
        calls?.incrementAndGet()
        capture?.invoke(request)
        ApiRawResponse(status, chatResponse(content))
    }

    private fun failWeb(calls: AtomicInteger) = WebTransport { _, _ ->
        calls.incrementAndGet()
        throw AssertionError("web transport must not be called")
    }

    private fun failApi(calls: AtomicInteger) = ApiTransport { _, _ ->
        calls.incrementAndGet()
        throw AssertionError("api transport must not be called")
    }

    // ---------- DirectorSettings ----------

    @Test fun disabledConfigHasNoErrors() {
        val v = DirectorSettings.validate(DirectorConfig(), hasCredential = false)
        assertTrue(v.errors.isEmpty())
        assertTrue(v.isValid)
        // Plaintext warning is still surfaced for a stored http URL.
        val http = DirectorConfig(apiBaseUrl = "http://api.example.com/v1")
        val v2 = DirectorSettings.validate(http, hasCredential = false)
        assertTrue(v2.errors.isEmpty())
        assertEquals(listOf(DirectorSettings.WARNING_PLAINTEXT_HTTP), v2.warnings)
    }

    @Test fun enabledValidationCodes() {
        val base = usableConfig()
        assertTrue(DirectorSettings.validate(base, hasCredential = true).errors.isEmpty())
        assertTrue(DirectorSettings.validate(base, hasCredential = true).warnings.isEmpty())

        for (badUrl in listOf(
            "", "not a url", "ftp://api.example.com/v1",
            "https://user:pass@api.example.com/v1",
            "https://api.example.com/v1?key=1",
            "https://api.example.com/v1#frag",
            "https://api.example.com:99999/v1"
        )) {
            val v = DirectorSettings.validate(base.copy(apiBaseUrl = badUrl), true)
            assertEquals("url=$badUrl", listOf(DirectorSettings.ERROR_API_URL_INVALID), v.errors)
        }

        assertEquals(
            listOf(DirectorSettings.ERROR_MODEL_MISSING),
            DirectorSettings.validate(base.copy(model = "  "), true).errors
        )
        assertEquals(
            listOf(DirectorSettings.ERROR_CREDENTIAL_MISSING),
            DirectorSettings.validate(base, hasCredential = false).errors
        )
        for (badBudget in listOf(
            base.copy(maxRequestsPerRun = 0),
            base.copy(maxTokensPerRun = 0),
            base.copy(maxTokensPerRun = 200_001),
            base.copy(maxCostMicrosPerRun = 0),
            base.copy(marketFreshnessMs = 0)
        )) {
            assertEquals(
                listOf(DirectorSettings.ERROR_BUDGET_INVALID),
                DirectorSettings.validate(badBudget, true).errors
            )
        }

        val allBad = DirectorSettings.validate(
            DirectorConfig(enabled = true), hasCredential = false
        )
        assertEquals(
            setOf(
                DirectorSettings.ERROR_API_URL_INVALID,
                DirectorSettings.ERROR_MODEL_MISSING,
                DirectorSettings.ERROR_CREDENTIAL_MISSING,
                DirectorSettings.ERROR_BUDGET_INVALID
            ),
            allBad.errors.toSet()
        )
    }

    @Test fun plaintextHttpWarningOnlyForRemoteHttp() {
        val base = usableConfig()
        val remoteConfig = base.copy(apiBaseUrl = "http://api.example.com/v1")
        val remote = DirectorSettings.validate(remoteConfig, true)
        assertEquals(
            listOf(DirectorSettings.ERROR_PLAINTEXT_HTTP_CONSENT_REQUIRED),
            remote.errors
        )
        assertEquals(listOf(DirectorSettings.WARNING_PLAINTEXT_HTTP), remote.warnings)
        assertFalse(remoteConfig.isUsable())

        val consented = remoteConfig.copy(plaintextHttpConsent = true)
        val consentedValidation = DirectorSettings.validate(consented, true)
        assertTrue(consentedValidation.errors.isEmpty())
        assertEquals(
            listOf(DirectorSettings.WARNING_PLAINTEXT_HTTP),
            consentedValidation.warnings
        )
        assertTrue(consented.isUsable())

        for (okUrl in listOf(
            "https://api.example.com/v1",
            "http://localhost:8080/v1",
            "http://127.0.0.1:8080/v1"
        )) {
            val v = DirectorSettings.validate(base.copy(apiBaseUrl = okUrl), true)
            assertTrue("url=$okUrl warnings=${v.warnings}", v.warnings.isEmpty())
            assertTrue("url=$okUrl errors=${v.errors}", v.errors.isEmpty())
        }
    }

    @Test fun plaintextRuntimeWithoutConsentNeverReadsCredentialOrTransport() {
        var credentialReads = 0
        val webCalls = AtomicInteger(0)
        val apiCalls = AtomicInteger(0)
        val runtime = DirectorRuntime.create(
            config = usableConfig().copy(apiBaseUrl = "http://192.168.1.10:8080/v1"),
            credentialProvider = { credentialReads++; "secret" },
            storageDir = storageDir,
            webTransport = failWeb(webCalls),
            apiTransport = failApi(apiCalls),
            resolver = publicResolver
        )
        assertFalse(runtime.isActive())
        assertEquals(DirectorRunResult.Skipped, runtime.runOnce(now))
        assertNull(runtime.dialogue("npc", "NPC", "hello", now))
        assertNull(runtime.playerQuery("status?", now))
        assertNull(runtime.hostileDialogue("boss", "Boss", "preset", now))
        assertEquals(0, credentialReads)
        assertEquals(0, webCalls.get())
        assertEquals(0, apiCalls.get())
    }

    @Test fun budgetPresetsApplyAndValidate() {
        assertEquals(3, DirectorSettings.BUDGET_PRESETS.size)
        assertEquals(listOf("low", "medium", "high"), DirectorSettings.BUDGET_PRESET_NAMES)
        val tokens = DirectorSettings.BUDGET_PRESETS.map { it.second }
        assertEquals(tokens.sorted(), tokens)
        for (index in DirectorSettings.BUDGET_PRESETS.indices) {
            val preset = DirectorSettings.BUDGET_PRESETS[index]
            val applied = DirectorSettings.withBudgetPreset(usableConfig(), index)
            assertEquals(preset.first, applied.maxRequestsPerRun)
            assertEquals(preset.second, applied.maxTokensPerRun)
            assertEquals(preset.third, applied.maxCostMicrosPerRun)
            // Non-budget fields preserved; preset config validates clean.
            assertEquals("https://api.example.com/v1", applied.apiBaseUrl)
            assertTrue(DirectorSettings.validate(applied, true).isValid)
        }
        val unchanged = usableConfig()
        assertEquals(unchanged, DirectorSettings.withBudgetPreset(unchanged, -1))
        assertEquals(unchanged, DirectorSettings.withBudgetPreset(unchanged, 3))
    }

    @Test fun apiClientMaxTokensValidationAndEmission() {
        for (bad in listOf(0, -1, 200_001)) {
            try {
                ApiClientConfig("https://api.example.com/v1", "m", maxTokens = bad)
                fail("maxTokens=$bad must be rejected")
            } catch (expected: IllegalArgumentException) {
                // expected
            }
        }
        ApiClientConfig("https://api.example.com/v1", "m", maxTokens = 1)
        ApiClientConfig("https://api.example.com/v1", "m", maxTokens = 200_000)

        val withCap = ApiClient(
            ApiClientConfig("https://api.example.com/v1", "m", maxTokens = 123),
            credentialProvider = { "secret" }
        )
        val ready = withCap.buildRequest(listOf(ChatMessage("user", "hi")))
        assertTrue(ready is ApiBuildResult.Ready)
        assertTrue((ready as ApiBuildResult.Ready).request.body.contains("\"max_tokens\":123"))

        val withoutCap = ApiClient(
            ApiClientConfig("https://api.example.com/v1", "m"),
            credentialProvider = { "secret" }
        )
        val ready2 = withoutCap.buildRequest(listOf(ChatMessage("user", "hi")))
        assertTrue(ready2 is ApiBuildResult.Ready)
        assertFalse((ready2 as ApiBuildResult.Ready).request.body.contains("max_tokens"))
    }

    // ---------- DirectorRuntime ----------

    @Test fun unconfiguredIsSkippedBaselineAndTouchesNoNetwork() {
        val webCalls = AtomicInteger()
        val apiCalls = AtomicInteger()
        val runtime = DirectorRuntime.create(
            config = DirectorConfig(),
            credentialProvider = { null },
            storageDir = storageDir,
            webTransport = failWeb(webCalls),
            apiTransport = failApi(apiCalls),
            resolver = HostResolver { throw AssertionError("resolver must not be called") }
        )
        assertFalse(runtime.isActive())
        assertEquals(DirectorRunResult.Skipped, runtime.runOnce(now))
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("boss:cursor"))
        assertEquals(1.0, runtime.storyIntensity(now), 0.0)
        assertNull(runtime.dialogue("boss:cursor", "Boss", "hello", now))
        assertEquals(0, webCalls.get())
        assertEquals(0, apiCalls.get())

        val runDone = CountDownLatch(1)
        var asyncResult: DirectorRunResult? = null
        assertTrue(runtime.runOnceAsync { asyncResult = it; runDone.countDown() })
        assertTrue(runDone.await(5, TimeUnit.SECONDS))
        assertEquals(DirectorRunResult.Skipped, asyncResult)

        val dialogueDone = CountDownLatch(1)
        var asyncReply: String? = "unset"
        assertTrue(runtime.dialogueAsync("boss:cursor", "Boss", "hello") {
            asyncReply = it; dialogueDone.countDown()
        })
        assertTrue(dialogueDone.await(5, TimeUnit.SECONDS))
        assertNull(asyncReply)
        assertEquals(0, webCalls.get())
        assertEquals(0, apiCalls.get())
    }

    private fun successfulRuntime(
        capture: ((ApiHttpRequest) -> Unit)? = null
    ): DirectorRuntime {
        val proposal = """{"changes":[""" +
            """{"entryId":"enemy.fickleUltChance","targetId":"boss:cursor","from":0.35,"to":0.5},""" +
            """{"entryId":"story.encounterIntensity","from":1,"to":1.5}]}"""
        return DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = webTransport("<html><body>New model released</body></html>"),
            apiTransport = apiTransport(proposal, capture = capture),
            resolver = publicResolver
        )
    }

    @Test fun configuredRunAppliesAndParamsReflectStrengthening() {
        var captured: ApiHttpRequest? = null
        val runtime = successfulRuntime { captured = it }
        assertTrue(runtime.isActive())
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("boss:cursor"))

        val result = runtime.runOnce(now)
        assertTrue("result=$result", result is DirectorRunResult.Submitted)
        val applied = (result as DirectorRunResult.Submitted).applyResult
        assertTrue("apply=$applied", applied is ApplyResult.Applied)

        assertEquals(0.5f, runtime.paramsFor("boss:cursor").fickleUltChance)
        assertEquals(1.5, runtime.storyIntensity(now), 0.0)
        // Other enemies stay baseline.
        assertEquals(0.35f, runtime.paramsFor("other").fickleUltChance)

        // Run budget is sent as max_tokens.
        assertNotNull(captured)
        assertTrue(captured!!.body.contains("\"max_tokens\":1000"))

        // Persisted snapshot + run log exist; a fresh runtime restores them.
        assertTrue(File(storageDir, DirectorRuntime.REGISTRY_FILE).isFile)
        assertTrue(File(storageDir, DirectorRuntime.RUN_LOG_FILE).isFile)
        val webCalls = AtomicInteger()
        val apiCalls = AtomicInteger()
        val restored = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = failWeb(webCalls),
            apiTransport = failApi(apiCalls),
            resolver = publicResolver
        )
        assertTrue(restored.isActive())
        assertEquals(0.5f, restored.paramsFor("boss:cursor").fickleUltChance)
        assertEquals(1.5, restored.storyIntensity(now), 0.0)
        assertEquals(0, webCalls.get())
        assertEquals(0, apiCalls.get())
    }

    @Test fun marketFailurePausesAndParamsUnchanged() {
        val apiCalls = AtomicInteger()
        val runtime = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = webTransport(null, status = 503),
            apiTransport = failApi(apiCalls),
            resolver = publicResolver
        )
        val result = runtime.runOnce(now)
        assertTrue("result=$result", result is DirectorRunResult.Paused)
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("boss:cursor"))
        assertEquals(1.0, runtime.storyIntensity(now), 0.0)
        assertEquals(0, apiCalls.get()) // model never called without fresh market data
    }

    @Test fun dialogueSuccessIsSanitizedCappedAndUntrustedLabelled() {
        var captured: ApiHttpRequest? = null
        val rawReply = "Hello\u0001 brave\nhero " + "x".repeat(300)
        val runtime = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = failWeb(AtomicInteger()),
            apiTransport = apiTransport(rawReply, capture = { captured = it }),
            resolver = publicResolver
        )
        val playerText = "a".repeat(500) + "TAILMARKER"
        val reply = runtime.dialogue("boss:cursor", "Boss", playerText, now)
        assertNotNull(reply)
        assertTrue(reply!!.length <= 240)
        assertTrue(reply.startsWith("Hello brave hero"))
        assertTrue(reply.none { it.code < 0x20 || it.code == 0x7F })

        assertNotNull(captured)
        val body = captured!!.body
        assertTrue(body.lowercase().contains("untrusted"))
        assertFalse(body.contains("TAILMARKER")) // player text capped at 500 chars
        // Dialogue never spends the full run token budget.
        assertTrue(body.contains("\"max_tokens\":${DirectorRuntime.DIALOGUE_MAX_TOKENS}"))
        // Dialogue cannot change game state.
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("boss:cursor"))
    }

    @Test fun dialogueFailureReturnsNullForPresetFallback() {
        val httpError = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            apiTransport = apiTransport("nope", status = 500),
            resolver = publicResolver
        )
        assertNull(httpError.dialogue("boss:cursor", "Boss", "hello", now))

        val throwing = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            apiTransport = ApiTransport { _, _ -> throw RuntimeException("boom") },
            resolver = publicResolver
        )
        assertNull(throwing.dialogue("boss:cursor", "Boss", "hello", now))

        val blank = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            apiTransport = apiTransport("  \n  "),
            resolver = publicResolver
        )
        assertNull(blank.dialogue("boss:cursor", "Boss", "hello", now))
    }

    @Test fun tamperedLogFailsClosed() {
        val runtime = successfulRuntime()
        assertTrue(runtime.runOnce(now) is DirectorRunResult.Submitted)
        assertEquals(0.5f, runtime.paramsFor("boss:cursor").fickleUltChance)

        val runLogFile = File(storageDir, DirectorRuntime.RUN_LOG_FILE)
        val original = runLogFile.readText()
        assertTrue(original.contains("MARKET_QUERY_OK"))
        runLogFile.writeText(original.replace("MARKET_QUERY_OK", "MARKET_QUERY_XX"))

        val webCalls = AtomicInteger()
        val apiCalls = AtomicInteger()
        val tampered = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = failWeb(webCalls),
            apiTransport = failApi(apiCalls),
            resolver = publicResolver
        )
        assertFalse(tampered.isActive())
        val result = tampered.runOnce(now)
        assertTrue("result=$result", result is DirectorRunResult.Failed)
        assertEquals(
            DirectorRuntime.CODE_LOG_TAMPERED,
            (result as DirectorRunResult.Failed).code
        )
        // Persisted strengthened snapshot is ignored: pure baseline.
        assertEquals(EnemyDirectorParams(), tampered.paramsFor("boss:cursor"))
        assertEquals(1.0, tampered.storyIntensity(now), 0.0)
        assertNull(tampered.dialogue("boss:cursor", "Boss", "hello", now))
        assertEquals(0, webCalls.get())
        assertEquals(0, apiCalls.get())
    }

    @Test fun dialogueAsyncIsSingleFlight() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val runtime = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            apiTransport = ApiTransport { _, _ ->
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
                ApiRawResponse(200, chatResponse("In character."))
            },
            resolver = publicResolver
        )
        val done = CountDownLatch(1)
        var reply: String? = null
        var callbackThread: String? = null
        assertTrue(runtime.dialogueAsync("boss:cursor", "Boss", "hello") {
            reply = it
            callbackThread = Thread.currentThread().name
            done.countDown()
        })
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        assertFalse(runtime.dialogueAsync("boss:cursor", "Boss", "again") { })
        release.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertEquals("In character.", reply)
        assertEquals("director-dialogue", callbackThread)
        // Flight flag cleared after completion: a new call is accepted.
        val done2 = CountDownLatch(1)
        assertTrue(runtime.dialogueAsync("boss:cursor", "Boss", "hello") { done2.countDown() })
        assertTrue(done2.await(5, TimeUnit.SECONDS))
    }

    @Test fun runOnceAsyncIsSingleFlight() {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val runtime = DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = storageDir,
            webTransport = WebTransport { _, _ ->
                entered.countDown()
                release.await(5, TimeUnit.SECONDS)
                WebRawResponse(503, mapOf("Content-Type" to "text/html"), null)
            },
            apiTransport = failApi(AtomicInteger()),
            resolver = publicResolver
        )
        val done = CountDownLatch(1)
        var result: DirectorRunResult? = null
        var callbackThread: String? = null
        assertTrue(runtime.runOnceAsync {
            result = it
            callbackThread = Thread.currentThread().name
            done.countDown()
        })
        assertTrue(entered.await(5, TimeUnit.SECONDS))
        assertFalse(runtime.runOnceAsync { })
        release.countDown()
        assertTrue(done.await(5, TimeUnit.SECONDS))
        assertTrue("result=$result", result is DirectorRunResult.Paused)
        assertEquals("director-run", callbackThread)
    }
}
