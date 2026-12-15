package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame
import com.aitrainer.game.Market
import com.aitrainer.game.world.DayPhase
import com.aitrainer.game.world.WeatherConfig
import com.aitrainer.game.world.WeatherKind
import com.aitrainer.game.world.WeatherState
import com.aitrainer.game.world.WeatherSystem
import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/** 天气接进战斗：室内和老板战不变，室外在 0.90x–1.12x 内，不消耗随机数，老存档照旧。 */
class WeatherBattleTest {
    private val config = WeatherConfig.parse(File("../content/weather.json").readText())
    private val rules = BattleRules(emptyMap(), .8f, emptySet(), emptySet(), WeatherSystem(config))
    private val market = Market(File("../content/market.json").readText())
    private val sheet = SkillSheet.of(market, "gpt", AiTrainerGame.Skill("guard", "", 0, 0, 1f, null, null, ""), 3, false)
    private val hit = AiTrainerGame.Skill("hit", "", 50, 0, 1f, null, null, "")
    private val me = Fighter("gpt", "代码", 5000, 5000, 900, 100)
    private val foe = Fighter("rival", "代码", 50000, 50000, 900, 100, skills = listOf(hit))
    private val types = listOf("代码", "长文", "搜索", "流量", "多模态", "未知")
    private val budget = 1_000_000L * Market.USD

    private fun state(w: WeatherState?, indoor: Boolean = false, bossId: String? = null) =
        BattleState(listOf(me), 0, foe, bossId, weather = w, indoor = indoor)

    /** 结算一回合，再从同一个随机源多取一个数，看随机数有没有被多用。 */
    private fun run(s: BattleState, seed: Int = 11): Pair<BattleEngine.Settlement, Int> {
        val rnd = Random(seed)
        val out = BattleEngine(rules, rnd).settleMove(s, BattleEngine.PlayerMove(sheet), budget)
        return out to rnd.nextInt()
    }

    private fun dmgOf(r: BattleResult, side: Side) = r.casts.filter { it.side == side }.sumOf { it.damage }

    private val storm = WeatherState(WeatherKind.STORM, DayPhase.NIGHT)

    @Test fun noWeatherAndClearDayAreExactlyTheOldResult() {
        val (old, oldNext) = run(state(null))
        for (w in listOf(WeatherState(), WeatherState.decode(""), WeatherState.decode(null))) {
            val (now, next) = run(state(w))
            assertEquals(old.result, now.result)
            assertEquals(old.after.copy(weather = w), now.after)
            assertEquals(oldNext, next)
        }
    }

    @Test fun indoorAndBossFightsAreNeutral() {
        val (oldIn, nIn) = run(state(null, indoor = true))
        val (stormIn, sIn) = run(state(storm, indoor = true))
        assertEquals(oldIn.result, stormIn.result)
        assertEquals(nIn, sIn)
        val (oldBoss, nBoss) = run(state(null, bossId = "jensen"))
        val (stormBoss, sBoss) = run(state(storm, bossId = "jensen"))
        assertEquals(oldBoss.result, stormBoss.result)
        assertEquals(nBoss, sBoss)
    }

    @Test fun outdoorStormMovesBothSidesWithinClampWithoutExtraRandom() {
        val (old, oldNext) = run(state(null))
        val (now, next) = run(state(storm))
        assertEquals("天气不能多用随机数", oldNext, next)
        val expect = WeatherBattle.mul(rules.weather, storm, false, false, "代码")
        assertNotEquals(1f, expect)
        for (side in listOf(Side.PLAYER, Side.FOE)) {
            val a = dmgOf(old.result, side)
            val b = dmgOf(now.result, side)
            assertTrue("$side 伤害要 > 0", a > 0)
            assertNotEquals("$side 伤害应该变", a, b)
            val ratio = b.toFloat() / a
            assertEquals("$side 倍率", expect, ratio, 0.02f)
            assertTrue(ratio in 0.89f..1.13f)
        }
    }

    @Test fun sameSeedSameWeatherSameResult() {
        assertEquals(run(state(storm), 5).first, run(state(storm), 5).first)
    }

    @Test fun everyWeatherPhaseAndTypeStaysInsideTheClamp() {
        val sys = WeatherSystem(config)
        val r = config.rules
        var moved = 0
        for (k in WeatherKind.entries) for (p in DayPhase.entries) for (t in types) {
            val w = WeatherState(k, p)
            val m = WeatherBattle.mul(sys, w, false, false, t)
            assertTrue("$k/$p/$t = $m", m >= r.damageMulMin && m <= r.damageMulMax)
            if (m != 1f) moved++
            assertEquals(1f, WeatherBattle.mul(sys, w, true, false, t))
            assertEquals(1f, WeatherBattle.mul(sys, w, false, true, t))
            assertEquals(1f, WeatherBattle.mul(sys, null, false, false, t))
        }
        assertTrue("室外天气总该有影响", moved > 0)
        // 风天命中 −3%，没有属性加成的出手伤害 ×0.97
        assertEquals(0.97f, WeatherBattle.mul(sys, WeatherState(WeatherKind.WIND, DayPhase.DAY), false, false, "代码"), 1e-4f)
    }

    @Test fun oldCallsWithoutWeatherStillBuild() {
        val s = BattleState(listOf(me), 0, foe)
        assertNull(s.weather)
        assertFalse(s.indoor)
        assertEquals(1f, WeatherBattle.mul(BattleRules(emptyMap(), .8f, emptySet(), emptySet()), s, "代码"))
    }
}
