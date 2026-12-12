package com.aitrainer.game

/**
 * 剧情版的数据（从网页版 world.js / boss.js 搬过来，2026-12-11）：
 * - 一张 28×40 格的剧情大地图（7 个区域、6 栋楼、硅谷高墙、喷泉、湖）
 * - 9 段主线（按 2022 → 2026 的真实时间线，事件出处见 docs/events-verified.md）
 * - 6 个年代、路人 AI 娘、真人 Boss 的数值和技能
 * 文字都在 content/lang/ 的三份 json 里（story.* / q.* / region.* 等 key），这里只放数据。
 * 坐标：x 向右，y 向下（第 0 行在最上面），和网页版一样。
 */
object Story {
    const val W = 28
    const val H = 40

    /** 一栋楼：左上角格子 + 宽高；门在底边中间的下一格 */
    data class Building(val id: String, val x: Int, val y: Int, val w: Int, val h: Int, val roof: String, val wall: String, val trim: String) {
        val doorX get() = x + w / 2
        val doorY get() = y + h
        fun contains(cx: Int, cy: Int) = cx in x until x + w && cy in y until y + h
    }

    val BUILDINGS = listOf(
        Building("launch", 9, 2, 11, 4, "2b2d42", "3d405b", "ffb703"),
        Building("assoc", 12, 14, 5, 3, "5b8def", "e9eef8", "2f5bc8"),
        Building("hq", 21, 7, 5, 5, "8ecae6", "cfe8f3", "219ebc"),
        Building("valley", 22, 24, 5, 3, "f4a261", "fff3e0", "e76f51"),
        Building("datacenter", 3, 24, 5, 3, "264653", "3a5a66", "2a9d8f"),
        Building("exchange", 12, 32, 5, 3, "e63946", "fdf0d5", "9d0208")
    )

    fun building(id: String) = BUILDINGS.first { it.id == id }

    /**
     * 地图格子：
     * . 草地  = 柏油路  , 土路  o 广场地砖  T 树（走不过去）  ~ 水  W 硅谷高墙  F 喷泉
     * B 楼（走不过去，画的时候整栋一起画）  D 楼门口（能站）  H 营地（花钱回血）
     */
    val tiles: Array<CharArray> by lazy { buildMap() }

    private fun buildMap(): Array<CharArray> {
        val m = Array(H) { CharArray(W) { '.' } }
        fun set(x: Int, y: Int, c: Char) { if (y in 0 until H && x in 0 until W) m[y][x] = c }
        fun hLine(y: Int, x0: Int, x1: Int, c: Char) { for (x in x0..x1) set(x, y, c) }
        fun vLine(x: Int, y0: Int, y1: Int, c: Char) { for (y in y0..y1) set(x, y, c) }

        // 开源丛林：西边一大片树（固定随机，每次一样）
        var seed = 7L
        fun rnd(): Float { seed = (seed * 16807L) % 2147483647L; return seed / 2147483647f }
        for (y in 8..30) for (x in 1..8) if (rnd() < 0.42f) set(x, y, 'T')
        // 其他地方零星几棵
        for (i in 0 until 60) {
            val x = 1 + (rnd() * (W - 2)).toInt()
            val y = 1 + (rnd() * (H - 2)).toInt()
            set(x, y, 'T')
        }

        // 路（先清出来）
        vLine(14, 6, 31, '=')               // 南北主干道
        hLine(12, 14, 23, '=')              // 去总部大楼
        hLine(21, 2, 26, '=')               // 东西大道（穿过硅谷高墙的门）
        hLine(31, 10, 18, '='); hLine(36, 10, 18, '=')   // 交易所外面一圈
        vLine(10, 31, 36, '='); vLine(18, 31, 36, '=')
        vLine(2, 21, 28, ','); hLine(28, 2, 5, ',')      // 丛林里去算力中心的土路
        vLine(21, 21, 28, '='); hLine(28, 21, 24, '=')   // 墙里去硅谷园区
        vLine(6, 12, 20, ',')                            // 丛林里的小土路（GLM、DeepSeek 在这）
        for (y in 12..18) for (x in 4..7) if (m[y][x] == 'T') set(x, y, '.')   // 丛林空地
        // 流量广场地砖 + 喷泉
        for (y in 18..24) for (x in 10..18) set(x, y, 'o')
        for (y in 20..22) for (x in 13..15) set(x, y, 'F')
        // 硅谷高墙（中间第 20–22 行留门）
        for (y in 15..30) if (y !in 20..22) set(20, y, 'W')
        // 湖
        for (y in 33..38) for (x in 19..27) {
            val dx = (x - 23.5f) / 3.6f
            val dy = (y - 35.5f) / 2.4f
            if (dx * dx + dy * dy < 1f) set(x, y, '~')
        }
        // 楼 + 门 + 门口一段路
        for (b in BUILDINGS) {
            for (y in b.y - 1..b.y + b.h) for (x in b.x - 1..b.x + b.w) if (m.getOrNull(y)?.getOrNull(x) == 'T') set(x, y, '.')
            for (y in b.y until b.y + b.h) for (x in b.x until b.x + b.w) set(x, y, 'B')
            set(b.doorX, b.doorY, 'D')
        }
        // 营地（广场西南角）
        set(10, 24, 'H')
        // 路人、主线人物站的地方别长树
        (NPCS.map { it.x to it.y } + listOf(START_X to START_Y)).forEach { (x, y) ->
            for (yy in y - 1..y + 1) for (xx in x - 1..x + 1) if (m.getOrNull(yy)?.getOrNull(xx) == 'T') set(xx, yy, '.')
        }
        // 四周一圈树（最后再补，前面清空地时可能清掉了）
        for (x in 0 until W) { set(x, 0, 'T'); set(x, H - 1, 'T') }
        for (y in 0 until H) { set(0, y, 'T'); set(W - 1, y, 'T') }
        return m
    }

