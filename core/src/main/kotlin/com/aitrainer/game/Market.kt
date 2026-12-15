package com.aitrainer.game

import com.aitrainer.game.battle.MoveKit
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.utils.JsonReader
import java.math.BigDecimal
import kotlin.math.roundToLong

/** All balances are integer nanodollars. Prices are in USD per million tokens. */
class Market(raw: String) {
    companion object {
        const val USD = 1_000_000_000L
        val gates = longArrayOf(0, 10_000, 100_000, 200_000, 300_000, 400_000,
            500_000, 600_000, 700_000, 800_000, 900_000, 1_000_000)
        fun money(n: Long) = BigDecimal.valueOf(n, 9).stripTrailingZeros().toPlainString()
    }

    data class Model(val name: String, val input: Double, val output: Double)
    /** kit：连击 / 分段受击 / 格挡反击等附加效果，招式数组第 5 项，默认全关。 */
    data class Move(val input: Int, val output: Int, val fx: String, val effect: String, val variant: Int = 0,
                    val kit: MoveKit = MoveKit.NONE)
    data class Profile(val color: Color, val titles: List<String>, val models: List<Model>, val skills: Map<String, Move>)
    data class Quote(val model: String, val move: Move, val input: Int, val output: Int,
                     val fee: Long, val power: Float, val tier: Int, val local: Boolean)

    val profiles = linkedMapOf<String, Profile>()
    private val balances = mutableMapOf<String, Long>()
    var effort = 1

    init {
        for (row in JsonReader().parse(raw)) {
            val models = row.get("models").map { m ->
                val name = m.getString(0).substringAfter('/').replace("gpt-", "GPT-")
                    .replace("-astra", " Astra").replace("-sol", " Sol")
                // Seed Pro is quoted in yuan. Fixed game exchange rate: CNY 7 per USD.
                val rate = if (name == "Seed 2.1 Pro") 7.0 else 1.0
                Model(name, m.getDouble(1) / rate, m.getDouble(2) / rate)
            }
            val moves = row.get("skills").associate { m ->
                m.name to Move(m.getInt(0), m.getInt(1), m.getString(2), m.getString(3), (row.name + "." + m.name).hashCode().ushr(1),
                    MoveKit.parse(m.get(4)))
            }
            profiles[row.name] = Profile(Color.valueOf(row.getString("color")), row.get("titles")?.asStringArray()?.toList() ?: emptyList(), models, moves)
        }
    }

    fun spent(id: String) = balances[id] ?: 0L
    /** 玩家累计消费总金额 = 所有 AI 娘个人累计消费之和（老板 2026-12-15「两套体系」）。只涨不减；花掉的部分记在 WorldState.paidNano。 */
    fun total(): Long = balances.values.fold(0L) { a, b -> a + b }
    fun tier(id: String) = gates.indexOfLast { spent(id) >= it * USD }
    /** The live tier uses actual progress. Other previews start at that tier's floor. */
    fun castsToNext(id: String, q: Quote): Long? {
        val next = gates.getOrNull(q.tier + 1) ?: return null
        if (q.fee <= 0L) return null
        val start = if (tier(id) == q.tier) spent(id) else gates[q.tier] * USD
        return 1L + (next * USD - start - 1L) / q.fee
    }

    /** Repeat one player's signature workload. Every unit is priced at the same pre-cast tier.
     * A batch stops at the first threshold, including the unit which crosses it. */
    data class Project(val unit: Quote, val times: Long) {
        val fee = unit.fee * times
        val input = unit.input * times
        val output = unit.output * times
        fun fits(remaining: Long) = fee < remaining
    }

    fun project(id: String, optimize: Boolean, size: Int): Project? {
        val q = quote(id, "signature", optimize = optimize)
        val untilNext = castsToNext(id, q) ?: return null
        val interval = (gates[q.tier+1] - gates[q.tier]) * USD
        val limit = interval / listOf(100L, 10L, 4L)[size]
        val count = minOf(untilNext, 1L + (limit - 1L) / q.fee)
        return Project(q, count)
    }

    fun charge(id: String, amount: Long) {
        if (id in Support.ids) return
        balances[id] = spent(id) + amount
    }
    fun encode() = balances.entries.joinToString("|") { "${it.key}:${it.value}" }
    fun restore(data: String) {
        balances.clear()
        for (entry in data.split('|')) {
            val id = entry.substringBefore(':')
            val n = entry.substringAfter(':').toLongOrNull() ?: continue
            if (id in profiles && id !in Support.ids && n in 0..Long.MAX_VALUE / 2) balances[id] = n
        }
    }

