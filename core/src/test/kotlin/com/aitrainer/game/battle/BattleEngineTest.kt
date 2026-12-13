package com.aitrainer.game.battle

import com.aitrainer.game.AiTrainerGame.CardDef
import com.aitrainer.game.AiTrainerGame.Mon
import com.aitrainer.game.AiTrainerGame.Skill
import com.aitrainer.game.Market
import com.aitrainer.game.MarketMoment
import com.aitrainer.game.Story
import com.aitrainer.game.Support
import com.badlogic.gdx.utils.JsonReader
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

/**
 * 锁住旧数值：Legacy 是 v1.5.0 AiTrainerGame 里 playerAttack / afterPlayerHit / foeAttack /
 * afterCounter / endTurn / planReply / calcDmg 的逐行照搬（动画回调按播放顺序立即执行）。
 * 同一个随机种子下，引擎和旧代码的伤害、血量、费用、回合、意图和剩余随机序列必须完全一致。
 */
class BattleEngineTest {
    private fun content(name: String) = File("../content/$name.json").readText()
    // 对照的是旧代码：旧代码没有连击 / 分段 / 格挡反击，这里把 market.json 里打开的 kit 全部关掉，逐位锁住旧数值。
    private val market = Market(content("market")).apply {
        for ((id, p) in profiles.toList()) profiles[id] = p.copy(skills = p.skills.mapValues { it.value.copy(kit = MoveKit.NONE) })
    }
    private val cards = mutableMapOf<String, CardDef>()
    private val chart = mutableMapOf<String, Map<String, Float>>()
    private val domestic = mutableSetOf<String>()
    private var dmgFactor = 0.8f

    init {
        val root = JsonReader().parse(content("cards"))
        root.get("rules")?.let { dmgFactor = it.getFloat("dmgFactor", 0.8f) }
        root.get("chart")?.forEach { row -> chart[row.name] = row.associate { it.name to it.asFloat() } }
        root.get("cards").forEach { item ->
            val st = item.get("stats")
            val skills = item.get("skills")?.map { sk ->
                Skill(sk.getString("id", "sk"), sk.getString("name", "攻击"), sk.getInt("pw", 30), sk.getInt("cost", 0),
                    sk.getFloat("acc", 1f), sk.getString("eff", null), sk.getString("risk", null), sk.getString("line", ""))
            }.orEmpty() + Skill("signature", "", 92, 0, 1f, null, null, "")
            val id = item.getString("id")
            if (item.getString("faction", "") in listOf("bigco", "newco") || id in listOf("moss", "ascend")) domestic.add(id)
            cards[id] = CardDef(id, item.getString("name", id), item.getString("type", "流量"), item.getString("art", id),
                st.getInt("hp", 200), st.getInt("atk", 100), st.getInt("df", 80), st.getInt("spd", 60), skills)
        }
        Story.PEOPLE.forEach { p ->
            cards[p.id] = CardDef(p.id, p.id, p.type, p.id, p.hp, p.atk, p.df, p.spd,
                p.skills.map { Skill(it.id, it.name, it.pw, 0, it.acc, it.eff, null, "") })
        }
    }

    private val rules get() = BattleRules(chart, dmgFactor, domestic, Story.ACCUSED)

    private fun mkUnit(id: String, lv: Int): Mon {
        val def = cards.getValue(id)
        val g = 1f + (lv - 1) * 0.06f
        val hpMax = ((def.hp * 0.25f + 300f) * g).roundToInt()
        return Mon(def, lv, hpMax, hpMax, ((def.atk * 0.5f + 65f) * g).roundToInt(), ((def.df * 0.5f + 50f) * g).roundToInt())
    }

    private fun quote(id: String, sk: Skill, optimize: Boolean = false) =
        market.quote(id, sk.id, if (id in Support.ids) 3 else market.tier(id), optimize)

