package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Story
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.battle.Outcome
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T31 / T32 老板系统后端回归测试。
 * 覆盖：门票与入场边界、全队阵亡判定、老板满血进场重置、
 * 失败强化上限、胜利重置与归属、老存档与异常字段兼容。
 * 注：离场全队回血逻辑位于 AiTrainerGame.storyWin / storyLose（LibGDX 主类），
 * 无法在纯 :core:test 中直接实例化，已在测试注释与评审报告中单独说明。
 */
class BossRegressionTest {
    private val rules = BattleRules(emptyMap(), 0.8f, emptySet(), Story.ACCUSED)
    private val strongHit = Skill("hit", "重击", 900, 0, 1f, null, null, "")

    // ---------- 1. 门票与入场边界 ----------

    @Test fun ticketAndEntryBoundaries() {
        val hq = AiBosses.of("hq")!!
        val idx = hq.storyUnlock
        val ticket = hq.thresholdNano
        val base = WorldState()

        // 余额 = 门票 - 1：禁止入场，状态与缺口精确
        val shortCheck = AiBosses.check("hq", idx, ticket - 1L, base)!!
        assertEquals(AiBosses.Status.NEED_MONEY, shortCheck.status)
        assertFalse(shortCheck.canChallenge)
        assertEquals(ticket, shortCheck.ticketNano)
        assertEquals(1L, shortCheck.gapNano)
        assertNull(Economy.enterBoss("hq", idx, ticket - 1L, base))

        // 余额 = 门票：允许入场，扣全额后余额归 0
        val exactCheck = AiBosses.check("hq", idx, ticket, base)!!
        assertEquals(AiBosses.Status.READY, exactCheck.status)
        assertTrue(exactCheck.canChallenge)
        assertEquals(0L, exactCheck.gapNano)
        val entered = Economy.enterBoss("hq", idx, ticket, base)
        assertNotNull(entered)
        assertEquals(ticket, entered!!.paidNano)
        assertEquals(0L, Economy.balance(ticket, entered))

        // 主线未到：即使有钱且有免票券也不能入场，且不消耗免票券
        val withPass = base.copy(passes = setOf("hq"))
        val locked = AiBosses.check("hq", idx - 1, ticket * 2, withPass)!!
        assertEquals(AiBosses.Status.STORY_LOCKED, locked.status)
        assertFalse(locked.canChallenge)
        assertNull(Economy.enterBoss("hq", idx - 1, ticket * 2, withPass))
        assertTrue("hq" in withPass.passes)

        // 新手战免票
        val launch = AiBosses.of("launch")!!
        assertEquals(0L, launch.ticketRealUsd)
        assertEquals(0L, launch.thresholdNano)
        val launchEntered = Economy.enterBoss("launch", launch.storyUnlock, 0L, base)
        assertNotNull(launchEntered)
        assertEquals(0L, launchEntered!!.paidNano)

        // 单次免票券：首次入场免扣并消耗，再次入场恢复全价
        val passEntered = Economy.enterBoss("hq", idx, 0L, withPass)
        assertNotNull(passEntered)
        assertEquals(0L, passEntered!!.paidNano)
        assertFalse("hq" in passEntered.passes)
        assertNull(Economy.enterBoss("hq", idx, 0L, passEntered))

        // 已击败重刷：门票 20%，且优先于残留的免票券
        val replayTicket = ticket * Economy.REPLAY_TICKET_PCT / 100
        val beatenWithPass = base.beatBoss("hq").copy(passes = setOf("hq"))
        assertEquals(replayTicket, Economy.ticketNano("hq", beatenWithPass, beaten = true))
        assertNull(Economy.enterBoss("hq", idx, replayTicket - 1L, beatenWithPass))
        val replayEntered = Economy.enterBoss("hq", idx, replayTicket, beatenWithPass)
        assertNotNull(replayEntered)
        assertEquals(replayTicket, replayEntered!!.paidNano)
        assertFalse("hq" in replayEntered.passes)
    }

