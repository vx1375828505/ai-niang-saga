package com.aitrainer.game

import com.aitrainer.game.world.BossKits
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T62（27 位 AI 娘大招）、T61（60 个老板普通招）、T64（老板战演出事件）映射单元测试。
 */
class EnergyMappingsTest {
    private val vfxRoot = File("../art/vfx")

    private fun loadRealIndex(): EnergyArt.AtlasIndex =
        EnergyArt.loadIndex({ name -> vfxRoot.resolve(name).takeIf { it.exists() }?.readText() })

    @Test fun allTwentySevenAiUltimatesMatchAtlasesAndCards() {
        val index = loadRealIndex()
        assertEquals(27, EnergyMappings.aiUltEntries.size)

        val cards = JsonReader().parse(File("../content/cards.json").readText()).get("cards")
        val cardIds = cards.map { it.getString("id") }.toSet()
        // 27 张新图集卡 + gpt/claude（旧版 energy 图集）覆盖全部 29 张卡
        assertEquals(cardIds, EnergyMappings.aiUltEntries.keys + setOf("gpt", "claude"))

        for ((id, expected) in EnergyMappings.aiUltEntries) {
            assertEquals(id, expected, EnergyMappings.aiUltimate(id, "ult", index))
            assertNull(id, EnergyMappings.aiUltimate(id, "signature", index))
        }
        assertEquals(EnergyArt.Entry("energy", 0, "ult-gpt"), EnergyMappings.aiUltimate("gpt", "ult", index))
        assertEquals(EnergyArt.Entry("energy", 3, "ult-claude"), EnergyMappings.aiUltimate("claude", "ult", index))
        assertNull(EnergyMappings.aiUltimate("nonexistent", "ult", index))
    }

    @Test fun allSixtyBossNormalMovesMatchBossKitsAndAtlases() {
        val index = loadRealIndex()
        val allKitMoves = BossKits.KITS.values.flatMap { it.moves }.map { it.id }.toSet()
        assertEquals(60, allKitMoves.size)
        assertEquals(allKitMoves, EnergyMappings.bossMoveEntries.keys)

        for ((moveId, expected) in EnergyMappings.bossMoveEntries) {
            assertEquals(moveId, expected, EnergyMappings.bossMove(moveId, index))
            assertEquals(moveId, expected, EnergyMappings.bossMove(moveId))
        }
        assertNull(EnergyMappings.bossMove("missing_move", index))
    }

    @Test fun stagingEventsMatchEnergy3AndHandleOptionalEnergy4() {
        val index = loadRealIndex()
        val coreKeys = EnergyMappings.eventEntries.keys - EnergyMappings.optionalEnergy4Keys
        assertEquals(12, coreKeys.size)
        for (key in coreKeys) {
            val expected = EnergyMappings.eventEntries.getValue(key)
            assertEquals(key, expected, EnergyMappings.event(key, index))
        }

        // 二阶段映射：萨姆/黄仁勋/李彦宏专属，其余回退通用爆发
        assertEquals("phase2-altman", EnergyMappings.phase2Entry("hq", index).key)
        assertEquals("phase2-jensen", EnergyMappings.phase2Entry("exchange", index).key)
        assertEquals("phase2-baidu", EnergyMappings.phase2Entry("baidu", index).key)
        assertEquals("phase2-burst", EnergyMappings.phase2Entry("google", index).key)

        // 当 energy4.keys.txt 存在（PR #66 合入后）可精确命中；未合入时安全返回 null
        val withEnergy4 = EnergyArt.buildIndex(
            mapOf("energy4" to "boss-name-sweep\nboss-coin-rain\nteam-levelup\nempty\n")
        )
        assertEquals(EnergyArt.Entry("energy4", 0, "boss-name-sweep"), EnergyMappings.event("boss-name-sweep", withEnergy4))
        assertEquals(EnergyArt.Entry("energy4", 1, "boss-coin-rain"), EnergyMappings.event("boss-coin-rain", withEnergy4))
        assertEquals(EnergyArt.Entry("energy4", 2, "team-levelup"), EnergyMappings.event("team-levelup", withEnergy4))

        val withoutEnergy4 = EnergyArt.buildIndex(emptyMap())
        assertNull(EnergyMappings.event("boss-name-sweep", withoutEnergy4))
        assertNotNull(EnergyMappings.event("boss-name-sweep"))
        assertTrue(EnergyMappings.eventEntries.size == 15)
    }

