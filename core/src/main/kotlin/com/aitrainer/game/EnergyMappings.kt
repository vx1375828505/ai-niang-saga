package com.aitrainer.game

/**
 * T62 / T61 / T64 特效图集数据映射层（基于 T60 的 EnergyArt 多图集索引）。
 * - T62：27 位 AI 娘大招（energy-ai1 0..15 + energy-ai2 0..10），外加 gpt/claude 回退旧版 energy。
 * - T61：20 位公司老板共 60 个普通招（energy-boss1..4，对应 BossKits.Move.id）。
 * - T64：老板战演出事件（energy3 4..15 为主分支现成资源；energy4 0..2 为 PR #66 可选扩展）。
 * 纯数据与索引查找，不修改任何绘制类或 UI。
 */
internal object EnergyMappings {
    val AI_ATLASES = listOf("energy-ai1", "energy-ai2")
    val BOSS_MOVE_ATLASES = listOf("energy-boss1", "energy-boss2", "energy-boss3", "energy-boss4")
    val EVENT_ATLASES = listOf("energy3", "energy4")

    // ---------- T62: 27 AI-niang ultimates ----------

    val aiUltEntries: Map<String, EnergyArt.Entry> = linkedMapOf(
        // energy-ai1 (0..15)
        "kimi" to EnergyArt.Entry("energy-ai1", 0, "ult-kimi"),
        "doubao" to EnergyArt.Entry("energy-ai1", 1, "ult-doubao"),
        "qianwen" to EnergyArt.Entry("energy-ai1", 2, "ult-qianwen"),
        "deepseek" to EnergyArt.Entry("energy-ai1", 3, "ult-deepseek"),
        "gemini" to EnergyArt.Entry("energy-ai1", 4, "ult-gemini"),
        "grok" to EnergyArt.Entry("energy-ai1", 5, "ult-grok"),
        "glm" to EnergyArt.Entry("energy-ai1", 6, "ult-glm"),
        "minimax" to EnergyArt.Entry("energy-ai1", 7, "ult-minimax"),
        "stepfun" to EnergyArt.Entry("energy-ai1", 8, "ult-stepfun"),
        "ernie" to EnergyArt.Entry("energy-ai1", 9, "ult-ernie"),
        "hunyuan" to EnergyArt.Entry("energy-ai1", 10, "ult-hunyuan"),
        "ling" to EnergyArt.Entry("energy-ai1", 11, "ult-ling"),
        "llama" to EnergyArt.Entry("energy-ai1", 12, "ult-llama"),
        "longcat" to EnergyArt.Entry("energy-ai1", 13, "ult-longcat"),
        "unisound" to EnergyArt.Entry("energy-ai1", 14, "ult-unisound"),
        "cohere" to EnergyArt.Entry("energy-ai1", 15, "ult-cohere"),
        // energy-ai2 (0..10)
        "mistral" to EnergyArt.Entry("energy-ai2", 0, "ult-mistral"),
        "mimo" to EnergyArt.Entry("energy-ai2", 1, "ult-mimo"),
        "cursor" to EnergyArt.Entry("energy-ai2", 2, "ult-cursor"),
        "nemotron" to EnergyArt.Entry("energy-ai2", 3, "ult-nemotron"),
        "rwkv" to EnergyArt.Entry("energy-ai2", 4, "ult-rwkv"),
        "comfyui" to EnergyArt.Entry("energy-ai2", 5, "ult-comfyui"),
        "ollama" to EnergyArt.Entry("energy-ai2", 6, "ult-ollama"),
        "moss" to EnergyArt.Entry("energy-ai2", 7, "ult-moss"),
        "suno" to EnergyArt.Entry("energy-ai2", 8, "ult-suno"),
        "stability" to EnergyArt.Entry("energy-ai2", 9, "ult-stability"),
        "ascend" to EnergyArt.Entry("energy-ai2", 10, "ult-ascend")
    )

