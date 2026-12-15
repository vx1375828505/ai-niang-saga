package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Story
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.battle.SkillSheet
import com.aitrainer.game.Market
import java.io.File
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BossTuningTest {
    private val rules = BattleRules(emptyMap(), .8f, emptySet(), Story.ACCUSED)
    private val hit = Skill("hit", "", 60, 0, 1f, null, null, "")
    private val block = Skill("block", "", 0, 0, 1f, null, null, "")
    private val sig = Skill("signature", "", 92, 0, 1f, null, null, "")

    @Test fun everyStoryBossIsTuned() {
        val ids = Story.QUESTS.mapNotNull { it.boss?.id }
        assertEquals(ids.toSet(), BossTuning.table.keys)
        BossTuning.table.values.forEach {
            assertTrue(it.hpMul >= 1f && it.atkMul >= 1f && it.ultPct in 1..150 && it.ultName.isNotBlank())
        }
        // 越往后大招越狠：最后三位满血不防御会被一招打倒
        assertTrue(listOf("distill2026", "musk2026", "jensen2026").all { BossTuning.table.getValue(it).ultPct >= 85 })
        assertTrue(listOf("deepseek2025", "musk2026", "jensen2026").all { BossTuning.table.getValue(it).ultPct >= 100 })
    }

    @Test fun tuningAppliesOnlyToBosses() {
        val f = Fighter("gpt", "多模态", 500, 500, 100, 80, skills = listOf(hit, block, sig))
        assertEquals(f, BossTuning.fighter(f, null))
        assertEquals(f, BossTuning.fighter(f, "arena2023"))
        val t = BossTuning.table.getValue("board2023")
        val b = BossTuning.fighter(f, "board2023")
        assertEquals(BossTuning.hp(500, t), b.hpMax)
        assertEquals(b.hpMax, b.hp)
        assertEquals(BossTuning.atk(100, t), b.atk)
        assertEquals(listOf("hit", "block", "ult"), b.skills.map { it.id })
        assertEquals(BattleEngine.ULT, b.skills.last().eff)
        // 套两次不会叠两个大招
        assertEquals(listOf("hit", "block", "ult"), BossTuning.skills(b.skills, t).map { it.id })
    }

    @Test fun ultFiresOnlyOnHeavyTurns() {
        val boss = BossTuning.fighter(Fighter("jensen", "代码", 900, 900, 150, 100, skills = listOf(hit, block)), "jensen2026")
        val ult = boss.skills.indexOfFirst { it.eff == BattleEngine.ULT }
        for (seed in 1..50) {
            val e = BattleEngine(rules, Random(seed))
            for (turn in 0..30) {
                val pick = e.planReply(boss, seed % 2 == 0, turn)
                if (turn % 3 == 2) assertEquals(ult, pick) else assertNotEquals(ult, pick)
            }
        }
        // 没有大招的对手：和旧版一样，随机数用量也一样
        val plain = Fighter("x", "代码", 900, 900, 150, 100, skills = listOf(hit, block, sig))
        val a = BattleEngine(rules, Random(7))
        val b = Random(7)
        for (turn in 0..20) {
            val choices = (0 until 2).filter { plain.skills[it].pw > 0 || turn > 0 }
            assertEquals(choices.random(b), a.planReply(plain, false, turn))
        }
    }

    @Test fun ultHitsByMaxHpAndGuardHalvesIt() {
        val market = Market(File("../content/market.json").readText()).apply { effort = 1 }
        val boss = BossTuning.fighter(Fighter("altman", "代码", 900, 900, 150, 100, skills = listOf(hit, block)), "board2023")
        val pct = BossTuning.table.getValue("board2023").ultPct
        val me = Fighter("doubao", "多模态", 800, 800, 120, 9000, skills = emptyList())
        // 用 Altman（大招 < 100%）：黄仁勋 150% 防了也会被秒，看不出减伤
        val ult = boss.skills.indexOfFirst { it.eff == BattleEngine.ULT }
        fun take(skill: String): Int {
            val e = BattleEngine(rules, Random(3))
            val s = BattleState(listOf(me, me.copy(id = "kimi")), 0, boss, "board2023", null, turn = 2, intent = ult)
            val sheet = SkillSheet.of(market, "doubao", Skill(skill, "", if (skill == "sweet") 0 else 40, 0, 1f, null, null, ""), 0, false)
            val (_, after) = e.settleMove(s, BattleEngine.PlayerMove(sheet), Long.MAX_VALUE)
            return 800 - after.party[0].hp
        }
        val open = take("vid")
        assertTrue("unguarded $open", open >= 800 * pct / 100 * 95 / 100 - 1 || open == 800)
        val guarded = take("sweet")
        assertTrue("guarded $guarded vs $open", guarded in 1 until 800 && guarded < open)
    }

    @Test fun noSaveFieldChanged() {
        assertNull(BossTuning.of("join"))
    }
}
