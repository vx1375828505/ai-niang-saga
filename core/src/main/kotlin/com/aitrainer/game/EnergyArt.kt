package com.aitrainer.game

import kotlin.math.sin

/** Atlas indices are independent of the 112 sound keys in sheets.txt. */
internal object EnergyArt {
    val keys = listOf("ult-gpt","ult-altman","ult-liang","ult-claude","ult-musk","ult-jensen",
        "wind-floor","wind-lift","aura-0","aura-1","aura-2","aura-3",
        "hit-cross","hit-ring","hit-shards","hit-wake")

    fun ultimate(actor: String?, skill: String): Int? {
        if (skill != "ult") return null
        return when (actor) {
            "gpt" -> 0
            "altman" -> 1
            "liang" -> 2
            "claude" -> 3
            "musk" -> 4
            "jensen" -> 5
            else -> null
        }
    }

    fun aura(level: Int) = 8 + level.coerceIn(0,3)
    fun strength(level: Int) = .34f + .21f * level.coerceIn(0,3)

    // ---------- T60 multi-atlas index & 20 company boss ultimates ----------

    const val LEGACY_ATLAS = "energy"
    val BOSS_ATLASES = listOf("energy", "energy2", "energy3")
    val KNOWN_ATLASES = listOf(
        "energy", "energy2", "energy3", "energy4",
        "energy-ai1", "energy-ai2",
        "energy-boss1", "energy-boss2", "energy-boss3", "energy-boss4"
    )

    private val INDEX_PREFIX = Regex("""^\d+\s+""")

    data class Entry(val atlas: String, val index: Int, val key: String)

    data class AtlasIndex(
        val pages: Map<String, List<String?>>,
        val byAtlas: Map<String, Map<String, Entry>>,
        val entries: Map<String, Entry>
    ) {
        /** Look up a key across atlases (default order: legacy first), or constrain to one atlas. */
        fun lookup(key: String?, atlas: String? = null): Entry? {
            if (key.isNullOrBlank()) return null
            return if (atlas != null) byAtlas[atlas]?.get(key) else entries[key]
        }

        /** Look up a key across an ordered list of preferred atlases (avoids boss vs AI key collisions). */
        fun lookupIn(key: String?, atlases: List<String>): Entry? {
            if (key.isNullOrBlank()) return null
            for (a in atlases) {
                byAtlas[a]?.get(key)?.let { return it }
            }
            return null
        }

        fun allOf(key: String?): List<Entry> {
            if (key.isNullOrBlank()) return emptyList()
            return byAtlas.values.mapNotNull { it[key] }
        }

        fun atlasOf(key: String?, preferred: List<String> = emptyList()): String? =
            (if (preferred.isNotEmpty()) lookupIn(key, preferred) else lookup(key))?.atlas

        fun cellOf(key: String?, preferred: List<String> = emptyList()): Int? =
            (if (preferred.isNotEmpty()) lookupIn(key, preferred) else lookup(key))?.index
    }

    /**
     * Parse a .keys.txt file into positional grid cells.
     * Supports:
     * - main legacy format with numeric prefixes ("00 ult-kimi") and "(empty)" placeholders
     * - cleaned PR #66 format without prefixes ("ult-kimi") and "empty" placeholders
     * Blank lines and "#" comments are skipped; placeholder slots stay null to preserve cell indices.
     */
    fun parseKeys(text: String): List<String?> =
        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") }
            .map { line ->
                val cleaned = line.replaceFirst(INDEX_PREFIX, "").trim()
                if (cleaned.isEmpty() ||
                    cleaned.equals("empty", ignoreCase = true) ||
                    cleaned.equals("(empty)", ignoreCase = true)
                ) null else cleaned
            }
            .toList()

    /** Build a multi-atlas index from atlasName -> keys.txt text. Always includes legacy "energy". */
    fun buildIndex(atlasTexts: Map<String, String>): AtlasIndex {
        val pages = linkedMapOf<String, List<String?>>()
        pages[LEGACY_ATLAS] = atlasTexts[LEGACY_ATLAS]?.let(::parseKeys) ?: keys
        for ((atlas, text) in atlasTexts) {
            if (atlas == LEGACY_ATLAS) continue
            pages[atlas] = parseKeys(text)
        }
        val byAtlas = linkedMapOf<String, Map<String, Entry>>()
        val entries = linkedMapOf<String, Entry>()
        for ((atlas, cells) in pages) {
            val map = linkedMapOf<String, Entry>()
            cells.forEachIndexed { idx, k ->
                if (k != null) {
                    val e = Entry(atlas, idx, k)
                    if (k !in map) map[k] = e
                    if (k !in entries) entries[k] = e
                }
            }
            byAtlas[atlas] = map
        }
        return AtlasIndex(pages, byAtlas, entries)
    }

