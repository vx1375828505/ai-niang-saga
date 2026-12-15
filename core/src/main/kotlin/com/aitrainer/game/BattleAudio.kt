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

/**
 * Only the current cast owns voices. Changing the preview cannot pile up previous attacks.
 * Android SoundPool decodes WAVs asynchronously, so we preload active fighters before combat/preview
 * and briefly retry any play() that returns -1 while SoundPool finishes decoding.
 */
internal class BattleAudio(private val score: SpellScore, private val platform: GamePlatform?) : Disposable {
    private data class PendingPlay(val key: String, val volume: Float, val pitch: Float, val pan: Float, var ttl: Float)

    private val allowed = BattleMix.bank(score).toSet()
    private val sounds = LinkedHashMap<String, Sound>(64, 0.75f, true)
    private val failed = mutableSetOf<String>()
    private val playing = mutableListOf<Pair<Sound, Long>>()
    private val pending = mutableListOf<PendingPlay>()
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

    /** Preload all WAV layers for an actor's active moves so Android SoundPool is ready before first cast. */
    fun preloadActor(actor: String, skills: Iterable<String>, rank: Int) {
        val keys = linkedSetOf<String>()
        for (skill in skills) {
            val spell = runCatching { score.resolve(actor, skill, rank) }.getOrNull() ?: continue
            keys.add("body_" + spell.crest)
            keys.add("move_" + spell.motion.name)
            keys.add("body_" + spell.subject)
            keys.add("body_" + spell.close)
        }
        for (key in keys) soundFor(key)
    }

    fun preloadAudition() {
        val sample = BattleMix.layers(score.resolve("gpt", "signature", 11), true, false, false)
        for (layer in sample) soundFor(layer.key)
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
        val vol = layer.gain * level
        val id = clip.play(vol, layer.pitch, layer.pan)
        if (id >= 0L) {
            playing.add(clip to id)
        } else {
            // Android SoundPool may still be decoding asynchronously; retry on the next few frames.
            pending.add(PendingPlay(layer.key, vol, layer.pitch, layer.pan, RETRY_WINDOW_SEC))
        }
    }

    fun tick(dt: Float) {
        if (pending.isEmpty()) return
        val iter = pending.iterator()
        while (iter.hasNext()) {
            val item = iter.next()
            item.ttl -= dt
            val clip = sounds[item.key]
            val id = clip?.play(item.volume, item.pitch, item.pan) ?: -1L
            if (id >= 0L && clip != null) {
                playing.add(clip to id)
                iter.remove()
            } else if (item.ttl <= 0f) {
                iter.remove()
            }
        }
    }

    fun frame(fx: SkillFx, before: Float, fast: Boolean, level: Float) {
        if (before == 0f) {
            stop()
            val spell = score.resolve(requireNotNull(fx.actor), fx.skill, fx.rank)
            layers = BattleMix.forCast(spell, fx, fast)
            // Kick off async decoding for all layers right at t=0 so later contact/close cues are ready.
            for (layer in layers) soundFor(layer.key)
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

    /** Play a one-shot preview spell sound (used by the interactive onboarding guide and settings audition). */
    fun audition(level: Float, actor: String = "gpt", skill: String = "signature", rank: Int = 11, special: Boolean = true) {
        stop()
        val spell = runCatching { score.resolve(actor, skill, rank) }.getOrNull() ?: return
        val sample = BattleMix.layers(spell, special, false, false)
        for (layer in sample) if (layer.at >= .62f) play(layer, level)
    }

    fun stop() {
        pending.clear()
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
        // 64 short mono WAVs (~1.4 MB PCM) safely hold active battle + preview fighters without OEM SoundPool overflow.
        private const val MAX_CACHED_SOUNDS = 64
        private const val RETRY_WINDOW_SEC = 0.24f
    }
}
