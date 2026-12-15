package com.aitrainer.game

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.Disposable

/** A voice is scheduled in normalised animation time. No turn logic or random draws here. */
internal data class SoundLayer(val at: Float, val key: String, val gain: Float, val pitch: Float, val pan: Float)

internal object BattleMix {
    fun bank(score: SpellScore) = score.pages.flatten().map { "body_$it" } +
        Motion.entries.map { "move_$it" }

    fun layers(s: Spell, special: Boolean, fast: Boolean, enemy: Boolean): List<SoundLayer> {
        val side = if (enemy) -1f else 1f
        val pace = if (fast) 1.17f else if (special) .84f else 1f
        val strength = 1.5f * (if (special) 1f else .88f) * (if (fast) .78f else 1f)
        val body = if (s.subject == s.close) .26f else .209f
        return buildList {
            add(SoundLayer(0f,"body_"+s.crest,.164f*strength,if (special) .9f else 1.02f,-.14f*side))
            add(SoundLayer(if (special) .31f else .21f,"move_"+s.motion.name,.182f*strength,pace,0f))
            add(SoundLayer(.62f,"body_"+s.subject,body*strength,if (special) .87f else 1f,.12f*side))
            if (s.subject != s.close)
                add(SoundLayer(.665f,"body_"+s.close,.125f*strength,1.04f,.08f*side))
        }
    }

    fun forCast(s: Spell, fx: SkillFx, fast: Boolean): List<SoundLayer> {
        val original = layers(s,fx.signature != null,fast,fx.enemy)
        val direction = if (fx.selfDirected) -1f else 1f
        return buildList {
            addAll(original.filter { it.at < SkillFx.CONTACT })
            val hit = original.first { it.at == SkillFx.CONTACT }
            for (i in 0 until fx.contacts) {
                val gain = if (fx.contacts==1) 1f else if (i==fx.contacts-1) .91f else .61f
                add(hit.copy(at=fx.contactAt(i),gain=hit.gain*gain,pan=hit.pan*direction,
                    pitch=hit.pitch*(1f+.04f*(i%3))))
            }
            val last = fx.contactAt(fx.contacts-1)
            for (tail in original.filter { it.at > SkillFx.CONTACT }) {
                val fraction = (tail.at-SkillFx.CONTACT)/(1f-SkillFx.CONTACT)
                add(tail.copy(at=last+(1f-last)*fraction,pan=tail.pan*direction))
            }
        }
    }

    // Crossing a phase fires it once, including at 2x or after a delayed frame.
    fun due(layer: SoundLayer, before: Float, now: Float): Boolean =
        now > before && (layer.at == 0f && before == 0f || before < layer.at && now >= layer.at)
}

/** Only the current cast owns voices. Changing the preview cannot pile up previous attacks. */
internal class BattleAudio(private val score: SpellScore, private val platform: GamePlatform?) : Disposable {
    private val allowed = BattleMix.bank(score).toSet()
    private val sounds = LinkedHashMap<String, Sound>(32, 0.75f, true)
    private val failed = mutableSetOf<String>()
    private val playing = mutableListOf<Pair<Sound, Long>>()
    private var layers = emptyList<SoundLayer>()

    private fun soundFor(key: String): Sound? {
        sounds[key]?.let { return it }
        if (key !in allowed || key in failed) return null
        val loaded = try {
            Gdx.audio.newSound(Gdx.files.internal("art/audio/battle/$key.wav"))
        } catch (e: Exception) {
            failed.add(key)
            platform?.logError("Sound $key", e)
            return null
        }
        sounds[key] = loaded
        evictIfNeeded(keep = key)
        return loaded
    }

    private fun evictIfNeeded(keep: String) {
        if (sounds.size <= MAX_CACHED_SOUNDS) return
        val active = playing.map { it.first }.toSet()
        val iter = sounds.entries.iterator()
        while (sounds.size > MAX_CACHED_SOUNDS && iter.hasNext()) {
            val entry = iter.next()
            if (entry.key == keep || entry.value in active) continue
            runCatching { entry.value.dispose() }
            iter.remove()
        }
    }

    private fun play(layer: SoundLayer, level: Float) {
        if (level <= 0f) return
        val clip = soundFor(layer.key) ?: return
        val id = clip.play(layer.gain * level, layer.pitch, layer.pan)
        if (id >= 0L) playing.add(clip to id)
    }

    fun frame(fx: SkillFx, before: Float, fast: Boolean, level: Float) {
        if (before == 0f) {
            stop()
            val spell = score.resolve(requireNotNull(fx.actor), fx.skill, fx.rank)
            layers = BattleMix.forCast(spell, fx, fast)
        }
        // If the renderer skipped several contacts, do not stack them at full gain.
        var contact: SoundLayer? = null
        for (layer in layers) {
            if (!BattleMix.due(layer, before, fx.time)) continue
            if (layer.at < SkillFx.CONTACT) play(layer, level)
            else if (layer.at <= fx.contactAt(fx.contacts - 1)) contact = layer
            else play(layer, level)
        }
        contact?.let { play(it, level) }
    }

    // Let the effects slider audition a real contact at combat gain.
    fun audition(level: Float) {
        stop()
        val sample = BattleMix.layers(score.resolve("gpt", "signature", 11), true, false, false)
        for (layer in sample) if (layer.at >= .62f) play(layer, level)
    }

    fun stop() {
        for ((sound, id) in playing) sound.stop(id)
        playing.clear()
    }

    override fun dispose() {
        stop()
        sounds.values.forEach { it.dispose() }
        sounds.clear()
        failed.clear()
    }

    companion object {
        // Keep Android SoundPool memory well under OEM per-pool limits while caching recent battle layers.
        private const val MAX_CACHED_SOUNDS = 24
    }
}