    fun aiUltimate(actorId: String?, skill: String = "ult", index: EnergyArt.AtlasIndex? = null): EnergyArt.Entry? {
        if (skill != "ult" || actorId.isNullOrBlank()) return null
        val key = aiUltEntries[actorId]?.key ?: ("ult-$actorId")
        if (index != null) {
            index.lookupIn(key, AI_ATLASES)?.let { return it }
            if (actorId == "gpt" || actorId == "claude") {
                index.lookup(key, EnergyArt.LEGACY_ATLAS)?.let { return it }
            }
        }
        aiUltEntries[actorId]?.let { return it }
        return if (actorId == "gpt" || actorId == "claude") {
            EnergyArt.ultimate(actorId, skill)?.let { EnergyArt.Entry(EnergyArt.LEGACY_ATLAS, it, EnergyArt.keys[it]) }
        } else null
    }

    // ---------- T61: 60 company boss normal attacks ----------

    val bossMoveEntries: Map<String, EnergyArt.Entry> = linkedMapOf(
        // energy-boss1 (0..15)
        "google_rank" to EnergyArt.Entry("energy-boss1", 0, "google-search-rank"),
        "google_ads" to EnergyArt.Entry("energy-boss1", 1, "google-ad-bid"),
        "google_android" to EnergyArt.Entry("energy-boss1", 2, "google-android-suite"),
        "meta_llama" to EnergyArt.Entry("energy-boss1", 3, "meta-llama-open"),
        "meta_vr" to EnergyArt.Entry("energy-boss1", 4, "meta-vr-headset"),
        "meta_poach" to EnergyArt.Entry("energy-boss1", 5, "meta-poach-talent"),
        "tencent_wechat" to EnergyArt.Entry("energy-boss1", 6, "tencent-wechat-bomb"),
        "tencent_pay" to EnergyArt.Entry("energy-boss1", 7, "tencent-topup-heal"),
        "tencent_game" to EnergyArt.Entry("energy-boss1", 8, "tencent-honor-squad"),
        "bytedance_feed" to EnergyArt.Entry("energy-boss1", 9, "bytedance-endless-scroll"),
        "bytedance_hot" to EnergyArt.Entry("energy-boss1", 10, "bytedance-trending-hit"),
        "bytedance_force" to EnergyArt.Entry("energy-boss1", 11, "bytedance-brute-force"),
        "alibaba_cloud" to EnergyArt.Entry("energy-boss1", 12, "alibaba-cloud-press"),
        "alibaba_flash" to EnergyArt.Entry("energy-boss1", 13, "alibaba-flash-sale"),
        "alibaba_qwen" to EnergyArt.Entry("energy-boss1", 14, "alibaba-qwen-shield"),
        "huawei_ascend" to EnergyArt.Entry("energy-boss1", 15, "huawei-ascend-compute"),
        // energy-boss2 (0..15)
        "huawei_wolf" to EnergyArt.Entry("energy-boss2", 0, "huawei-wolf-spirit"),
        "huawei_harmony" to EnergyArt.Entry("energy-boss2", 1, "huawei-harmony-guard"),
        "xiaomi_value" to EnergyArt.Entry("energy-boss2", 2, "xiaomi-value-strike"),
        "xiaomi_fans" to EnergyArt.Entry("energy-boss2", 3, "xiaomi-fan-heal"),
        "xiaomi_car" to EnergyArt.Entry("energy-boss2", 4, "xiaomi-ev-drift"),
        "ant_scan" to EnergyArt.Entry("energy-boss2", 5, "ant-qr-scan"),
        "ant_credit" to EnergyArt.Entry("energy-boss2", 6, "ant-credit-seal"),
        "ant_yuebao" to EnergyArt.Entry("energy-boss2", 7, "ant-yuebao-heal"),
        "meituan_rider" to EnergyArt.Entry("energy-boss2", 8, "meituan-rider-charge"),
        "meituan_coupon" to EnergyArt.Entry("energy-boss2", 9, "meituan-coupon-slice"),
        "meituan_ai" to EnergyArt.Entry("energy-boss2", 10, "meituan-longcat-pounce"),
        "cursor_tab" to EnergyArt.Entry("energy-boss2", 11, "cursor-tab-complete"),
        "cursor_agent" to EnergyArt.Entry("energy-boss2", 12, "cursor-agent-refactor"),
        "cursor_diff" to EnergyArt.Entry("energy-boss2", 13, "cursor-one-diff"),
        "baidu_ernie" to EnergyArt.Entry("energy-boss2", 14, "baidu-ernie-scroll"),
        "baidu_robotaxi" to EnergyArt.Entry("energy-boss2", 15, "baidu-apollo-rush"),
        // energy-boss3 (0..15)
        "baidu_search" to EnergyArt.Entry("energy-boss3", 0, "baidu-search-ping"),
        "minimax_video" to EnergyArt.Entry("energy-boss3", 1, "minimax-hailuo-wave"),
        "minimax_talk" to EnergyArt.Entry("energy-boss3", 2, "minimax-xingye-dream"),
        "minimax_voice" to EnergyArt.Entry("energy-boss3", 3, "minimax-voice-clone"),
        "zhipu_glm" to EnergyArt.Entry("energy-boss3", 4, "zhipu-glm-open"),
        "zhipu_agent" to EnergyArt.Entry("energy-boss3", 5, "zhipu-autoglm-chain"),
        "zhipu_ipo" to EnergyArt.Entry("energy-boss3", 6, "zhipu-ipo-gong"),
        "moonshot_read" to EnergyArt.Entry("energy-boss3", 7, "moonshot-hundred-books"),
        "moonshot_k2" to EnergyArt.Entry("energy-boss3", 8, "moonshot-k2-open"),
        "moonshot_long" to EnergyArt.Entry("energy-boss3", 9, "moonshot-2m-context"),
        "mistral_open" to EnergyArt.Entry("energy-boss3", 10, "mistral-open-weights"),
        "mistral_euro" to EnergyArt.Entry("energy-boss3", 11, "mistral-sovereign-ai"),
        "mistral_chat" to EnergyArt.Entry("energy-boss3", 12, "mistral-le-chat"),
        "cohere_rag" to EnergyArt.Entry("energy-boss3", 13, "cohere-rag-fetch"),
        "cohere_paper" to EnergyArt.Entry("energy-boss3", 14, "cohere-transformer"),
        "cohere_deal" to EnergyArt.Entry("energy-boss3", 15, "cohere-enterprise-shield"),
        // energy-boss4 (0..11)
        "stepfun_step" to EnergyArt.Entry("energy-boss4", 0, "stepfun-multimodal"),
        "stepfun_jump" to EnergyArt.Entry("energy-boss4", 1, "stepfun-leap-strike"),
        "stepfun_think" to EnergyArt.Entry("energy-boss4", 2, "stepfun-deep-reason"),
        "suno_song" to EnergyArt.Entry("energy-boss4", 3, "suno-one-click-song"),
        "suno_remix" to EnergyArt.Entry("energy-boss4", 4, "suno-remix-mash"),
        "suno_loop" to EnergyArt.Entry("energy-boss4", 5, "suno-loop-heal"),
        "unisound_asr" to EnergyArt.Entry("energy-boss4", 6, "unisound-voice-rec"),
        "unisound_med" to EnergyArt.Entry("energy-boss4", 7, "unisound-med-consult"),
        "unisound_shan" to EnergyArt.Entry("energy-boss4", 8, "unisound-shanhai"),
        "stability_sd" to EnergyArt.Entry("energy-boss4", 9, "stability-sd-gen"),
        "stability_open" to EnergyArt.Entry("energy-boss4", 10, "stability-open-model"),
        "stability_film" to EnergyArt.Entry("energy-boss4", 11, "stability-hollywood")
    )