    @Test fun negativeOrUnknownEntryIsRejected() {
        val w = WorldState()
        assertNull(Economy.pay(1000L, w, -1L))
        assertNull(Economy.enterBoss("unknown_boss", 5, Long.MAX_VALUE / 4, w))
        assertNull(AiBosses.check("unknown_boss", 5, 0L, w))
    }

    // ---------- 2. 只有全队阵亡才判负 ----------

    @Test fun defeatTriggeredOnlyWhenWholePartyWipes() {
        val engine = BattleEngine(rules, Random(42))
        val boss = Fighter("altman", "代码", 9999, 9999, 500, 100, skills = listOf(strongHit))

        // 双人队：前排被打到 0 HP，但后排仍存活 -> CONTINUE
        val twoUnitState = BattleState(
            party = listOf(
                Fighter("doubao", "多模态", 10, 100, 50, 10),
                Fighter("kimi", "文本", 100, 100, 50, 10)
            ),
            active = 0,
            foe = boss,
            bossId = "hq",
            intent = 0,
            bossHit = 200,
            bossAtk0 = 500
        )
        val firstDown = engine.settleReply(twoUnitState)
        assertEquals(0, firstDown.after.party[0].hp)
        assertTrue(firstDown.after.party[1].hp > 0)
        assertEquals(Outcome.CONTINUE, firstDown.result.outcome)

        // 最后一名存活成员被打到 0 HP -> PARTY_WIPE
        val lastUnitState = twoUnitState.copy(
            party = listOf(
                Fighter("doubao", "多模态", 0, 100, 50, 10),
                Fighter("kimi", "文本", 10, 100, 50, 10)
            ),
            active = 1
        )
        val wipe = engine.settleReply(lastUnitState)
        assertEquals(0, wipe.after.party[0].hp)
        assertEquals(0, wipe.after.party[1].hp)
        assertEquals(Outcome.PARTY_WIPE, wipe.result.outcome)
    }

    // ---------- 3. 每次进场老板满血重置 ----------

    @Test fun bossAlwaysSpawnsAtFullHpOnEntry() {
        val w = WorldState().loseBoss("hq").loseBoss("hq")
        val damagedBase = Fighter("altman", "代码", 1, 1000, 120, 80, skills = listOf(strongHit))
        val first = AiBosses.fighter(damagedBase, "hq", w)
        val second = AiBosses.fighter(first.copy(hp = 1), "hq", w)
        assertEquals(first.hpMax, first.hp)
        assertEquals(second.hpMax, second.hp)
    }

    // ---------- 4. 失败强化上限 ----------

    @Test fun lossStacksCapAtFiveAndScaleStats() {
        var w = WorldState()
        assertEquals(0, w.losses("hq"))
        assertEquals(w, w.loseBoss("unknown_boss"))

        val baseTune = AiBosses.tuneFor("hq", w)!!
        val baseHit = AiBosses.hitPct("hq", w)
        assertTrue(baseHit > 0)

        for (i in 1..AiBosses.MAX_LOSS_STACKS) {
            w = w.loseBoss("hq")
            assertEquals(i, w.losses("hq"))
        }
        // 第 6 次、第 10 次失败仍封顶 5 层（+50%）
        repeat(5) { w = w.loseBoss("hq") }
        assertEquals(AiBosses.MAX_LOSS_STACKS, w.losses("hq"))

        val cappedTune = AiBosses.tuneFor("hq", w)!!
        val maxMul = 1f + AiBosses.LOSS_STEP * AiBosses.MAX_LOSS_STACKS
        assertEquals(baseTune.hpMul * maxMul, cappedTune.hpMul, 0.001f)
        assertEquals(baseTune.atkMul * maxMul, cappedTune.atkMul, 0.001f)
        assertEquals(Math.round(baseHit * maxMul), AiBosses.hitPct("hq", w))
    }

    // ---------- 5. 胜利重置与归属 ----------

