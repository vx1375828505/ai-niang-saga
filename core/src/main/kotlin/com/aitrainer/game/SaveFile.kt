package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/**
 * 本地存档文件（需求 #18）：不上云，一份存档 = 一个 .md 文件。
 * - 上半部分给人看：玩家名、玩家 ID、存档编码、保存时间、版本、进度概况、读取方法
 * - 下半部分 ```json 代码块是游戏读取用的数据，后面跟一行校验码；数据改动任何一个字，校验对不上就拒绝读取
 * - 玩家 ID：新建角色时生成一次，之后不变；存档编码：每次保存都新随机一个（格式 XXXX-XXXX）
 */
object SaveFile {
    const val FORMAT = 1
    const val MAX_BYTES = 512 * 1024
    private const val GAME = "ai-trainer"
    private const val SALT = "ai-trainer-save-v1|"
    // 去掉容易看混的 0/O、1/I
    private const val ALPHA = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    data class Member(val id: String, val lv: Int, val hp: Int, val hpMax: Int, val atk: Int, val df: Int)

    /** 剧情进度（v0.5.4 起）：主线第几段、队伍等级、开局搭档、能量饮料。老存档没有这块 → null */
    data class StoryState(val q: Int, val teamLv: Int, val starter: String, val drinks: Int)

    data class Data(
        val playerName: String,
        val playerId: String,
        val saveCode: String,
        val savedAt: String,
        val version: String,
        val episode: Int,
        val totalSpend: Int,
        val fraction: Long,
        val ledger: String,
        val field: String,
        val hairStyle: Int,
        val hairColor: Int,
        val clothColor: Int,
        val px: Int,
        val py: Int,
        val party: List<Member>,
        val activeIdx: Int,
        val freeBalls: Int,
        val maxBalls: Int,
        val story: StoryState? = null,
        /** 候补伙伴（v0.5.7 起）：队伍满 6 个后加入的；老存档没有 → 空 */
        val bench: List<Member> = emptyList(),
        val season: String = "",
        /** 多地图状态（v1.5.x 起，WorldState.encode()）；老存档没有 → 空，读档时按主线进度迁移 */
        val world: String = "",
        /** 天气与昼夜状态（T39，WeatherState.encode()）；老存档没有 → 空，默认白天晴 */
        val weather: String = "",
        /** 刷怪点冷却进度（ProgressCodec.encodeSpawns）；老存档没有 → 空，默认各点未冷却 */
        val zoneSpawns: String = ""
    )

    sealed class Result {
        class Ok(val data: Data) : Result()
        class Bad(val reason: String) : Result()
    }

    private fun code(n: Int) = (1..n).map { ALPHA[Random.nextInt(ALPHA.length)] }.joinToString("")
    fun newPlayerId() = "P" + code(8)
    fun newSaveCode() = code(4) + "-" + code(4)
    fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

    /** 文件名：AI训练师_玩家名_存档编码.md（名字里文件名不能用的字符换成 _） */
    fun fileName(d: Data): String {
        val safe = d.playerName.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").ifBlank { I18n.t("save.noName") }
        return "${I18n.t("save.filePrefix")}_${safe}_${d.saveCode}.md"
    }

