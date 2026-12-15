package com.aitrainer.game

/** The closing image can be overridden for a particular skill. */
internal enum class Motion(val close: String) {
    forge("pixel"), bloom("bloom"), surge("plume"), fuse("nova"), roll("spark"),
    step("glint"), split("glass"), scan("flare"), link("shock"), rise("rays"),
    orbit("ring"), beam("shock"), stamp("crack"), spiral("gale"), model("glass"),
    rush("spark"), prism("glass"), veil("aura"), swarm("nova"), seal("ring"),
    clone("smoke"), fall("plume"), pull("rift"), warp("aura"), rake("spark"),
    tether("bolt"), cross("nova"), project("sunburst"), arc("plume"), dance("bloom"),
    twin("shock"), cinema("flare"), rain("spark"), burst("sunburst"), script("ink"),
    celestial("stars"), slice("glint"), flood("plume"), library("stars"),
    broadcast("echo"), opera("bloom"), pulse("ring"), concert("note")
}

internal data class Spell(val crest: String, val motion: Motion, val subject: String, val close: String)

internal class SpellScore(sheets: String, score: String) {
    val pages = sheets.trim().lines().map { it.trim().split(' ').also { names -> require(names.size == 16) } }
    private val spells = mutableMapOf<String,Spell>()
    // Each actor's last ordinary move, used as the cue for a boss ult that has no art of its own.
    private val lastMove = mutableMapOf<String,String>()
    val size get() = spells.size

    init {
        val sprites = pages.flatten().toSet()
        require(sprites.size == pages.size * 16)
        var actor = ""
        var crest = ""
        fun add(skill: String, spec: String) {
            val key = "$actor/$skill"
            val parts = spec.split('/')
            require(parts.size in 2..3)
            val motion = Motion.valueOf(parts[0])
            val spell = Spell(crest,motion,parts[1],parts.getOrNull(2) ?: motion.close)
            require(crest in sprites && spell.subject in sprites && spell.close in sprites) { key }
            require(spells.put(key,spell) == null) { "Duplicate spell $key" }
        }
        for (raw in score.lines()) {
            val line = raw.substringBefore('#').trim()
            if (line.isEmpty()) continue
            val words = line.split(' ')
            val tag = words.first()
            when {
                tag.startsWith('@') -> {
                    actor = tag.drop(1)
                    crest = words[1]
                }
                tag == "signature" || tag == "art" -> {
                    require(words.size == 1 + Market.gates.size) { "$actor $tag" }
                    for (rank in Market.gates.indices) add("$tag.$rank",words[rank+1])
                }
                else -> for (word in words) {
                    add(word.substringBefore('='),word.substringAfter('='))
                    lastMove[actor] = "$actor/" + word.substringBefore('=')
                }
            }
        }
    }

    // Learned techniques retain their own rank even after the model levels up.
    // A boss ult (BattleEngine.ULT) or a boss's own move (AI 老板借 AI 娘代打时的专属招) has no art of its own:
    // it borrows the actor's top signature, or else its last listed move.
    fun resolve(actor: String, skill: String, rank: Int): Spell {
        val key = "$actor/" + if (skill == "signature") "signature.$rank" else skill
        spells[key]?.let { return it }
        require(skill != "signature" && actor in lastMove) { key }
        return spells["$actor/signature.${Market.gates.lastIndex}"] ?: spells.getValue(lastMove.getValue(actor))
    }
}