    // One player's project totals across its work stages, not a single context window.
    private val projectM = intArrayOf(2, 4, 6, 8, 10, 12, 15, 18, 22, 28, 36, 50)
    private val patterns = listOf("pages", "node", "wave", "frame", "star", "seal",
        "burst", "orbit", "cut", "mesh", "plan", "prism")
    private val effects = listOf("focus", "chain", "guard", "break", "finish")
    private fun project(id: String, rank: Int, p: Profile): Move {
        val seed = p.skills.getValue("signature").variant
        val scale = when (id) {
            "claude" -> 10
            "kimi", "cohere", "cursor" -> 4
            "gemini", "qianwen", "deepseek" -> 2
            else -> 1
        }
        val tokens = projectM[rank] * 1_000_000 * scale
        val pattern = when (id) {
            "gpt" -> listOf("frame","node","pages","wave","seal","orbit","star","burst","prism","cut","plan","mesh")[rank]
            "claude" -> listOf("pages","orbit","node","frame","cut","prism","seal","wave","burst","mesh","star","plan")[rank]
            else -> patterns[(seed % patterns.size + rank) % patterns.size]
        }
        return Move(tokens / 5 * 4, tokens / 5, pattern,
            if (rank == 11) "finish" else effects[rank % effects.size], seed xor (rank * 937))
    }

    // Each gate permanently opens one technique. Repeat casts use today's endpoint,
    // but retain the original technique's workload, effect and motion.
    private val techniques = listOf("focus","break","guard","chain","mend","pierce",
        "open","brace","clutch","press","counter","finale")
    private fun technique(id: String, unlocked: Int, learned: Int, p: Profile): Move {
        require(learned in 0..unlocked)
        val base = project(id, learned, p)
        val work = base.input + base.output
        val output = work / (20 + (learned % 3) * 5)
        return Move(work / 5 - output, output,
            patterns[(patterns.indexOf(base.fx) + 5) % patterns.size],
            techniques[learned], base.variant xor 0x37A9)
    }

    fun quote(id: String, skill: String, rank: Int = tier(id), optimize: Boolean = false): Quote {
        val p = profiles.getValue(id)
        val move = when {
            skill == "signature" -> project(id, rank, p)
            skill.startsWith("art.") -> technique(id, rank, skill.substringAfter('.').toInt(), p)
            else -> p.skills.getValue(skill)
        }
        // Shorter product lines reuse a real endpoint between releases; ranks are game levels.
        val model = p.models[rank * p.models.lastIndex / gates.lastIndex]
        val image = id == "gpt" && skill == "guard"
        val fixed = id == "stability"
        val endpoint = if (image) Model("GPT-Image-2.5", 5.0, 30.0) else model
        val output = when {
            skill == "signature" && id == "claude" && rank == 11 -> move.output + maxOf(0, effort - 1) * 25_000_000
            else -> move.output * when (effort) { 0 -> 1; 1 -> 2; 2 -> 4; else -> 6 } / 2
        }
        val local = id in Support.ids
        val input = if (optimize && !fixed) move.input * 9L / 10L else move.input.toLong()
        val fee = if (local) 0L else if (fixed) 80_000_000L else
            ((input * endpoint.input + output * endpoint.output) / 1_000_000.0 * USD).roundToLong()
        val power = (1f + rank * 0.065f) * when (effort) {
            0 -> 0.84f
            1 -> 1f
            2 -> 1.21f
            else -> 1.42f
        }
        return Quote(endpoint.name, move, if (fixed || local) 0 else input.toInt(), if (fixed || local) 0 else output,
            fee, power, rank, local)
    }
}

/** Only living members of the deployed party provide passive effects. */
object Support {
    val ids = setOf("unisound", "rwkv", "comfyui", "ollama", "moss", "suno", "ascend")
    fun rank(level: Int) = ((level - Story.START_LV).coerceAtLeast(0) * Market.gates.lastIndex /
        (Story.QUESTS.size * Story.LV_PER_QUEST)).coerceAtMost(Market.gates.lastIndex)

    fun bonus(allies: Set<String>, turn: Int, image: Boolean, effort: Int, domestic: Boolean): Float {
        var bonus = 0f
        if ("rwkv" in allies) bonus += minOf(turn, 5) * .04f
        if ("comfyui" in allies && image) bonus += .25f
        if ("moss" in allies && effort >= 2) bonus += .12f
        if ("ascend" in allies && domestic) bonus += .15f
        return bonus
    }

    fun silence(allies: Set<String>, turn: Int) = "unisound" in allies && (turn + 1) % 4 == 0
    fun heal(allies: Set<String>, turn: Int, hp: Int, cap: Int) =
        if ("suno" in allies && (turn + 1) % 3 == 0 && hp > 0) minOf(cap - hp, maxOf(1, cap / 20)) else 0
}