    @Test fun allSixtyBossNormalMovesResolveAndRenderWithSafeFallback() {
        val index = loadRealIndex()
        for (atlas in EnergyMappings.BOSS_MOVE_ATLASES) {
            assertTrue("missing atlas png: $atlas.png", vfxRoot.resolve("$atlas.png").exists())
        }
        val selfDirectedIds = BossKits.KITS.values
            .flatMap { it.moves }
            .filter { it.pw == 0 }
            .map { it.id }
            .toSet()
        assertEquals(10, selfDirectedIds.size)

        val tokens = mutableSetOf<String>()
        for ((moveId, expected) in EnergyMappings.bossMoveEntries) {
            val resolved = EnergyMappings.bossMove(moveId, index)
            assertEquals(expected, resolved)
            // Never use empty slots 12..15 in energy-boss4
            if (resolved!!.atlas == "energy-boss4") {
                assertTrue("empty energy-boss4 slot used by $moveId", resolved.index in 0..11)
            }
            val expectedToken = EnergyArt.atlasToken(resolved)
            tokens += expectedToken

            val isSelf = moveId in selfDirectedIds
            for (soft in listOf(false, true)) {
                val seen = mutableListOf<String>()
                val probe = object : SpellLayers {
                    override fun show(
                        id: String, u: Float, dy: Float, width: Float, opacity: Float,
                        turn: Float, height: Float, flip: Boolean
                    ) {
                        assertEquals(expectedToken, id)
                        if (isSelf) assertEquals(0f, u, 0f)
                        assertTrue(u in 0f..1f && opacity in 0f..1f)
                        assertTrue(width > 0f && height > 0f && dy.isFinite() && turn.isFinite())
                        if (opacity > 0f) seen += id
                    }
                }
                for (step in 0..100) probe.bossMoveArt(resolved, step / 100f, soft, isSelf)
                assertTrue("no visible frames for $moveId (soft=$soft)", seen.isNotEmpty())
            }
        }
        assertEquals(60, tokens.size)
        assertNull(EnergyMappings.bossMove("", index))
        assertNull(EnergyMappings.bossMove("unknown_boss_move", index))
    }

    @Test fun allTwentyNineCharactersResolveAndRenderThroughMultiAtlasUltimateArt() {
        val index = loadRealIndex()
        for (atlas in listOf(EnergyArt.LEGACY_ATLAS) + EnergyMappings.AI_ATLASES) {
            assertTrue("missing atlas png: $atlas.png", vfxRoot.resolve("$atlas.png").exists())
        }
        // MiMo uses ult-mimo regardless of form/rank; empty slots 11..15 in energy-ai2 stay unused
        assertEquals(EnergyArt.Entry("energy-ai2", 1, "ult-mimo"), EnergyMappings.aiUltimate("mimo", "ult", index))
        // Overlapping IDs stay in AI atlases on player side (not boss energy2/energy3)
        for (overlap in listOf("minimax", "stepfun", "suno", "cohere")) {
            val e = EnergyMappings.aiUltimate(overlap, "ult", index)
            assertNotNull("missing player ult for $overlap", e)
            assertTrue("wrong atlas for player $overlap: ${e!!.atlas}", e.atlas in EnergyMappings.AI_ATLASES)
        }

        val cards = JsonReader().parse(File("../content/cards.json").readText()).get("cards")
        val cardIds = cards.map { it.getString("id") }.toSet()
        assertEquals(29, cardIds.size)

        val renderedTokens = mutableSetOf<String>()
        for (id in cardIds) {
            val entry = EnergyMappings.aiUltimate(id, "ult", index)
            assertNotNull("AI girl ultimate fell back to generic: $id", entry)
            val expectedToken = EnergyArt.atlasToken(entry!!)
            renderedTokens += expectedToken
            for (soft in listOf(false, true)) {
                val seen = mutableListOf<String>()
                val probe = object : SpellLayers {
                    override fun show(
                        key: String, u: Float, dy: Float, width: Float, opacity: Float,
                        turn: Float, height: Float, flip: Boolean
                    ) {
                        assertEquals(expectedToken, key)
                        assertTrue(u in 0f..1f && opacity in 0f..1f)
                        assertTrue(width > 0f && height > 0f && dy.isFinite() && turn.isFinite())
                        if (opacity > 0f) seen += key
                    }
                }
                for (step in 0..100) probe.ultimateArt(entry, step / 100f, soft)
                assertTrue("no visible frames for $id (soft=$soft)", seen.isNotEmpty())
            }
        }
        assertEquals(29, renderedTokens.size)
        assertNull(EnergyMappings.aiUltimate("", "ult", index))
        assertNull(EnergyMappings.aiUltimate("missing_ai_girl", "ult", index))
    }

