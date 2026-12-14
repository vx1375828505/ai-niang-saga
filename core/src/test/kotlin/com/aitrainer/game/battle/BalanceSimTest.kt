package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Campaign
import com.aitrainer.game.Market
import com.aitrainer.game.Story
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 平衡模拟：第一季 8 场主线战，打开连击 / 分段 / 格挡反击前后各打几百局，比较胜率、回合数、每招伤害和花费。
 * 「关」= 同一份 market.json 把所有招式的 kit 换成 NONE，其余完全相同。
 *
 * 模拟的假设（只用于前后对比，不是真实玩家数据）：
 * - 队伍按主线顺序入队（开局三选一 + GPT、劲敌、DeepSeek、Claude、Grok），等级 = 6 + 2 × 第几段主线，每场满血开打。
 * - 属性按 AiTrainerGame.mkUnit 的公式换算；档位 = 已打赢的大新闻 Boss 数；思考档 1；不带辅助，不喝饮料，不批量。
 * - 出战的倒下就换下一个活着的；每回合从出战角色的 4 招里随机选一招。80 回合打不完算输。
 * 报告写到 core/build/balance-report.md。
 */
class BalanceSimTest {
    private data class Card(val id: String, val type: String, val hp: Int, val atk: Int, val df: Int, val skills: List<Skill>)
    private data class Fight(val quest: String, val foe: String, val lv: Int, val bossId: String?, val mech: String?)
    private data class Tally(var wins: Int = 0, var games: Int = 0, var turns: Int = 0, var fee: Long = 0,
                             var dealt: Long = 0, var casts: Int = 0, var taken: Long = 0)

    private val root = JsonReader().parse(File("../content/cards.json").readText())
    private val rules = run {
        val chart = mutableMapOf<String, Map<String, Float>>()
        for (row in root.get("chart")) chart[row.name] = row.associate { it.name to it.asFloat() }
        BattleRules(chart, root.get("rules").getFloat("dmgFactor", .8f), emptySet(), Story.ACCUSED)
    }
    private val cards: Map<String, Card> = buildMap {
        for (c in root.get("cards")) {
            val st = c.get("stats")
            put(c.getString("id"), Card(c.getString("id"), c.getString("type"), st.getInt("hp"), st.getInt("atk"), st.getInt("df"),
                c.get("skills").map { Skill(it.getString("id"), "", it.getInt("pw", 30), 0, 1f, it.getString("eff", null), null, "") }))
        }
        for (p in Story.PEOPLE) put(p.id, Card(p.id, p.type, p.hp, p.atk, p.df, p.skills.map { Skill(it.id, "", it.pw, 0, it.acc, it.eff, null, "") }))
    }

    private val on = Market(File("../content/market.json").readText())
    private val off = only(emptySet())

    /** 只保留 keep 里这些招（"id.skill"）的 kit，其余关闭。 */
    private fun only(keep: Set<String>) = Market(File("../content/market.json").readText()).apply {
        for ((id, p) in profiles.toList()) profiles[id] = p.copy(skills = p.skills.mapValues {
            if ("$id.${it.key}" in keep) it.value else it.value.copy(kit = MoveKit.NONE)
        })
    }

    /** 同 AiTrainerGame.mkUnit。 */
    private fun unit(id: String, lv: Int): Fighter {
        val c = cards.getValue(id)
        val g = 1f + (lv - 1) * 0.06f
        val hp = ((c.hp * .25f + 300f) * g).roundToInt()
        return Fighter(id, c.type, hp, hp, ((c.atk * .5f + 65f) * g).roundToInt(), ((c.df * .5f + 50f) * g).roundToInt(),
            skills = c.skills)
    }

    /** 主线 8 场战斗（第 0 段「报到」没有战斗），劲敌按开局角色定。 */
    private fun fights(starter: String) = Story.QUESTS.mapIndexedNotNull { q, quest ->
        val lv = Story.START_LV + Story.LV_PER_QUEST * q
        when {
            quest.boss != null -> Fight(quest.id, quest.boss.foe, quest.boss.lv, quest.boss.id, quest.boss.mech)
            quest.id == "arena2023" -> Fight(quest.id, Campaign.rival(starter), 8, null, null)
            quest.id == "ds2025" -> Fight(quest.id, "deepseek", 14, null, null)
            else -> null
        }?.let { Triple(q, lv, it) }
    }

    /** 打这一段之前已入队的角色（最多 6 位）。 */
    private fun party(starter: String, quest: Int): List<String> {
        val joins = listOf("launch2022" to "gpt", "arena2023" to Campaign.rival(starter), "ds2025" to "deepseek",
            "distill2026" to "claude", "musk2026" to "grok")
        val done = Story.QUESTS.take(quest).map { it.id }.toSet()
        return (listOf(starter) + joins.filter { it.first in done }.map { it.second }).distinct().take(6)
    }

