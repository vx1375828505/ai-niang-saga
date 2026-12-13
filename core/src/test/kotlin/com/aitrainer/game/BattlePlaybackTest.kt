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

    @Test fun counterPlaysOnceBeforeReplyAndAnInterruptedAttackStaysSilent() {
        val initial = settle(state)
        val active = requireNotNull(initial.playerCast)
        val counter = active.copy(castId=7, effect="parry", charge=null, damage=50)
        val reply = requireNotNull(initial.foeCast).copy(castId=9, effect="hit", damage=15)
        val hit = Beat(2,7,Phase.IMPACT,me.id,boss.id,Side.FOE,BeatKind.DAMAGE,50,650,600,setOf("parry","counter"))
        val start = hit.copy(index=1,phase=Phase.START,kind=BeatKind.SHIELD_UP,targetSide=Side.PLAYER,targetId=me.id)
        val back = Beat(3,9,Phase.IMPACT,boss.id,me.id,Side.PLAYER,BeatKind.DAMAGE,15,400,385)
        val miss = back.copy(kind=BeatKind.MISS,amount=0,hpAfter=400,tags=setOf("parried"))
        for (stop in listOf(false,true)) for (dt in listOf(1f/60,2f/60,2f)) {
            val r = initial.copy(casts=listOf(active,counter,reply),
                beats=listOf(start,hit,hit,if(stop) miss else back),
                outcome=if(stop) Outcome.FOE_DOWN else Outcome.CONTINUE)
            val animated = mutableListOf<Int>()
            val seen = mutableListOf<Int>()
            var end = 0
            var current: SkillFx? = null
            fun show(b: Beat) { seen += b.index }
            r.playFollowUps(
                phase = { id,p -> r.beatsOf(id,p).forEach(::show) },
                animate = { c,done ->
                    animated += c.castId
                    current = SkillFx.fromCast(c,r,sheet.move,Color.WHITE,{ b,_ -> show(b) },{},done)
                },
                complete = { end++ })
            assertEquals(listOf(1),seen)
            assertEquals(0,end)
            while (current != null) {
                val fx = requireNotNull(current)
                repeat(100) { fx.advance(dt) }
                assertEquals(1f,fx.time,0f)
                current = null
                fx.finish()
            }
            assertEquals(if(stop) listOf(7) else listOf(7,9),animated)
            assertEquals(listOf(1,2,3),seen)
            assertEquals(1,end)
            assertEquals(1,r.casts.count { it.charge != null })
        }
    }

    @Test fun replyOnlyAndNoReplyCloseOnce() {
        val initial = settle(state)
        val reply = requireNotNull(initial.foeCast)
        for (casts in listOf(listOf(reply),emptyList())) {
            val played = mutableListOf<Int>()
            var end = 0
            initial.copy(casts=casts).playFollowUps({ _,_ -> },{ c,done -> played += c.castId; done() },{ end++ })
            assertEquals(casts.map { it.castId },played)
            assertEquals(1,end)
        }
    }

    @Test fun segmentedHitsAndFreeCounterFromComboEngine() {
        // #33 独立构建没有 MoveKit。只在引擎提供新协议时运行这组真实结算。
        org.junit.Assume.assumeTrue(Beat::class.java.declaredFields.any { it.name == "hit" })
        val fixture = Market("""{"gpt":{"color":"ffffffff","models":[["test/m",1,1]],
            "skills":{"voice":[1000,500,"wave","guard",{"combo":2,"comboScale":0.6,
            "segments":3,"parry":{"power":80}}]}}}""")
        val move = SkillSheet.of(fixture,"gpt",skill.copy(id="voice",pw=60),0,false)
        val foe = boss.copy(id=me.id,skills=listOf(skill.copy(pw=40)))
        val s = state.copy(foe=foe)
        val (r,after) = engine.settleMove(s,BattleEngine.PlayerMove(move),Long.MAX_VALUE)
        assertEquals(listOf("guard","parry","hit"),r.casts.map { it.effect })
        assertEquals(listOf(move.unitFee),r.casts.mapNotNull { it.charge?.amountNanoUsd })
        for (dt in listOf(1f/60,2f/60,2f)) {
            val hp = mutableMapOf(Side.PLAYER to me.hp,Side.FOE to foe.hp)
            val hits = mutableListOf<Int>()
            val seen = mutableListOf<Int>()
            fun show(b: Beat, strike: Int) {
                seen += b.index
                if (b.kind != BeatKind.DAMAGE) return
                assertEquals(hp[b.targetSide],b.hpBefore)
                hp[b.targetSide] = b.hpAfter
                hits += strike
            }
            fun phase(id: Int,p: Phase) = r.beatsOf(id,p).forEach { show(it,1) }
            fun play(c: Cast, done: () -> Unit) {
                val fx = requireNotNull(SkillFx.fromCast(c,r,move.move,Color.WHITE,::show,{},done))
                val mix = BattleMix.forCast(score.resolve(c.actorId,c.skillId,c.modelTier),fx,dt>.02f)
                assertEquals(1,mix.count { it.at==0f })
                repeat(160) { fx.advance(dt) }
                assertEquals(1f,fx.time,0f)
                fx.finish()
            }
            val primary = requireNotNull(r.playerCast)
            phase(primary.castId,Phase.START)
            play(primary) { phase(primary.castId,Phase.AFTER) }
            var ends = 0
            r.playFollowUps(::phase,::play) { phase(-1,Phase.TURN_END); ends++ }
            assertEquals(1,ends)
            assertEquals(r.beats.map { it.index },seen)
            assertEquals(listOf(1,1,1,2,2,2,1,1),hits)
            assertEquals(after.foe.hp,hp[Side.FOE])
            assertEquals(after.party[0].hp,hp[Side.PLAYER])
        }
    }
}