    @Test fun victoryResetsLossesAndGrantsOwnership() {
        var w = WorldState()
        repeat(4) { w = w.loseBoss("hq") }
        assertEquals(4, w.losses("hq"))

        // 未知节点不改状态
        assertEquals(w, w.beatBoss("unknown_boss"))

        // 击败萨姆·奥特曼（hq）：清零连输、记入 beaten、排行榜归玩家、自身不进 captured
        val afterHq = w.beatBoss("hq")
        assertEquals(0, afterHq.losses("hq"))
        assertTrue("hq" in afterHq.beaten)
        assertFalse("hq" in afterHq.captured)
        assertTrue(AiBosses.capitalOn(afterHq))

        val hqRow = AiBosses.leaderboard(0, 0L, afterHq).first { it.boss.nodeId == "hq" }
        assertTrue(hqRow.playerHolds)
        assertFalse(hqRow.capturedCap)
        assertEquals(BossGates.Status.CLEARED, BossGates.check("hq", 0, 0L, afterHq)!!.status)

        // 首胜开启市值觉醒，再战才计入市值。之后重复获胜不能重复入账。
        val replay = afterHq.beatBoss("hq")
        assertEquals(afterHq.captured + "hq", replay.captured)
        assertEquals(afterHq.beaten, replay.beaten)
        assertEquals(replay, replay.beatBoss("hq"))

        // 开启市值觉醒后击败公司老板：清零连输、记入 captured、排行榜双标记为真
        val afterGoogle = afterHq.loseBoss("google").loseBoss("google").beatBoss("google")
        assertEquals(0, afterGoogle.losses("google"))
        assertTrue("google" in afterGoogle.beaten)
        assertTrue("google" in afterGoogle.captured)
        val googleRow = AiBosses.leaderboard(5, 0L, afterGoogle).first { it.boss.nodeId == "google" }
        assertTrue(googleRow.playerHolds)
        assertTrue(googleRow.capturedCap)
    }

    // ---------- 6. 老存档与异常字段兼容 ----------

    @Test fun legacyAndCorruptSaveFieldsDecodeSafely() {
        val currentQuestIdx = 2
        val expectedPass = BossGates.TABLE
            .filter { BossGates.questIndex(it.questId) == currentQuestIdx }
            .map { it.nodeId }
            .toSet()

        // 空串 / 乱码 / 旧版本号（v0）：均按 migrate 兜底，且给当前主线老板发放免票券
        for (raw in listOf(null, "", "corrupt_text", "v0|map=hq")) {
            val migrated = WorldState.decode(raw, currentQuestIdx)
            assertEquals("raw=$raw", expectedPass, migrated.passes)
            assertEquals("raw=$raw", 0L, migrated.paidNano)
        }

        // 脏字段过滤：未知 boss、负/零/超上限连输、负 paid、不在 beaten 中的 captured 都会被清理
        val dirty = "v1|cb=hq,fake|bl=hq:9,google:0,meta:-3,fake:2|paid=-500|pass=valley,fake|cap=hq,valley,fake"
        val decoded = WorldState.decode(dirty, 0)
        assertEquals(setOf("hq"), decoded.beaten)
        assertEquals(mapOf("hq" to AiBosses.MAX_LOSS_STACKS), decoded.bossLosses)
        assertEquals(0L, decoded.paidNano)
        assertEquals(setOf("valley"), decoded.passes)
        assertEquals(setOf("hq"), decoded.captured)

        // 正常往返编码
        val full = WorldState(
            beaten = setOf("hq", "google"),
            bossLosses = mapOf("meta" to 3),
            paidNano = 123_456L,
            passes = setOf("valley"),
            captured = setOf("google")
        )
        val roundTrip = WorldState.decode(full.encode(), 0)
        assertEquals(full.beaten, roundTrip.beaten)
        assertEquals(full.bossLosses, roundTrip.bossLosses)
        assertEquals(full.paidNano, roundTrip.paidNano)
        assertEquals(full.passes, roundTrip.passes)
        assertEquals(full.captured, roundTrip.captured)
    }
}
