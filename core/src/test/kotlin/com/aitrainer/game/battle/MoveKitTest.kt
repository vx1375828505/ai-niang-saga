package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Market
import com.aitrainer.game.MarketMoment
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/**
 * 连击 / 分段受击 / 格挡反击。样例招式只在这里打开；真实招式全部关闭（见 realMovesAreOff），
 * 旧数值由 BattleEngineTest 逐位锁住。
 */
class MoveKitTest {
    /** 数随机数用量：每次 nextBits 记一次。 */
    private class Counting(seed: Int) : Random() {
        private val inner = Random(seed)
        var draws = 0
        override fun nextBits(bitCount: Int): Int { draws++; return inner.nextBits(bitCount) }
    }

    private val rules = BattleRules(emptyMap(), .8f, emptySet(), emptySet())
    private val jab = Skill("jab", "", 40, 0, 1f, null, null, "")
    private val cover = Skill("cover", "", 0, 0, 1f, null, null, "")
    private val hero = Fighter("hero", "流量", 500, 500, 120, 90)
    private fun rival(hp: Int = 900, move: Skill = jab) = Fighter("rival", "流量", hp, 900, 110, 80, skills = listOf(move))

    private fun sheet(kit: MoveKit = MoveKit.NONE, effect: String = "hit", power: Int = 60) =
        SkillSheet("hero", "punch", 1, 2, "m", 1000, 0, 0, false, power, 1.2f, effect,
            Market.Move(0, 0, "seal", effect), false, null, kit)

    private data class Run(val r: BattleResult, val after: BattleState, val draws: Int)

    private fun run(sheet: SkillSheet, seed: Int, foe: Fighter = rival(), mech: String? = null,
                    tactic: MarketMoment.Tactic? = null): Run {
        val rnd = Counting(seed)
        val engine = BattleEngine(rules, rnd)
        val state = BattleState(listOf(hero), 0, foe, if (mech != null) "boss" else null, mech)
        val (r, after) = engine.settleMove(state, BattleEngine.PlayerMove(sheet, tactic = tactic), Long.MAX_VALUE)
        check(r)
        return Run(r, after, rnd.draws)
    }

    /** 通用检查：拍号连续、至多一笔扣费、每拍扣血不超过当时血量、同一侧血量首尾相接。 */
    private fun check(r: BattleResult) {
        assertEquals(r.beats.indices.toList(), r.beats.map { it.index })
        assertTrue(r.casts.count { it.charge != null } <= 1)
        val last = mutableMapOf<Side, Int>()
        for (b in r.beats) {
            when (b.kind) {
                BeatKind.DAMAGE -> assertEquals(b.amount.coerceAtMost(b.hpBefore), b.hpBefore - b.hpAfter)
                BeatKind.HEAL -> assertEquals(b.amount, b.hpAfter - b.hpBefore)
                else -> {}
            }
            if (b.kind == BeatKind.DAMAGE || b.kind == BeatKind.HEAL || b.kind == BeatKind.REVIVE) {
                last[b.targetSide]?.let { assertEquals("beat ${b.index} chains", it, b.hpBefore) }
                last[b.targetSide] = b.hpAfter
            }
        }
    }

    private fun foeDamage(r: BattleResult, castId: Int) =
        r.beats.filter { it.castId == castId && it.kind == BeatKind.DAMAGE && it.targetSide == Side.FOE }

    /** 只有下面这几招打开了效果（数值见 BalanceSimTest 的报告）；其余真实招式、专属技、历代招式都关闭。 */
    private val live = mapOf(
        "doubao.push" to MoveKit(combo = 3, comboScale = .34f),
        "kimi.cite" to MoveKit(combo = 3, comboScale = .34f),
        "gpt.all" to MoveKit(segments = 3),
        "deepseek.gpu" to MoveKit(segments = 4),
        "doubao.sweet" to MoveKit(parry = Parry(20, .7f)),
        "claude.ban" to MoveKit(parry = Parry(20, .7f))
    )

