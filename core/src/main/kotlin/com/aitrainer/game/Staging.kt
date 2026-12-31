package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue

/**
 * 1.6 技能演出数据，读 content/staging.json（设计见 docs/SKILL_STAGING.md）。
 * 只管怎么演：动作类型、姿势、道具动作、特效图、粒子和三形态图名。
 * 不碰伤害、命中和结算时机；表里没有的角色或技能返回 null，前端按现在的方式播。
 */
class Staging(raw: String) {
    /** 七类出招动作，对应文档里的 M1–M7。 */
    enum class Motion { dash, chant, summon, slam, sweep, hex, ward }
    enum class Pose { strike, cast }
    enum class PropAction { swing, glow, point }
    enum class Form { Q, MID, FULL }

    data class Cast(val motion: Motion, val pose: Pose, val propAction: PropAction, val fx: String, val end: String,
                    val particles: List<String>, val target: String?)
    data class Actor(val prop: String, val forms: Map<Form, String?>, val skills: Map<String, Cast>, val ult: String?)
    data class Beats(val windup: Float, val charge: Float, val cutin: Float, val release: Float, val recover: Float)

    companion object {
        /** 粒子种类，对应文档里的 P1–P10。 */
        val particleKinds = setOf("runeRing", "motes", "trail", "burst", "shockRing", "shards",
            "glyphStream", "converge", "fallDown", "embers")
    }

    val midRank: Int
    val fullRank: Int
    val beats: Beats
    val actors = linkedMapOf<String, Actor>()

    init {
        val root = JsonReader().parse(raw)
        val forms = root.get("forms")
        midRank = forms.getInt("midRank")
        fullRank = forms.getInt("fullRank")
        require(midRank in 1 until fullRank && fullRank <= Market.gates.lastIndex)
        val b = root.get("ultBeats")
        beats = Beats(b.getFloat("windup"), b.getFloat("charge"), b.getFloat("cutin"), b.getFloat("release"), b.getFloat("recover"))
        for (a in root.get("actors")) {
            val f = a.get("forms")
            fun img(key: String): String? = f.get(key)?.takeUnless { it.isNull }?.asString()
            val skills = a.get("skills").associate { s ->
                val particles = s.get("particles").map(JsonValue::asString)
                require(particles.all { it in particleKinds }) { "${a.name}/${s.name}" }
                s.name to Cast(Motion.valueOf(s.getString("motion")), Pose.valueOf(s.getString("pose")),
                    PropAction.valueOf(s.getString("propAction")), s.getString("fx"), s.getString("end"),
                    particles, s.getString("target", null))
            }
            actors[a.name] = Actor(a.getString("prop"),
                mapOf(Form.Q to img("q"), Form.MID to img("mid"), Form.FULL to img("full")),
                skills, a.get("ult")?.getString("name", null))
        }
    }

    /** 按这位 AI 娘自己的消费档位（Market.tier，0–11）选形态。 */
    fun formFor(tier: Int) = when {
        tier >= fullRank -> Form.FULL
        tier >= midRank -> Form.MID
        else -> Form.Q
    }

    /** 该档位要显示的图名；这一形态还没画就往下退一档，都没有就给 fallback（现在的战斗形象）。 */
    fun image(id: String, tier: Int, fallback: String): String {
        val forms = actors[id]?.forms ?: return fallback
        val order = when (formFor(tier)) {
            Form.FULL -> listOf(Form.FULL, Form.MID, Form.Q)
            Form.MID -> listOf(Form.MID, Form.Q)
            Form.Q -> listOf(Form.Q)
        }
        return order.firstNotNullOfOrNull { forms[it] } ?: fallback
    }

    fun cast(id: String, skill: String): Cast? = actors[id]?.skills?.get(skill)

    internal fun stancePath(id: String, tier: Int, key: String, exists: (String) -> Boolean): String? {
        val form = image(id, tier, "")
        if (form.isEmpty()) return null
        val dir = "art/edition/stances/$form/"
        val file = "$dir$key.png"
        if (exists(file)) return file
        // Only breathing frames are interchangeable. Keep the old attack and hit animations.
        return if (key == "m02") "${dir}m01.png".takeIf(exists) else null
    }

    internal fun stance(id: String, skill: String?, frame: CastPose, hurt: Boolean, alternate: Boolean): String? {
        if (hurt) return "m08"
        if (skill == null || frame == CastPose.READY) return if (alternate) "m02" else "m01"
        val release = frame == CastPose.RELEASE || frame == CastPose.EXTEND
        if (skill == "signature") return when {
            release -> "c09"
            frame == CastPose.RECOVER -> "m01"
            else -> "c08"
        }
        val motion = cast(id, skill)?.motion ?: return null
        if (!release) return if (motion == Motion.dash && frame != CastPose.RECOVER) "m04" else "m01"
        return when (motion) {
            Motion.dash -> "c01"
            Motion.chant -> "c02"
            Motion.summon -> "c03"
            Motion.slam -> "c04"
            Motion.sweep -> "c05"
            Motion.hex -> "c06"
            Motion.ward -> "c07"
        }
    }
}