    fun bossMove(moveId: String?, index: EnergyArt.AtlasIndex? = null): EnergyArt.Entry? {
        if (moveId.isNullOrBlank()) return null
        val static = bossMoveEntries[moveId] ?: return null
        return index?.lookupIn(static.key, BOSS_MOVE_ATLASES) ?: static
    }

    // ---------- T64: boss staging / battle event mapping ----------

    val eventEntries: Map<String, EnergyArt.Entry> = linkedMapOf(
        // energy3 (4..15) — present on main
        "phase2-altman" to EnergyArt.Entry("energy3", 4, "phase2-altman"),
        "phase2-jensen" to EnergyArt.Entry("energy3", 5, "phase2-jensen"),
        "phase2-baidu" to EnergyArt.Entry("energy3", 6, "phase2-baidu"),
        "phase2-burst" to EnergyArt.Entry("energy3", 7, "phase2-burst"),
        "boss-intro-beam" to EnergyArt.Entry("energy3", 8, "boss-intro-beam"),
        "boss-intro-ring" to EnergyArt.Entry("energy3", 9, "boss-intro-ring"),
        "boss-defeat-shatter" to EnergyArt.Entry("energy3", 10, "boss-defeat-shatter"),
        "boss-defeat-dissolve" to EnergyArt.Entry("energy3", 11, "boss-defeat-dissolve"),
        "recruit-pillar" to EnergyArt.Entry("energy3", 12, "recruit-pillar"),
        "recruit-burst" to EnergyArt.Entry("energy3", 13, "recruit-burst"),
        "conquer-pillar" to EnergyArt.Entry("energy3", 14, "conquer-pillar"),
        "conquer-crown" to EnergyArt.Entry("energy3", 15, "conquer-crown"),
        // energy4 (0..2) — added by PR #66 (optional fallback when absent on main)
        "boss-name-sweep" to EnergyArt.Entry("energy4", 0, "boss-name-sweep"),
        "boss-coin-rain" to EnergyArt.Entry("energy4", 1, "boss-coin-rain"),
        "team-levelup" to EnergyArt.Entry("energy4", 2, "team-levelup")
    )

