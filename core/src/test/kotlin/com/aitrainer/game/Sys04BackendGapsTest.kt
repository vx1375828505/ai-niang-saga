package com.aitrainer.game

import com.aitrainer.game.director.ApiRawResponse
import com.aitrainer.game.director.ApiTransport
import com.aitrainer.game.director.ApplyResult
import com.aitrainer.game.director.DirectorConfig
import com.aitrainer.game.director.DirectorRunResult
import com.aitrainer.game.director.DirectorRuntime
import com.aitrainer.game.director.DirectorStoryModules
import com.aitrainer.game.director.HostResolver
import com.aitrainer.game.director.RejectCode
import com.aitrainer.game.director.StoryTrigger
import com.aitrainer.game.director.StoryTriggerType
import com.aitrainer.game.director.WebRawResponse
import com.aitrainer.game.director.WebTransport
import com.aitrainer.game.world.AiBosses
import com.aitrainer.game.world.BossGates
import com.aitrainer.game.world.Economy
import com.aitrainer.game.world.Hd2dSceneRules
import com.aitrainer.game.world.WorldState
import com.aitrainer.game.world.WorldTree
import java.io.ByteArrayInputStream
import java.net.InetAddress
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * AI娘-SYS-04 后端缺口修复回归单测：
 * 1. SaveFile .md 导出/导入 zoneSpawns 冷却字段及老存档兼容
 * 2. AI 导演 ENTER_AREA 覆盖 WorldTree 普通地图与未知地图拒绝
 * 3. 26 老板门票、20% 重刷及连输叠层（0..5）一致性
 * 4. HD-2D 画质档位与性能采样器接口契约
 */
class Sys04BackendGapsTest {

