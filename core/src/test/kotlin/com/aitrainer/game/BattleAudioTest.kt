package com.aitrainer.game

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.Assert.*
import org.junit.Test

class BattleAudioTest {
    private val assets = File("../art")
    private val score = SpellScore(assets.resolve("vfx/sheets.txt").readText(),assets.resolve("vfx/score.txt").readText())

    @Test fun musicTaperKeepsMuteAndFullScale() {
        assertEquals(0f, AudioLevels.musicGain(0f), 0f)
        assertEquals(1f, AudioLevels.musicGain(1f), 0f)
        assertTrue(AudioLevels.musicGain(AudioLevels.MUSIC_DEFAULT) in .20f.. .22f)
        assertTrue((0 until 100).all { AudioLevels.musicGain(it/100f) < AudioLevels.musicGain((it+1)/100f) })
    }

    @Test fun allLayersAreShortBoundedMonoPcm() {
        val bank = BattleMix.bank(score)
        assertEquals(155,bank.distinct().size)
        for (key in bank) {
            val wav = assets.resolve("audio/battle/$key.wav").readBytes()
            val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
            assertEquals(1,b.getShort(20).toInt())
            assertEquals(1,b.getShort(22).toInt())
            assertEquals(32000,b.getInt(24))
            assertEquals(16,b.getShort(34).toInt())
            assertTrue(wav.size in 16000..25000)
            var peak = 0
            for (i in 44 until wav.size step 2) peak = maxOf(peak,abs(b.getShort(i).toInt()))
            assertTrue("$key peak=$peak",peak in 1000..20000)
            assertEquals(0,b.getShort(44).toInt())
            assertEquals(0,b.getShort(wav.size-2).toInt())
        }
    }

    @Test fun timingDoesNotDoubleTriggerEvenWhenFramesSkip() {
        for (special in listOf(false,true)) for (fast in listOf(false,true)) {
            val skill = score.resolve("gpt",if (special) "signature" else "guard",11)
            val mix = BattleMix.layers(skill,special,fast,false)
            assertEquals(4,mix.size)
            assertEquals(.62f,mix[2].at,0f)
            val timeline = listOf(0f,0f,.18f,.44f,.62f,.62f,.89f,1f)
            for (cue in mix) {
                assertEquals(1,timeline.zipWithNext().count { (a,b) -> BattleMix.due(cue,a,b) })
                assertTrue(BattleMix.due(cue,0f,1f))
            }
            val enemy = BattleMix.layers(skill,special,fast,true)
            assertEquals(-mix.first().pan,enemy.first().pan,0f)
            assertTrue(mix.sumOf { it.gain.toDouble() } * .611 < .69)
        }
    }

    @Test fun allVariantsHaveDistinctSoundSequences() {
        val keys = mutableSetOf<List<String>>()
        val bank = BattleMix.bank(score).toSet()
        val market = Market(File("../content/market.json").readText())
        fun checkCast(id: String, skill: String, rank: Int=0) {
            val spell = score.resolve(id,skill,rank)
            val layers = BattleMix.layers(spell,skill=="signature",false,false).map { it.key }
            assertTrue(layers.all { it in bank })
            assertTrue("$id $skill $rank",keys.add(layers))
        }
        for ((id,p) in market.profiles) if (p.skills.isNotEmpty()) {
            for (skill in p.skills.keys - "signature") checkCast(id,skill)
            for (rank in Market.gates.indices) {
                checkCast(id,"signature",rank)
                checkCast(id,"art.$rank",rank)
            }
        }
        for (boss in Story.PEOPLE) for (skill in boss.skills) checkCast(boss.id,skill.id)
        for (beast in Wild.all) for (skill in listOf("pulse","surge")) checkCast(beast.id,skill)
        assertEquals(score.size,keys.size)
    }
}