    private fun era(quest: Int) = Story.QUESTS.take(quest).count { it.boss != null }.coerceAtMost(Market.gates.lastIndex)

    /** pick：给出战角色的 4 招选一招（下标）。返回是否打赢。 */
    private fun play(market: Market, starter: String, quest: Int, teamLv: Int, f: Fight, seed: Int, t: Tally,
                     lead: String? = null, pick: (Fighter, Random) -> Int) {
        market.effort = 1
        val rnd = Random(seed)
        val engine = BattleEngine(rules, rnd)
        val rank = era(quest)
        val foe = unit(f.foe, f.lv)
        val ids = party(starter, quest).sortedBy { if (it == lead) 0 else 1 }
        var s = BattleState(ids.map { unit(it, teamLv) }, 0, foe, f.bossId, f.mech)
        s = s.copy(intent = engine.planReply(foe, false, 0))
        val choose = Random(seed * 31 + 7)
        var won = false
        for (turn in 0 until 80) {
            if (s.party[s.active].hp <= 0) s = s.copy(active = s.party.indexOfFirst { it.hp > 0 })
            val me = s.party[s.active]
            val skill = cards.getValue(me.id).skills[pick(me, choose)]
            val sheet = SkillSheet.of(market, me.id, skill, rank, false)
            val hpBefore = s.party.sumOf { it.hp }
            val (r, after) = engine.settleMove(s, BattleEngine.PlayerMove(sheet), Long.MAX_VALUE)
            t.turns++
            t.fee += r.playerCast?.charge?.amountNanoUsd ?: 0
            t.dealt += r.playerCasts.sumOf { it.damage }
            t.casts++
            t.taken += (hpBefore - after.party.sumOf { it.hp }).coerceAtLeast(0)
            s = after
            if (r.outcome == Outcome.FOE_DOWN) { won = true; break }
            if (r.outcome == Outcome.PARTY_WIPE || s.party.none { it.hp > 0 }) break
        }
        t.games++
        if (won) t.wins++
    }

    private fun sim(market: Market, starter: String, policy: (Fighter, Random) -> Int, games: Int = 300): Map<String, Tally> =
        fights(starter).associate { (q, lv, f) ->
            val t = Tally()
            for (seed in 1..games) play(market, starter, q, lv, f, seed, t, pick = policy)
            f.quest to t
        }

    private val randomPick: (Fighter, Random) -> Int = { me, r -> r.nextInt(cards.getValue(me.id).skills.size) }

    /** 打开了 kit 的招式（market.json 第 5 项）。 */
    private val enabled = on.profiles.flatMap { (id, p) -> p.skills.filterValues { !it.kit.plain }.map { Triple(id, it.key, it.value.kit) } }

