package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Story
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.Fighter
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * T43 市值觉醒后端回归测试。
 * 覆盖：20% 血线阈值且每场只触发一次、未开启或已击杀不触发、
 * 已捕获资产不可消费、存档往返一致与异常字段过滤。
 */
class CapitalAwakeningRegressionTest {
    private val rules = BattleRules(emptyMap(), 0.8f, emptySet(), Story.ACCUSED)
    private val tap = Skill("tap", "轻击", 10, 0, 1f, null, null, "")

    @Test fun capitalPhaseTriggersAtTwentyPercentOnlyOnce() {
        val me = Fighter("doubao", "流量", 1000, 1000, 50, 50)

        // 21% 血量：不触发
        val above = BattleState(
            party = listOf(me),
            active = 0,
            foe = Fighter("pichai", "搜索", 210, 1000, 100, 100, skills = listOf(tap)),
            bossId = "google",
            intent = 0,
            capital = 1000,
            capitalUsed = false
        )
        val afterAbove = BattleEngine(rules, Random(1)).settleReply(above).after
        assertFalse(afterAbove.capitalUsed)
        assertEquals(210, afterAbove.foe.hp)

        // 20% 血量：触发一次并置 capitalUsed = true，回血且攻防提升
        val atTwenty = above.copy(foe = above.foe.copy(hp = 200))
        val afterFirst = BattleEngine(rules, Random(1)).settleReply(atTwenty).after
        assertTrue(afterFirst.capitalUsed)
        assertTrue(afterFirst.foe.hp > 200)
        assertTrue(afterFirst.foe.atk > 100)
        assertTrue(afterFirst.foe.df > 100)

        // 第二回合再次处于 <= 20% 血量：不会第二次触发
        val lowAgain = afterFirst.copy(foe = afterFirst.foe.copy(hp = 150))
        val afterSecond = BattleEngine(rules, Random(1)).settleReply(lowAgain).after
        assertTrue(afterSecond.capitalUsed)
        assertEquals(150, afterSecond.foe.hp)
        assertEquals(afterFirst.foe.atk, afterSecond.foe.atk)
        assertEquals(afterFirst.foe.df, afterSecond.foe.df)

        // 未开启（capital = -1）或已死亡（hp = 0）：均不触发
        val locked = atTwenty.copy(capital = -1)
        assertFalse(BattleEngine(rules, Random(1)).settleReply(locked).after.capitalUsed)
        val dead = atTwenty.copy(foe = atTwenty.foe.copy(hp = 0))
        assertFalse(BattleEngine(rules, Random(1)).settleReply(dead).after.capitalUsed)
    }

    @Test fun ownedAssetsCannotBeSpentAndRoundTripSafely() {
        val base = WorldState()
        val afterHq = base.beatBoss("hq")
        assertTrue(AiBosses.capitalOn(afterHq))
        assertFalse("hq" in afterHq.captured)

        val won = afterHq.beatBoss("google").beatBoss("meta")
        val expectedAssets = AiBosses.of("google")!!.companyCapUsd + AiBosses.of("meta")!!.companyCapUsd
        assertEquals(expectedAssets, AiBosses.assetsUsd(won))

        // 资产只供展示，绝不增加可消费余额
        val totalNano = 500_000L
        assertEquals(Economy.balance(totalNano, base), Economy.balance(totalNano, won))

        // 存档往返保留 captured；不在 beaten 中的脏 captured 会被清除
        val decoded = WorldState.decode(won.encode(), 0)
        assertEquals(setOf("google", "meta"), decoded.captured)
        assertEquals(expectedAssets, AiBosses.assetsUsd(decoded))

        val dirty = WorldState.decode("v1|cb=hq|cap=hq,google,fake", 0)
        assertEquals(setOf("hq"), dirty.captured)
    }
}