    fun tile(x: Int, y: Int): Char = tiles.getOrNull(y)?.getOrNull(x) ?: 'T'
    fun walkable(c: Char) = c != 'T' && c != '~' && c != 'W' && c != 'F' && c != 'B'

    const val START_X = 14
    const val START_Y = 18

    /** 区域（和网页版一样 7 个），每个区域有一张背景图 art/bg/<区域>.jpg（场景卡和战斗背景用） */
    val REGIONS = listOf("plaza", "jungle", "valley", "exchange", "launch", "hq", "datacenter")

    fun regionAt(x: Int, y: Int): String = when {
        y < 8 && x in 8..20 -> "launch"
        x < 9 && y in 22..30 -> "datacenter"
        x >= 20 && y < 15 -> "hq"
        x < 9 && y in 8..30 -> "jungle"
        x > 20 && y in 15..30 -> "valley"
        y >= 31 -> "exchange"
        else -> "plaza"
    }

    /**
     * 路人。lines = 不同年代说的话（key 后缀 .0 .1 .2）；hideAfterQ = 主线过了第几段就不再出现
     * recruit = 能切磋、赢了加入的 AI 娘（2026-12-11 第二批 19 个）；fromQ = 主线到第几段才出现（按真实发布年份）
     */
    data class Npc(val id: String, val art: String?, val x: Int, val y: Int, val lines: Int = 0, val hideAfterQ: Int = 99,
                   val recruit: Boolean = false, val fromQ: Int = 0)

    /** 年代对应的主线段：2022 从第 1 段起（先选了搭档），2023 从第 2 段起，2025 从第 4 段起 */
    private const val Q2022 = 1
    private const val Q2023 = 2
    private const val Q2025 = 4
    private fun side(id: String, x: Int, y: Int, fromQ: Int) = Npc(id, id, x, y, recruit = true, fromQ = fromQ)

    val NPCS = listOf(
        Npc("rival", null, 18, 20),
        Npc("deepseek", "deepseek", 5, 16, hideAfterQ = 4),
        Npc("kimi", "kimi", 11, 26, lines = 3, recruit = true, fromQ = Q2023),
        Npc("gemini", "gemini", 25, 18, lines = 3, recruit = true, fromQ = Q2023),
        Npc("glm", "glm", 6, 12, lines = 3),
        Npc("minimax", "minimax", 20, 38, lines = 3, recruit = true, fromQ = Q2023),
        // ---- 第二批：路边切磋、赢了加入（站在路边一格，不挡路） ----
        // 开源丛林：开源模型和工具
        side("doubao", 16, 25, 3), side("qianwen", 19, 16, 3),
        side("llama", 7, 13, Q2023), side("mistral", 4, 14, Q2023), side("moss", 8, 16, Q2023),
        side("rwkv", 5, 19, Q2023), side("comfyui", 7, 19, Q2023), side("ollama", 4, 20, Q2023),
        // 算力中心：芯片和显卡家的
        side("ascend", 8, 25, Q2023), side("nemotron", 1, 25, Q2025),
        // 流量广场：国内大厂和做歌的
        side("ernie", 11, 19, Q2023), side("hunyuan", 17, 23, Q2023), side("suno", 12, 24, Q2023), side("ling", 17, 19, Q2025),
        // 硅谷高墙里：海外公司
        side("stability", 23, 17, Q2022), side("cohere", 23, 22, Q2023), side("cursor", 25, 23, Q2023),
        // 发布会现场 / 总部大楼 / 算力交易所
        side("stepfun", 12, 7, Q2025), side("mimo", 25, 13, Q2025),
        side("longcat", 11, 33, Q2025), side("unisound", 17, 33, Q2023)
    )