    @Test fun bossShowEventsResolveEnergy3AndSafelySkipMissingEnergy4() {
        val index = loadRealIndex()
        assertTrue("missing energy3.png", vfxRoot.resolve("energy3.png").exists())

        assertEquals(
            listOf("boss-intro-beam", "boss-intro-ring"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.INTRO, index = index).map { it.key }
        )
        assertEquals(
            listOf("phase2-altman"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.PHASE2, "hq", index).map { it.key }
        )
        assertEquals(
            listOf("phase2-jensen"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.PHASE2, "exchange", index).map { it.key }
        )
        assertEquals(
            listOf("phase2-baidu"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.PHASE2, "baidu", index).map { it.key }
        )
        assertEquals(
            listOf("phase2-burst"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.PHASE2, "google", index).map { it.key }
        )
        assertEquals(
            listOf("boss-defeat-shatter"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.DEFEAT_STORY, index = index).map { it.key }
        )
        assertEquals(
            listOf("boss-defeat-dissolve"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.DEFEAT_COMPANY, index = index).map { it.key }
        )
        assertEquals(
            listOf("recruit-pillar", "recruit-burst"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.RECRUIT, index = index).map { it.key }
        )
        assertEquals(
            listOf("conquer-pillar", "conquer-crown"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.CONQUER, index = index).map { it.key }
        )

        // Optional energy4 events resolve cleanly when energy4.keys.txt is present, else empty safely
        val withoutE4 = EnergyArt.buildIndex(emptyMap())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.NAME_SWEEP, index = withoutE4).isEmpty())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.COIN_RAIN, index = withoutE4).isEmpty())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.TEAM_LEVELUP, index = withoutE4).isEmpty())

        val withE4 = EnergyArt.buildIndex(mapOf("energy4" to "boss-name-sweep\nboss-coin-rain\nteam-levelup\nempty\n"))
        assertEquals(
            listOf("boss-name-sweep"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.NAME_SWEEP, index = withE4).map { it.key }
        )
        assertEquals(
            listOf("boss-coin-rain"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.COIN_RAIN, index = withE4).map { it.key }
        )
        assertEquals(
            listOf("team-levelup"),
            EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.TEAM_LEVELUP, index = withE4).map { it.key }
        )
    }

    @Test fun drawAndDrawParticlesPreserveGenericParticlesWhenKeysExistButPngOrSlotMissing() {
        val index = loadRealIndex()

        // 1. 键表与纹理均存在时：统一接管绘制并抑制通用粒子
        assertTrue(
            SpellStage.resolveActiveEnergyArt(
                enemy = true, actor = "google", skill = "ult", bossNodeId = "google",
                index = index, hasArt = { true }
            ) is SpellStage.ActiveArt.Ultimate
        )
        assertTrue(
            SpellStage.shouldSuppressGenericParticles(
                enemy = true, actor = "google", skill = "ult", bossNodeId = "google",
                index = index, hasArt = { true }
            )
        )
        assertTrue(
            SpellStage.shouldSuppressGenericParticles(
                enemy = false, actor = "kimi", skill = "ult", bossNodeId = null,
                index = index, hasArt = { true }
            )
        )
        assertTrue(
            SpellStage.shouldSuppressGenericParticles(
                enemy = true, actor = "google", skill = "google_rank", bossNodeId = "google",
                index = index, hasArt = { true }
            )
        )

        // 2. 键表存在但 PNG 或槽位缺失（hasArt=false）：统一回退 Generic 且保留通用粒子
        for ((enemy, actor, skill, bossNode) in listOf(
            listOf(true, "google", "ult", "google"),
            listOf(false, "kimi", "ult", null),
            listOf(true, "google", "google_rank", "google")
        )) {
            val resolved = SpellStage.resolveActiveEnergyArt(
                enemy = enemy as Boolean,
                actor = actor as String?,
                skill = skill as String,
                bossNodeId = bossNode as String?,
                index = index,
                hasArt = { false }
            )
            assertEquals(SpellStage.ActiveArt.Generic, resolved)
            assertTrue(
                "Generic particles must be preserved when PNG/slot is missing for $actor/$skill",
                !SpellStage.shouldSuppressGenericParticles(
                    enemy = enemy,
                    actor = actor,
                    skill = skill,
                    bossNodeId = bossNode,
                    index = index,
                    hasArt = { false }
                )
            )
        }
    }

    @Test fun bossShowControllerAndCallChainVerifyFireOnceSkipCleanupAndMotionModes() {
        val controller = BossShowController()

        assertTrue(!BossShowController.isBossDown(true, null))
        assertTrue(!BossShowController.isBossDown(false, "meta"))
        assertTrue(BossShowController.isBossDown(true, "meta"))
        assertTrue(!controller.shouldDraw(false, false, 0))
        controller.trigger(EnergyMappings.BossShowKind.DEFEAT_COMPANY, 196f, 328f, 112f,
            soft = true, bossNodeId = "meta")
        assertTrue(controller.shouldDraw(false, false, 0))
        assertEquals("meta", controller.active?.bossNodeId)
        val kind = ResultBanner.Kind.RECRUIT
        assertEquals(0f, ResultBannerShow.alphaAt(kind, .5f, false, false), 0f)
        assertTrue(ResultBannerShow.alphaAt(kind, .5f, true, true) < ResultBannerShow.alphaAt(kind, .5f, true, false))
        assertTrue(ResultBannerShow.scaleFactor(true) < ResultBannerShow.scaleFactor(false))
        assertNotNull(controller.active)
        assertEquals(EnergyMappings.BossShowKind.DEFEAT_COMPANY, controller.active!!.kind)
        assertTrue(controller.active!!.soft)
        assertNotNull(controller.active!!.progress())
        // 再次触发同一类型不会覆盖或重复触发
        assertTrue(!controller.trigger(EnergyMappings.BossShowKind.DEFEAT_COMPANY, 196f, 328f, 112f, soft = false))

        // 2. 点击跳过立刻停止且同场不复发；clear() 后下场可重新触发
        controller.skip()
        assertNull(controller.active)
        assertTrue(controller.hasFired(EnergyMappings.BossShowKind.DEFEAT_COMPANY))
        assertTrue(!controller.trigger(EnergyMappings.BossShowKind.DEFEAT_COMPANY, 196f, 328f, 112f, soft = false))
        controller.clear()
        assertTrue(!controller.hasFired(EnergyMappings.BossShowKind.DEFEAT_COMPANY))

        // 3. INTRO / PHASE2：正常播完自动结束；关闭动效（motion=false）不播动画
        assertTrue(controller.trigger(EnergyMappings.BossShowKind.INTRO, 196f, 328f, 116f, soft = false, motion = true))
        controller.tick(0.5f)
        assertNotNull(controller.active?.progress())
        controller.tick(0.6f)
        assertNull(controller.active)

        assertTrue(!controller.trigger(EnergyMappings.BossShowKind.PHASE2, 196f, 328f, 116f, soft = false, motion = false, bossNodeId = "hq"))
        assertNull(controller.active)
        assertTrue(controller.hasFired(EnergyMappings.BossShowKind.PHASE2))

        // 4. ResultBanner 结算收服/占领时序：仅在 (0, 1.15s) 播一次，关闭动效返回 null
        assertNotNull(ResultBannerShow.progressAt(ResultBanner.Kind.RECRUIT, 0.35f, motion = true))
        assertNotNull(ResultBannerShow.progressAt(ResultBanner.Kind.CONQUER, 0.55f, motion = true))
        assertNull(ResultBannerShow.progressAt(ResultBanner.Kind.RECRUIT, 1.20f, motion = true))
        assertNull(ResultBannerShow.progressAt(ResultBanner.Kind.CONQUER, 0.35f, motion = false))
        assertNull(ResultBannerShow.progressAt(ResultBanner.Kind.VICTORY, 0.35f, motion = true))
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Test fun optionalEnergy4KeysAndThreeEventTriggersBehaveSafely() {
        val index = loadRealIndex()
        val expectedEnergy4Sha = "5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045"

        // 1. 键表规范化：16 行，energy4 前三格命中、其余为 null；归档原图 SHA256 实盘核对
        assertEquals(16, index.pages["energy-ai1"]?.size)
        assertEquals(16, index.pages["energy-ai2"]?.size)
        assertEquals(16, index.pages["energy-boss4"]?.size)
        assertEquals(16, index.pages["energy4"]?.size)
        assertEquals("boss-name-sweep", index.pages["energy4"]?.get(0))
        assertEquals("boss-coin-rain", index.pages["energy4"]?.get(1))
        assertEquals("team-levelup", index.pages["energy4"]?.get(2))
        assertTrue((3..15).all { index.pages["energy4"]?.get(it) == null })

        val archivedEnergy4 = File("../人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png")
        assertTrue("missing archived energy4.png", archivedEnergy4.exists())
        assertEquals(expectedEnergy4Sha, sha256Hex(archivedEnergy4))

        val runtimeEnergy4 = vfxRoot.resolve("energy4.png")
        assertTrue("missing runtime art/vfx/energy4.png", runtimeEnergy4.exists())
        assertEquals(expectedEnergy4Sha, sha256Hex(runtimeEnergy4))
        val manifest = File("../art/images.sha256").readLines()
        assertTrue(
            "art/images.sha256 missing energy4.png entry",
            manifest.any { it.trim() == "$expectedEnergy4Sha  art/vfx/energy4.png" }
        )

        // 缺图 / 缺键表兜底：不抛异常、不返回无效条目
        val emptyIndex = EnergyArt.buildIndex(emptyMap())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.NAME_SWEEP, index = emptyIndex).isEmpty())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.COIN_RAIN, index = emptyIndex).isEmpty())
        assertTrue(EnergyMappings.bossShowEntries(EnergyMappings.BossShowKind.TEAM_LEVELUP, index = emptyIndex).isEmpty())

        // 2. NAME_SWEEP 独立轻叠层：仅真 Boss 调度、不覆盖 INTRO、关闭动效抑制、跳过/退场清理
        val ctrl = BossShowController()
        assertTrue(!ctrl.scheduleNameSweep(null, 135f, 360f, 80f, soft = false, motion = true))
        assertNull(ctrl.sweepActive)
        assertTrue(ctrl.trigger(EnergyMappings.BossShowKind.INTRO, 196f, 328f, 116f, soft = false, motion = true, bossNodeId = "meta"))
        assertTrue(ctrl.scheduleNameSweep("meta", 135f, 360f, 80f, soft = false, motion = true, delay = 0.25f))
        assertEquals(EnergyMappings.BossShowKind.INTRO, ctrl.active?.kind)
        assertEquals(EnergyMappings.BossShowKind.NAME_SWEEP, ctrl.sweepActive?.kind)
        // 延迟期 progress 为 null，不抢开场
        assertNull(ctrl.sweepActive?.progress())
        ctrl.tick(0.30f)
        assertNotNull(ctrl.sweepActive?.progress())
        assertTrue(ctrl.shouldDraw(false, false, 0))
        ctrl.skip()
        assertNull(ctrl.active)
        assertNull(ctrl.sweepActive)
        assertTrue(ctrl.hasFired(EnergyMappings.BossShowKind.NAME_SWEEP))
        ctrl.clear()
        assertTrue(!ctrl.hasFired(EnergyMappings.BossShowKind.NAME_SWEEP))
        assertTrue(!ctrl.scheduleNameSweep("meta", 135f, 360f, 80f, soft = false, motion = false))
        assertNull(ctrl.sweepActive)

        // 3. COIN_RAIN（有奖/无奖）与结算附加演出：无金币奖励时严禁触发；失败结算永不触发；关闭动效为 0
        assertTrue(ResultBannerShow.extraEventsFor(ResultBanner.Kind.DEFEAT, true, true).isEmpty())
        assertTrue(ResultBannerShow.extraEventsFor(ResultBanner.Kind.VICTORY, false, false).isEmpty())
        assertTrue(ResultBannerShow.extraEventsFor(ResultBanner.Kind.CONQUER, false, false).isEmpty())
        assertEquals(
            listOf(EnergyMappings.BossShowKind.COIN_RAIN),
            ResultBannerShow.extraEventsFor(ResultBanner.Kind.VICTORY, true, false)
        )
        assertEquals(
            listOf(EnergyMappings.BossShowKind.COIN_RAIN, EnergyMappings.BossShowKind.TEAM_LEVELUP),
            ResultBannerShow.extraEventsFor(ResultBanner.Kind.CONQUER, true, true)
        )
        assertEquals(0f, ResultBannerShow.extraAlphaAt(0.4f, motion = false, soft = false), 0f)
        assertTrue(ResultBannerShow.extraAlphaAt(0.4f, motion = true, soft = true) < ResultBannerShow.extraAlphaAt(0.4f, motion = true, soft = false))

        // 4. TEAM_LEVELUP 真实升档链（completeQuest 改变 teamLv）：未升级/降级/关闭动效均不触发；真实升档单次播完清零
        val lvShow = TeamLevelUpShow()
        assertTrue(!lvShow.onLevelChanged(prevLv = 5, newLv = 5, motion = true, soft = false))
        assertTrue(!lvShow.onLevelChanged(prevLv = 5, newLv = 4, motion = true, soft = false))
        assertNull(lvShow.active)
        assertTrue(!lvShow.onLevelChanged(prevLv = 5, newLv = 6, motion = false, soft = false))
        assertNull(lvShow.active)
        assertEquals(0f, lvShow.alpha(), 0f)

        assertTrue(lvShow.onLevelChanged(prevLv = 5, newLv = 6, motion = true, soft = false))
        assertNotNull(lvShow.active)
        assertEquals(5, lvShow.active!!.fromLv)
        assertEquals(6, lvShow.active!!.toLv)
        lvShow.tick(0.45f)
        val normalAlpha = lvShow.alpha()
        assertNotNull(lvShow.progress())
        assertTrue(normalAlpha > 0f)
        lvShow.tick(0.80f)
        assertNull(lvShow.active)
        assertEquals(0f, lvShow.alpha(), 0f)

        assertTrue(lvShow.onLevelChanged(prevLv = 6, newLv = 7, motion = true, soft = true))
        lvShow.tick(0.45f)
        assertTrue(lvShow.alpha() in 0.001f..normalAlpha)
        lvShow.clear()
        assertNull(lvShow.active)
    }

    @Test fun mainlineLevelUpWiringTriggersOnlyOnRealQuestLevelUp() {
        val game = File("src/main/kotlin/com/aitrainer/game/AiTrainerGame.kt").readText()
        val completeQuest = game.substringAfter("private fun completeQuest()").substringBefore("private fun addPartner")
        assertTrue(completeQuest.contains("val prevTeamLv = teamLv"))
        assertTrue(completeQuest.contains("teamLv += Story.LV_PER_QUEST"))
        assertTrue(completeQuest.indexOf("val prevTeamLv = teamLv") < completeQuest.indexOf("teamLv += Story.LV_PER_QUEST"))
        assertTrue(completeQuest.contains("resultBanner.triggerTeamLevelUp(prevTeamLv, teamLv, motion = motion, soft = soft)"))
        assertTrue(!completeQuest.contains("hasCoinReward"))

        val storyWin = game.substringAfter("private fun storyWin(target: Mon)").substringBefore("private fun storyLose")
        assertTrue("ordinary victory must not trigger team level-up", !storyWin.contains("triggerTeamLevelUp"))

        val renderFrame = game.substringAfter("internal fun renderFrame(dt: Float)").substringBefore("private var archivePick")
        assertTrue(renderFrame.contains("resultBanner.tickAndDrawTeamLevelUp(dt, VW, VH, batch)"))
        assertTrue(renderFrame.indexOf("drawButtons()") < renderFrame.indexOf("tickAndDrawTeamLevelUp"))

        val loadProgress = game.substringAfter("private fun loadProgress()").substringBefore("private fun saveToFile")
        val applySave = game.substringAfter("private fun applySave(d: SaveFile.Data)").substringBefore("private fun rebuildButtons")
        val finishCreate = game.substringAfter("private fun finishCreate()").substringBefore("private fun curQuest")
        val pause = game.substringAfter("override fun pause()").substringBefore("override fun resize")
        assertTrue(loadProgress.contains("resultBanner.clearTeamLevelUp()"))
        assertTrue(applySave.contains("resultBanner.clearTeamLevelUp()"))
        assertTrue(finishCreate.contains("resultBanner.clearTeamLevelUp()"))
        assertTrue(pause.contains("resultBanner.clearTeamLevelUp()"))

        val motionToggle = game.substringAfter("action(139,68,113,31,t(\"prefs.motion\")").substringBefore("action(")
        assertTrue(motionToggle.contains("if (!motion)"))
        assertTrue(motionToggle.contains("resultBanner.clearTeamLevelUp()"))

        val drawCall = game.substringAfter("resultBanner.draw(").substringBefore("return")
        assertTrue(drawCall.contains("hasCoinReward = false"))
        assertTrue(drawCall.contains("teamLeveledUp = false"))
        assertTrue(!game.contains("hasCoinReward = true"))

        val banner = File("src/main/kotlin/com/aitrainer/game/ResultBanner.kt").readText()
        val tickDraw = banner.substringAfter("fun tickAndDrawTeamLevelUp").substringBefore("override fun dispose")
        assertTrue(tickDraw.contains("if (fade <= 0.01f || !ensureEnergy4()) return"))
        assertTrue(tickDraw.contains("batch.begin()"))
        assertTrue(tickDraw.contains("batch.end()"))
        assertTrue(banner.contains("teamLevelUpShow.clear()"))

        val lvShow = TeamLevelUpShow()
        assertTrue(!lvShow.onLevelChanged(prevLv = 8, newLv = 8, motion = true, soft = false))
        assertTrue(lvShow.onLevelChanged(prevLv = 8, newLv = 10, motion = true, soft = true))
        assertTrue(!lvShow.onLevelChanged(prevLv = 10, newLv = 10, motion = true, soft = true))
        lvShow.clear()
        assertNull(lvShow.active)
        assertTrue(!lvShow.onLevelChanged(prevLv = 10, newLv = 12, motion = false, soft = false))
        assertNull(lvShow.active)
    }
}
