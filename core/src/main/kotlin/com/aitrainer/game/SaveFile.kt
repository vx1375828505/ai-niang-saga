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

    data class Data(
        val playerName: String,
        val playerId: String,
        val saveCode: String,
        val savedAt: String,
        val version: String,
        val episode: Int,
        val totalSpend: Int,
        val hairStyle: Int,
        val hairColor: Int,
        val clothColor: Int,
        val px: Int,
        val py: Int,
        val party: List<Member>,
        val activeIdx: Int,
        val freeBalls: Int,
        val maxBalls: Int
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
        val safe = d.playerName.replace(Regex("[\\\\/:*?\"<>|\\s]"), "_").ifBlank { "玩家" }
        return "AI训练师_${safe}_${d.saveCode}.md"
    }

    /** partyText 是给人看的队伍概况，比如「豆包 Lv2、千问 Lv3」 */
    fun toMarkdown(d: Data, partyText: String): String {
        val json = toJson(d)
        val show = { s: String -> s.replace("\n", " ") }
        return buildString {
            append("# AI 训练师 存档\n\n")
            append("- **玩家**：").append(show(d.playerName)).append('\n')
            append("- **玩家 ID**：").append(d.playerId).append('\n')
            append("- **存档编码**：").append(d.saveCode).append('\n')
            append("- **保存时间**：").append(d.savedAt).append('\n')
            append("- **游戏版本**：v").append(d.version).append('\n')
            append("- **进度**：第 ").append(d.episode).append(" 集，累计消费 $").append(d.totalSpend).append('\n')
            append("- **队伍**：").append(show(partyText)).append('\n')
            append('\n')
            append("**怎么读取**：打开游戏，点「读取」，在弹出的选文件窗口里选中这个文件。\n\n")
            append("**换手机**：把这个文件发到新手机（微信、QQ 都行），再按上面的方法读取。\n\n")
            append("## 存档数据\n\n")
            append("下面这段给游戏读取用，改动任何一个字都会读取失败。\n\n")
            append("```json\n").append(json).append("\n```\n\n")
            append("校验码：`").append(checksum(json)).append("`\n")
        }
    }

    fun parse(raw: String): Result {
        val text = raw.removePrefix("﻿").replace("\r\n", "\n").replace('\r', '\n')
        val start = text.indexOf("```json\n")
        if (start < 0) return Result.Bad("这不是 AI 训练师的存档文件")
        val bodyStart = start + "```json\n".length
        val end = text.indexOf("\n```", bodyStart)
        if (end < 0) return Result.Bad("存档数据不完整，文件可能坏了")
        val json = text.substring(bodyStart, end)
        val m = Regex("校验码：`?([0-9A-Fa-f]{16})`?").find(text, end)
            ?: return Result.Bad("存档缺少校验码，文件可能坏了")
        if (!m.groupValues[1].equals(checksum(json), ignoreCase = true)) {
            return Result.Bad("存档被改过或已损坏，读不了")
        }
        val root: JsonValue = try {
            JsonReader().parse(json)
        } catch (e: Exception) {
            return Result.Bad("存档数据读不出来")
        }
        if (root.getString("game", "") != GAME) return Result.Bad("这不是 AI 训练师的存档文件")
        if (root.getInt("format", 0) > FORMAT) return Result.Bad("这个存档来自更新的版本，\n请先更新游戏")

        val party = mutableListOf<Member>()
        var p = root.get("party")?.child
        while (p != null) {
            party.add(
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
        val look = root.get("look")
        val pos = root.get("pos")
        val balls = root.get("balls")
        return Result.Ok(
            Data(
                playerName = root.getString("playerName", ""),
                playerId = root.getString("playerId", ""),
                saveCode = root.getString("saveCode", ""),
                savedAt = root.getString("savedAt", ""),
                version = root.getString("version", "?"),
                episode = root.getInt("episode", 1),
                totalSpend = root.getInt("totalSpend", 0),
                hairStyle = look?.getInt("hairStyle", 0) ?: 0,
                hairColor = look?.getInt("hairColor", 0) ?: 0,
                clothColor = look?.getInt("clothColor", 1) ?: 1,
                px = pos?.getInt("x", -1) ?: -1,
                py = pos?.getInt("y", -1) ?: -1,
                party = party,
                activeIdx = root.getInt("activeIdx", 0),
                freeBalls = balls?.getInt("free", 7) ?: 7,
                maxBalls = balls?.getInt("max", 1) ?: 1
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
        append("  \"look\": { \"hairStyle\": ").append(d.hairStyle)
            .append(", \"hairColor\": ").append(d.hairColor)
            .append(", \"clothColor\": ").append(d.clothColor).append(" },\n")
        append("  \"pos\": { \"x\": ").append(d.px).append(", \"y\": ").append(d.py).append(" },\n")
        append("  \"party\": [\n")
        d.party.forEachIndexed { i, m ->
            append("    { \"id\": ").append(esc(m.id))
                .append(", \"lv\": ").append(m.lv)
                .append(", \"hp\": ").append(m.hp)
                .append(", \"hpMax\": ").append(m.hpMax)
                .append(", \"atk\": ").append(m.atk)
                .append(", \"df\": ").append(m.df).append(" }")
            append(if (i < d.party.size - 1) ",\n" else "\n")
        }
        append("  ],\n")
        append("  \"activeIdx\": ").append(d.activeIdx).append(",\n")
        append("  \"balls\": { \"free\": ").append(d.freeBalls).append(", \"max\": ").append(d.maxBalls).append(" }\n")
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
