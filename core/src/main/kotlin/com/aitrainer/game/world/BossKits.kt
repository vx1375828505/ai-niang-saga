package com.aitrainer.game.world

import com.aitrainer.game.AiTrainerGame
import com.aitrainer.game.battle.BattleEngine as E

/**
 * 每位 AI 老板的技能、专属机制和打法提示（2026-12-15，老板原话「设计好 boss 的技能和数值还有机制，全部 boss」）。
 * 技能名取自本人或公司公开的事件、产品、外号，夸张但不编造事实。
 *
 * 老板出招规则（引擎 BattleEngine.reply）：
 * - pw > 0：普通攻击，伤害走攻防公式。
 * - pw = 0、eff = heal：回 10% 血；pw = 0 其他：架盾（我方下一击 ×0.65）。
 * - 大招（ult）：强攻回合（第 3、6、9… 回合）必放，伤害 = 出战 AI 娘最大体力 × ult%，防御 ×0.55；
 *   ult ≥ 100 时满血不防也会被一招打倒。数值在 AiBosses（星级）或 BossTuning（主线）。
 * - 机制（mech）每场只有一个，让每位老板打法不一样。
 */
object BossKits {
    data class Move(val id: String, val name: String, val pw: Int, val eff: String? = null)

    data class Kit(
        /** 本人（简体） */
        val who: String,
        /** 3 个普通招（主线老板为空：用 Story.PEOPLE / cards.json 里已有的招） */
        val moves: List<Move>,
        val mech: String,
        /** 机制名（简体，三语 key：mech.<mech>.<nodeId>） */
        val mechName: String,
        /** 机制一句话说明 */
        val mechDesc: String,
        /** 打法提示：谁克他、为什么要团队 */
        val counter: String,
        /** 血量微调：代打 AI 娘底子和机制强弱不同，按模拟把同星级老板拉到差不多难度（BossBalanceTest） */
        val hp: Float = 1f
    )

    private fun k(who: String, mech: String, mechName: String, mechDesc: String, counter: String, vararg moves: Move) =
        Kit(who, moves.toList(), mech, mechName, mechDesc, counter)
    private fun m(id: String, name: String, pw: Int, eff: String? = null) = Move(id, name, pw, eff)