    /** Load known .keys.txt files via reader(fileName); missing files fall back cleanly. */
    fun loadIndex(readText: (String) -> String?, atlases: List<String> = KNOWN_ATLASES): AtlasIndex {
        val texts = linkedMapOf<String, String>()
        for (atlas in atlases) {
            if (atlas == LEGACY_ATLAS) continue
            readText("$atlas.keys.txt")?.let { texts[atlas] = it }
        }
        return buildIndex(texts)
    }

    /** Static mapping for all 20 company boss ultimates in energy2 (0..15) and energy3 (0..3). */
    val bossUltEntries: Map<String, Entry> = linkedMapOf(
        "google" to Entry("energy2", 0, "ult-google"),
        "meta" to Entry("energy2", 1, "ult-meta"),
        "tencent" to Entry("energy2", 2, "ult-tencent"),
        "bytedance" to Entry("energy2", 3, "ult-bytedance"),
        "alibaba" to Entry("energy2", 4, "ult-alibaba"),
        "huawei" to Entry("energy2", 5, "ult-huawei"),
        "xiaomi" to Entry("energy2", 6, "ult-xiaomi"),
        "ant" to Entry("energy2", 7, "ult-ant"),
        "meituan" to Entry("energy2", 8, "ult-meituan"),
        "cursor" to Entry("energy2", 9, "ult-cursor"),
        "baidu" to Entry("energy2", 10, "ult-baidu"),
        "minimax" to Entry("energy2", 11, "ult-minimax"),
        "zhipu" to Entry("energy2", 12, "ult-zhipu"),
        "moonshot" to Entry("energy2", 13, "ult-moonshot"),
        "mistral" to Entry("energy2", 14, "ult-mistral"),
        "cohere" to Entry("energy2", 15, "ult-cohere"),
        "stepfun" to Entry("energy3", 0, "ult-stepfun"),
        "suno" to Entry("energy3", 1, "ult-suno"),
        "unisound" to Entry("energy3", 2, "ult-unisound"),
        "stability" to Entry("energy3", 3, "ult-stability")
    )

    val bossUltimates: Map<String, String> = bossUltEntries.mapValues { it.value.key }

    /** Resolve boss ultimate art key for all 20 company bosses (nodeId) and 6 story bosses (foe id). */
    fun bossUltimateKey(actorOrNodeId: String?, skill: String): String? {
        if (skill != "ult" || actorOrNodeId.isNullOrBlank()) return null
        bossUltimates[actorOrNodeId]?.let { return it }
        return ultimate(actorOrNodeId, skill)?.let { keys[it] }
    }

    /** Resolve boss ultimate Entry using index (preferring boss atlases), falling back to static tables. */
    fun bossUltimate(actorOrNodeId: String?, skill: String, index: AtlasIndex? = null): Entry? {
        if (skill != "ult" || actorOrNodeId.isNullOrBlank()) return null
        val key = bossUltimateKey(actorOrNodeId, skill) ?: return null
        if (index != null) {
            index.lookupIn(key, BOSS_ATLASES)?.let { return it }
        }
        bossUltEntries[actorOrNodeId]?.let { return it }
        return ultimate(actorOrNodeId, skill)?.let { Entry(LEGACY_ATLAS, it, keys[it]) }
    }
    /** Stand-in foe id -> company boss nodeId (matches AiBosses.ALL; tested in EnergyArtIndexTest). */
    val bossNodeByFoe: Map<String, String> = linkedMapOf(
        "gemini" to "google",
        "llama" to "meta",
        "hunyuan" to "tencent",
        "doubao" to "bytedance",
        "qianwen" to "alibaba",
        "ascend" to "huawei",
        "mimo" to "xiaomi",
        "ling" to "ant",
        "longcat" to "meituan",
        "cursor" to "cursor",
        "ernie" to "baidu",
        "minimax" to "minimax",
        "moss" to "zhipu",
        "kimi" to "moonshot",
        "mistral" to "mistral",
        "cohere" to "cohere",
        "stepfun" to "stepfun",
        "suno" to "suno",
        "unisound" to "unisound",
        "stability" to "stability"
    )

    /** Encode an atlas-qualified token so SpellStage distinguishes same-named keys across atlases. */
    fun atlasToken(entry: Entry): String =
        if (entry.atlas == LEGACY_ATLAS) entry.key else "${entry.atlas}:${entry.key}"

    /**
     * Resolve the ultimate art entry for runtime rendering:
     * - Enemy side (bosses): check explicit bossNodeId first, then actor directly (story bosses and
     *   same-named company bosses), then stand-in foe -> boss nodeId mapping (all 20 company bosses).
     * - Player side: keep legacy gpt/claude mapping (27 AI-girl ultimates are wired in T62).
     */
    fun resolveUltimate(
        actor: String?,
        skill: String,
        bossNodeId: String? = null,
        enemy: Boolean = true,
        index: AtlasIndex? = null
    ): Entry? {
        if (skill != "ult") return null
        if (enemy) {
            bossUltimate(bossNodeId, skill, index)?.let { return it }
            bossUltimate(actor, skill, index)?.let { return it }
            bossNodeByFoe[actor]?.let { bossUltimate(it, skill, index)?.let { e -> return e } }
            return null
        }
        return ultimate(actor, skill)?.let { Entry(LEGACY_ATLAS, it, keys[it]) }
    }
}

