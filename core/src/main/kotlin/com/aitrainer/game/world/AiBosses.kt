package com.aitrainer.game.world

import com.aitrainer.game.Mon
import com.aitrainer.game.Market
import com.aitrainer.game.Story
import kotlin.math.roundToLong

/**
 * AI 老板总表（2026-12-15，老板原话：「门票是身价才是他们的门票」「不是公司市值」
 * 「他们的市值可以挂在排行榜，他们公司门面上」「真实数字，没有挑战难度谁玩」；马斯克比黄仁勋贵「可以无所谓」）。
 * 数值等老板确认，详表和来源见 docs/BOSS_TABLE.md。
 *
 * - 一张图一位老板：主线 6 位（大厦 Boss）+ 每家公司图的 CEO。id = 地图 id（WorldTree.WORLD）。
 * - 门票 = 老板本人现实中的个人身价（净资产，美元），原数照搬。公司市值 / 估值另存一列，挂在广场排行榜和大厦门面上对照。
 * - 钱的量级：游戏里所有金额（AI 娘消费、玩家总金额、门票、商店）显示时都 × Economy.SCALE 换成「真实量级」，
 *   内部仍是 Market 的纳美元 Long，不会溢出。门票的内部值 = 身价 ÷ SCALE。
 * - 主线第一位（GPT 发布会，打的是 ChatGPT 本身）是新手战，免票。
 * - 星级按身价分档，星级决定公司老板的血量、攻击、大招；主线 6 位用 BossTuning 里模拟调好的数值（黄仁勋战斗最强不变）。
 * - 公司老板还没有立绘：暂由该公司的 AI 娘「代打」（foe），等美术给了老板形象再换 foe，其余数值不变。
 * - 规则：
 *   1. 门票从玩家总金额（所有 AI 娘消费之和）里扣（Economy）。「有钱就可以上」：余额够就能开战，
 *      打不打得过另说——队伍太弱照样被一招秒。打败后再刷门票 20%。
 *   2. 输一次，下次血、攻各 +10%，最多 +50%（WorldState.bossLosses）；打赢后清零。
 *   3. 每次进副本老板都是满血（不留残血，退出等于重置）。
 *   4. 打赢：WorldState.beaten 记下，这栋楼归玩家；广场排行榜这一行显示玩家名字（Row.playerHolds）。
 *   5. 只有出战 AI 娘全部阵亡才算输（玩家本人不上场、没有血条）。复活卡不限次数，见 Items。
 */
object AiBosses {
    const val LOSS_STEP = 0.10f
    const val MAX_LOSS_STACKS = 5

    data class AiBoss(
        val nodeId: String,
        /** 老板本人（简体，显示名 i18n：aiboss.<nodeId>） */
        val person: String,
        /** 个人身价（十亿美元，真实量级）= 门票 */
        val worthB: Double,
        /** 身价来源和日期（来源链接在 docs/BOSS_TABLE.md） */
        val worthAsOf: String,
        /** true = 榜单上没有，按持股和公司估值估算 */
        val worthEstimate: Boolean,
        /** 公司名（排行榜、大厦门面） */
        val company: String,
        /** 公司市值或估值（十亿美元，真实量级） */
        val companyCapB: Double,
        /** 市值 / 估值的来源和日期 */
        val capAsOf: String,
        /** true = 上市公司市值；false = 未上市，最近一轮估值或估算 */
        val listed: Boolean,
        /** 现在打的单位（cards.json / Story.PEOPLE id） */
        val foe: String,
        /** 主线大厦 Boss 的主线段 id；公司老板为 null */
        val storyQuest: String? = null,
        /** 公司老板的大招名（简体，界面用 i18n aiboss.<nodeId>.ult） */
        val ultName: String = ""
    ) {
        val nameKey get() = "aiboss.$nodeId"
        /** 门票（真实量级，整数美元）：显示用 */
        val ticketRealUsd: Long get() = if (storyQuest == FIRST_STORY) 0L else Math.round(worthB * 1e9)
        /** 公司市值（真实量级，整数美元）：显示用 */
        val companyCapUsd: Long get() = Math.round(companyCapB * 1e9)
        /** 门票（游戏内部纳美元）= 身价 ÷ SCALE */
        val thresholdNano: Long get() = Economy.toNano(ticketRealUsd)
        /** 门票（游戏内部整数美元，老字段，向下取整） */
        val thresholdUsd: Long get() = thresholdNano / Market.USD
        val stars: Int get() = if (storyQuest == FIRST_STORY) 1 else starsFor(worthB)
        val base: BossTuning.Tune get() = BossTuning.of(storyQuest)
            ?: tierTune(stars, ultName).let { t -> t.copy(hpMul = t.hpMul * (BossKits.of(nodeId)?.hp ?: 1f)) }
        /** 主线要走到第几段（Story.QUESTS 下标）才开门 */
        val storyUnlock: Int get() = storyQuest?.let { q -> Story.QUESTS.indexOfFirst { it.id == q } }
            ?: Dungeons.on(nodeId).minOfOrNull { it.unlockQuest }?.coerceAtLeast(1) ?: 1
        /** 公司老板的等级：门槛和哪位主线老板相当，就按那一段的等级 + 星级 */
        val level: Int get() = storyQuest?.let { q -> Story.QUESTS.first { it.id == q }.boss!!.lv }
            ?: (Story.START_LV + Story.LV_PER_QUEST * maxOf(storyUnlock, stageFor(thresholdUsd)) + stars)
    }

