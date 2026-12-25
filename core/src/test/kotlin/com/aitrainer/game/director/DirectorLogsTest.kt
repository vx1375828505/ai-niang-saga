package com.aitrainer.game.director

import org.junit.Assert.*
import org.junit.Test

/**
 * 双日志分离与哈希链完整性；配置不含凭据值；凭据存储不泄漏。
 */
class DirectorLogsTest {

    @Test fun runAndErrorLogsAreSeparated() {
        val run = RunLog()
        val error = ErrorLog()
        run.append(LogKind.CHANGESET_APPLIED, "enemy.fickleUltChance", 1000L, "cs-1", 1L)
        error.append(LogKind.CHANGESET_REJECTED, "WEAKENING_FORBIDDEN", 1000L, "cs-2", 1L)
        assertEquals(1, run.size())
        assertEquals(1, error.size())
        assertTrue(run.lines().single().contains("CHANGESET_APPLIED"))
        assertFalse(run.lines().single().contains("REJECTED"))
        assertTrue(error.lines().single().contains("CHANGESET_REJECTED"))
        // 错误类别写不进 RunLog，运行类别写不进 ErrorLog
        assertThrows(IllegalArgumentException::class.java) {
            run.append(LogKind.CHANGESET_REJECTED, "X", 1000L)
        }
        assertThrows(IllegalArgumentException::class.java) {
            error.append(LogKind.CHANGESET_APPLIED, "X", 1000L)
        }
        assertEquals(1, run.size())
        assertEquals(1, error.size())
    }

    @Test fun hashChainVerifiesAndDetectsTampering() {
        val run = RunLog()
        run.append(LogKind.ENGINE_STARTED, "BOOT", 1000L)
        run.append(LogKind.CHANGESET_APPLIED, "enemy.ultPeriodTurns", 2000L, "cs-1", 1L)
        run.append(LogKind.CHANGESET_PAUSED, "MARKET_QUERY_FAILED", 3000L, "cs-2", 1L)
        val lines = run.lines()
        assertTrue(run.verify())
        assertTrue(DirectorLog.verify(lines))

        // 篡改中间一行的时间戳 → 校验失败
        val tampered = lines.toMutableList()
        tampered[1] = tampered[1].replace("\"ts\":2000", "\"ts\":9999")
        assertFalse(DirectorLog.verify(tampered))

        // 删除一行 → 校验失败
        assertFalse(DirectorLog.verify(lines.filterIndexed { i, _ -> i != 1 }))

        // 重排 → 校验失败
        assertFalse(DirectorLog.verify(listOf(lines[1], lines[0], lines[2])))

        // 伪造 hash → 校验失败
        val forged = lines.toMutableList()
        forged[2] = forged[2].replace(
            Regex("\"hash\":\"[0-9a-f]{64}\""),
            "\"hash\":\"" + "0".repeat(64) + "\""
        )
        assertFalse(DirectorLog.verify(forged))
    }

    @Test fun logFieldsAreMinimalAndSanitized() {
        val error = ErrorLog()
        // 即使调用方误传自由文本，空格/引号等也会被清洗，不会把金额或凭据原样写进日志
        error.append(LogKind.CHANGESET_REJECTED, "paid 100 USD \"secret\"", 1000L, "cs 1", 0L)
        val line = error.lines().single()
        assertFalse(line.contains(" "))
        assertFalse(line.contains("USD\""))
        val record = DirectorLog.parse(line)
        assertNotNull(record)
        assertEquals("cs_1", record!!.changeSetId)
        assertTrue(error.verify())
    }

    @Test fun configHasNoCredentialValueAndDefaultsDisabled() {
        val config = DirectorConfig()
        assertFalse(config.enabled)
        assertFalse(config.isUsable())
        assertNull(config.credentialRef)

        val usable = DirectorConfig(
            enabled = true,
            apiBaseUrl = "https://api.example.com/v1",
            model = "some-model",
            credentialRef = "director-api-key",
            maxRequestsPerRun = 10,
            maxTokensPerRun = 100_000L,
            maxCostMicrosPerRun = 1_000_000L
        )
        assertTrue(usable.isUsable())
        // 配置里只有凭据引用名，没有凭据值字段可填
        assertEquals("director-api-key", usable.credentialRef)
    }

    @Test fun credentialStoreRoundTripWithoutLeaking() {
        val store = InMemoryCredentialStore()
        assertNull(store.get("director-api-key"))
        store.put("director-api-key", "sk-test-value")
        assertEquals("sk-test-value", store.get("director-api-key"))
        assertFalse(store.toString().contains("sk-test-value"))
        store.delete("director-api-key")
        assertNull(store.get("director-api-key"))
    }
}
