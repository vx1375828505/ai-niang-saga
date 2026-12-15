package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Campaign
import com.aitrainer.game.Market
import com.aitrainer.game.Story
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.battle.Outcome
import com.aitrainer.game.battle.SkillSheet
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Boss 强度与消费节奏模拟（2026-12-15）。报告写到 core/build/boss-balance-report.md。
 *
 * 三种打法：
 * - 随便打：出战角色 4 招里随机选，不换人、不喝饮料，看见大招预告也不管。
 * - 会防大招：平时随机出招；大招预告那回合换上有防御招、血够的人防御。
 * - 认真打：平时选伤害最高的招（含专属技）；大招回合防御，没人能防就换上扛得住或快倒的人去挨；
 *   残血换人；带 3 罐饮料，没人可换时喝。
 * 队伍、等级、档位和 BalanceSimTest 一样按主线顺序；满血开打。
 */
class BossBalanceTest {
    private data class Card(val id: String, val type: String, val hp: Int, val atk: Int, val df: Int, val skills: List<Skill>)
    enum class Play(val label: String) { RANDOM("随便打"), GUARD("会防大招"), SMART("认真打") }
    data class Run(var games: Int = 0, var wins: Int = 0, var turns: Int = 0, var kos: Int = 0, var ultKos: Int = 0,
                   var ultSeen: Int = 0)

    private val root = JsonReader().parse(File("../content/cards.json").readText())
    private val rules = run {
        val chart = mutableMapOf<String, Map<String, Float>>()
        for (row in root.get("chart")) chart[row.name] = row.associate { it.name to it.asFloat() }
        BattleRules(chart, root.get("rules").getFloat("dmgFactor", .8f), emptySet(), Story.ACCUSED)
    }
    private val signature = Skill("signature", "", 92, 0, 1f, null, null, "")
    private val cards: Map<String, Card> = buildMap {
        for (c in root.get("cards")) {
            val st = c.get("stats")
            put(c.getString("id"), Card(c.getString("id"), c.getString("type"), st.getInt("hp"), st.getInt("atk"), st.getInt("df"),
                c.get("skills").map { Skill(it.getString("id"), "", it.getInt("pw", 30), 0, 1f, it.getString("eff", null), null, "") }))
        }
        for (p in Story.PEOPLE) put(p.id, Card(p.id, p.type, p.hp, p.atk, p.df, p.skills.map { Skill(it.id, "", it.pw, 0, it.acc, it.eff, null, "") }))
    }
    /** 野怪在游戏里没有自己的卡，mkUnit 退回 cards.json 第一张卡。 */
    private val wildCard = root.get("cards").first().getString("id")

    private fun market() = Market(File("../content/market.json").readText()).apply { effort = 1 }

    /** 同 AiTrainerGame.mkUnit。 */
    private fun unit(id: String, lv: Int): Fighter {
        val c = cards.getValue(id)
        val g = 1f + (lv - 1) * 0.06f
        val hp = ((c.hp * .25f + 300f) * g).roundToInt()
        return Fighter(id, c.type, hp, hp, ((c.atk * .5f + 65f) * g).roundToInt(), ((c.df * .5f + 50f) * g).roundToInt(),
            skills = c.skills)
    }

    private fun party(starter: String, quest: Int): List<String> {
        val joins = listOf("launch2022" to "gpt", "arena2023" to Campaign.rival(starter), "ds2025" to "deepseek",
            "distill2026" to "claude", "musk2026" to "grok")
        val done = Story.QUESTS.take(quest).map { it.id }.toSet()
        return (listOf(starter) + joins.filter { it.first in done }.map { it.second }).distinct().take(6)
    }

    private fun era(quest: Int) = Story.QUESTS.take(quest).count { it.boss != null }.coerceAtMost(Market.gates.lastIndex)
    private fun lvAt(quest: Int) = Story.START_LV + Story.LV_PER_QUEST * quest
    private val bosses = Story.QUESTS.withIndex().filter { it.value.boss != null }

    private fun moves(id: String) = cards.getValue(id).skills + signature