    private const val TEAM = "大招打单人"
    val KITS: Map<String, Kit> = linkedMapOf(
        // ---- 主线 6 位：招式沿用剧情，机制沿用 Story.Boss.mech ----
        "launch" to k("ChatGPT", "viral", "爆款传播", "每回合攻击 +4%，拖得越久越疼", "新手战，打快就赢；大招只有 20%，不会秒人"),
        "hq" to k("萨姆·奥特曼", "comeback", "董事会回归", "第一次被打倒会满血回来再打一轮", "两条命：留好饮料和复活卡打第二轮；大招 45% 不防会掉一大截"),
        "datacenter" to k("梁文锋", "busy", "服务器繁忙", "30% 回合没空出手，白挨打", "血最厚（×4.5），靠持久战；大招不防会被秒，要有能防御的 AI 娘轮流挡"),
        "valley" to k("达里奥·阿莫迪", "distill", "蒸馏指控", "被点名的 AI 娘挨打 ×1.5，还可能被封一回合", "被点名的别上场，用没被点名的打；大招 85%"),
        "xhq" to k("埃隆·马斯克", "statute", "诉讼缠身", "官司缠身，每回合攻击 -10%，越拖越弱", "前几回合最危险，先防住开头两次大招（115% 必秒）再反攻"),
        "exchange" to k("黄仁勋", "comeback", "皮衣二阶段", "第一次被打倒会满血回来（两条命）",
            "全场最强：大招「算力垄断」150% 必秒，防御也只剩一半血；两条命要换人轮着防，复活卡越多越稳，单挑没有胜算"),

        // ---- 公司老板（暂由公司的 AI 娘代打，招式换成老板本人的）----
        "google" to k("桑达尔·皮查伊", E.DRAIN, "流量虹吸", "普通招打中我方后回复伤害的 25%（大招不回）", "它越打越回血，要高爆发一口气压血；会防御的 AI 娘挡大招，少挨打它就少回血",
            m("google_rank", "搜索排名", 70), m("google_ads", "广告竞价", 55), m("google_android", "安卓全家桶", 0)),
        "meta" to k("马克·扎克伯格", "viral", "全员开源", "每回合攻击 +4%", "攻击一直涨，拖不起：开局集中火力，大招回合换防御型顶住",
            m("meta_llama", "Llama 开源", 65), m("meta_vr", "元宇宙头盔", 50), m("meta_poach", "天价挖角", 80)),
        "tencent" to k("马化腾", E.REGEN, "全家桶续命", "每回合末回 3% 血", "回血快，伤害不够打不动；带满输出位，有余力再上辅助",
            m("tencent_wechat", "微信轰炸", 60), m("tencent_pay", "充值礼包", 0, "heal"), m("tencent_game", "王者开黑", 75)),
        "bytedance" to k("梁汝波", E.THORNS, "推荐沉迷", "每次打中它，反弹 10% 伤害给出手的人", "越猛的招反弹越多：主力别一直站场，轮换出手；带饮料补反弹的血",
            m("bytedance_feed", "刷不停", 55), m("bytedance_hot", "热榜爆款", 75), m("bytedance_force", "大力出奇迹", 85)),
        "alibaba" to k("吴泳铭", E.ENRAGE, "双十一零点", "血量掉到一半时攻击 ×1.3", "后半场更凶：半血前把饮料和复活卡留着，过半后轮换着防",
            m("alibaba_cloud", "阿里云压顶", 70), m("alibaba_flash", "淘宝秒杀", 60), m("alibaba_qwen", "千问开源", 0)),
        "huawei" to k("任正非", E.FORTRESS, "备胎转正", "每隔一回合架盾，我方伤害 ×0.65", "盾回合用穿透招（pierce）或留着防御；不架盾的回合再全力输出",
            m("huawei_ascend", "昇腾算力", 75), m("huawei_wolf", "狼性文化", 85), m("huawei_harmony", "鸿蒙护体", 0)),
        "xiaomi" to k("雷军", E.ENRAGE, "Are you OK", "血量掉到一半时攻击 ×1.3", "半血后的大招最危险，提前把防御型换上来",
            m("xiaomi_value", "性价比冲击", 60), m("xiaomi_fans", "米粉狂欢", 0, "heal"), m("xiaomi_car", "造车狂飙", 85)),
        "ant" to k("井贤栋", E.DRAIN, "余额宝复利", "普通招打中我方后回复伤害的 25%（大招不回）", "少挨打就少回血：大招回合必须防住",
            m("ant_scan", "扫码支付", 60), m("ant_credit", "芝麻信用", 55), m("ant_yuebao", "余额宝", 0, "heal")),
        "meituan" to k("王兴", "viral", "外卖补贴战", "每回合攻击 +4%", "越拖越凶，开局全力打",
            m("meituan_rider", "骑手冲锋", 65), m("meituan_coupon", "满减券", 50), m("meituan_ai", "龙猫上岗", 75)),
        "cursor" to k("迈克尔·特鲁尔", E.FICKLE, "Tab 一下", "大招不按 3 回合一放，每回合 35% 随机放", "大招没规律：预告一出就防，平时让血多的站场",
            m("cursor_tab", "Tab 补全", 55), m("cursor_agent", "Agent 改全仓", 80), m("cursor_diff", "一键 diff", 60)),
        "baidu" to k("李彦宏", "comeback", "All in AI", "第一次被打倒会满血回来", "两条命，第二轮要留资源",
            m("baidu_ernie", "文心一言", 65), m("baidu_robotaxi", "萝卜快跑", 75), m("baidu_search", "百度一下", 55)),
        "minimax" to k("闫俊杰", E.FICKLE, "海螺随机", "大招每回合 35% 随机放", "看预告随时防，血少的别站场",
            m("minimax_video", "海螺视频", 70), m("minimax_talk", "星野聊天", 50), m("minimax_voice", "语音克隆", 60)),
        "zhipu" to k("张鹏", E.FORTRESS, "清华学派", "每隔一回合架盾", "盾回合用穿透或防御，空档回合输出",
            m("zhipu_glm", "GLM 开源", 65), m("zhipu_agent", "AutoGLM 代办", 60), m("zhipu_ipo", "港股敲钟", 0)),
        "moonshot" to k("杨植麟", E.DRAIN, "长上下文", "普通招打中我方后回复伤害的 25%（大招不回）", "读得越多回得越多：大招必须防",
            m("moonshot_read", "百卷精读", 65), m("moonshot_k2", "K2 开源", 70), m("moonshot_long", "两百万字", 50)),
        "mistral" to k("阿瑟·门施", "viral", "开源西风", "每回合攻击 +4%", "开局集中火力",
            m("mistral_open", "权重开源", 60), m("mistral_euro", "欧洲主权 AI", 70), m("mistral_chat", "Le Chat", 50)),
        "cohere" to k("艾丹·戈麦斯", E.FORTRESS, "企业合同", "每隔一回合架盾", "盾回合别浪费大招",
            m("cohere_rag", "检索增强", 60), m("cohere_paper", "Transformer 作者", 70), m("cohere_deal", "大客户合同", 0)),
        "stepfun" to k("姜大昕", E.ENRAGE, "阶跃突破", "血量掉到一半时攻击 ×1.3", "半血后小心",
            m("stepfun_step", "Step 多模态", 60), m("stepfun_jump", "阶跃一跳", 55), m("stepfun_think", "推理加深", 0)),
        "suno" to k("麦奇·舒尔曼", E.THORNS, "洗脑神曲", "每次打中它，反弹 10% 伤害", "轮换出手分摊反弹",
            m("suno_song", "一键成歌", 55), m("suno_remix", "翻唱混音", 50), m("suno_loop", "单曲循环", 0, "heal")),
        "unisound" to k("黄伟", "busy", "语音识别中", "30% 回合听不清，没出手", "趁它发呆多输出",
            m("unisound_asr", "语音识别", 55), m("unisound_med", "医疗问诊", 50), m("unisound_shan", "山海大模型", 65)),
        "stability" to k("普雷姆·阿卡拉朱", "statute", "版权官司", "官司缠身，每回合攻击 -10%", "最弱的老板，熬过开头两回合就好打",
            m("stability_sd", "Stable Diffusion", 60), m("stability_open", "开源模型", 50), m("stability_film", "好莱坞合作", 55))
    )

    fun of(nodeId: String): Kit? = KITS[nodeId]

    /** 公司老板的整套招（3 普通 + 大招）；主线老板返回 null，用剧情原招 */
    fun skills(nodeId: String, t: BossTuning.Tune): List<AiTrainerGame.Skill>? {
        val kit = of(nodeId) ?: return null
        if (kit.moves.isEmpty()) return null
        return kit.moves.map { AiTrainerGame.Skill(it.id, it.name, it.pw, 0, 1f, it.eff, null, "") } + BossTuning.ult(t)
    }
}