    private val publicResolver = HostResolver {
        listOf(InetAddress.getByAddress(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34)))
    }

    private fun usableConfig() = DirectorConfig(
        enabled = true,
        apiBaseUrl = "https://api.example.com/v1",
        model = "m",
        credentialRef = "k",
        maxRequestsPerRun = 1,
        maxTokensPerRun = 4000,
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

    private fun createRuntime(proposalJson: String): DirectorRuntime {
        val dir = Files.createTempDirectory("sys04-director-test").toFile()
        dir.deleteOnExit()
        val body = """{"choices":[{"message":{"content":${jsonString(proposalJson)}}}]}"""
        return DirectorRuntime.create(
            config = usableConfig(),
            credentialProvider = { "secret" },
            storageDir = dir,
            webTransport = WebTransport { _, _ ->
                WebRawResponse(
                    200,
                    mapOf("Content-Type" to "text/html"),
                    ByteArrayInputStream("<html><body>Official release note</body></html>".toByteArray())
                )
            },
            apiTransport = ApiTransport { _, _ -> ApiRawResponse(200, body) },
            resolver = publicResolver
        )
    }

    private fun sampleSave(zoneSpawns: String = ""): SaveFile.Data = SaveFile.Data(
        playerName = "Tester",
        playerId = "PABCDEFGH",
        saveCode = "ABCD-EFGH",
        savedAt = "2026-12-30 12:00:00",
        version = "1.7.0",
        episode = 2,
        totalSpend = 500,
        fraction = 0L,
        ledger = "",
        field = "",
        hairStyle = 0,
        hairColor = 0,
        clothColor = 1,
        px = 10,
        py = 12,
        party = listOf(SaveFile.Member("kimi", 8, 220, 220, 80, 50)),
        activeIdx = 0,
        freeBalls = 0,
        maxBalls = 0,
        story = SaveFile.StoryState(2, 8, "kimi", 3),
        world = "",
        weather = "",
        zoneSpawns = zoneSpawns
    )

    @Test
    fun saveFileRoundTripsZoneSpawnsAndKeepsLegacyCompatibility() {
        val expectedSpawns = mapOf("plaza_wild_0" to 24, "valley_elite_1" to 120)
        val encoded = ProgressCodec.encodeSpawns(expectedSpawns)
        val md = SaveFile.toMarkdown(sampleSave(zoneSpawns = encoded), "Kimi Lv8", "Era 1")
        assertTrue(md.contains("\"zoneSpawns\""))

        val parsed = SaveFile.parse(md)
        assertTrue("Expected Ok save parse", parsed is SaveFile.Result.Ok)
        val restored = ProgressCodec.decodeSpawns((parsed as SaveFile.Result.Ok).data.zoneSpawns)
        assertEquals(expectedSpawns, restored)

        // Legacy .md save without zoneSpawns must still parse cleanly.
        val legacyMd = SaveFile.toMarkdown(sampleSave(zoneSpawns = ""), "Kimi Lv8", "Era 1")
        assertFalse(legacyMd.contains("\"zoneSpawns\""))
        val legacyParsed = SaveFile.parse(legacyMd)
        assertTrue("Expected legacy Ok parse", legacyParsed is SaveFile.Result.Ok)
        val legacySpawns = ProgressCodec.decodeSpawns((legacyParsed as SaveFile.Result.Ok).data.zoneSpawns)
        assertTrue(legacySpawns.isEmpty())
    }

    @Test
    fun directorEnterAreaSupportsWorldTreeMapsAndRejectsUnknownArea() {
        assertTrue("backend:enter-area-trigger" in DirectorStoryModules.AVAILABLE)

        val validProposal = """
            {
              "changes": [],
              "storyNodes": [
                {
                  "nodeId": "dir.sys04-plaza-enter",
                  "kind": "DIALOGUE",
                  "trigger": { "type": "ENTER_AREA", "refId": "plaza" },
                  "actors": ["narrator"],
                  "lines": [{ "speakerId": "narrator", "text": "Plaza market buzzes." }],
                  "branches": [],
                  "requiredModules": [
                    { "kind": "FRONTEND", "moduleId": "dialogue" },
                    { "kind": "BACKEND", "moduleId": "enter-area-trigger" }
                  ]
                }
              ]
            }
        """.trimIndent()
        val rt = createRuntime(validProposal)
        val run = rt.runOnce(5_000_000L) as DirectorRunResult.Submitted
        assertTrue("WorldTree map plaza must be accepted", run.applyResult is ApplyResult.Applied)

        val pendingPlaza = rt.pendingStoryNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, "plaza"))
        assertEquals(listOf("dir.sys04-plaza-enter"), pendingPlaza.map { it.nodeId })
        assertTrue(rt.pendingStoryNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, "studio")).isEmpty())

        rt.markStoryNodeShown("dir.sys04-plaza-enter", 5_000_100L)
        assertTrue(rt.pendingStoryNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, "plaza")).isEmpty())

        // Unknown area must still be hard-rejected.
        val badAreaProposal = validProposal
            .replace("dir.sys04-plaza-enter", "dir.sys04-bad-area")
            .replace("\"plaza\"", "\"nonexistent_map_xyz\"")
        val badRt = createRuntime(badAreaProposal)
        val badRun = badRt.runOnce(5_000_200L) as DirectorRunResult.Submitted
        assertTrue(badRun.applyResult is ApplyResult.Rejected)
        val rejected = badRun.applyResult as ApplyResult.Rejected
        assertTrue(rejected.issues.any { it.code == RejectCode.STORY_NODE_INVALID })
    }

    @Test
    fun all26BossesTicketReplayAndLossStreakAreConsistent() {
        assertEquals(26, AiBosses.ALL.size)
        val baseWorld = WorldState()

        for (boss in AiBosses.ALL) {
            assertTrue("Boss node must exist in WorldTree: ${boss.nodeId}", WorldTree.has(boss.nodeId))
            if (boss.nodeId == "launch") {
                assertEquals(0L, boss.thresholdNano)
            } else {
                assertTrue("Boss threshold must be positive: ${boss.nodeId}", boss.thresholdNano > 0L)
            }

            val firstTicket = Economy.ticketNano(boss.nodeId, baseWorld, false)
            assertEquals(boss.thresholdNano, firstTicket)

            val clearedWorld = baseWorld.copy(beaten = setOf(boss.nodeId))
            val replayTicket = Economy.ticketNano(boss.nodeId, clearedWorld, true)
            assertEquals(boss.thresholdNano * Economy.REPLAY_TICKET_PCT / 100L, replayTicket)

            // Loss streak stacks 0..5 (+10% per loss, capped at 5).
            var w = baseWorld
            for (step in 1..6) {
                w = w.loseBoss(boss.nodeId)
                assertEquals(minOf(step, 5), w.bossLosses[boss.nodeId])
            }
        }

        // Story BossGates must match AiBosses definitions and Economy tickets.
        assertEquals(6, BossGates.TABLE.size)
        for (gate in BossGates.TABLE) {
            val boss = AiBosses.of(gate.nodeId)
            assertTrue("BossGates node must exist in AiBosses: ${gate.nodeId}", boss != null)
            assertEquals(boss!!.thresholdUsd, gate.thresholdUsd)
            assertEquals(boss.stars, gate.stars)

            val firstCheck = BossGates.check(gate.nodeId, Story.QUESTS.size, gate.thresholdNano, baseWorld)!!
            assertEquals(Economy.ticketNano(gate.nodeId, baseWorld, true), firstCheck.thresholdNano)
        }
    }

    @Test
    fun hd2dQualityTiersAndPerfSamplerContract() {
        assertEquals(
            listOf(Hd2dSceneRules.QualityTier.LOW, Hd2dSceneRules.QualityTier.MID, Hd2dSceneRules.QualityTier.HIGH),
            Hd2dSceneRules.QualityTier.entries
        )
        val sampler = Hd2dSceneRules.FramePerfSampler(16)
        sampler.record(0.016f)
        sampler.record(0.020f)
        val snap = sampler.snapshot()
        assertTrue(snap.toString().isNotBlank())
    }
}