    /** 一场仗。rankOf：每位角色当时的档位；返回 (结果, 本场花费纳美元)。 */
    private fun fight(ids: List<String>, teamLv: Int, foe: Fighter, bossId: String?, mech: String?, side: Boolean,
                      play: Play, seed: Int, run: Run, market: Market, rankOf: (String) -> Int, drinks0: Int = 3,
                      start: List<Fighter>? = null): Pair<List<Fighter>, Long> {
        val rnd = Random(seed)
        val engine = BattleEngine(rules, rnd)
        val choose = Random(seed * 31 + 7)
        var s = BattleState(start ?: ids.map { unit(it, teamLv) }, 0, foe, bossId, mech, sideFight = side)
        s = s.copy(intent = engine.planReply(foe, false, 0))
        var drinks = if (play == Play.SMART) drinks0 else 0
        var fee = 0L
        var won = false
        val sheets = ids.associateWith { id -> moves(id).map { SkillSheet.of(market, id, it, rankOf(id), false) } }
        fun guardIdx(id: String) = sheets.getValue(id).indexOfFirst { it.effect == "guard" || it.effect == "brace" }
        for (turn in 0 until 120) {
            if (s.party[s.active].hp <= 0) s = s.copy(active = s.party.indexOfFirst { it.hp > 0 })
            val intent = s.foe.skills.getOrNull(s.intent)
            val ultNext = intent?.eff == BattleEngine.ULT
            if (ultNext) run.ultSeen++
            fun ultDmg(f: Fighter) = f.hpMax * intent!!.pw / 100f * (if (mech == "distill" && f.id in Story.ACCUSED) 1.5f else 1f)
            var pick: Int? = null
            if (ultNext && play != Play.RANDOM) {
                val alive = s.party.withIndex().filter { it.value.hp > 0 }
                val guards = alive.filter { guardIdx(it.value.id) >= 0 && it.value.hp > ultDmg(it.value) * .55f * 1.06f }
                val g = guards.firstOrNull { it.index == s.active } ?: guards.maxByOrNull { it.value.hp }
                if (g != null) {
                    s = s.copy(active = g.index)
                    pick = guardIdx(g.value.id)
                } else if (play == Play.SMART) {
                    val tank = alive.filter { it.value.hp > ultDmg(it.value) * 1.06f }.maxByOrNull { it.value.hp }
                        ?: alive.minBy { it.value.hp }
                    s = s.copy(active = tank.index)
                }
            }
            if (play == Play.SMART && !ultNext) {
                val me = s.party[s.active]
                if (me.hp * 10 < me.hpMax * 3) {
                    val fresh = s.party.withIndex().filter { it.value.hp * 10 > it.value.hpMax * 6 }.maxByOrNull { it.value.hp }
                    if (fresh != null) s = s.copy(active = fresh.index)
                    else if (drinks > 0) {
                        drinks--
                        fee += 5 * Market.USD
                        val heal = minOf(me.hpMax - me.hp, (me.hpMax * .4f).roundToInt())
                        s = s.copy(party = s.party.toMutableList().also { it[s.active] = me.copy(hp = me.hp + heal) })
                        val before = s.party.count { it.hp > 0 }
                        val (r, after) = engine.settleReply(s)
                        run.turns++
                        run.kos += before - after.party.count { it.hp > 0 }
                        s = after
                        if (r.outcome == Outcome.PARTY_WIPE || s.party.none { it.hp > 0 }) break
                        continue
                    }
                }
            }
            val me = s.party[s.active]
            val list = sheets.getValue(me.id)
            val idx = pick ?: when (play) {
                Play.SMART -> list.indices.maxBy { i ->
                    val sh = list[i]
                    val b = when (sh.effect) {
                        "finish", "finale" -> if (s.foe.hp * 2 <= s.foe.hpMax) 1.45f else 1f
                        "press" -> if (s.foe.hp * 2 > s.foe.hpMax) 1.3f else 1f
                        "chain" -> if (s.lastMove.isNotEmpty() && s.lastMove != "${me.id}.${sh.skillId}") 1.22f else 1f
                        "open" -> if (s.turn == 0) 1.4f else 1f
                        else -> 1f
                    }
                    val k = if (sh.kit.combo > 1) sh.kit.combo * sh.kit.comboScale else 1f
                    sh.power * sh.scale * b * k
                }
                Play.GUARD -> choose.nextInt(list.size)
                Play.RANDOM -> choose.nextInt(list.size - 1)
            }
            val before = s.party.map { it.hp > 0 }
            val activeBefore = s.active
            val (r, after) = engine.settleMove(s, BattleEngine.PlayerMove(list[idx]), Long.MAX_VALUE)
            val charge = r.playerCast?.charge?.amountNanoUsd ?: 0
            fee += charge
            market.charge(me.id, charge)
            run.turns++
            val downs = before.indices.count { before[it] && after.party[it].hp <= 0 }
            run.kos += downs
            if (ultNext && before[activeBefore] && after.party[activeBefore].hp <= 0) run.ultKos++
            s = after
            if (r.outcome == Outcome.FOE_DOWN) { won = true; break }
            if (r.outcome == Outcome.PARTY_WIPE || s.party.none { it.hp > 0 }) break
        }
        run.games++
        if (won) run.wins++
        return s.party to fee
    }

