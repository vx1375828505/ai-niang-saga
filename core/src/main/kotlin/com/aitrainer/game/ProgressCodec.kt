package com.aitrainer.game

/**
 * 手机进度里的队伍和刷怪冷却格式。
 * 键名和字符串格式保持原样，读写仍由游戏流程决定何时发生。
 */
object ProgressCodec {
    data class SavedMember(val id: String, val levelText: String, val hpText: String)

    fun encodeMembers(members: List<Mon>): String =
        members.joinToString("|") { "${it.def.id}:${it.lv}:${it.hp}" }

    /** 只拆出三段式记录。角色是否存在、是否已在队伍里，仍由读取流程判断。 */
    fun decodeMembers(raw: String): List<SavedMember> =
        raw.split("|").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.size == 3) SavedMember(parts[0], parts[1], parts[2]) else null
        }

    fun encodeSpawns(cooldowns: Map<String, Int>): String =
        cooldowns.entries.joinToString(",") { "${it.key}:${it.value}" }

    fun decodeSpawns(raw: String): Map<String, Int> {
        val out = linkedMapOf<String, Int>()
        raw.split(',').forEach { entry ->
            val id = entry.substringBefore(':')
            val remaining = entry.substringAfter(':', "").toIntOrNull()
            if (id.isNotBlank() && remaining != null && remaining > 0) out[id] = remaining
        }
        return out
    }
}
