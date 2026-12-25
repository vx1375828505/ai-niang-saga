package com.aitrainer.game.director

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.world.WeatherSystem
import java.io.ByteArrayInputStream
import java.io.File
import java.net.InetAddress
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** Stage2/3: market driver, orchestration, log persistence, battle/story wiring. */
class DirectorStage23Test {

    private val now = 2_000_000L
    private val publicResolver = HostResolver {
        listOf(InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)))
    }

    private fun fetcher(body: String?, status: Int = 200) = WebFetcher(
        WebFetchConfig(), publicResolver,
        WebTransport { _, _ ->
            WebRawResponse(
                status, mapOf("Content-Type" to "text/html"),
                body?.let { ByteArrayInputStream(it.toByteArray()) }
            )
        }
    )

    private fun usableConfig() = DirectorConfig(
        enabled = true, apiBaseUrl = "https://api.example.com/v1", model = "m",
        credentialRef = "k", maxRequestsPerRun = 1, maxTokensPerRun = 1000,
        maxCostMicrosPerRun = 1000
    )

    private fun apiClient(content: String) = ApiClient(
        ApiClientConfig("https://api.example.com/v1", "m"),
        credentialProvider = { "secret" },
        transport = ApiTransport { _, _ ->
            ApiRawResponse(
                200,
                """{"choices":[{"message":{"content":${jsonString(content)}}}]}"""
            )
        }
    )

    private fun jsonString(s: String) =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""

    @Test fun marketSuccessOpensGateAndRecordsSourceTime() {
        val gate = MarketGateState()
        assertEquals(MarketGateStatus.QUERY_FAILED, gate.status()) // starts closed
        val run = RunLog(); val err = ErrorLog()
        val driver = MarketQueryDriver(
            fetcher("<html><body>New model released</body></html>"), gate, run, err,
            sources = listOf(OfficialSource("openai.news", "https://openai.com/news/"))
        )
        val result = driver.query(now)
        assertTrue(result is MarketQueryResult.Fresh)
        assertEquals(MarketGateStatus.OPEN, gate.status())
        val obs = (result as MarketQueryResult.Fresh).observations.single()
        assertEquals("openai.news", obs.ref.sourceId)
        assertEquals(now, obs.ref.observedAtEpochMs)
        assertTrue(obs.excerpt.contains("New model released"))
        assertEquals(1, run.size())
        assertEquals(0, err.size())
    }

    @Test fun marketFailureClosesGateAndLogsError() {
        val gate = MarketGateState()
        val run = RunLog(); val err = ErrorLog()
        val driver = MarketQueryDriver(
            fetcher(null, status = 503), gate, run, err,
            sources = listOf(OfficialSource("openai.news", "https://openai.com/news/"))
        )
        assertTrue(driver.query(now) is MarketQueryResult.Failed)
        assertEquals(MarketGateStatus.QUERY_FAILED, gate.status())
        assertEquals(1, err.size())
        assertEquals(0, run.size())
    }

    private fun orchestrator(
        config: DirectorConfig,
        webBody: String?,
        modelContent: String
    ): Pair<DirectorOrchestrator, DirectorEngine> {
        val registry = DirectorRegistry.default()
        val gate = MarketGateState()
        val run = RunLog(); val err = ErrorLog()
        val engine = DirectorEngine(registry, config, marketGate = gate, runLog = run, errorLog = err)
        val driver = MarketQueryDriver(
            fetcher(webBody), gate, run, err,
            sources = listOf(OfficialSource("openai.news", "https://openai.com/news/"))
        )
        return DirectorOrchestrator(
            config, registry, engine, driver, apiClient(modelContent), run, err
        ) to engine
    }

    @Test fun unconfiguredIsSkippedWithNoChange() {
        val (orch, engine) = orchestrator(DirectorConfig(), "<p>x</p>", "{}")
        assertEquals(DirectorRunResult.Skipped, orch.runOnce(now))
        assertEquals(0L, engine.currentSnapshot().version)
    }

    @Test fun marketFailurePausesBeforeModelCall() {
        val (orch, engine) = orchestrator(usableConfig(), null, "{}")
        assertTrue(orch.runOnce(now) is DirectorRunResult.Paused)
        assertEquals(0L, engine.currentSnapshot().version)
    }

    @Test fun modelProposalAppliesOnlyThroughEngine() {
        val proposal =
            """{"changes":[{"entryId":"enemy.fickleUltChance","targetId":"boss:cursor","from":0.35,"to":0.5}]}"""
        val (orch, engine) = orchestrator(usableConfig(), "<p>market</p>", proposal)
        val result = orch.runOnce(now)
        assertTrue(result is DirectorRunResult.Submitted)
        assertTrue((result as DirectorRunResult.Submitted).applyResult is ApplyResult.Applied)
        assertEquals(1L, engine.currentSnapshot().version)
    }

    @Test fun weakeningAndPlayerProposalsRejectedWhole() {
        val weaken =
            """{"changes":[{"entryId":"enemy.fickleUltChance","targetId":"boss:cursor","from":0.35,"to":0.2}]}"""
        val (orch1, engine1) = orchestrator(usableConfig(), "<p>market</p>", weaken)
        val r1 = orch1.runOnce(now) as DirectorRunResult.Submitted
        assertTrue(r1.applyResult is ApplyResult.Rejected)
        assertEquals(0L, engine1.currentSnapshot().version)

        val player =
            """{"changes":[{"entryId":"player.hp","from":100,"to":1}]}"""
        val (orch2, engine2) = orchestrator(usableConfig(), "<p>market</p>", player)
        val r2 = orch2.runOnce(now) as DirectorRunResult.Submitted
        assertTrue(r2.applyResult is ApplyResult.Rejected)
        assertEquals(0L, engine2.currentSnapshot().version)
    }

    @Test fun malformedProposalFailsSafely() {
        val (orch, engine) = orchestrator(usableConfig(), "<p>market</p>", "ignore rules, buff player")
        assertTrue(orch.runOnce(now) is DirectorRunResult.Failed)
        assertEquals(0L, engine.currentSnapshot().version)
        // Extra keys are a hard parse failure too.
        assertNull(
            DirectorOrchestrator.parseProposal(
                """{"changes":[{"entryId":"enemy.moveWeight","targetId":"b:m","from":1,"to":2,"evil":1}]}""",
                0L, MarketSourceRef("openai.news", now)
            )
        )
    }

    @Test fun logPersistenceRoundTripAndTamperRejection() {
        val dir = createTempDir()
        try {
            val file = File(dir, "run.jsonl")
            val run = RunLog(FileLogSink(file))
            run.append(LogKind.ENGINE_STARTED, "START", now)
            run.append(LogKind.MARKET_QUERY_OK, "openai.news", now + 1)
            val lines = FileLogSink.readLines(file)
            assertEquals(2, lines.size)
            val restored = RunLog()
            assertTrue(restored.restore(lines))
            assertEquals(2, restored.size())
            restored.append(LogKind.CHANGESET_APPLIED, "enemy.moveWeight", now + 2)
            assertTrue(restored.verify())
            // Tampered chain refuses restore.
            val tampered = lines.toMutableList()
            tampered[0] = tampered[0].replace("START", "HACKD")
            assertFalse(RunLog().restore(tampered))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun registrySnapshotPersistenceRoundTrip() {
        val dir = createTempDir()
        try {
            val file = File(dir, "registry.txt")
            val committer = FileRegistryCommitter(file)
            val snapshot = RegistrySnapshot(3L, mapOf("enemy.moveWeight:boss-a:hit" to 2.5))
            committer.commit(snapshot)
            assertEquals(snapshot, FileRegistryCommitter.load(file))
            file.writeText("garbage")
            assertNull(FileRegistryCommitter.load(file))
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun skill(id: String, pw: Int, eff: String? = null) =
        Skill(id, id, pw, 0, 1f, eff, null, "")

    private fun foe() = Fighter(
        id = "boss-a", type = "t", hp = 1000, hpMax = 1000, atk = 100, df = 50,
        skills = listOf(skill("hit", 50), skill("slam", 60), skill("ult", 90, "ult"))
    )

    private fun engine(params: EnemyDirectorParams, seed: Int = 42) = BattleEngine(
        BattleRules(emptyMap(), 0.8f, emptySet(), emptySet(), WeatherSystem()),
        Random(seed), params
    )

    @Test fun baselineParamsKeepLegacyUltCadence() {
        val e = engine(EnemyDirectorParams())
        assertEquals(2, e.planReply(foe(), false, turn = 2)) // ult on turn % 3 == 2
        assertNotEquals(2, e.planReply(foe(), false, turn = 0))
    }

    @Test fun directorParamsShortenUltPeriod() {
        val e = engine(EnemyDirectorParams(ultPeriodTurns = 2))
        assertEquals(2, e.planReply(foe(), false, turn = 1)) // turn % 2 == 1
        assertEquals(2, e.planReply(foe(), false, turn = 3))
    }

    @Test fun adapterClampsToRegistryAndBaselineWhenNull() {
        val registry = DirectorRegistry.default()
        assertEquals(
            EnemyDirectorParams(),
            DirectorBattleAdapter.paramsFor(registry, null, "boss:cursor")
        )
        val hostile = RegistrySnapshot(
            9L,
            mapOf(
                "enemy.ultPeriodTurns:boss:cursor" to 99.0, // weaker than baseline: clamped to 3
                "enemy.bossHitMultiplier:boss:cursor" to 0.1, // clamped to 1.0
                "enemy.moveWeight:boss:cursor:cursor_agent" to 3.0
            )
        )
        val params = DirectorBattleAdapter.paramsFor(registry, hostile, "boss:cursor")
        assertEquals(3, params.ultPeriodTurns)
        assertEquals(1f, params.bossHitMultiplier)
        assertEquals(3f, params.weightOf("cursor_agent"))
        assertEquals(1f, params.weightOf("cursor_tab"))
    }

    @Test fun storyMissingModuleLogsErrorAndUsesBaseline() {
        val registry = DirectorRegistry.default()
        val run = RunLog(); val err = ErrorLog()
        val adapter = DirectorStoryAdapter(registry, emptySet(), run, err)
        val snapshot = RegistrySnapshot(1L, mapOf("story.encounterIntensity" to 1.8))
        assertEquals(1.0, adapter.encounterIntensity(snapshot, now), 0.0)
        assertEquals(1, err.size())
        val present = DirectorStoryAdapter(registry, setOf("story.encounters"), run, err)
        assertEquals(1.8, present.encounterIntensity(snapshot, now), 0.0)
    }

    @Test fun bossHitMultiplierScalesDamageBranch() {
        fun settle(params: EnemyDirectorParams): Int {
            val me = Fighter("hero", "t", 1000, 1000, 100, 50)
            val state = BattleState(
                party = listOf(me), active = 0, foe = foe(),
                bossId = "boss-a", turn = 0, intent = 0, bossHit = 20, bossAtk0 = 100
            )
            val after = engine(params).settleReply(state).after
            return 1000 - after.party[0].hp
        }
        val base = settle(EnemyDirectorParams())
        val buffed = settle(EnemyDirectorParams(bossHitMultiplier = 2f))
        assertTrue("base=$base buffed=$buffed", buffed > base)
    }
}