    private const val FIRST_STORY = "launch2022"

    /** 星级按个人身价（十亿美元） */
    fun starsFor(worthB: Double) = when {
        worthB < 1 -> 1
        worthB < 5 -> 2
        worthB < 30 -> 3
        worthB < 150 -> 4
        else -> 5
    }

    /** 公司老板按星级的数值（套在代打 AI 娘的基础数值上） */
    fun tierTune(stars: Int, ultName: String) = when (stars) {
        1 -> BossTuning.Tune(1.8f, 1.05f, 45, ultName)
        2 -> BossTuning.Tune(2.4f, 1.10f, 65, ultName)
        3 -> BossTuning.Tune(3.0f, 1.15f, 85, ultName)
        4 -> BossTuning.Tune(3.6f, 1.20f, 110, ultName)
        else -> BossTuning.Tune(4.2f, 1.25f, 130, ultName)
    }

    private const val TRACKER = "2026-12-15 实时富豪榜"
    private const val HURUN = "2026-10 胡润百富榜"
    private const val SA = "2026-12-14 美股市值"

    private fun story(node: String, quest: String, person: String, worth: Double, worthAsOf: String, company: String, cap: Double,
                      capAsOf: String, listed: Boolean, worthEst: Boolean = false) =
        AiBoss(node, person, worth, worthAsOf, worthEst, company, cap, capAsOf, listed, Story.QUESTS.first { it.id == quest }.boss!!.foe, quest)

    private fun co(node: String, person: String, worth: Double, worthAsOf: String, company: String, cap: Double, capAsOf: String,
                   listed: Boolean, foe: String, ult: String, worthEst: Boolean = false) =
        AiBoss(node, person, worth, worthAsOf, worthEst, company, cap, capAsOf, listed, foe, null, ult)

