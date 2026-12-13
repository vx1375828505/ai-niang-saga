package com.aitrainer.game

import com.aitrainer.game.battle.*
import com.badlogic.gdx.graphics.Color
import java.io.File
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test

class BattlePlaybackTest {
    private val market = Market(File("../content/market.json").readText())
    private val skill = AiTrainerGame.Skill("guard","",0,0,1f,null,null,"")
    private val sheet = SkillSheet.of(market,"gpt",skill,3,false)
    private val engine = BattleEngine(BattleRules(emptyMap(),.8f,emptySet(),emptySet()),Random(17))
    private val me = Fighter("gpt","",400,500,100,100)
    private val boss = Fighter("jensen","",650,700,105,90,skills=listOf(skill.copy(id="coat")))
    private val state = BattleState(listOf(me),0,boss,turn=1)
    private fun settle(s: BattleState) =
        engine.settleMove(s,BattleEngine.PlayerMove(sheet),1000L*Market.USD).result
    private fun playback(c: Cast, r: BattleResult) =
        SkillFx.fromCast(c,r,sheet.move,Color.WHITE,{ _,_ -> },{},{})
    private val score = SpellScore(File("../art/vfx/sheets.txt").readText(), File("../art/vfx/score.txt").readText())

    @Test fun realImageHitAndSelfGuardUseTheirOwnTargets() {
        val r = settle(state)
        val us = requireNotNull(r.playerCast)
        val them = requireNotNull(r.foeCast)
        val image = requireNotNull(playback(us,r))
        val guard = requireNotNull(playback(them,r))
        assertTrue(image.damage>0 && !image.selfDirected)
        assertEquals(3,image.rank)
        assertTrue(guard.selfDirected && guard.enemy)
        assertEquals("coat",guard.skill)
        val mix = BattleMix.forCast(score.resolve("jensen","coat",0),guard,false)
        assertTrue(mix.first().pan>0f && mix.last().pan>0f)
        assertEquals(1,r.casts.count { it.charge!=null })
        assertEquals(BeatKind.SHIELD_UP,r.beatsOf(them.castId,Phase.IMPACT).single().kind)
    }

    @Test fun aBannedMoveHasNoVoicesOrAnimationButTheReplyPlays() {
        val r = settle(state.copy(party=listOf(me.copy(status="ban"))))
        val banned = requireNotNull(r.playerCast)
        assertNull(banned.charge)
        assertNull(playback(banned,r))
        assertNotNull(playback(requireNotNull(r.foeCast),r))
    }

    @Test fun threeContactsOneWindUpOneRecovery() {
        val r = settle(state)
        val first = requireNotNull(r.playerCast).copy(castId=8,damage=60)
        fun damage(i: Int) = Beat(i,8,Phase.IMPACT,"gpt",boss.id,Side.FOE,BeatKind.DAMAGE,20,
            650-20*i,630-20*i)
        val input = r.copy(casts=listOf(first),beats=listOf(damage(2),damage(1),damage(0),damage(1),
            damage(3).copy(castId=9),damage(4).copy(phase=Phase.AFTER)))
        for (dt in listOf(.016f,.033f,.20f,2f)) {
            val seen = mutableListOf<Int>()
            var finalHit = 0
            val fx = requireNotNull(SkillFx.fromCast(first,input,sheet.move,Color.WHITE,
                { b,n -> assertEquals(n,b.index+1); seen.add(b.hpAfter) },{ finalHit++ },{}))
            val sounds = BattleMix.forCast(score.resolve("gpt","guard",3),fx,dt>.03f)
            assertEquals(1,sounds.count { it.at == 0f })
            assertEquals(1,sounds.count { it.key.startsWith("move_") })
            assertEquals(3,sounds.count { it.key == "body_paint" })
            assertEquals(1,sounds.count { it.key == "body_butterfly" })
            assertFalse(fx.advance(.5f))
            assertTrue(seen.isEmpty())
            if (dt<.04f) {
                fx.advance(.06f)
                assertEquals(listOf(630),seen)
            }
            repeat(100) { fx.advance(dt) }
            assertEquals(listOf(630,610,590),seen)
            assertEquals(1,finalHit)
            assertEquals(1f,fx.time,0f)
        }
    }

    @Test fun sameNameOpponentsAndEndTurnHealingRemainSeparate() {
        val hud = BattleFeedback()
        val heal = Beat(0,-1,Phase.TURN_END,"suno","gpt",Side.PLAYER,BeatKind.HEAL,25,400,425)
        hud.push(heal,1) { it }
        hud.push(heal.copy(targetSide=Side.FOE,kind=BeatKind.SHIELD_UP),1) { it }
        hud.push(heal.copy(targetSide=Side.FOE,kind=BeatKind.DAMAGE),2) { "Hits" }
        assertEquals(listOf("+25","beat.SHIELD_UP","-25   2 Hits"),hud.readings.map { it.label })
        assertEquals(listOf(false,true,true),hud.readings.map { it.foe })
        hud.tick(.64f)
        assertTrue(hud.readings.isEmpty())
    }
}