    private fun bossFoe(b: Story.Boss, tuned: Boolean) = unit(b.foe, b.lv).let { if (tuned) BossTuning.fighter(it, b.id) else it }

    /** 调参用：给定一组加强，返回三种打法的胜率（%）。 */
    fun rates(questId: String, t: BossTuning.Tune, games: Int): List<Double> {
        val q = Story.QUESTS.indexOfFirst { it.id == questId }
        val b = Story.QUESTS[q].boss!!
        val base = unit(b.foe, b.lv)
        val hpMax = BossTuning.hp(base.hpMax, t)
        val foe = base.copy(hp = hpMax, hpMax = hpMax, atk = BossTuning.atk(base.atk, t), skills = BossTuning.skills(base.skills, t))
        return Play.values().map { play ->
            val run = Run()
            val m = market()
            for (starter in Campaign.starters) for (seed in 1..games)
                fight(party(starter, q), lvAt(q), foe, b.id, b.mech, false, play, seed, run, m, { era(q) })
            pct(run)
        }
    }

    private fun story(starter: String, q: Int, b: Story.Boss, tuned: Boolean, play: Play, games: Int): Run {
        val run = Run()
        val m = market()
        for (seed in 1..games) fight(party(starter, q), lvAt(q), bossFoe(b, tuned), b.id, b.mech, false, play, seed, run, m, { era(q) })
        return run
    }

    private fun replay(starter: String, q: Int, wins: Int, tuned: Boolean, games: Int): Run {
        val last = Story.QUESTS.size
        val b = ReplayRules.opponent(Story.QUESTS[q].id, starter, lvAt(last), wins)
        val run = Run()
        val m = market()
        val foe = unit(b.foe, b.lv).let { if (tuned) BossTuning.fighter(it, b.id) else it }
        for (seed in 1..games) fight(party(starter, last), lvAt(last), foe, b.id, b.mech, true, Play.SMART, seed, run, m, { era(last) })
        return run
    }

    private fun pct(r: Run) = 100.0 * r.wins / r.games

    @Test fun bossesAreRealFights() {
        val out = StringBuilder("# Boss 强度模拟（BossBalanceTest）\n\n")
        out.append("每位 Boss × 3 个开局 × 每种打法 300 局，满血开打。大招 = 出战角色最大体力的百分比，防御 ×0.55。\n\n")
        out.append("| Boss | 等级 vs 队伍 | 血量 旧 → 新 | 大招 | 打法 | 胜率 旧 → 新 | 平均回合 旧 → 新 | 每局倒下 旧 → 新 | 大招打倒/放出 |\n")
        out.append("|---|---|---|---|---|---|---|---|---|\n")
        val bad = mutableListOf<String>()
        for ((q, quest) in bosses) {
            val b = quest.boss!!
            val t = BossTuning.of(b.id)!!
            for (play in Play.values()) {
                val old = Run()
                val new = Run()
                for (starter in Campaign.starters) {
                    fun add(into: Run, r: Run) { into.games += r.games; into.wins += r.wins; into.turns += r.turns
                        into.kos += r.kos; into.ultKos += r.ultKos; into.ultSeen += r.ultSeen }
                    add(old, story(starter, q, b, false, play, 300))
                    add(new, story(starter, q, b, true, play, 300))
                }
                out.append("| ${b.foe}（${b.id}） | ${b.lv} vs ${lvAt(q)} | ${bossFoe(b, false).hpMax} → ${bossFoe(b, true).hpMax}" +
                    " | ${t.ultName} ${t.ultPct}%% | ${play.label} | %.0f%% → %.0f%% | %.1f → %.1f | %.2f → %.2f | %d/%d |\n".format(
                        pct(old), pct(new), old.turns.toDouble() / old.games, new.turns.toDouble() / new.games,
                        old.kos.toDouble() / old.games, new.kos.toDouble() / new.games, new.ultKos, new.ultSeen))
                if (play == Play.SMART && pct(new) < 55.0) bad += "${b.id} smart win ${pct(new)}% too hard"
                if (play == Play.RANDOM && pct(new) > 85.0 && t.ultPct >= 90) bad += "${b.id} random win ${pct(new)}% too easy"
            }
        }
        out.append("\n## 反复挑战（剧情打完的满编队伍、认真打，每局 300 × 3 开局）\n\n| Boss | 第 1 次（等级） | 第 6 次起（等级） |\n|---|---|---|\n")
        for ((q, quest) in bosses) {
            val r0 = Run(); val r5 = Run()
            for (starter in Campaign.starters) {
                replay(starter, q, 0, true, 300).let { r0.games += it.games; r0.wins += it.wins }
                replay(starter, q, 5, true, 300).let { r5.games += it.games; r5.wins += it.wins }
            }
            val last = Story.QUESTS.size
            out.append("| ${quest.boss!!.foe} | %.0f%%（%d） | %.0f%%（%d） |\n".format(pct(r0),
                ReplayRules.opponent(quest.id, "doubao", lvAt(last), 0).lv, pct(r5), ReplayRules.opponent(quest.id, "doubao", lvAt(last), 5).lv))
        }
        report(out)
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
    }