    /**
     * partyText 是给人看的队伍概况，比如「豆包 Lv2、千问 Lv3」。
     * 给人看的部分用保存时的游戏语言写；数据块和校验码跟语言无关，哪种语言存的都能读。
     */
    fun toMarkdown(d: Data, partyText: String, storyText: String = ""): String {
        val json = toJson(d)
        val show = { s: String -> s.replace("\n", " ") }
        val t = { key: String -> I18n.t(key) }
        val colon = t("save.md.colon")
        fun item(key: String, value: String) = "- **${t(key)}**$colon$value\n"
        return buildString {
            append("# ").append(t("save.md.title")).append("\n\n")
            append(item("save.md.player", show(d.playerName)))
            append(item("save.md.playerId", d.playerId))
            append(item("save.md.code", d.saveCode))
            append(item("save.md.time", d.savedAt))
            append(item("save.md.version", "v" + d.version))
            append(item("save.md.progress", I18n.t("save.md.progressText", d.episode, d.totalSpend)))
            if (storyText.isNotBlank()) append(item("save.md.chapter", show(storyText)))
            append(item("save.md.party", show(partyText)))
            append('\n')
            append(t("save.md.howLoad")).append("\n\n")
            append(t("save.md.newPhone")).append("\n\n")
            append("## ").append(t("save.md.dataHead")).append("\n\n")
            append(t("save.md.dataNote")).append("\n\n")
            append("```json\n").append(json).append("\n```\n\n")
            append(t("save.md.checksum")).append(colon).append('`').append(checksum(json)).append("`\n")
        }
    }

    fun parse(raw: String): Result {
        val text = raw.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n')
        val start = text.indexOf("```json\n")
        if (start < 0) return Result.Bad(I18n.t("save.err.notSave"))
        val bodyStart = start + "```json\n".length
        val end = text.indexOf("\n```", bodyStart)
        if (end < 0) return Result.Bad(I18n.t("save.err.incomplete"))
        val json = text.substring(bodyStart, end)
        // 简体、繁体、英文存的都认（v0.5.2 存的是「校验码：`…`」）
        val m = Regex("(?:校验码|校驗碼|Checksum)\\s*[：:]\\s*`?([0-9A-Fa-f]{16})`?").find(text, end)
            ?: return Result.Bad(I18n.t("save.err.noChecksum"))
        if (!m.groupValues[1].equals(checksum(json), ignoreCase = true)) {
            return Result.Bad(I18n.t("save.err.tampered"))
        }
        val root: JsonValue = try {
            JsonReader().parse(json)
        } catch (e: Exception) {
            return Result.Bad(I18n.t("save.err.unreadable"))
        }
        if (root.getString("game", "") != GAME) return Result.Bad(I18n.t("save.err.notSave"))
        if (root.getInt("format", 0) > FORMAT) return Result.Bad(I18n.t("save.err.newer"))

        fun members(key: String): List<Member> {
            val out = mutableListOf<Member>()
            var p = root.get(key)?.child
            while (p != null) {
                out.add(
                    Member(
                        id = p.getString("id", ""),
                        lv = p.getInt("lv", 1),
                        hp = p.getInt("hp", 1),
                        hpMax = p.getInt("hpMax", 1),
                        atk = p.getInt("atk", 1),
                        df = p.getInt("df", 1)
                    )
                )
                p = p.next
            }
            return out
        }
        val party = members("party")
        val bench = members("bench")
        val look = root.get("look")
        val pos = root.get("pos")
        val balls = root.get("balls")
        val story = root.get("story")
        return Result.Ok(
            Data(
                playerName = root.getString("playerName", ""),
                playerId = root.getString("playerId", ""),
                saveCode = root.getString("saveCode", ""),
                savedAt = root.getString("savedAt", ""),
                version = root.getString("version", "?"),
                episode = root.getInt("episode", 1),
                totalSpend = root.getInt("totalSpend", 0),
                fraction = root.getLong("fraction", 0L),
                ledger = root.getString("ledger", ""),
                field = root.getString("field", ""),
                hairStyle = look?.getInt("hairStyle", 0) ?: 0,
                hairColor = look?.getInt("hairColor", 0) ?: 0,
                clothColor = look?.getInt("clothColor", 1) ?: 1,
                px = pos?.getInt("x", -1) ?: -1,
                py = pos?.getInt("y", -1) ?: -1,
                party = party,
                activeIdx = root.getInt("activeIdx", 0),
                freeBalls = balls?.getInt("free", 7) ?: 7,
                maxBalls = balls?.getInt("max", 1) ?: 1,
                story = story?.let {
                    StoryState(it.getInt("q", 0), it.getInt("teamLv", 6), it.getString("starter", ""), it.getInt("drinks", 3))
                },
                bench = bench,
                season = root.getString("season", ""),
                world = root.getString("world", ""),
                weather = root.getString("weather", ""),
                zoneSpawns = root.getString("zoneSpawns", "")
            )
        )
    }