    /**
     * 主线。at = 目标格子（楼门口或人物）。
     * boss = 大新闻 Boss（打赢进入下一个年代）；fight / join 由 AiTrainerGame 按 id 写剧本。
     */
    data class Quest(val id: String, val atX: Int, val atY: Int, val boss: Boss? = null, val npc: String? = null)

    /** foe = 对手（cards.json 的 AI 娘，或下面 PEOPLE 里的真人）；lines = 开场旁白几句（key boss.<id>.<n>） */
    data class Boss(val id: String, val foe: String, val lv: Int, val lines: Int, val mech: String,
                    val after: String? = null, val refund: Int = 0)

    /** 被 Anthropic 点名指控「蒸馏」的三家（2026-02-24）：蒸馏追责 Boss 打他们 ×1.5，还可能封号一回合 */
    val ACCUSED = setOf("deepseek", "kimi", "minimax")

    val QUESTS: List<Quest> by lazy {
        val d = { id: String -> building(id) }
        listOf(
            Quest("join", d("assoc").doorX, d("assoc").doorY),
            Quest("launch2022", d("launch").doorX, d("launch").doorY, Boss("launch2022", "gpt", 6, 1, "viral", after = "gpt")),
            Quest("arena2023", 18, 20, npc = "rival"),
            Quest("board2023", d("hq").doorX, d("hq").doorY, Boss("board2023", "altman", 12, 2, "comeback")),
            Quest("ds2025", 5, 16, npc = "deepseek"),
            Quest("deepseek2025", d("datacenter").doorX, d("datacenter").doorY, Boss("deepseek2025", "liang", 16, 2, "busy", refund = 100)),
            Quest("distill2026", d("valley").doorX, d("valley").doorY, Boss("distill2026", "claude", 20, 1, "distill", after = "claude")),
            Quest("musk2026", d("hq").doorX, d("hq").doorY, Boss("musk2026", "musk", 22, 1, "statute", after = "grok")),
            Quest("jensen2026", d("exchange").doorX, d("exchange").doorY, Boss("jensen2026", "jensen", 24, 1, "comeback"))
        )
    }

    /** 年代 = 打赢了几个大新闻 Boss（0 = 2022 ChatGPT 元年 … 5 = 2026 年底皮衣风暴） */
    const val ERA_COUNT = 6
    fun eraOf(q: Int): Int = QUESTS.take(q.coerceIn(0, QUESTS.size)).count { it.boss != null }.coerceAtMost(ERA_COUNT - 1)

    const val START_LV = 6
    const val LV_PER_QUEST = 2
    const val DRINKS = 3

    /** 真人 Boss（只在大新闻 Boss 战出场）。数值、技能照网页版 boss.js 的 BOSS_CAST */
    data class Person(val id: String, val type: String, val hp: Int, val atk: Int, val df: Int, val spd: Int, val skills: List<PSkill>)
    data class PSkill(val id: String, val name: String, val pw: Int, val acc: Float, val eff: String?)

    val PEOPLE = listOf(
        Person("jensen", "代码", 1000, 160, 120, 50, listOf(
            PSkill("coat", "皮衣护体", 0, 1f, "acc"), PSkill("price", "显卡涨价", 70, 1f, "defDn"),
            PSkill("keynote", "主题演讲", 50, 1f, "conf"), PSkill("crush", "算力碾压", 90, 0.9f, null))),
        Person("altman", "多模态", 900, 150, 110, 60, listOf(
            PSkill("launch", "发布新模型", 70, 1f, null), PSkill("raise", "融资千亿", 0, 1f, "acc"),
            PSkill("vision", "画大饼", 40, 1f, "conf"), PSkill("letter", "员工联名信", 82, 0.9f, null))),
        Person("musk", "搜索", 900, 155, 100, 80, listOf(
            PSkill("tweet", "深夜发推", 50, 1f, "conf"), PSkill("sue", "一纸诉状", 72, 1f, "defDn"),
            PSkill("grok", "Grok上线", 0, 1f, "acc"), PSkill("rocket", "火箭升空", 88, 0.9f, null))),
        Person("liang", "代码", 420, 140, 90, 70, listOf(
            PSkill("oss", "权重开源", 72, 1f, null), PSkill("butch", "价格屠夫", 60, 1f, "defDn"),
            PSkill("quiet", "低调回血", 0, 1f, "heal"), PSkill("busy", "服务器繁忙", 0, 0.5f, "miss")))
    )
}