    @Test fun realMovesAreOff() {
        val market = Market(File("../content/market.json").readText())
        for ((id, p) in market.profiles) {
            for ((skill, move) in p.skills) assertEquals("$id.$skill", live["$id.$skill"] ?: MoveKit.NONE, move.kit)
            // 专属技和历代招式由程序生成，也必须是关闭的（没有专属技的角色跳过）。
            for (skill in listOf("signature", "art.2")) runCatching { market.quote(id, skill, 3) }.getOrNull()?.let {
                assertEquals("$id.$skill", MoveKit.NONE, it.move.kit)
            }
        }
    }

    @Test fun parseKitFromMarketJson() {
        val raw = """{"x":{"color":"ffffffff","models":[["a/m1",1,2]],"skills":{
            "plain":[100,50,"seal","hit"],
            "rush":[100,50,"seal","hit",{"combo":3,"comboScale":0.45,"segments":2}],
            "wall":[100,50,"seal","guard",{"parry":{"power":40,"block":0.3}}]}}}"""
        val skills = Market(raw).profiles.getValue("x").skills
        assertSame(MoveKit.NONE, skills.getValue("plain").kit)
        assertEquals(MoveKit(3, .45f, 2), skills.getValue("rush").kit)
        assertEquals(Parry(40, .3f), skills.getValue("wall").kit.parry)
        assertEquals(MoveKit.NONE, MoveKit.parse(JsonReader().parse("[1]").get(0)))
    }

    @Test fun combo() {
        val kit = MoveKit(combo = 3, comboScale = .5f)
        for (seed in 1..60) {
            val plain = run(sheet(), seed)
            val a = run(sheet(kit), seed)
            assertEquals("same seed, same result", a, run(sheet(kit), seed))
            assertEquals("two extra rolls", plain.draws + 2, a.draws)
            val c = requireNotNull(a.r.playerCast)
            assertEquals(1000L, c.charge?.amountNanoUsd)
            assertEquals(1, a.r.casts.count { it.charge != null })
            val hits = foeDamage(a.r, c.castId)
            assertEquals(3, c.hits)
            assertEquals(listOf(0, 1, 2), hits.map { it.hit })
            assertTrue(hits.all { "combo" in it.tags && it.phase == Phase.IMPACT && it.segs == 1 })
            assertEquals(c.damage, hits.sumOf { it.amount })
            // 对手被打的血 = 我方三下之和，不多不少；之后才是对手回击。
            val foeHit = requireNotNull(a.r.foeCast)
            assertEquals(900 - c.damage, a.after.foe.hp)
            assertEquals(500 - foeHit.damage, a.after.party[0].hp)
            assertTrue(a.r.casts.indexOf(foeHit) > a.r.casts.indexOf(c))
        }
    }

    @Test fun comboStopsAtZero() {
        val kit = MoveKit(combo = 5)
        for (seed in 1..40) {
            val a = run(sheet(kit), seed, rival(hp = 60))
            val c = requireNotNull(a.r.playerCast)
            val hits = foeDamage(a.r, c.castId)
            assertTrue(c.hits in 1..4)
            assertEquals(c.hits, hits.size)
            assertEquals(0, hits.last().hpAfter)
            assertTrue(hits.dropLast(1).all { it.hpAfter > 0 })
            assertEquals(Outcome.FOE_DOWN, a.r.outcome)
            assertNull(a.r.foeCast)
            assertEquals("all five rolled up front, no reply", 5, a.draws)
        }
    }

    @Test fun segmentsKeepTotal() {
        for (segments in 2..MoveKit.MAX) for (seed in 1..40) for (hp in listOf(900, 40)) {
            val plain = run(sheet(), seed, rival(hp))
            val split = run(sheet(MoveKit(segments = segments)), seed, rival(hp))
            assertEquals("no extra random", plain.draws, split.draws)
            assertEquals("whole state identical", plain.after, split.after)
            assertEquals(plain.r.outcome, split.r.outcome)
            val one = foeDamage(plain.r, 0).single()
            val parts = foeDamage(split.r, 0)
            assertEquals(one.amount, requireNotNull(split.r.playerCast).damage)
            assertEquals(one.hpBefore - one.hpAfter, parts.first().hpBefore - parts.last().hpAfter)
            if (one.hpAfter > 0) {
                assertEquals(segments, parts.size)
                assertEquals(one.amount, parts.sumOf { it.amount })
                assertEquals((0 until segments).toList(), parts.map { it.seg })
                assertTrue(parts.all { it.segs == segments && "seg" in it.tags && it.hit == 0 })
                assertTrue(parts.maxOf { it.amount } - parts.minOf { it.amount } <= 1)
            } else {
                assertEquals(0, parts.last().hpAfter)
            }
        }
    }

