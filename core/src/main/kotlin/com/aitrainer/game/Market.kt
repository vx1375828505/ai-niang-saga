package com.aitrainer.game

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
    data class Move(val input: Int, val output: Int, val fx: String, val effect: String, val variant: Int = 0)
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
                m.name to Move(m.getInt(0), m.getInt(1), m.getString(2), m.getString(3), (row.name + "." + m.name).hashCode().ushr(1))
            }
            profiles[row.name] = Profile(Color.valueOf(row.getString("color")), row.get("titles")?.asStringArray()?.toList() ?: emptyList(), models, moves)
        }
    }

    fun spent(id: String) = balances[id] ?: 0L
    fun tier(id: String) = gates.indexOfLast { spent(id) >= it * USD }
    fun charge(id: String, amount: Long) {
        balances[id] = spent(id) + amount
    }
    fun encode() = balances.entries.joinToString("|") { "${it.key}:${it.value}" }
    fun restore(data: String) {
        balances.clear()
        for (entry in data.split('|')) {
            val id = entry.substringBefore(':')
            val n = entry.substringAfter(':').toLongOrNull() ?: continue
            if (id in profiles && n in 0..Long.MAX_VALUE / 2) balances[id] = n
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

    fun quote(id: String, skill: String, rank: Int = tier(id)): Quote {
        val p = profiles.getValue(id)
        val move = if (skill == "signature") project(id, rank, p) else p.skills.getValue(skill)
        // Shorter product lines reuse a real endpoint between releases; ranks are game levels.
        val model = p.models[rank * p.models.lastIndex / gates.lastIndex]
        val image = id == "gpt" && skill == "guard"
        val fixed = id == "stability"
        val endpoint = if (image) Model("GPT-Image-2.5", 5.0, 30.0) else model
        val output = when {
            skill == "signature" && id == "claude" && rank == 11 -> move.output + maxOf(0, effort - 1) * 25_000_000
            else -> move.output * when (effort) { 0 -> 1; 1 -> 2; 2 -> 4; else -> 6 } / 2
        }
        val fee = if (fixed) 80_000_000L else
            ((move.input * endpoint.input + output * endpoint.output) / 1_000_000.0 * USD).roundToLong()
        val power = (1f + rank * 0.065f) * when (effort) {
            0 -> 0.84f
            1 -> 1f
            2 -> 1.21f
            else -> 1.42f
        }
        return Quote(endpoint.name, move, if (fixed) 0 else move.input, if (fixed) 0 else output,
            fee, power, rank, fee == 0L)
    }
}
