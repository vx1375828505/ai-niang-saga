package com.aitrainer.game

/**
 * 野怪领域数据与刷新冷却规则（纯 Kotlin，不依赖 libGDX 图形与画面类）。
 * 存档格式与旧版 Wild.Field 保持逐字节兼容：wins,w0,w1,...,w6。
 */
object WildRules {
    const val RESPAWN_STEPS = 24
    const val MAX_WINS = 1_000_000

    data class Spec(
        val id: String,
        val x: Int,
        val y: Int,
        val type: String,
        val strength: Int,
        val fx: String,
        val hexColor: String
    ) {
        fun level(team: Int) = (team + strength - 2).coerceAtLeast(1)
    }

    val all: List<Spec> = listOf(
        Spec("spam", 12, 18, "流量", 0, "wave", "ff9063"),
        Spec("bug", 6, 17, "代码", 1, "cut", "70e8aa"),
        Spec("ghost", 23, 28, "搜索", 2, "orbit", "bf89ff"),
        Spec("miner", 18, 34, "代码", 3, "mesh", "ffcb52"),
        Spec("flash", 16, 6, "多模态", 1, "star", "ff86cd"),
        Spec("leak", 21, 12, "长文", 2, "pages", "50d4ff"),
        Spec("heat", 2, 25, "流量", 3, "burst", "ff594b")
    )

    val byId: Map<String, Spec> = all.associateBy { it.id }
    private val indexById: Map<String, Int> = all.withIndex().associate { (idx, spec) -> spec.id to idx }

    class FieldState {
        private val wait = IntArray(all.size)
        var wins = 0
            private set

        fun step() {
            for (i in wait.indices) {
                if (wait[i] > 0) wait[i]--
            }
        }

        fun available(id: String): Boolean {
            val idx = indexById[id] ?: return false
            return wait[idx] == 0
        }

        fun remaining(id: String): Int {
            val idx = indexById[id] ?: return 0
            return wait[idx]
        }

        fun defeat(id: String) {
            val idx = indexById[id] ?: return
            if (wait[idx] != 0) return
            wait[idx] = RESPAWN_STEPS
            wins = minOf(MAX_WINS, wins + 1)
        }

        fun encode(): String = "$wins," + wait.joinToString(",")

        fun restore(data: String) {
            val values = data.split(',')
            wins = (values.first().toIntOrNull() ?: 0).coerceIn(0, MAX_WINS)
            for (i in wait.indices) {
                wait[i] = (values.getOrNull(i + 1)?.toIntOrNull() ?: 0).coerceIn(0, RESPAWN_STEPS)
            }
        }
    }
}