    /** 顺序随便，id 永远不改（存档存 id）。来源链接见 docs/BOSS_TABLE.md。worthEst = 榜单上查不到，估算。 */
    val ALL: List<AiBoss> by lazy {
        listOf(
            story("launch", "launch2022", "ChatGPT", 0.0, "新手战，免票", "OpenAI", 1250.0, "2026-11 融资报道", false),
            story("hq", "board2023", "萨姆·奥特曼", 3.3, "2026-08 福布斯", "OpenAI", 1250.0, "2026-11 融资报道", false),
            story("datacenter", "deepseek2025", "梁文锋", 59.27, TRACKER, "DeepSeek", 52.0, "2026-07 融资", false),
            story("valley", "distill2026", "达里奥·阿莫迪", 29.31, TRACKER, "Anthropic", 1660.0, SA, true),
            story("xhq", "musk2026", "埃隆·马斯克", 916.3, TRACKER, "SpaceX（含 xAI）", 1995.0, "2026-12 美股市值", true),
            story("exchange", "jensen2026", "黄仁勋", 108.5, TRACKER, "英伟达", 3070.0, SA, true),
            co("google", "桑达尔·皮查伊", 1.1, "2025-07 彭博", "Alphabet", 3310.0, SA, true, "gemini", "搜索垄断"),
            co("meta", "马克·扎克伯格", 226.3, TRACKER, "Meta", 1760.0, SA, true, "llama", "元宇宙吞噬"),
            co("tencent", "马化腾", 38.89, TRACKER, "腾讯", 410.0, "2026-12 港股市值", true, "hunyuan", "全家桶围剿"),
            co("bytedance", "梁汝波", 4.0, "估算（约 1% 股份）", "字节跳动", 400.0, "2026 员工回购估值", false, "doubao", "算法推送", worthEst = true),
            co("alibaba", "吴泳铭", 0.5, "估算", "阿里巴巴", 222.1, "2026-12 港股市值", true, "qianwen", "双十一洪流", worthEst = true),
            co("huawei", "任正非", 1.6, "估算（约 0.7% 股份）", "华为", 160.0, "未上市，估算", false, "ascend", "备胎转正", worthEst = true),
            co("xiaomi", "雷军", 23.7, "$HURUN 推算（1690 亿元）", "小米", 81.23, "2026-12 港股市值", true, "mimo", "性价比屠夫", worthEst = true),
            co("ant", "井贤栋", 0.3, "估算", "蚂蚁集团", 78.54, "2023 回购估值", false, "ling", "分期账单", worthEst = true),
            co("meituan", "王兴", 5.0, "估算（约 8% 股份）", "美团", 55.51, "2026-12 港股市值", true, "longcat", "外卖狂潮", worthEst = true),
            co("cursor", "迈克尔·特鲁尔", 1.3, "估算（约 4.5% 股份）", "Anysphere（Cursor）", 29.3, "2025-11 D 轮", false, "cursor", "自动补全", worthEst = true),
            co("baidu", "李彦宏", 4.5, "估算（约 16% 股份）", "百度", 27.9, "2026-09 市值（1982 亿元）", true, "ernie", "竞价排名", worthEst = true),
            co("minimax", "闫俊杰", 3.2, "$HURUN（225 亿元）", "MiniMax", 20.4, "2026-06 港股市值（1593 亿港元）", true, "minimax", "海螺巨浪"),
            co("zhipu", "张鹏", 1.0, "估算", "智谱", 75.1, "2026-06 港股市值（5858 亿港元）", true, "moss", "清华学派", worthEst = true),
            co("moonshot", "杨植麟", 3.0, "估算（胡润 U35 白手创业第一）", "月之暗面", 50.0, "2026-10 融资", false, "kimi", "长文本吞没", worthEst = true),
            co("mistral", "阿瑟·门施", 2.0, "估算", "Mistral AI", 24.4, "2026-09 融资", false, "mistral", "开源西风", worthEst = true),
            co("cohere", "艾丹·戈麦斯", 0.8, "估算", "Cohere", 7.0, "2025-09 融资", false, "cohere", "企业合同", worthEst = true),
            co("stepfun", "姜大昕", 0.5, "估算", "阶跃星辰", 10.0, "2026-05 融资（约百亿美元）", false, "stepfun", "阶跃跃迁", worthEst = true),
            co("suno", "麦奇·舒尔曼", 0.5, "估算", "Suno", 5.4, "2026-06 D 轮", false, "suno", "一键成曲", worthEst = true),
            co("unisound", "黄伟", 0.1, "估算（2026 胡润落榜）", "云知声", 0.5, "估算（港股）", true, "unisound", "声纹锁定", worthEst = true),
            co("stability", "普雷姆·阿卡拉朱", 0.05, "估算", "Stability AI", 0.49, "2026-08 估值", false, "stability", "扩散雪崩", worthEst = true)
        )
    }

    private val byNode by lazy { ALL.associateBy { it.nodeId } }
    fun of(nodeId: String): AiBoss? = byNode[nodeId]

    /** 门槛相当于主线第几段（最后一位门槛 ≤ 它的主线老板所在段） */
    fun stageFor(thresholdUsd: Long): Int =
        ALL.filter { it.storyQuest != null && it.thresholdUsd <= thresholdUsd }
            .maxOfOrNull { Story.QUESTS.indexOfFirst { q -> q.id == it.storyQuest } } ?: 0

    /** STORY_LOCKED 主线没到 / NEED_MONEY 余额不够门票 / READY 能买票开战 / BEATEN 打败过（能再刷） */
    enum class Status { STORY_LOCKED, NEED_MONEY, READY, BEATEN }

    data class Check(
        val boss: AiBoss,
        val status: Status,
        /** 能买票进场（READY，或 BEATEN 且够付重刷门票） */
        val canChallenge: Boolean,
        /** 这次门票（纳美元）：没打败前全价 = 身价，打败后 20% */
        val ticketNano: Long,
        /** 余额离门票还差多少（纳美元），够了是 0 */
        val gapNano: Long,
        val losses: Int
    )

    fun beaten(b: AiBoss, questIdx: Int, w: WorldState) =
        b.nodeId in w.beaten || b.nodeId in w.cleared ||
            (b.storyQuest != null && questIdx > Story.QUESTS.indexOfFirst { it.id == b.storyQuest })

