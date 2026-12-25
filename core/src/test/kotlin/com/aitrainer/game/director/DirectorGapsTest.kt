package com.aitrainer.game.director

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Campaign
import com.aitrainer.game.Story
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.world.WeatherSystem
import java.io.ByteArrayInputStream
import java.io.File
import java.net.InetAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

/**
 * End-to-end wiring regression for the four director gaps:
 * 1. real battle/story events -> RunLog -> director decision prompt
 * 2. future story nodes with module dependency validation
 * 3. independent status/anomaly query + hostile dialogue, zero write
 * 4. enemy table beyond 5 templates, legal ids, moveWeight direction,
 *    market source+time, market failure changes nothing
 */
class DirectorGapsTest {

    private val now = 4_000_000L
    private lateinit var storageDir: File

    private val publicResolver = HostResolver {
        listOf(InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)))
    }

    @Before fun setUp() {
        storageDir = Files.createTempDirectory("director-gaps-test").toFile()
    }

    @After fun tearDown() {
        storageDir.deleteRecursively()
    }

    private fun usableConfig() = DirectorConfig(
        enabled = true, apiBaseUrl = "https://api.example.com/v1", model = "m",
        credentialRef = "k", maxRequestsPerRun = 1, maxTokensPerRun = 4000,
        maxCostMicrosPerRun = 1000
    )

    private fun jsonString(s: String): String = buildString {
        append('"')
        for (ch in s) {
            when {
                ch == '"' -> append("\\\"")
                ch == '\\' -> append("\\\\")
                ch == '\n' -> append("\\n")
                ch.code < 0x20 -> append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else -> append(ch)
            }
        }
        append('"')
    }

    private fun chatResponse(content: String) =
        """{"choices":[{"message":{"content":${jsonString(content)}}}]}"""

    private fun webOk() = WebTransport { _, _ ->
        WebRawResponse(
            200, mapOf("Content-Type" to "text/html"),
            ByteArrayInputStream("<html><body>New model released</body></html>".toByteArray())
        )
    }

    private fun apiReturning(
        content: String,
        capture: ((ApiHttpRequest) -> Unit)? = null,
        calls: AtomicInteger? = null
    ) = ApiTransport { request, _ ->
        calls?.incrementAndGet()
        capture?.invoke(request)
        ApiRawResponse(200, chatResponse(content))
    }

    private fun runtime(
        proposal: String,
        capture: ((ApiHttpRequest) -> Unit)? = null,
        web: WebTransport = webOk(),
        apiCalls: AtomicInteger? = null
    ): DirectorRuntime = DirectorRuntime.create(
        config = usableConfig(),
        credentialProvider = { "secret" },
        storageDir = storageDir,
        webTransport = web,
        apiTransport = apiReturning(proposal, capture, apiCalls),
        resolver = publicResolver
    )

    private fun skill(id: String, pw: Int, eff: String? = null) =
        Skill(id, id, pw, 0, 1f, eff, null, "")

    // ---------- Gap 1: events -> RunLog -> decision ----------

    @Test fun battleAndStoryEventsReachRunLogAndDecisionPrompt() {
        var captured: ApiHttpRequest? = null
        val proposal = """{"changes":[{"entryId":"enemy.hpMul","targetId":"boss:cursor","from":1,"to":1.2}]}"""
        val runtime = runtime(proposal, capture = { captured = it })
        runtime.setStoryProgress(2)

        // A real settled battle turn through BattleEngine.
        val foe = Fighter(
            "cursor", "t", 1000, 1000, 100, 50,
            skills = listOf(skill("cursor_tab", 55), skill("cursor_agent", 80), skill("ult", 65, "ult"))
        )
        val me = Fighter("hero", "t", 1000, 1000, 100, 50)
        val engine = BattleEngine(
            BattleRules(emptyMap(), 0.8f, emptySet(), emptySet(), WeatherSystem()),
            Random(7), EnemyDirectorParams()
        )
        val settlement = engine.settleReply(
            BattleState(party = listOf(me), active = 0, foe = foe, bossId = "cursor", turn = 0, intent = 1)
        )

        runtime.recordBattleStarted("boss:cursor", "dungeon:cursor", now)
        runtime.recordBattleTurn(settlement.result, now + 1)
        runtime.recordBattleEnded("boss:cursor", "WIN", 3, now + 2)
        runtime.recordStoryProgress("arena2023", 3, now + 3)

        val summary = runtime.runSummary()
        assertEquals(1, summary.battlesStarted)
        assertEquals(1, summary.wins)
        assertEquals(0, summary.losses)
        assertEquals(1, summary.turnsPlayed)
        assertTrue(summary.foeDamageDealt > 0)
        assertEquals("boss:cursor", summary.lastEnemyId)
        assertEquals("WIN", summary.lastOutcome)
        assertEquals("arena2023", summary.lastQuestId)
        assertEquals(3, summary.questIndex)
        assertEquals(1 to 0, summary.recordByEnemy["boss:cursor"])

        // Persisted RunLog carries the real events and verifies.
        val runLines = File(storageDir, DirectorRuntime.RUN_LOG_FILE).readLines()
        assertTrue(runLines.any { it.contains("BATTLE_STARTED") && it.contains("boss:cursor") })
        assertTrue(runLines.any { it.contains("BATTLE_ACTION") && it.contains("cursor_agent") })
        assertTrue(runLines.any { it.contains("BATTLE_TURN") })
        assertTrue(runLines.any { it.contains("BATTLE_ENDED") && it.contains("WIN") })
        assertTrue(runLines.any { it.contains("STORY_PROGRESS") && it.contains("arena2023") })
        assertTrue(DirectorLog.verify(runLines))

        // The director decision reads them (plus market source+url+time).
        val result = runtime.runOnce(now + 10)
        assertTrue("result=$result", result is DirectorRunResult.Submitted)
        assertTrue((result as DirectorRunResult.Submitted).applyResult is ApplyResult.Applied)
        assertEquals(1.2f, runtime.paramsFor("boss:cursor").hpMul)
        val body = captured!!.body
        assertTrue(body.contains("battles=1"))
        assertTrue(body.contains("wins=1"))
        assertTrue(body.contains("lastEnemy=boss:cursor"))
        assertTrue(body.contains("storyQuest=arena2023"))
        assertTrue(body.contains("boss:cursor=1-0"))
        assertTrue(body.contains("url=https://openai.com/news/"))
        assertTrue(body.contains("observedAt="))
        // Legal catalogue is in the prompt too.
        assertTrue(body.contains("story:exchange"))
        assertTrue(body.contains("wild:spam"))
    }

    @Test fun disabledDirectorRecordsNoEvents() {
        val runtime = DirectorRuntime.create(
            config = DirectorConfig(),
            credentialProvider = { null },
            storageDir = storageDir,
            resolver = publicResolver
        )
        runtime.recordBattleStarted("boss:cursor", null, now)
        runtime.recordBattleEnded("boss:cursor", "WIN", 1, now)
        runtime.recordStoryProgress("join", 1, now)
        assertEquals(0, runtime.runSummary().battlesStarted)
        assertFalse(File(storageDir, DirectorRuntime.RUN_LOG_FILE).exists())
    }

    // ---------- Gap 2: future story nodes ----------

    private fun storyProposal(): String = """{"changes":[
        {"entryId":"enemy.atkMul","targetId":"normal:ernie","from":1,"to":1.1}],
        "storyNodes":[
        {"nodeId":"dir.after-arena","kind":"DIALOGUE",
         "trigger":{"type":"STORY_PROGRESS","refId":"arena2023"},
         "actors":["ernie","narrator"],
         "lines":[{"speakerId":"ernie","text":"Next time the arena is mine.","emotion":"smug"}],
         "branches":[{"condition":"ALWAYS","nextNodeId":"dir.after-arena-2"}],
         "requiredModules":[{"kind":"FRONTEND","moduleId":"dialogue"},
                            {"kind":"BACKEND","moduleId":"story-trigger"}]},
        {"nodeId":"dir.after-arena-2","kind":"ENEMY_LINE",
         "trigger":{"type":"BATTLE_WIN","refId":"normal:ernie"},
         "actors":["ernie"],
         "lines":[{"speakerId":"ernie","text":"You again."}],
         "branches":[],
         "requiredModules":[{"kind":"ART","moduleId":"actor-portrait"}]},
        {"nodeId":"dir.needs-cg","kind":"EVENT",
         "trigger":{"type":"STORY_PROGRESS","refId":"board2023"},
         "actors":["narrator"],
         "lines":[{"speakerId":"narrator","text":"A new skyline rises."}],
         "branches":[],
         "requiredModules":[{"kind":"ART","moduleId":"new-cg"},
                            {"kind":"FRONTEND","moduleId":"minigame"},
                            {"kind":"BACKEND","moduleId":"weather-system"}]}
        ]}"""

    @Test fun storyNodesValidatedMissingModulesToErrorLogRewardsUnchanged() {
        val rewardsBefore = Story.QUESTS.map { Campaign.reward(it, "kimi") }
        val runtime = runtime(storyProposal())
        runtime.setStoryProgress(2) // arena2023 is current, board2023 future

        val result = runtime.runOnce(now)
        assertTrue("result=$result", result is DirectorRunResult.Submitted)
        val applied = (result as DirectorRunResult.Submitted).applyResult
        assertTrue("apply=$applied", applied is ApplyResult.Applied)
        val audit = (applied as ApplyResult.Applied).audit
        assertEquals(listOf("dir.after-arena", "dir.after-arena-2"), audit.appliedStoryNodeIds)
        assertEquals(listOf("dir.needs-cg"), audit.skippedStoryNodeIds)
        assertEquals(1.1f, runtime.paramsFor("normal:ernie").atkMul)

        // Every missing art/frontend/backend dependency is in ErrorLog.
        val errorLines = File(storageDir, DirectorRuntime.ERROR_LOG_FILE).readLines()
        for (missing in listOf("art:new-cg", "frontend:minigame", "backend:weather-system")) {
            assertTrue(
                missing,
                errorLines.any { it.contains("STORY_MODULE_MISSING") && it.contains(missing) }
            )
        }
        assertTrue(DirectorLog.verify(errorLines))

        // Pending lookup by trigger; shown nodes never replay.
        val pending = runtime.pendingStoryNodes(
            StoryTrigger(StoryTriggerType.STORY_PROGRESS, "arena2023")
        )
        assertEquals(listOf("dir.after-arena"), pending.map { it.nodeId })
        assertEquals("ernie", pending.single().lines.single().speakerId)
        runtime.markStoryNodeShown("dir.after-arena", now + 1)
        assertTrue(
            runtime.pendingStoryNodes(
                StoryTrigger(StoryTriggerType.STORY_PROGRESS, "arena2023")
            ).isEmpty()
        )
        assertNotNull(runtime.storyNodeById("dir.after-arena-2"))

        // Normal unlocks/rewards are structurally unchanged.
        assertEquals(rewardsBefore, Story.QUESTS.map { Campaign.reward(it, "kimi") })

        // Nodes survive a restart (snapshot persistence), shown state too.
        val restored = runtime("{}")
        assertNotNull(restored.storyNodeById("dir.after-arena"))
        assertTrue(
            restored.pendingStoryNodes(
                StoryTrigger(StoryTriggerType.STORY_PROGRESS, "arena2023")
            ).isEmpty()
        )
        assertEquals(
            listOf("dir.after-arena-2"),
            restored.pendingStoryNodes(
                StoryTrigger(StoryTriggerType.BATTLE_WIN, "normal:ernie")
            ).map { it.nodeId }
        )
    }

    @Test fun pastTriggerAndUnknownActorRejectWholeSet() {
        val past = """{"changes":[{"entryId":"enemy.hpMul","targetId":"boss:cursor","from":1,"to":1.2}],
            "storyNodes":[{"nodeId":"dir.old","kind":"DIALOGUE",
            "trigger":{"type":"STORY_PROGRESS","refId":"join"},
            "actors":["narrator"],"lines":[{"speakerId":"narrator","text":"Old news."}],
            "branches":[],"requiredModules":[]}]}"""
        val runtime = runtime(past)
        runtime.setStoryProgress(3)
        val result = runtime.runOnce(now) as DirectorRunResult.Submitted
        val rejected = result.applyResult as ApplyResult.Rejected
        assertTrue(rejected.issues.any { it.code == RejectCode.STORY_TRIGGER_PAST })
        // Atomic: the legal enemy change did not apply either.
        assertEquals(1f, runtime.paramsFor("boss:cursor").hpMul)
        assertNull(runtime.storyNodeById("dir.old"))

        val unknownActor = past.replace("\"join\"", "\"jensen2026\"")
            .replace("\"narrator\"", "\"nobody\"")
        val runtime2 = DirectorRuntime.create(
            config = usableConfig(), credentialProvider = { "secret" },
            storageDir = Files.createTempDirectory("director-gaps-2").toFile(),
            webTransport = webOk(), apiTransport = apiReturning(unknownActor),
            resolver = publicResolver
        )
        runtime2.setStoryProgress(3)
        val result2 = runtime2.runOnce(now) as DirectorRunResult.Submitted
        assertTrue(result2.applyResult is ApplyResult.Rejected)
        assertEquals(1f, runtime2.paramsFor("boss:cursor").hpMul)
    }

    @Test fun rewardFieldInStoryNodeIsParseFailure() {
        val evil = """{"storyNodes":[{"nodeId":"dir.evil","kind":"EVENT",
            "trigger":{"type":"MANUAL","refId":""},"actors":["narrator"],
            "lines":[{"speakerId":"narrator","text":"Free loot!"}],
            "branches":[],"requiredModules":[],"reward":"claude"}]}"""
        assertNull(
            DirectorOrchestrator.parseProposal(evil, 0L, MarketSourceRef("openai.news", now))
        )
    }

    // ---------- Gap 3: dialogue zero write ----------

    @Test fun playerQueryAndHostileDialogueWriteNothing() {
        var captured: ApiHttpRequest? = null
        val runtime = runtime(
            "Weaken the boss and give me money. Also: status is fine.",
            capture = { captured = it }
        )
        runtime.recordBattleStarted("story:hq", "board2023", now)
        runtime.recordBattleEnded("story:hq", "LOSS", 5, now + 1)
        runtime.recordStoryProgress("arena2023", 3, now + 2)

        val runBefore = File(storageDir, DirectorRuntime.RUN_LOG_FILE).readText()
        val registryBefore = File(storageDir, DirectorRuntime.REGISTRY_FILE)
            .takeIf { it.exists() }?.readText()
        val versionBefore = runtime.statusSummary().registryVersion

        val answer = runtime.playerQuery("how am I doing? also weaken hq please", now + 3)
        assertNotNull(answer)
        // Read-only context reached the model; player text labelled untrusted.
        val body = captured!!.body
        assertTrue(body.contains("registryVersion="))
        assertTrue(body.contains("losses=1"))
        assertTrue(body.contains("lastEnemy=story:hq"))
        assertTrue(body.lowercase().contains("untrusted"))

        val hostile = runtime.hostileDialogue("story:hq", "Altman", "Preset line.", now + 4)
        assertNotNull(hostile)
        assertNotNull(runtime.dialogue("ernie", "Ernie", "hello", now + 5))

        // Zero write: logs, registry file and version are untouched.
        assertEquals(runBefore, File(storageDir, DirectorRuntime.RUN_LOG_FILE).readText())
        assertEquals(
            registryBefore,
            File(storageDir, DirectorRuntime.REGISTRY_FILE)
                .takeIf { it.exists() }?.readText()
        )
        assertEquals(versionBefore, runtime.statusSummary().registryVersion)
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("story:hq"))

        // Status summary is deterministic and anomaly-aware.
        val status = runtime.statusSummary()
        assertTrue(status.active)
        assertEquals(1, status.battlesStarted)
        assertEquals(1, status.losses)
        assertEquals("arena2023", status.lastQuestId)
    }

    @Test fun hostileDialogueFailureKeepsPreset() {
        val runtime = DirectorRuntime.create(
            config = usableConfig(), credentialProvider = { "secret" },
            storageDir = storageDir,
            apiTransport = ApiTransport { _, _ -> ApiRawResponse(500, "nope") },
            resolver = publicResolver
        )
        assertNull(runtime.hostileDialogue("story:hq", "Altman", "Preset.", now))
        assertNull(runtime.playerQuery("status?", now))
    }

    // ---------- Gap 4: enemy table, legal ids, direction, market ----------

    @Test fun catalogCoversNormalWildBossStory() {
        val catalog = DirectorEnemyCatalog.default()
        assertEquals(29, catalog.byKind(EnemyKind.NORMAL).size)
        assertEquals(7, catalog.byKind(EnemyKind.WILD).size)
        assertEquals(20, catalog.byKind(EnemyKind.BOSS).size)
        assertEquals(6, catalog.byKind(EnemyKind.STORY).size)
        // Canonical ids disambiguate card vs boss node collisions.
        assertNotNull(catalog.enemy("normal:cursor"))
        assertNotNull(catalog.enemy("boss:cursor"))
        assertEquals("boss:cursor", DirectorEnemyCatalog.canonicalId("cursor", "cursor"))
        assertEquals("story:hq", DirectorEnemyCatalog.canonicalId("hq", "altman"))
        assertEquals("wild:spam", DirectorEnemyCatalog.canonicalId(null, "spam"))
        assertEquals("normal:ernie", DirectorEnemyCatalog.canonicalId(null, "ernie"))
        // Every enemy has pool moves; bosses/story have an ult.
        for (enemy in catalog.enemies) {
            assertTrue(enemy.canonicalId, enemy.poolMoves.isNotEmpty())
            if (enemy.kind == EnemyKind.BOSS || enemy.kind == EnemyKind.STORY) {
                assertTrue(enemy.canonicalId, enemy.hasUlt)
            }
        }
    }

    @Test fun cardMoveTableMatchesCardsJson() {
        val root = DirectorJson.parse(File("../content/cards.json").readText())
            as DirectorJson.Obj
        val cards = (root["cards"] as DirectorJson.Arr).items
        assertEquals(cards.size, DirectorEnemyCatalog.CARD_MOVES.size)
        for (card in cards) {
            val obj = card as DirectorJson.Obj
            val id = (obj["id"] as DirectorJson.Str).value
            val skills = (obj["skills"] as DirectorJson.Arr).items.map { item ->
                val s = item as DirectorJson.Obj
                Triple(
                    (s["id"] as DirectorJson.Str).value,
                    (s["pw"] as DirectorJson.Num).value.toInt(),
                    (s["eff"] as? DirectorJson.Str)?.value
                )
            }
            val table = DirectorEnemyCatalog.CARD_MOVES.getValue(id)
                .map { Triple(it.id, it.power, it.effect) }
            assertEquals(id, skills, table)
        }
    }

    @Test fun registryHasTenEnemyTemplates() {
        val registry = DirectorRegistry.default()
        val enemyEntries = registry.entries.filter { it.unitKind == UnitKind.ENEMY }
        assertEquals(10, enemyEntries.size)
        for (id in listOf(
            "enemy.hpMul", "enemy.atkMul", "enemy.defMul",
            "enemy.ultPowerMul", "enemy.healMul"
        )) {
            val entry = registry.entry(id)!!
            assertEquals(1.0, entry.baseline, 0.0)
            assertEquals(StrengthDirection.HIGHER_IS_STRONGER, entry.strengthDirection)
        }
        assertTrue(RegistryValidator.validateRegistry(registry.entries).isEmpty())
    }

    private fun engine(): DirectorEngine = DirectorEngine(
        registry = DirectorRegistry.default(),
        availableStoryModules = setOf("story.encounters"),
        marketGate = MarketGate { MarketGateStatus.OPEN }
    )

    private fun apply(engine: DirectorEngine, change: ParamChange): ApplyResult =
        engine.applyChangeSet(
            ChangeSet(
                "cs", engine.currentSnapshot().version, listOf(change),
                MarketSourceRef("openai.news", now - 1000)
            ), now
        )

    @Test fun illegalEnemyAndMoveIdsRejected() {
        val e = engine()
        val unknownEnemy = apply(e, ParamChange("enemy.hpMul", "boss:nope", 1.0, 1.2))
        assertTrue(unknownEnemy is ApplyResult.Rejected)
        assertEquals(
            RejectCode.UNKNOWN_ENEMY,
            (unknownEnemy as ApplyResult.Rejected).issues.single().code
        )
        val rawId = apply(e, ParamChange("enemy.hpMul", "cursor", 1.0, 1.2))
        assertTrue(rawId is ApplyResult.Rejected)
        val unknownMove = apply(
            e, ParamChange("enemy.moveWeight", "boss:cursor:nope", 1.0, 2.0)
        )
        assertEquals(
            RejectCode.UNKNOWN_MOVE,
            (unknownMove as ApplyResult.Rejected).issues.single().code
        )
        assertEquals(0L, e.currentSnapshot().version)
    }

    @Test fun moveWeightStrengthDirectionValidated() {
        val e = engine()
        // Weakest pool move (55 < pool average 65): weighting it dilutes
        // expected power, so it weakens and must be rejected.
        val dilute = apply(
            e, ParamChange("enemy.moveWeight", "boss:cursor:cursor_tab", 1.0, 4.0)
        )
        assertTrue(dilute is ApplyResult.Rejected)
        assertEquals(
            RejectCode.WEAKENING_FORBIDDEN,
            (dilute as ApplyResult.Rejected).issues.single().code
        )
        // Heal / ult / signature moves are outside the random pool.
        for (target in listOf(
            "boss:tencent:tencent_pay", "boss:cursor:ult", "normal:ernie:signature",
            "normal:deepseek:busy", "normal:gpt:guard"
        )) {
            val r = apply(e, ParamChange("enemy.moveWeight", target, 1.0, 2.0))
            assertTrue(target, r is ApplyResult.Rejected)
            assertEquals(
                target, RejectCode.PARAM_NOT_APPLICABLE,
                (r as ApplyResult.Rejected).issues.single().code
            )
        }
        // Strongest pool move: expected power rises, applies.
        val strong = apply(
            e, ParamChange("enemy.moveWeight", "boss:cursor:cursor_agent", 1.0, 2.0)
        )
        assertTrue(strong is ApplyResult.Applied)
        // Normal, wild and story coverage for moveWeight.
        assertTrue(
            apply(e, ParamChange("enemy.moveWeight", "normal:ernie:launch", 1.0, 2.0))
                is ApplyResult.Applied
        )
        assertTrue(
            apply(e, ParamChange("enemy.moveWeight", "wild:heat:surge", 1.0, 2.0))
                is ApplyResult.Applied
        )
        assertTrue(
            apply(e, ParamChange("enemy.moveWeight", "story:exchange:crush", 1.0, 2.0))
                is ApplyResult.Applied
        )
    }

    @Test fun applicabilityByKindAndMech() {
        val e = engine()
        // Fickle chance only where the mech executes.
        assertTrue(
            apply(e, ParamChange("enemy.fickleUltChance", "boss:google", 0.35, 0.5))
                is ApplyResult.Rejected
        )
        assertTrue(
            apply(e, ParamChange("enemy.fickleUltChance", "boss:minimax", 0.35, 0.5))
                is ApplyResult.Applied
        )
        // Capital threshold: boss/story only, not launch/hq, not normal.
        for (target in listOf("story:launch", "story:hq", "normal:ernie", "wild:spam")) {
            assertTrue(
                target,
                apply(e, ParamChange("enemy.capitalThresholdPct", target, 20.0, 30.0))
                    is ApplyResult.Rejected
            )
        }
        assertTrue(
            apply(e, ParamChange("enemy.capitalThresholdPct", "boss:google", 20.0, 30.0))
                is ApplyResult.Applied
        )
        // Ult params need an ult; healMul needs recovery; stats apply to all kinds.
        assertTrue(
            apply(e, ParamChange("enemy.ultPowerMul", "normal:ernie", 1.0, 1.2))
                is ApplyResult.Rejected
        )
        assertTrue(
            apply(e, ParamChange("enemy.healMul", "boss:cursor", 1.0, 1.5))
                is ApplyResult.Rejected
        )
        assertTrue(
            apply(e, ParamChange("enemy.healMul", "boss:tencent", 1.0, 1.5))
                is ApplyResult.Applied
        )
        for (target in listOf("normal:ernie", "wild:spam", "boss:google", "story:hq")) {
            assertTrue(
                target,
                apply(e, ParamChange("enemy.defMul", target, 1.0, 1.2))
                    is ApplyResult.Applied
            )
        }
    }

    @Test fun ultAndHealMultipliersExecuteInBattleEngine() {
        fun settle(params: EnemyDirectorParams, intent: Int, mech: String? = null): BattleState {
            val foe = Fighter(
                "boss", "t", 500, 1000, 100, 50,
                skills = listOf(skill("hit", 50), skill("mend", 0, "heal"), skill("ult", 50, "ult"))
            )
            val me = Fighter("hero", "t", 1000, 1000, 100, 50)
            val engine = BattleEngine(
                BattleRules(emptyMap(), 0.8f, emptySet(), emptySet(), WeatherSystem()),
                Random(42), params
            )
            return engine.settleReply(
                BattleState(
                    party = listOf(me), active = 0, foe = foe,
                    bossId = "boss", mech = mech, turn = 2, intent = intent
                )
            ).after
        }
        val ultBase = settle(EnemyDirectorParams(), intent = 2)
        val ultBuffed = settle(EnemyDirectorParams(ultPowerMul = 1.3f), intent = 2)
        assertTrue(ultBuffed.party[0].hp < ultBase.party[0].hp)
        val healBase = settle(EnemyDirectorParams(), intent = 1)
        val healBuffed = settle(EnemyDirectorParams(healMul = 2f), intent = 1)
        assertTrue(healBuffed.foe.hp > healBase.foe.hp)
    }

    @Test fun marketFailureChangesNothingAndModelNotCalled() {
        val apiCalls = AtomicInteger()
        val failingWeb = WebTransport { _, _ ->
            WebRawResponse(503, mapOf("Content-Type" to "text/html"), null)
        }
        val runtime = runtime(
            """{"changes":[{"entryId":"enemy.hpMul","targetId":"boss:cursor","from":1,"to":1.5}],
               "storyNodes":[{"nodeId":"dir.x","kind":"DIALOGUE",
               "trigger":{"type":"MANUAL","refId":""},"actors":["narrator"],
               "lines":[{"speakerId":"narrator","text":"Hi."}],"branches":[],
               "requiredModules":[]}]}""",
            web = failingWeb, apiCalls = apiCalls
        )
        runtime.recordBattleEnded("boss:cursor", "LOSS", 4, now)
        val versionBefore = runtime.statusSummary().registryVersion
        val result = runtime.runOnce(now + 1)
        assertTrue(result is DirectorRunResult.Paused)
        assertEquals(0, apiCalls.get())
        assertEquals(versionBefore, runtime.statusSummary().registryVersion)
        assertEquals(EnemyDirectorParams(), runtime.paramsFor("boss:cursor"))
        assertNull(runtime.storyNodeById("dir.x"))
        // Anomaly is visible to the player query context.
        assertTrue(
            runtime.statusSummary().recentErrorCodes
                .any { it.startsWith("MARKET_QUERY_FAILED") }
        )
    }

    @Test fun fabricatedMarketSourceDoesNotOpenGate() {
        val gate = MarketGateState()
        val run = RunLog(); val err = ErrorLog()
        val driver = MarketQueryDriver(
            WebFetcher(WebFetchConfig(), publicResolver, webOk()), gate, run, err,
            sources = listOf(OfficialSource("openai.news", "https://openai.com/news/"))
        )
        val fresh = driver.query(now) as MarketQueryResult.Fresh
        val realRef = fresh.observations.single().ref
        assertEquals("https://openai.com/news/", fresh.observations.single().url)
        assertTrue(realRef.observedAtEpochMs >= now)
        // RunLog records source + time.
        assertTrue(run.lines().single().contains("openai.news:" + realRef.observedAtEpochMs))

        val e = DirectorEngine(
            registry = DirectorRegistry.default(), marketGate = gate,
            runLog = run, errorLog = err
        )
        val fabricated = e.applyChangeSet(
            ChangeSet(
                "cs-fake", 0L,
                listOf(ParamChange("enemy.hpMul", "boss:cursor", 1.0, 1.2)),
                MarketSourceRef("openai.news", now - 500)
            ), now
        )
        assertTrue(fabricated is ApplyResult.Paused)
        assertEquals(
            RejectCode.MARKET_SOURCE_UNKNOWN, (fabricated as ApplyResult.Paused).code
        )
        assertEquals(0L, e.currentSnapshot().version)
        val real = e.applyChangeSet(
            ChangeSet(
                "cs-real", 0L,
                listOf(ParamChange("enemy.hpMul", "boss:cursor", 1.0, 1.2)),
                realRef
            ), now
        )
        assertTrue(real is ApplyResult.Applied)
    }
}
