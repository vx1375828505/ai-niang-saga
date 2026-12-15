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
                   var ultSeen: Int = 0, var revives: Int = 0)

    /** 调试：非 null 时记下每一步 */
    var trace: StringBuilder? = null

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
                      start: List<Fighter>? = null, revives0: Int = 0, capital: Int = -1, bossHit: Int = 0): Pair<List<Fighter>, Long> {
        val rnd = Random(seed)
        val engine = BattleEngine(rules, rnd)
        val choose = Random(seed * 31 + 7)
        var s = BattleState(start ?: ids.map { unit(it, teamLv) }, 0, foe, bossId, mech, sideFight = side, capital = capital,
            bossHit = bossHit, bossAtk0 = if (bossHit > 0) foe.atk else 0)
        s = s.copy(intent = engine.planReply(foe, false, 0))
        var drinks = if (play == Play.SMART) drinks0 else 0
        // 复活卡（不限次数，只受带了几张限制）：认真打时有人倒下、下回合不是大招、只剩一位或站场的快倒了，就把倒下的最强那位拉起来
        var bag = Bag().add(Items.REVIVE, if (play == Play.SMART) revives0 else 0).first
        var used = mapOf<String, Int>()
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
            // 只剩最后一位、或当前这位快倒了时才用（用卡占一回合，短仗里乱用反而亏）
            val alive = s.party.count { it.hp > 0 }
            val low = s.party[s.active].let { it.hp * 10 < it.hpMax * 3 }
            if (play == Play.SMART && !ultNext && bag.has(Items.REVIVE) && s.party.any { it.hp <= 0 } && (alive == 1 || low)) {
                val target = s.party.indices.filter { s.party[it].hp <= 0 }.maxBy { s.party[it].hpMax }
                val r = BattleItems.use(Items.REVIVE, s.party, target, bag, used)
                if (r.fail == null) {
                    bag = r.bag; used = r.used; run.revives++
                    s = s.copy(party = r.party)
                    val before = s.party.count { it.hp > 0 }
                    val (res, after) = engine.settleReply(s)
                    run.turns++
                    run.kos += before - after.party.count { it.hp > 0 }
                    s = after
                    if (res.outcome == Outcome.PARTY_WIPE || s.party.none { it.hp > 0 }) break
                    continue
                }
            }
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
            trace?.append("t$turn ${me.id} ${list[idx].skillId} -> foe ${after.foe.hp}/${after.foe.hpMax} party ${after.party.joinToString { "${it.id}:${it.hp}/${it.hpMax}" }} ${r.outcome}\n")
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

    /** 主线老板的市值觉醒：打败萨姆·奥特曼（AiBosses.CAPITAL_UNLOCK）之后的主线老板都有 */
    private fun storyCapital(q: Int): Int {
        val node = BossGates.TABLE.firstOrNull { it.questId == Story.QUESTS[q].id }?.nodeId ?: return -1
        val unlockQ = Story.QUESTS.indexOfFirst { it.id == AiBosses.of(AiBosses.CAPITAL_UNLOCK)!!.storyQuest }
        return if (q > unlockQ) AiBosses.capitalPower(node, WorldState(beaten = setOf(AiBosses.CAPITAL_UNLOCK))) else -1
    }

    private fun story(starter: String, q: Int, b: Story.Boss, tuned: Boolean, play: Play, games: Int, revives: Int = 0): Run {
        val run = Run()
        val m = market()
        // tuned = 新规则：走 AiBosses（校准血量、按百分比的普通招、市值觉醒），和游戏里打主线老板一样
        val node = BossGates.TABLE.first { it.questId == Story.QUESTS[q].id }.nodeId
        val w = WorldState(beaten = setOf(AiBosses.CAPITAL_UNLOCK))
        val foe = if (tuned) AiBosses.fighter(unit(b.foe, b.lv), node, w) else bossFoe(b, false)
        for (seed in 1..games) fight(party(starter, q), lvAt(q), foe, b.id, b.mech, false, play, seed, run, m, { era(q) },
            revives0 = revives, capital = if (tuned) storyCapital(q) else -1, bossHit = if (tuned) AiBosses.hitPct(node, w) else 0)
        return run
    }

    private fun add(into: Run, r: Run) { into.games += r.games; into.wins += r.wins; into.turns += r.turns
        into.kos += r.kos; into.ultKos += r.ultKos; into.ultSeen += r.ultSeen; into.revives += r.revives }

    /** 调参用：公司老板在某个额外血量倍数下，认真打不带卡的胜率（%） */
    fun companyRate(nodeId: String, extraHp: Float, games: Int): Double = pct(company(AiBosses.of(nodeId)!!, Play.SMART, games, 0, extraHp = extraHp))

    /** 调参用：(胜率 %, 平均回合)，认真打、不带卡；extraHp / extraAtk 乘在最终数值上 */
    fun bossStats(nodeId: String, extraHp: Float, hit: Int, games: Int): Pair<Double, Double> =
        company(AiBosses.of(nodeId)!!, Play.SMART, games, 0, extraHp = extraHp, hit = hit).let { pct(it) to it.turns.toDouble() / it.games }

    /** 文档用：认真打不带卡 / 带 3 张 / 随便打 / 连输 5 次后带 3 张 的胜率，和认真打平均回合 */
    fun summary(nodeId: String, games: Int): List<Double> {
        val b = AiBosses.of(nodeId)!!
        val smart = company(b, Play.SMART, games, 0)
        return listOf(pct(smart), pct(company(b, Play.SMART, games, 3)), pct(company(b, Play.RANDOM, games, 0)),
            pct(company(b, Play.SMART, games, 3, AiBosses.MAX_LOSS_STACKS)), smart.turns.toDouble() / smart.games)
    }

    /**
     * 任意 AI 老板（主线老板也走 AiBosses 这条路，和游戏里一样）：队伍按它相当的主线段，满血开打。
     * 市值觉醒按「已开启」算（萨姆·奥特曼之后），GPT 发布会和萨姆·奥特曼本人没有。
     */
    private fun company(b: AiBosses.AiBoss, play: Play, games: Int, revives: Int, losses: Int = 0, extraHp: Float = 1f,
                        hit: Int = -1): Run {
        val q = maxOf(b.storyUnlock, AiBosses.stageFor(b.thresholdUsd)).coerceIn(1, Story.QUESTS.size - 1).let { st ->
            if (b.storyQuest != null) Story.QUESTS.indexOfFirst { it.id == b.storyQuest } else st }
        val sb = b.storyQuest?.let { id -> Story.QUESTS.first { it.id == id }.boss }
        val w = WorldState(beaten = setOf(AiBosses.CAPITAL_UNLOCK), bossLosses = if (losses > 0) mapOf(b.nodeId to losses) else emptyMap())
        val foe = AiBosses.fighter(unit(b.foe, b.level), b.nodeId, w).let { f ->
            val hp = (f.hpMax * extraHp).roundToInt().coerceAtLeast(1)
            f.copy(hp = hp, hpMax = hp) }
        val bossHit = if (hit >= 0) hit else AiBosses.hitPct(b.nodeId, w)
        val capital = if (b.nodeId == AiBosses.CAPITAL_UNLOCK || b.storyQuest == "launch2022") -1 else AiBosses.capitalPower(b.nodeId, w)
        val run = Run()
        for (starter in Campaign.starters) {
            val m = market()
            for (seed in 1..games) fight(party(starter, q), lvAt(q), foe, sb?.id, sb?.mech ?: AiBosses.mech(b.nodeId), false, play, seed, run, m,
                { era(q) }, revives0 = revives, capital = capital, bossHit = bossHit)
        }
        return run
    }

    /**
     * 全部 AI 老板（公司老板）：三种打法 + 认真打带 3 张复活卡 + 连输 5 次后。
     * 公司老板没有剧情 mech 的 bossId，用 AiBosses.mech 的专属机制。
     */
    @Test fun companyBossesAreRealFights() {
        val out = StringBuilder("\n# 公司 AI 老板（每种 200 局 × 3 开局，满血开打）\n\n")
        out.append("| 老板 | ★ | 门票 | 等级 vs 队伍 | 机制 | 随便打 | 会防大招 | 认真打 | 认真打+3 复活卡（平均用掉） | 连输 5 次后（+3 卡） |\n")
        out.append("|---|---|---|---|---|---|---|---|---|---|\n")
        val bad = mutableListOf<String>()
        for (b in AiBosses.ALL.filter { it.storyQuest == null }.sortedBy { it.thresholdUsd }) {
            val q = maxOf(b.storyUnlock, AiBosses.stageFor(b.thresholdUsd)).coerceIn(1, Story.QUESTS.size - 1)
            val r = Play.values().map { company(b, it, 200, 0) }
            val rev = company(b, Play.SMART, 200, 3)
            val hard = company(b, Play.SMART, 200, 3, AiBosses.MAX_LOSS_STACKS)
            out.append("| ${b.company}（${b.nodeId}） | ${b.stars} | ${Economy.fmtUsdZh(b.ticketRealUsd)} | ${b.level} vs ${lvAt(q)} | ${BossKits.of(b.nodeId)!!.mech} | " +
                r.joinToString(" | ") { "%.0f%%".format(pct(it)) } + " | %.0f%%（%.1f） | %.0f%% |\n".format(pct(rev),
                    rev.revives.toDouble() / rev.games, pct(hard)))
            // 按身价分大小老板：带 3 张复活卡认真打要过得去；不带卡认真打不能稳赢（身价越高越难）；随便打赢不了几次
            if (pct(rev) < 35.0) bad += "${b.nodeId} smart+revive ${pct(rev)}% too hard"
            if (pct(r[2]) > 88.0 - 10.0 * b.stars) bad += "${b.nodeId} smart ${pct(r[2])}% too easy for ${b.stars} stars"
            if (pct(r[0]) > 50.0) bad += "${b.nodeId} random ${pct(r[0])}% too easy"
        }
        report(out)
        assertTrue(bad.joinToString("\n"), bad.isEmpty())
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
        val withCards = StringBuilder("\n## 主线老板：认真打 + 复活卡（不限次数，看带几张）\n\n| Boss | 0 张 | 3 张（平均用掉） | 6 张（平均用掉） | 连输 5 次后 +6 张 |\n|---|---|---|---|---|\n")
        val bad = mutableListOf<String>()
        for ((q, quest) in bosses) {
            val b = quest.boss!!
            val t = BossTuning.of(b.id)!!
            for (play in Play.values()) {
                val old = Run()
                val new = Run()
                for (starter in Campaign.starters) {
                    add(old, story(starter, q, b, false, play, 300))
                    add(new, story(starter, q, b, true, play, 300))
                }
                out.append("| ${b.foe}（${b.id}） | ${b.lv} vs ${lvAt(q)} | ${bossFoe(b, false).hpMax} → ${bossFoe(b, true).hpMax}" +
                    " | ${t.ultName} ${t.ultPct}%% | ${play.label} | %.0f%% → %.0f%% | %.1f → %.1f | %.2f → %.2f | %d/%d |\n".format(
                        pct(old), pct(new), old.turns.toDouble() / old.games, new.turns.toDouble() / new.games,
                        old.kos.toDouble() / old.games, new.kos.toDouble() / new.games, new.ultKos, new.ultSeen))
                if (play == Play.RANDOM && pct(new) > 85.0 && t.ultPct >= 90) bad += "${b.id} random win ${pct(new)}% too easy"
            }
            val c = listOf(0, 3, 6).map { n -> Run().also { r -> Campaign.starters.forEach { add(r, story(it, q, b, true, Play.SMART, 300, n)) } } }
            val node = BossGates.TABLE.first { it.questId == quest.id }.nodeId
            val lostFive = Run().also { r -> Campaign.starters.forEach { st ->
                val lw = WorldState(beaten = setOf(AiBosses.CAPITAL_UNLOCK), bossLosses = mapOf(node to AiBosses.MAX_LOSS_STACKS))
                val foe = AiBosses.fighter(unit(b.foe, b.lv), node, lw)
                val m = market()
                for (seed in 1..300) fight(party(st, q), lvAt(q), foe, b.id, b.mech, false, Play.SMART, seed, r, m, { era(q) }, revives0 = 6,
                    capital = storyCapital(q), bossHit = AiBosses.hitPct(node, lw))
            } }
            withCards.append("| ${b.foe}（${b.id}） | %.0f%% | %.0f%%（%.1f） | %.0f%%（%.1f） | %.0f%% |\n".format(pct(c[0]), pct(c[1]),
                c[1].revives.toDouble() / c[1].games, pct(c[2]), c[2].revives.toDouble() / c[2].games, pct(lostFive)))
            // 按身价分档：认真打不带卡只能赢一部分（新手战 GPT 除外）；带 6 张卡要明显更稳；黄仁勋最难
            if (pct(c[2]) < 45.0) bad += "${b.id} smart+6 revives ${pct(c[2])}% too hard"
            if (pct(c[0]) < 15.0) bad += "${b.id} smart ${pct(c[0])}% too hard"
            if (b.id != "launch2022" && b.id != "jensen2026" && pct(c[0]) > 75.0) bad += "${b.id} smart ${pct(c[0])}% too easy"
            if (b.id == "jensen2026" && pct(c[0]) > 35.0) bad += "jensen smart without revives ${pct(c[0])}% too easy"
        }
        out.append(withCards)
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

    /**
     * 门票节奏（2026-12-15「两套体系」）：货币 = 所有 AI 娘个人消费之和（Market.total，营地回血不算），
     * 买门票扣掉（paid）。主线每段之间打 6 场野怪；走到主线老板门口钱不够就在当地继续打野怪攒，
     * 按最近 20 场野战的平均进账估算还要打几场。打完主线后，按满级每场野战的进账估算公司老板门票要几场。
     */
    @Test fun ticketPacing() {
        val out = StringBuilder("\n# 门票节奏（玩家总金额 = AI 娘消费之和，门票每次都扣；3 个开局平均）\n\n")
        val habits = listOf("不开批量" to 0, "每段 1 次中批量" to 1, "每场野战 1 次中批量" to 2)
        val tickets = Story.QUESTS.withIndex().filter { it.value.boss != null }.map { (q, quest) ->
            q to AiBosses.of(BossGates.TABLE.first { it.questId == quest.id }.nodeId)!!
        }
        out.append("| 主线老板 | 门票 | " + habits.joinToString(" | ") { "${it.first}：到门口余额 / 还要打几场" } + " |\n|---|---|" +
            habits.joinToString("") { "---|" } + "\n")
        val runs = habits.map { (_, habit) -> Campaign.starters.map { ticketRun(it, habit, tickets) } }
        for ((i, t) in tickets.withIndex()) {
            out.append("| ${t.second.company}（${t.second.nodeId}） | \$${"%,d".format(t.second.thresholdUsd)} | " + runs.joinToString(" | ") { r ->
                val bal = r.map { it.arrive[i] }.average()
                val extra = r.map { it.extra[i] }.average()
                "\$${"%,.0f".format(bal)} / ${"%,.0f".format(extra)}"
            } + " |\n")
        }
        out.append("\n满级每场野战平均进账：" + habits.indices.joinToString("，") { h ->
            "${habits[h].first} \$${"%,.0f".format(runs[h].map { it.perFight }.average())}" } + "\n\n")
        out.append("| 公司老板 | 门票 | " + habits.joinToString(" | ") { "${it.first}：满级要打几场" } + " |\n|---|---|" +
            habits.joinToString("") { "---|" } + "\n")
        for (b in AiBosses.ALL.filter { it.storyQuest == null }.sortedBy { it.thresholdUsd }) {
            out.append("| ${b.company} | \$${"%,d".format(b.thresholdUsd)} | " + habits.indices.joinToString(" | ") { h ->
                "%,.0f".format(b.thresholdUsd / runs[h].map { it.perFight }.average().coerceAtLeast(0.01)) } + " |\n")
        }
        out.append("\n复活卡：商店 \$${Economy.ware(Items.REVIVE)!!.priceUsd} 一张；期望掉落 野怪 ${Loot.expected(Loot.Source.WILD, Items.REVIVE)} 张/场、" +
            "精英 ${Loot.expected(Loot.Source.ELITE, Items.REVIVE)} 张/场。\n")
        report(out)
    }

    private class TicketRun(val arrive: MutableList<Double> = mutableListOf(), val extra: MutableList<Double> = mutableListOf(),
                            var perFight: Double = 0.0)

    private fun ticketRun(starter: String, habit: Int, tickets: List<Pair<Int, AiBosses.AiBoss>>): TicketRun {
        val m = market()
        val rnd = Random(starter.hashCode() * 7 + habit)
        var paid = 0L
        var virtual = 0L // 估算出来的「再打几场」攒的钱（不真的模拟，档位不跟着涨）
        val recent = ArrayDeque<Long>()
        val res = TicketRun()
        fun wild(ids: List<String>, lv: Int): Long {
            val before = m.total()
            val run = Run()
            fight(ids, lv, unit(wildCard, (lv + rnd.nextInt(4) - 2).coerceAtLeast(1)), null, null, true, Play.SMART, rnd.nextInt(), run, m,
                { m.tier(it) }, drinks0 = 0)
            if (habit == 2) project(m, ids.first())
            val got = m.total() - before
            recent.addLast(got); if (recent.size > 20) recent.removeFirst()
            return got
        }
        for ((q, _) in Story.QUESTS.withIndex()) {
            val ids = party(starter, q)
            if (q > 0) repeat(6) { wild(ids, lvAt(q)) }
            if (habit == 1 && q > 0) project(m, ids.first())
            val t = tickets.firstOrNull { it.first == q }?.second ?: continue
            val bal = m.total() + virtual - paid
            res.arrive += bal.toDouble() / Market.USD
            val gap = t.thresholdNano - bal
            if (gap > 0) {
                val avg = recent.average().coerceAtLeast(1.0)
                res.extra += Math.ceil(gap / avg)
                virtual += gap
            } else res.extra += 0.0
            paid += t.thresholdNano
        }
        val last = Story.QUESTS.size - 1
        val ids = party(starter, last)
        res.perFight = (1..30).map { wild(ids, lvAt(last)) }.average() / Market.USD
        return res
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