    /** @param totalNano 玩家累计消费总金额 Market.total()；余额 = 它 − w.paidNano */
    fun check(nodeId: String, questIdx: Int, totalNano: Long, w: WorldState): Check? {
        val b = of(nodeId) ?: return null
        val wasBeaten = beaten(b, questIdx, w)
        val ticket = Economy.ticketNano(nodeId, w, wasBeaten)
        val gap = (ticket - Economy.balance(totalNano, w)).coerceAtLeast(0L)
        val status = when {
            wasBeaten -> Status.BEATEN
            questIdx < b.storyUnlock -> Status.STORY_LOCKED
            gap > 0L -> Status.NEED_MONEY
            else -> Status.READY
        }
        val can = status == Status.READY || (status == Status.BEATEN && gap == 0L)
        return Check(b, status, can, ticket, gap, w.losses(nodeId))
    }

    /**
     * 打法校准（BossBalanceTest 模拟定的，见 docs/BOSS_TABLE.md）：
     * hp = 血量再乘多少（目标：刚够门票的满编三人队，按身价分大小老板：不带卡胜率 ★1 约 65% 到 ★5 约 30%，黄仁勋最难约 20%）；
     * hit = 普通招按出战角色最大体力的百分比打（BattleState.bossHit），决定难度。
     */
    data class Fit(val hp: Float, val hit: Int)
    val FIT: Map<String, Fit> = mapOf(
        "launch" to Fit(0.409f, 20),
        "hq" to Fit(0.298f, 75),
        "datacenter" to Fit(0.451f, 153),
        "valley" to Fit(0.302f, 124),
        "xhq" to Fit(0.262f, 400),
        "exchange" to Fit(0.257f, 104),
        "google" to Fit(0.202f, 43),
        "meta" to Fit(0.390f, 71),
        "tencent" to Fit(0.219f, 80),
        "bytedance" to Fit(0.670f, 60),
        "alibaba" to Fit(0.631f, 19),
        "huawei" to Fit(0.416f, 37),
        "xiaomi" to Fit(0.443f, 55),
        "ant" to Fit(0.415f, 123),
        "meituan" to Fit(0.497f, 63),
        "cursor" to Fit(0.547f, 35),
        "baidu" to Fit(0.230f, 52),
        "minimax" to Fit(0.324f, 41),
        "zhipu" to Fit(0.345f, 68),
        "moonshot" to Fit(0.600f, 3),
        "mistral" to Fit(0.576f, 32),
        "cohere" to Fit(0.446f, 68),
        "stepfun" to Fit(0.628f, 100),
        "suno" to Fit(0.540f, 98),
        "unisound" to Fit(0.404f, 95),
        "stability" to Fit(0.323f, 31)
    )

    fun fit(nodeId: String) = FIT[nodeId] ?: Fit(1f, 0)

    /** 开战时填 BattleState.bossHit（含输了变强）；同时 bossAtk0 = 老板开战时的攻击 */
    fun hitPct(nodeId: String, w: WorldState): Int {
        if (of(nodeId) == null) return 0
        val h = fit(nodeId).hit
        return if (h <= 0) 0 else Math.round(h * (1f + LOSS_STEP * w.losses(nodeId).coerceIn(0, MAX_LOSS_STACKS)))
    }

    /** 这一场老板的最终数值：基础 × 校准 × 输了变强。每次开战都重新算，满血开打。 */
    fun tuneFor(nodeId: String, w: WorldState): BossTuning.Tune? {
        val b = of(nodeId) ?: return null
        val t = b.base.let { it.copy(hpMul = it.hpMul * fit(nodeId).hp) }
        return scaled(t, w.losses(nodeId))
    }

    fun mech(nodeId: String): String? = BossKits.of(nodeId)?.mech

    /** 引擎 / 模拟用：base = 代打单位（mkUnit(foe, level)），套上招式和数值 */
    fun fighter(base: com.aitrainer.game.battle.Fighter, nodeId: String, w: WorldState): com.aitrainer.game.battle.Fighter {
        val t = tuneFor(nodeId, w) ?: return base
        val f = BossTuning.fighter(base, t)
        return BossKits.skills(nodeId, t)?.let { f.copy(skills = it) } ?: f
    }

    /** 游戏里用：mkUnit(boss.foe, boss.level) 之后套一次；开战时 BattleState.mech = mech(nodeId) */
    fun mon(m: com.aitrainer.game.Mon, nodeId: String, w: WorldState): com.aitrainer.game.Mon {
        val t = tuneFor(nodeId, w) ?: return m
        val b = BossTuning.mon(m, t)
        return BossKits.skills(nodeId, t)?.let { b.copy(def = b.def.copy(skills = it)) } ?: b
    }

