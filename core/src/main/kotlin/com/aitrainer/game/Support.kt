package com.aitrainer.game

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
