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