    fun scaled(t: BossTuning.Tune, losses: Int): BossTuning.Tune {
        val grow = 1f + LOSS_STEP * losses.coerceIn(0, MAX_LOSS_STACKS)
        return t.copy(hpMul = t.hpMul * grow, atkMul = t.atkMul * grow)
    }

    // ---------- 血条 = 身价（老板 12-15 同意：「可以」） ----------

    /**
     * 血条上显示的钱（真实美元）：觉醒前 = 身价 × 剩余血量比例，打一下掉一笔钱，打空 = 把他打破产。
     * 市值觉醒后（BattleState.capitalUsed）公司市值并进来：显示 = (身价 + 公司市值) × 剩余血量比例，数字一下子跳上去。
     * 一下伤害显示的钱 = 打之前的 moneyBar − 打之后的 moneyBar。
     */
    fun moneyBar(nodeId: String, hp: Int, hpMax: Int, awakened: Boolean): Long {
        val b = of(nodeId) ?: return 0L
        if (hpMax <= 0) return 0L
        val pool = b.worthB * 1e9 + if (awakened) b.companyCapB * 1e9 else 0.0
        return Math.round(pool * hp.coerceIn(0, hpMax) / hpMax)
    }

    /**
     * 队伍越有钱伤害越高（老板 12-15 同意的方案：AI 娘伤害按队伍累计消费换算）：
     * 开战时出场 AI 娘的攻击 × partyAtkMul。队伍累计消费刚够门票 = ×1.0；每多 10 倍 +25%，最多 ×1.6。
     * @param teamNano 出场 AI 娘个人累计消费之和；ticketNano 这位老板的全价门票
     */
    fun partyAtkMul(nodeId: String, teamNano: Long): Float {
        val ticket = of(nodeId)?.thresholdNano ?: return 1f
        if (ticket <= 0L || teamNano <= ticket) return 1f
        val x = Math.log10(teamNano.toDouble() / ticket)
        return (1.0 + 0.25 * x).coerceAtMost(1.6).toFloat()
    }

    // ---------- 市值觉醒（老板 12-15：「第一个老板大 boss 被击败，启动一个逻辑，后续的老板 boss 可以在血量剩余 20%
    // 把市值转化为真实数值，打败了就是玩家资产，输了就退出大厦，他们状态刷新」） ----------

    /** 打败这位老板后开启（萨姆·奥特曼：GPT 发布会是新手战，他是第一位要买票的大 Boss） */
    const val CAPITAL_UNLOCK = "hq"
    /** 觉醒强度封顶的市值（十亿美元）：≥ 它的公司按满强度算，免得最贵的老板变成数学上打不过 */
    const val CAPITAL_FULL_B = 3500.0

    fun capitalOn(w: WorldState) = CAPITAL_UNLOCK in w.beaten

    /** 开战时填 BattleState.capital：0..1000 = 强度；-1 = 还没开启（或不是 AI 老板） */
    fun capitalPower(nodeId: String, w: WorldState): Int {
        val b = of(nodeId) ?: return -1
        if (!capitalOn(w)) return -1
        return Math.round(capitalPowerOf(b.companyCapB) * 1000f)
    }
    /** 市值 → 0..1：ln(市值) / ln(3.5 万亿)，不到 10 亿美元按 0 */
    fun capitalPowerOf(capB: Double): Float =
        if (capB <= 1.0) 0f else (Math.log(capB) / Math.log(CAPITAL_FULL_B)).coerceIn(0.0, 1.0).toFloat()

    /** 玩家资产（真实美元）= 觉醒后打败的老板的公司市值之和，同一家公司只算一次。只显示，不能花。 */
    fun assetsUsd(w: WorldState): Long =
        w.captured.mapNotNull { of(it) }.distinctBy { it.company }.sumOf { it.companyCapUsd }

    /** 排行榜一行。playerHolds = 玩家打败过（大厦归玩家，名字替换老板）；capturedCap = 公司市值已记进玩家资产 */
    data class Row(val boss: AiBoss, val rank: Int, val playerHolds: Boolean, val capturedCap: Boolean, val check: Check)

    /** 广场排行榜：按门票（个人身价）从高到低。公司市值 boss.companyCapUsd 挂在旁边和大厦门面上。 */
    fun leaderboard(questIdx: Int, totalNano: Long, w: WorldState): List<Row> =
        ALL.sortedByDescending { it.ticketRealUsd }.mapIndexed { i, b ->
            val c = check(b.nodeId, questIdx, totalNano, w)!!
            Row(b, i + 1, c.status == Status.BEATEN, b.nodeId in w.captured, c)
        }
}
