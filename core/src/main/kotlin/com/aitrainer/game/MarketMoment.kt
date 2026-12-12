package com.aitrainer.game

/** 主线首招的一次战术选择。回看单独创建实例，不持有战斗、账本或存档引用。 */
class MarketMoment(val id: String, val speaker: String, val options: List<Tactic>) {
    enum class Tactic(val power: Float, val counter: Float) {
        PUSH(1.5f, 1f), PAUSE(1f, 0f), SPLIT(1.25f, .5f)
    }
    var selected: Int? = null
        private set
    fun choose(index: Int): Tactic? {
        if (selected != null || index !in options.indices) return null
        selected = index
        return options[index]
    }

    companion object {
        fun forQuest(id: String?, starter: String): MarketMoment? {
            if (id == null) return null
            fun pair(who: String, a: Tactic, b: Tactic) = MarketMoment(id, who, listOf(a, b))
            return when (id) {
                "launch2022" -> pair("gpt", Tactic.PUSH, Tactic.PAUSE)
                "arena2023" -> pair(if (starter == "doubao") "qianwen" else "doubao", Tactic.SPLIT, Tactic.PUSH)
                "board2023" -> pair("gpt", Tactic.PAUSE, Tactic.PUSH)
                "ds2025" -> pair("deepseek", Tactic.PUSH, Tactic.SPLIT)
                "deepseek2025" -> pair("deepseek", Tactic.PAUSE, Tactic.SPLIT)
                "distill2026" -> pair("claude", Tactic.SPLIT, Tactic.PAUSE)
                "musk2026" -> pair("grok", Tactic.PAUSE, Tactic.PUSH)
                "jensen2026" -> pair("gpt", Tactic.PUSH, Tactic.SPLIT)
                else -> null
            }
        }
        fun unlocked(progress: Int, starter: String) =
            Story.QUESTS.take(progress.coerceIn(0, Story.QUESTS.size)).mapNotNull { forQuest(it.id, starter) }
    }
}