    // ------------------------------------------------------------------ 旧代码（照搬）
    private inner class Legacy(val party: MutableList<Mon>, var foe: Mon, val mech: String?, val bossId: String?,
                               val sideFight: Boolean, val rnd: Random, var budgetLeft: Long) {
        var activeIdx = 0
        var turn = 0; var intent = 0; var focused = false; var guarded = false; var exposed = false
        var shield = false; var recovery = false; var lastMove = ""; var bossBack = false
        val charges = mutableListOf<Long>()
        val hits = mutableListOf<Int>()
        var won = false; var ended = false

        fun supports() = party.filter { it.hp > 0 && it.def.id in Support.ids }.map { it.def.id }.toSet()
        fun dangerous() = turn % 3 == 2
        fun typeMul(a: String, b: String) = chart[a]?.get(b) ?: 1f
        fun calcDmg(src: Mon, tgt: Mon, sk: Skill): Int {
            if (sk.pw <= 0) return 0
            var d = sk.pw * (src.atk.toFloat() / max(10, tgt.df)) * dmgFactor * typeMul(src.def.type, tgt.def.type)
            d *= 0.9f + rnd.nextFloat() * 0.16f
            if (party.any { it === src }) d *= 1.4f
            if (party.any { it === tgt }) d *= 0.65f
            return max(1, d.roundToInt())
        }
        fun planReply() {
            val moves = foe.def.skills
            val count = moves.size - if (moves.last().id == "signature") 1 else 0
            val choices = (0 until count).filter { moves[it].pw > 0 || (!recovery && turn > 0 && moves[it].eff != "miss") }
            intent = choices.randomOrNull(rnd) ?: 0
        }
        fun playerAttack(sk: Skill, q: Market.Quote, batch: Market.Project? = null, tactic: MarketMoment.Tactic? = null) {
            val me = party[activeIdx]; val target = foe
            if (me.status == "ban") { me.status = null; foeAttack(); return }
            val id = me.def.id
            val amount = batch?.fee ?: q.fee
            charges += amount
            budgetLeft -= amount
            if (budgetLeft <= 0) { ended = true; return }
            val bonus = when (q.move.effect) {
                "open" -> if (turn == 0) 1.4f else 1f
                "clutch" -> if (me.hp * 2 <= me.hpMax) 1.5f else 1f
                "press" -> if (target.hp * 2 > target.hpMax) 1.3f else 1f
                "counter" -> if (dangerous()) 1.35f else 1f
                "finish","finale" -> if (target.hp * 2 <= target.hpMax) 1.45f else 1f
                "chain" -> if (lastMove.isNotEmpty() && lastMove != "$id.${sk.id}") 1.22f else 1f
                else -> 1f
            }
            val attack = sk.copy(pw = SkillSheet.power(id, sk, q.tier))
            val image = id == "stability" || id == "comfyui" || (id == "gpt" && sk.id == "guard")
            val boost = Support.bonus(supports(), turn, image, market.effort, id in domestic)
            val dmg = (calcDmg(me, target, attack) * q.power * bonus * (1f + boost) *
                (if (shield && q.move.effect != "pierce") .65f else 1f) * (if (batch != null) 1.25f else 1f) * (tactic?.power ?: 1f) *
                (if (focused) 1.3f else 1f) * (if (exposed) 1.2f else 1f)).roundToInt()
            hits += dmg
            shield = false
            focused = q.move.effect == "focus" || q.move.effect == "brace"
            exposed = q.move.effect == "break" || q.move.effect == "finale"
            guarded = q.move.effect == "guard" || q.move.effect == "brace"
            lastMove = "$id.${sk.id}"
            if (q.move.effect == "mend") me.hp = min(me.hpMax, me.hp + max(1,me.hpMax*8/100))
            target.hp = max(0, target.hp - dmg)
            afterPlayerHit(target, tactic)
        }
        fun afterPlayerHit(target: Mon, tactic: MarketMoment.Tactic?) {
            if (target.hp <= 0) {
                if (mech == "comeback" && !bossBack) { bossBack = true; target.hp = target.hpMax; endTurn(); return }
                won = true; return
            }
            if (tactic == MarketMoment.Tactic.PAUSE) { guarded = false; endTurn() } else foeAttack(tactic?.counter ?: 1f)
        }
        fun endTurn() {
            val allies = supports()
            for (unit in party) unit.hp += Support.heal(allies, turn, unit.hp, unit.hpMax)
            turn++
            planReply()
            val f = foe
            if (f.hp <= 0) return
            when (mech) {
                "viral" -> f.atk = (f.atk * 1.04f).roundToInt()
                "statute" -> f.atk = max(20, (f.atk * 0.9f).roundToInt())
            }
        }
        fun foeAttack(counter: Float = 1f) {
            val me = party[activeIdx]; val target = foe
            if (Support.silence(supports(), turn)) { guarded = false; endTurn(); return }
            if (mech == "busy" && rnd.nextFloat() < 0.3f) { endTurn(); return }
            val sk = target.def.skills[intent]
            recovery = sk.pw == 0
            val power = (if (dangerous()) 1.35f else 1f) * (if (sideFight && bossId != null) 1.25f else 1f)
            var dmg = (calcDmg(target, me, sk) * counter * power).roundToInt()
            val accused = mech == "distill" && me.def.id in Story.ACCUSED
            if (accused) dmg = (dmg * 1.5f).roundToInt()
            if (guarded) dmg = (dmg * .55f).roundToInt()
            guarded = false
            if (sk.pw == 0) {
                if (sk.eff == "heal") target.hp = min(target.hpMax,target.hp+max(1,target.hpMax/10)) else shield = true
            } else me.hp = max(0, me.hp - dmg)
            if (accused && sk.pw > 0 && me.hp > 0 && me.status == null && rnd.nextFloat() < 0.4f) me.status = "ban"
            endTurn()
            if (me.hp <= 0) {
                val nextAlive = party.indexOfFirst { it.hp > 0 }
                if (nextAlive >= 0) activeIdx = nextAlive
            }
        }
    }