    private fun toJson(d: Data): String = buildString {
        append("{\n")
        append("  \"game\": \"").append(GAME).append("\",\n")
        append("  \"format\": ").append(FORMAT).append(",\n")
        append("  \"version\": ").append(esc(d.version)).append(",\n")
        append("  \"playerName\": ").append(esc(d.playerName)).append(",\n")
        append("  \"playerId\": ").append(esc(d.playerId)).append(",\n")
        append("  \"saveCode\": ").append(esc(d.saveCode)).append(",\n")
        append("  \"savedAt\": ").append(esc(d.savedAt)).append(",\n")
        append("  \"episode\": ").append(d.episode).append(",\n")
        append("  \"totalSpend\": ").append(d.totalSpend).append(",\n")
        append("  \"fraction\": ").append(d.fraction).append(",\n")
        append("  \"ledger\": ").append(esc(d.ledger)).append(",\n")
        append("  \"season\": ").append(esc(d.season)).append(",\n")
        if (d.world.isNotEmpty()) append("  \"world\": ").append(esc(d.world)).append(",\n")
        if (d.weather.isNotEmpty()) append("  \"weather\": ").append(esc(d.weather)).append(",\n")
        if (d.zoneSpawns.isNotEmpty()) append("  \"zoneSpawns\": ").append(esc(d.zoneSpawns)).append(",\n")
        append("  \"field\": ").append(esc(d.field)).append(",\n")
        append("  \"look\": { \"hairStyle\": ").append(d.hairStyle)
            .append(", \"hairColor\": ").append(d.hairColor)
            .append(", \"clothColor\": ").append(d.clothColor).append(" },\n")
        append("  \"pos\": { \"x\": ").append(d.px).append(", \"y\": ").append(d.py).append(" },\n")
        fun list(key: String, ms: List<Member>) {
            append("  \"").append(key).append("\": [\n")
            ms.forEachIndexed { i, m ->
                append("    { \"id\": ").append(esc(m.id))
                    .append(", \"lv\": ").append(m.lv)
                    .append(", \"hp\": ").append(m.hp)
                    .append(", \"hpMax\": ").append(m.hpMax)
                    .append(", \"atk\": ").append(m.atk)
                    .append(", \"df\": ").append(m.df).append(" }")
                append(if (i < ms.size - 1) ",\n" else "\n")
            }
            append("  ],\n")
        }
        list("party", d.party)
        if (d.bench.isNotEmpty()) list("bench", d.bench)
        append("  \"activeIdx\": ").append(d.activeIdx).append(",\n")
        append("  \"balls\": { \"free\": ").append(d.freeBalls).append(", \"max\": ").append(d.maxBalls).append(" }")
        d.story?.let { st ->
            append(",\n  \"story\": { \"q\": ").append(st.q)
                .append(", \"teamLv\": ").append(st.teamLv)
                .append(", \"starter\": ").append(esc(st.starter))
                .append(", \"drinks\": ").append(st.drinks).append(" }")
        }
        append("\n")
        append("}")
    }

    private fun esc(s: String): String {
        val sb = StringBuilder("\"")
        for (c in s) {
            when {
                c == '"' -> sb.append("\\\"")
                c == '\\' -> sb.append("\\\\")
                c == '\n' -> sb.append("\\n")
                c == '\r' -> sb.append("\\r")
                c == '\t' -> sb.append("\\t")
                c < ' ' -> sb.append(String.format(Locale.US, "\\u%04x", c.code))
                else -> sb.append(c)
            }
        }
        return sb.append('"').toString()
    }

    private fun checksum(json: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest((SALT + json).toByteArray(Charsets.UTF_8))
        return md.take(8).joinToString("") { "%02X".format(it) }
    }
}