    @Test fun comboWithSegments() {
        val a = run(sheet(MoveKit(combo = 2, comboScale = .6f, segments = 3)), 11)
        val hits = foeDamage(a.r, 0)
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2, 1 to 0, 1 to 1, 1 to 2), hits.map { it.hit to it.seg })
        assertEquals(requireNotNull(a.r.playerCast).damage, hits.sumOf { it.amount })
    }

    @Test fun guardCounter() {
        val kit = MoveKit(parry = Parry(50))
        for (seed in 1..60) {
            val plain = run(sheet(effect = "guard"), seed)
            val a = run(sheet(kit, effect = "guard"), seed)
            assertEquals(a, run(sheet(kit, effect = "guard"), seed))
            assertEquals("one extra roll for the counter", plain.draws + 1, a.draws)
            val (me, counter, foeCast) = a.r.casts
            assertEquals(Side.PLAYER, me.side); assertNotNull(me.charge)
            assertEquals(Side.PLAYER, counter.side); assertNull(counter.charge)
            assertEquals("parry", counter.effect)
            assertEquals(foeCast.castId, counter.counterOf)
            assertEquals(Side.FOE, foeCast.side); assertNull(foeCast.charge)
            assertEquals(1, a.r.casts.count { it.charge != null })
            assertSame(me, a.r.playerCast)
            assertSame(foeCast, a.r.foeCast)
            assertEquals(listOf(me, counter), a.r.playerCasts)
            assertEquals(listOf(foeCast), a.r.foeCasts)
            assertEquals(listOf(counter), a.r.counters)
            // 每拍都带自己的 amount / hpBefore / hpAfter / targetSide，按 index 播。
            assertEquals(a.r.beats.filter { it.castId == counter.castId }, a.r.beatsOf(counter))

            val up = a.r.beatsOf(counter.castId, Phase.START).single()
            assertEquals(BeatKind.SHIELD_UP, up.kind); assertEquals(Side.PLAYER, up.targetSide); assertTrue("parry" in up.tags)
            val back = foeDamage(a.r, counter.castId).single()
            assertEquals(setOf("parry", "counter"), back.tags)
            assertEquals(counter.damage, back.amount)
            assertTrue(a.r.beatsOf(foeCast.castId, Phase.IMPACT).any { it.kind == BeatKind.SHIELD_BREAK && "parry" in it.tags })

            // 对手那一掷在反击之前：吃到的伤害和普通格挡完全一样，只多了反击。
            val plainFoe = requireNotNull(plain.r.foeCast)
            assertEquals(plainFoe.damage, foeCast.damage)
            assertEquals(plain.after.party[0].hp, a.after.party[0].hp)
            assertEquals(plain.after.foe.hp - counter.damage, a.after.foe.hp)
            assertNull(a.after.parry)
            assertFalse(a.after.guarded)
        }
    }

    @Test fun guardCounterBlockSetting() {
        val soft = run(sheet(MoveKit(parry = Parry(50, block = 1f)), effect = "guard"), 3)
        val hard = run(sheet(MoveKit(parry = Parry(50, block = .2f)), effect = "guard"), 3)
        assertTrue(soft.r.foeCast!!.damage > hard.r.foeCast!!.damage)
    }

    @Test fun guardCounterFinishes() {
        val kit = MoveKit(parry = Parry(80))
        for (seed in 1..30) {
            val a = run(sheet(kit, effect = "guard", power = 0), seed, rival(hp = 5))
            assertEquals(Outcome.FOE_DOWN, a.r.outcome)
            assertEquals(3, a.r.casts.size)
            val foeCast = a.r.casts[2]
            assertEquals(0, foeCast.damage)
            assertTrue(a.r.beatsOf(foeCast.castId, Phase.IMPACT).single().let { it.kind == BeatKind.MISS && "parried" in it.tags })
            assertEquals(500, a.after.party[0].hp)
            assertEquals(0, a.after.foe.hp)
            assertEquals("no turn end after a knockout", 0, a.after.turn)

            val boss = run(sheet(kit, effect = "guard", power = 0), seed, rival(hp = 5), mech = "comeback")
            assertEquals(Outcome.BOSS_COMEBACK, boss.r.outcome)
            assertEquals(900, boss.after.foe.hp)
            assertTrue(boss.after.bossBack)
            assertEquals(1, boss.after.turn)
            assertTrue(boss.r.has("comeback"))
            // 演出按这两个字段分流：倒在反击里时先播回击段，再判胜负 / Boss 复活
            assertEquals(a.r.casts[1].castId, a.r.downCastId)
            assertTrue(a.r.downOnCounter)
            assertEquals(boss.r.counters.single().castId, boss.r.downCastId)
            assertTrue(boss.r.downOnCounter)
            assertEquals(boss.r.counters.single().castId, boss.r.log.single { it.key == "comeback" }.castId)
        }
    }

    /** 我方主动招打倒对手时不算反击；没打倒时两个字段都为空。 */
    @Test fun downOnPlayerCast() {
        val kit = MoveKit(parry = Parry(80))
        for (seed in 1..30) {
            val ko = run(sheet(kit, effect = "guard", power = 60), seed, rival(hp = 5))
            assertEquals(Outcome.FOE_DOWN, ko.r.outcome)
            assertEquals(ko.r.playerCast!!.castId, ko.r.downCastId)
            assertFalse(ko.r.downOnCounter)
            val combo = run(sheet(MoveKit(combo = 3, comboScale = .4f)), seed, rival(hp = 30))
            if (combo.r.outcome == Outcome.FOE_DOWN) assertEquals(combo.r.playerCast!!.castId, combo.r.downCastId)
            val alive = run(sheet(kit, effect = "guard"), seed)
            assertEquals(Outcome.CONTINUE, alive.r.outcome)
            assertNull(alive.r.downCastId)
            assertFalse(alive.r.downOnCounter)
        }
    }

    /** Boss 被我方主动招打到复活时没有回击，格挡反击留到下一回合：游戏要在 battleState()/adopt() 里带上它。 */
    @Test fun parryCarriesOverComeback() {
        val kit = MoveKit(parry = Parry(40))
        for (seed in 1..20) {
            val first = run(sheet(kit, effect = "guard", power = 60), seed, rival(hp = 5), mech = "comeback")
            assertEquals(Outcome.BOSS_COMEBACK, first.r.outcome)
            assertFalse(first.r.downOnCounter)
            assertTrue(first.after.guarded)
            val ready = requireNotNull(first.after.parry)
            val (r, after) = BattleEngine(rules, Random(seed)).settleReply(first.after)
            check(r)
            assertEquals(1, r.counters.size)
            assertEquals(ready.skillId, r.counters.single().skillId)
            assertNull(after.parry)
            assertFalse(after.guarded)
        }
    }

    @Test fun guardCounterNeedsGuardAndAnAttack() {
        val kit = MoveKit(parry = Parry(50))
        for (seed in 1..20) {
            val notGuard = run(sheet(kit, effect = "hit"), seed)
            assertEquals(run(sheet(), seed), notGuard)
            val idle = run(sheet(kit, effect = "guard"), seed, rival(move = cover))
            assertEquals(run(sheet(effect = "guard"), seed, rival(move = cover)), idle)
            assertTrue(idle.r.casts.none { it.counterOf != null })
            assertNull(idle.after.parry)
            val paused = run(sheet(kit, effect = "guard"), seed, tactic = MarketMoment.Tactic.PAUSE)
            assertNull(paused.after.parry)
        }
    }

    /** 跨回合：架好的格挡反击记在状态里，喝饮料（只结算回击）时照样触发。 */
    @Test fun guardCounterOnReplyOnly() {
        val ready = ParryReady("hero", "punch", 2, null, 1, 50, 1.2f, Parry.BLOCK)
        val rnd = Counting(9)
        val state = BattleState(listOf(hero), 0, rival(), guarded = true, parry = ready)
        val (r, after) = BattleEngine(rules, rnd).settleReply(state)
        check(r)
        assertNull(r.casts.first { it.side == Side.PLAYER }.charge)
        assertEquals(r.casts[1].castId, r.casts[0].counterOf)
        assertNull(after.parry)
    }
}