    // ------------------------------------------------------------------ 新引擎的驱动
    private inner class Driver(party: List<Mon>, foe: Mon, val mech: String?, val bossId: String?, val sideFight: Boolean,
                               seed: Int, var budgetLeft: Long) {
        val rnd = Random(seed)
        val engine = BattleEngine(rules, rnd)
        var state = BattleState(party.map(::fighter), 0, fighter(foe), bossId, mech, sideFight = sideFight)
        val results = mutableListOf<BattleResult>()
        fun fighter(m: Mon) = Fighter(m.def.id, m.def.type, m.hp, m.hpMax, m.atk, m.df, m.status, m.statusTurn, m.def.skills)
        fun start() { state = state.copy(intent = engine.planReply(state.foe, state.recovery, state.turn)) }
        fun move(sk: Skill, q: Market.Quote, batch: Market.Project? = null, tactic: MarketMoment.Tactic? = null): BattleResult {
            val (r, after) = engine.settleMove(state,
                BattleEngine.PlayerMove(SkillSheet.from(state.party[state.active].id, sk, q, market.effort), batch?.times, batch?.fee, tactic),
                budgetLeft)
            r.playerCast?.charge?.let { budgetLeft -= it.amountNanoUsd }
            var next = after
            if (next.party[next.active].hp <= 0) {
                val alive = next.party.indexOfFirst { it.hp > 0 }
                if (alive >= 0) next = next.copy(active = alive)
            }
            state = next
            results += r
            return r
        }
    }

    private fun assertSame(why: String, old: Legacy, new: Driver) {
        val s = new.state
        assertEquals("$why foe hp", old.foe.hp, s.foe.hp)
        assertEquals("$why foe atk", old.foe.atk, s.foe.atk)
        assertEquals("$why party hp", old.party.map { it.hp }, s.party.map { it.hp })
        assertEquals("$why status", old.party.map { it.status }, s.party.map { it.status })
        assertEquals("$why active", old.activeIdx, s.active)
        assertEquals("$why turn", old.turn, s.turn)
        assertEquals("$why intent", old.intent, s.intent)
        assertEquals("$why shield", old.shield, s.shield)
        assertEquals("$why guarded", old.guarded, s.guarded)
        assertEquals("$why flags", listOf(old.focused, old.exposed, old.recovery, old.bossBack, old.lastMove),
            listOf(s.focused, s.exposed, s.recovery, s.bossBack, s.lastMove))
        assertEquals("$why charges", old.charges, new.results.mapNotNull { it.playerCast?.charge?.amountNanoUsd })
        assertEquals("$why hits", old.hits, new.results.mapNotNull { r -> r.playerCast?.takeIf { !it.banned && r.outcome != Outcome.BUDGET_END }?.damage })
        assertEquals("$why random stream", old.rnd.nextLong(), new.rnd.nextLong())
    }