    val optionalEnergy4Keys: Set<String> = setOf("boss-name-sweep", "boss-coin-rain", "team-levelup")

    fun event(key: String?, index: EnergyArt.AtlasIndex? = null): EnergyArt.Entry? {
        if (key.isNullOrBlank()) return null
        val static = eventEntries[key] ?: return null
        if (index != null) {
            index.lookupIn(static.key, EVENT_ATLASES)?.let { return it }
            if (key in optionalEnergy4Keys) return null
        }
        return static
    }

    /** Phase-2 / comeback visual for a boss nodeId; falls back to generic phase2-burst. */
    fun phase2Entry(nodeId: String?, index: EnergyArt.AtlasIndex? = null): EnergyArt.Entry =
        when (nodeId) {
            "hq" -> event("phase2-altman", index)
            "exchange" -> event("phase2-jensen", index)
            "baidu" -> event("phase2-baidu", index)
            else -> event("phase2-burst", index)
        } ?: eventEntries.getValue("phase2-burst")

    enum class BossShowKind {
        INTRO, PHASE2, DEFEAT_STORY, DEFEAT_COMPANY, RECRUIT, CONQUER,
        NAME_SWEEP, COIN_RAIN, TEAM_LEVELUP
    }

    /** Resolve ordered atlas entries for T64 boss staging / settlement events; missing optional energy4 returns empty. */
    fun bossShowEntries(
        kind: BossShowKind,
        nodeId: String? = null,
        index: EnergyArt.AtlasIndex? = null
    ): List<EnergyArt.Entry> = when (kind) {
        BossShowKind.INTRO -> listOfNotNull(event("boss-intro-beam", index), event("boss-intro-ring", index))
        BossShowKind.PHASE2 -> listOf(phase2Entry(nodeId, index))
        BossShowKind.DEFEAT_STORY -> listOfNotNull(event("boss-defeat-shatter", index))
        BossShowKind.DEFEAT_COMPANY -> listOfNotNull(event("boss-defeat-dissolve", index))
        BossShowKind.RECRUIT -> listOfNotNull(event("recruit-pillar", index), event("recruit-burst", index))
        BossShowKind.CONQUER -> listOfNotNull(event("conquer-pillar", index), event("conquer-crown", index))
        BossShowKind.NAME_SWEEP -> listOfNotNull(event("boss-name-sweep", index))
        BossShowKind.COIN_RAIN -> listOfNotNull(event("boss-coin-rain", index))
        BossShowKind.TEAM_LEVELUP -> listOfNotNull(event("team-levelup", index))
    }
}