    /**
     * 消费节奏：主线每段之间在野外打 wilds 场（野怪 = 游戏里的 mkUnit 兜底卡，等级 = 队伍 + 0~3 − 2），
     * 打完把掉血的人在营地回满（$30/人）。三种花钱习惯：不开批量 / 每段开 1 次中批量 / 每场野战开 1 次中批量。
     * 记下走到每位 Boss 门口时的全队总消费。
     */
    @Test fun spendPacing() {
        val out = StringBuilder("\n# 消费节奏（走到 Boss 门口时的全队总消费，3 个开局取平均）\n\n")
        val habits = listOf("不开批量" to 0, "每段 1 次中批量" to 1, "每场野战 1 次中批量" to 2)
        for (wilds in listOf(3, 6)) {
            out.append("### 每段之间打 $wilds 场野怪\n\n| Boss | 门槛 | " + habits.joinToString(" | ") { it.first } + " |\n|---|---|" +
                habits.joinToString("") { "---|" } + "\n")
            val table = habits.map { (_, habit) -> Campaign.starters.map { pace(it, wilds, habit) } }
            for ((q, quest) in bosses) {
                val gate = BossGates.TABLE.firstOrNull { it.questId == quest.id }?.thresholdUsd ?: 0
                out.append("| ${quest.boss!!.foe} | \$${"%,d".format(gate)} | " + table.joinToString(" | ") { runs ->
                    val avg = runs.map { it.getValue(q) }.average()
                    val rank = runs.map { it.getValue(-q - 1) }.average()
                    "\$${"%,.0f".format(avg)}（最高档 %.1f）".format(rank)
                } + " |\n")
            }
            out.append("\n")
        }
        report(out)
    }

    /** 返回 quest 下标 → 走到该段时的总消费（美元）；-q-1 → 当时队里最高档位。 */
    private fun pace(starter: String, wilds: Int, habit: Int): Map<Int, Double> {
        val m = market()
        var total = 0L
        val res = mutableMapOf<Int, Double>()
        val rnd = Random(starter.hashCode())
        var hp = mapOf<String, Int>()
        for ((q, quest) in Story.QUESTS.withIndex()) {
            val ids = party(starter, q)
            val lv = lvAt(q)
            if (q > 0) for (w in 0 until wilds) {
                val run = Run()
                val strength = rnd.nextInt(4)
                val start = ids.map { id -> unit(id, lv).let { u -> u.copy(hp = hp[id]?.coerceAtMost(u.hpMax) ?: u.hpMax) } }
                    .map { if (it.hp <= 0) it.copy(hp = (it.hpMax * .5f).roundToInt()) else it }
                val (after, fee) = fight(ids, lv, unit(wildCard, (lv + strength - 2).coerceAtLeast(1)), null, null, true, Play.SMART,
                    rnd.nextInt(), run, m, { m.tier(it) }, drinks0 = 0, start = start)
                total += fee
                if (habit == 2) total += project(m, after.firstOrNull { it.hp > 0 }?.id ?: ids.first())
                // 回营地把掉血的人补满
                val hurt = after.count { it.hp < it.hpMax }
                total += 30L * hurt * Market.USD
                hp = after.associate { it.id to it.hpMax }
            }
            if (habit == 1 && q > 0) total += project(m, ids.first())
            if (quest.boss != null) {
                res[q] = total.toDouble() / Market.USD
                res[-q - 1] = ids.maxOf { m.tier(it) }.toDouble()
            }
        }
        return res
    }

    private fun project(m: Market, id: String): Long {
        val p = m.project(id, false, 1) ?: return 0
        m.charge(id, p.fee)
        return p.fee
    }

    private fun report(text: StringBuilder) {
        val file = File("build/boss-balance-report.md")
        file.parentFile.mkdirs()
        synchronized(BossBalanceTest::class.java) { file.appendText(text.toString()) }
        println(text)
    }
}