    private fun pair(seed: Int, ids: List<String>, foeId: String, lv: Int, mech: String?, sideFight: Boolean = false,
                     budget: Long = 1_000_000 * Market.USD): Pair<Legacy, Driver> {
        val old = Legacy(ids.map { mkUnit(it, lv) }.toMutableList(), mkUnit(foeId, lv + 2), mech,
            if (mech != null) "boss" else null, sideFight, Random(seed), budget)
        val new = Driver(ids.map { mkUnit(it, lv) }, mkUnit(foeId, lv + 2), mech, if (mech != null) "boss" else null,
            sideFight, seed, budget)
        old.planReply()
        new.start()
        return old to new
    }

    @Test fun doubaoNormalAttack() {
        for (seed in 1..40) {
            val (old, new) = pair(seed, listOf("doubao"), "deepseek", 8, null)
            val sk = cards.getValue("doubao").skills.first()
            val q = quote("doubao", sk)
            old.playerAttack(sk, q)
            val r = new.move(sk, q)
            assertSame("seed $seed", old, new)
            val c = requireNotNull(r.playerCast)
            assertEquals(q.fee, c.charge?.amountNanoUsd)
            assertEquals(q.tier, c.modelTier)
            val hit = r.beats.single { it.castId == c.castId && it.kind == BeatKind.DAMAGE }
            assertEquals(c.damage, hit.hpBefore - hit.hpAfter)
            assertEquals(Side.FOE, hit.targetSide)
            r.foeCast?.let { f -> assertNull(f.charge); assertTrue(r.casts.indexOf(f) > r.casts.indexOf(c)) }
        }
    }

    @Test fun gptImageMove() {
        val guard = cards.getValue("gpt").skills.first { it.id == "guard" }
        assertEquals(0, guard.pw)
        for (seed in 1..40) {
            val (old, new) = pair(seed, listOf("gpt", "comfyui"), "kimi", 10, null)
            val q = quote("gpt", guard)
            assertEquals("GPT-Image-2.5", q.model)
            old.playerAttack(guard, q)
            val r = new.move(guard, q)
            assertSame("seed $seed", old, new)
            val c = requireNotNull(r.playerCast)
            assertTrue("image move hits", c.damage > 0)
            assertEquals(.25f, c.boost, 1e-6f)
            val sheet = SkillSheet.from("gpt", guard, q, market.effort)
            assertEquals(68, sheet.power)
            assertTrue(sheet.image)
        }
    }

    @Test fun bossSelfShield() {
        val coat = cards.getValue("jensen").skills.indexOfFirst { it.id == "coat" }
        for (seed in 1..30) {
            val (old, new) = pair(seed, listOf("doubao"), "jensen", 20, "comeback")
            old.intent = coat
            new.state = new.state.copy(intent = coat)
            val sk = cards.getValue("doubao").skills.first()
            val q = quote("doubao", sk)
            old.playerAttack(sk, q)
            val r1 = new.move(sk, q)
            assertSame("seed $seed turn 1", old, new)
            val up = r1.beats.single { it.kind == BeatKind.SHIELD_UP }
            assertEquals(up.actorId, up.targetId)
            assertEquals("jensen", up.targetId)
            assertEquals(Side.FOE, up.targetSide)
            assertTrue(new.state.shield)
            old.playerAttack(sk, q)
            val r2 = new.move(sk, q)
            assertSame("seed $seed turn 2", old, new)
            val c = requireNotNull(r2.playerCast)
            val broke = r2.beats.single { it.kind == BeatKind.SHIELD_BREAK && it.targetSide == Side.FOE }
            assertEquals(Phase.START, broke.phase)
            assertEquals(c.castId, broke.castId)
        }
    }