// The existing light shader masks faces and the HUD. All timing is read-only.
internal fun SpellLayers.ultimateArt(index: Int, t: Float, soft: Boolean) {
    val p = ((t-.08f)/(SkillFx.CONTACT-.08f)).coerceIn(0f,1f)
    val fade = ((1f-t)/.38f).coerceIn(0f,1f)
    val u = p*p*(3f-2f*p)
    val size = (if (soft) 91f else 108f) * (.57f+.43f*p+.22f*(1f-fade))
    val alpha = (p*3f).coerceAtMost(1f)*fade
    val arch = sin(p*3.14159f)
    val key = EnergyArt.keys[index]
    when (index) {
        0 -> show(key,u,13f*arch,size*1.2f,alpha,height=size)
        1 -> show(key,u,27f*arch,size,alpha,(1f-u)*32f)
        2 -> show(key,p,4f*arch,size*1.33f,alpha,p*23f,size*.89f)
        3 -> show(key,u,18f*arch,size,alpha)
        4 -> show(key,p*p,18f*(1f-p),size,alpha)
        5 -> show(key,u,5f*arch,size*1.13f,alpha,height=size)
    }
}

internal fun SpellLayers.ultimateArt(entry: EnergyArt.Entry, t: Float, soft: Boolean) {
    if (entry.atlas == EnergyArt.LEGACY_ATLAS && entry.index in 0..5) {
        ultimateArt(entry.index, t, soft)
        return
    }
    val p = ((t-.08f)/(SkillFx.CONTACT-.08f)).coerceIn(0f,1f)
    val fade = ((1f-t)/.38f).coerceIn(0f,1f)
    val u = p*p*(3f-2f*p)
    val size = (if (soft) 91f else 108f) * (.57f+.43f*p+.22f*(1f-fade))
    val alpha = (p*3f).coerceAtMost(1f)*fade
    val arch = sin(p*3.14159f)
    val token = EnergyArt.atlasToken(entry)
    when (entry.index % 6) {
        0 -> show(token,u,13f*arch,size*1.2f,alpha,height=size)
        1 -> show(token,u,27f*arch,size,alpha,(1f-u)*32f)
        2 -> show(token,p,4f*arch,size*1.33f,alpha,p*23f,size*.89f)
        3 -> show(token,u,18f*arch,size,alpha)
        4 -> show(token,p*p,18f*(1f-p),size,alpha)
        else -> show(token,u,5f*arch,size*1.13f,alpha,height=size)
    }
}

/**
 * T61 company boss normal move art (energy-boss1..4).
 * Self-directed shield/heal moves stay anchored on the boss (u = 0f);
 * offensive moves travel across the same timing window and light shader as ultimates.
 */
internal fun SpellLayers.bossMoveArt(entry: EnergyArt.Entry, t: Float, soft: Boolean, selfDirected: Boolean) {
    val p = ((t - .06f) / (SkillFx.CONTACT - .06f)).coerceIn(0f, 1f)
    val fade = ((1f - t) / .34f).coerceIn(0f, 1f)
    val u = p * p * (3f - 2f * p)
    val alpha = (p * 3.2f).coerceAtMost(1f) * fade
    val token = EnergyArt.atlasToken(entry)
    if (selfDirected) {
        val pulse = sin(p * 3.14159f)
        val size = (if (soft) 72f else 86f) * (.72f + .28f * pulse)
        show(token, 0f, 4f * pulse, size, alpha * (if (soft) .78f else .92f))
        return
    }
    val arch = sin(p * 3.14159f)
    val size = (if (soft) 76f else 92f) * (.58f + .42f * p + .16f * (1f - fade))
    when (entry.index % 3) {
        0 -> show(token, u, 14f * arch, size, alpha)
        1 -> show(token, p, 6f * arch, size * 1.12f, alpha, (1f - u) * 18f, size * .94f)
        else -> show(token, u, 18f * (1f - p), size * 1.06f, alpha, p * 16f)
    }
}

internal fun SpellLayers.contactArt(level: Int, age: Float, soft: Boolean) {
    if (age < 0f || age >= 1f) return
    val s = EnergyArt.strength(level)
    val r = (60f+57f*s)*(if (soft) .84f else 1f)
    val fade = (1f-age)*(.36f+.58f*s)*(if (soft) .68f else 1f)
    show("hit-cross",1f,0f,r*(.63f+age*.5f),fade*(1f-age),turn=age*12f)
    if (level >= 1) show("hit-ring",1f,0f,r*(.51f+age),fade*.79f)
    if (!soft && level >= 2) show("hit-shards",1f,0f,r*(.8f+age),fade*.81f)
    if (level >= 3) show("hit-wake",1f,0f,r*(.76f+.62f*age),fade*.64f,turn=age*34f)
}