    @Test fun storyFightsStayBalanced() {
        val out = StringBuilder("# 平衡模拟（BalanceSimTest）\n\n")
        out.append("打开的招式：\n\n")
        for ((id, skill, kit) in enabled) out.append("- $id.$skill：${describe(kit)}\n")
        out.append("\n## 主线 8 场，每场 300 局，随机选招（关 → 开）\n\n")
        val bad = mutableListOf<String>()
        out.append("| 开局 | 战斗 | 胜率 | 平均回合 | 我方每招伤害 | 每局花费 \$ |\n|---|---|---|---|---|---|\n")
        for (starter in Campaign.starters) {
            val a = sim(off, starter, randomPick)
            val b = sim(on, starter, randomPick)
            for ((quest, x) in a) {
                val y = b.getValue(quest)
                fun pct(t: Tally) = 100.0 * t.wins / t.games
                fun per(t: Tally) = t.dealt.toDouble() / t.casts
                fun usd(t: Tally) = t.fee.toDouble() / Market.USD / t.games
                out.append("| $starter | $quest | %.0f%% → %.0f%% | %.1f → %.1f | %.1f → %.1f | %.4f → %.4f |\n".format(
                    pct(x), pct(y), x.turns.toDouble() / x.games, y.turns.toDouble() / y.games, per(x), per(y), usd(x), usd(y)))
                if (abs(pct(x) - pct(y)) > 8.0) bad += "$starter $quest win rate ${pct(x)} -> ${pct(y)}"
                if (abs(per(y) / per(x) - 1) > .12) bad += "$starter $quest damage per cast ${per(x)} -> ${per(y)}"
            }
        }
        report(out)
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** 每招单独看：同一场对局只用这一招，比较打开前后的平均伤害、花费，以及防御招会不会比最强攻击招更好用。 */
    @Test fun enabledMovesStayClose() {
        val out = StringBuilder("\n## 单招对比（只打开这一招；这个角色第一个出战、只用它，倒下后队友随机出招；它入队后的主线各场，每场 200 局）\n\n")
        out.append("| 招式 | 效果 | 胜率 关 → 开 | 每招伤害 关 → 开 | 每回合我方掉血 关 → 开 |\n|---|---|---|---|---|\n")
        for ((id, skill, kit) in enabled) {
            val starter = Campaign.starters.firstOrNull { it == id } ?: "doubao"
            val idx = cards.getValue(id).skills.indexOfFirst { it.id == skill }
            // 这个角色出战时只用这一招；别的角色随机。角色不在队里就让它当开局唯一出战（换掉开局）。
            val policy: (Fighter, Random) -> Int = { me, r -> if (me.id == id) idx else randomPick(me, r) }
            fun total(m: Market): Tally {
                val sum = Tally()
                for ((q, lv, f) in fights(starter)) {
                    if (id !in party(starter, q)) continue
                    val t = Tally()
                    for (seed in 1..200) play(m, starter, q, lv, f, seed, t, id, policy)
                    sum.wins += t.wins; sum.games += t.games; sum.turns += t.turns; sum.fee += t.fee
                    sum.dealt += t.dealt; sum.casts += t.casts; sum.taken += t.taken
                }
                return sum
            }
            val a = total(off)
            val b = total(only(setOf("$id.$skill")))
            out.append("| $id.$skill | ${describe(kit)} | %.0f%% → %.0f%% | %.1f → %.1f | %.1f → %.1f |\n".format(
                100.0 * a.wins / a.games, 100.0 * b.wins / b.games, a.dealt.toDouble() / a.casts, b.dealt.toDouble() / b.casts,
                a.taken.toDouble() / a.turns, b.taken.toDouble() / b.turns))
            val card = cards.getValue(id).skills[idx]
            for (rank in 0..Market.gates.lastIndex) assertEquals("fee $id.$skill rank $rank",
                SkillSheet.of(off, id, card, rank, false).unitFee, SkillSheet.of(on, id, card, rank, false).unitFee)
        }
        val bad = mutableListOf<String>()
        out.append("\n## 防御招不能压过攻击招（只用一招对打，开之后）\n\n| 角色 | 只用防御招 关 | 只用防御招 开 | 只用最强攻击招 |\n|---|---|---|---|\n")
        for ((id, skill, kit) in enabled.filter { it.third.parry != null }) {
            val skills = cards.getValue(id).skills
            val guard = skills.indexOfFirst { it.id == skill }
            val best = skills.indices.filter { on.profiles.getValue(id).skills.getValue(skills[it].id).effect != "guard" }
                .maxBy { SkillSheet.of(on, id, skills[it], 0, false).let { s -> s.power * s.scale } }
            fun solo(i: Int, m: Market = on): Double {
                var wins = 0
                var games = 0
                for ((q, lv, f) in fights(id)) {
                    val t = Tally()
                    for (seed in 1..200) playSolo(m, id, q, lv, f, seed, t, i)
                    wins += t.wins; games += t.games
                }
                return 100.0 * wins / games
            }
            val g0 = solo(guard, off)
            val g = solo(guard)
            val a = solo(best)
            out.append("| $id | ${skills[guard].id} %.0f%% | %.0f%% | ${skills[best].id} %.0f%% |\n".format(g0, g, a))
            if (g > a + 2.0) bad += "$id guard-only $g% beats attack-only $a%"
        }
        report(out)
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /** 单挑：只派这一个角色（同等级），只用一招，看防御反击是否压过攻击。 */
    private fun playSolo(market: Market, id: String, quest: Int, lv: Int, f: Fight, seed: Int, t: Tally, idx: Int) {
        val rnd = Random(seed)
        val engine = BattleEngine(rules, rnd)
        val foe = unit(f.foe, f.lv)
        var s = BattleState(listOf(unit(id, lv)), 0, foe, f.bossId, f.mech)
        s = s.copy(intent = engine.planReply(foe, false, 0))
        market.effort = 1
        val sheet = SkillSheet.of(market, id, cards.getValue(id).skills[idx], era(quest), false)
        var won = false
        for (turn in 0 until 80) {
            val (r, after) = engine.settleMove(s, BattleEngine.PlayerMove(sheet), Long.MAX_VALUE)
            s = after
            if (r.outcome == Outcome.FOE_DOWN) { won = true; break }
            if (r.outcome == Outcome.PARTY_WIPE || s.party[0].hp <= 0) break
        }
        t.games++
        if (won) t.wins++
    }

    private fun describe(k: MoveKit) = listOfNotNull(
        if (k.combo > 1) "连击 ${k.combo} 下 ×${k.comboScale}" else null,
        if (k.segments > 1) "分 ${k.segments} 拍" else null,
        k.parry?.let { "格挡反击 威力 ${it.power} 减伤 ×${it.block}" }
    ).joinToString("，")

    private fun report(text: StringBuilder) {
        val file = File("build/balance-report.md")
        file.parentFile.mkdirs()
        synchronized(BalanceSimTest::class.java) { file.appendText(text.toString()) }
        println(text)
    }
}