    /** 随机多回合：各种 Boss 机制、辅助、批量、战术、思考档、预算用尽，逐回合和旧代码比对。 */
    @Test fun fuzzMatchesLegacy() {
        val mechs = listOf(null, "viral", "statute", "busy", "distill", "comeback")
        val rosters = listOf(listOf("doubao", "suno", "unisound"), listOf("deepseek", "rwkv", "ollama"),
            listOf("kimi", "moss", "ascend", "gpt"), listOf("claude", "comfyui", "minimax"))
        val foes = listOf("gpt", "claude", "liang", "altman", "musk", "jensen", "kimi")
        val tactics = listOf(null, null, MarketMoment.Tactic.PUSH, MarketMoment.Tactic.PAUSE, MarketMoment.Tactic.SPLIT)
        for (seed in 1..300) {
            val pick = Random(seed * 31)
            val ids = rosters[pick.nextInt(rosters.size)]
            val mech = mechs[pick.nextInt(mechs.size)]
            val budget = if (seed % 10 == 0) 5 * Market.USD else 1_000_000 * Market.USD
            val (old, new) = pair(seed, ids, foes[pick.nextInt(foes.size)], 4 + pick.nextInt(20), mech, seed % 7 == 0, budget)
            for (step in 0 until 12) {
                if (old.won || old.ended || old.party.none { it.hp > 0 }) break
                market.effort = pick.nextInt(4)
                val me = old.party[old.activeIdx]
                val id = me.def.id
                val sk = me.def.skills[pick.nextInt(me.def.skills.size)]
                val optimize = "ollama" in old.supports()
                val batch = if (sk.id == "signature" && pick.nextInt(3) == 0) market.project(id, optimize, pick.nextInt(3)) else null
                val q = batch?.unit ?: quote(id, sk, optimize)
                val tactic = if (step == 0) tactics[pick.nextInt(tactics.size)] else null
                old.playerAttack(sk, q, batch, tactic)
                val r = new.move(sk, q, batch, tactic)
                assertSame("seed $seed step $step", old, new)
                if (old.won) assertEquals(Outcome.FOE_DOWN, r.outcome)
                if (old.ended) assertEquals(Outcome.BUDGET_END, r.outcome)
                for (b in r.beats) when (b.kind) {
                    BeatKind.DAMAGE -> assertEquals(b.amount.coerceAtMost(b.hpBefore), b.hpBefore - b.hpAfter)
                    BeatKind.HEAL -> assertEquals(b.amount, b.hpAfter - b.hpBefore)
                    else -> {}
                }
                assertEquals(r.beats.indices.toList(), r.beats.map { it.index })
                assertTrue(r.casts.count { it.charge != null } <= 1)
            }
        }
        market.effort = 1
    }

    /** 敌方回击单独结算（喝饮料后）也和旧代码一致。 */
    @Test fun replyOnly() {
        for (seed in 1..40) {
            val (old, new) = pair(seed, listOf("kimi"), "claude", 12, "distill")
            old.foeAttack()
            val (r, after) = new.engine.settleReply(new.state)
            new.state = after
            new.results += r
            assertNull(r.playerCast)
            assertSame("seed $seed", old, new)
        }
    }

    @Test fun previewUsesNoRandom() {
        val rnd = Random(7)
        val engine = BattleEngine(rules, rnd)
        val sk = cards.getValue("claude").skills.last()
        val sheet = SkillSheet.of(market, "claude", sk, 5, optimize = false)
        assertEquals(92 + 5 * 6, sheet.power)
        val range = sheet.damageRange(200, 150, 1f, dmgFactor)
        assertTrue(range.first in 1..range.last)
        assertEquals(Random(7).nextLong(), rnd.nextLong())
        assertNotNull(engine)
    }
}
