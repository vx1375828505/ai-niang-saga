package com.aitrainer.game

import java.io.File
import javax.imageio.ImageIO
import com.badlogic.gdx.utils.JsonReader
import org.junit.Assert.*
import org.junit.Test

class CastVisualsTest {
    @Test fun portraitKeepsFeetAndHeadAnchoredWithSixReadablePoses() {
        val timeline=(0..100).map { CastPose.at(it/100f) }
        assertEquals(CastPose.entries.toSet(),timeline.toSet())
        assertEquals(CastPose.RELEASE,CastPose.at(SkillFx.CONTACT))
        val distinct=CastPose.entries.map { it.key to it.bend(.43f) }
        assertEquals(6,distinct.distinct().size)
        for(pose in CastPose.entries) {
            assertEquals(0f,pose.bend(0f),0f)
            assertEquals(0f,pose.bend(.9f),0f)
            assertEquals(0f,pose.bend(1f),0f)
        }
    }

    @Test fun impactParticlesSpreadAndFadeWithoutAnExtraContact() {
        for (lane in 0 until 16) {
            val start=CastParticles.burst(0f,lane,.97f,25)
            val mid=CastParticles.burst(.47f,lane,.97f,25)
            val end=CastParticles.burst(1f,lane,.97f,25)
            assertEquals(.97f,start.u,1e-5f)
            assertTrue(mid.alpha>start.alpha)
            assertEquals(0f,end.alpha,1e-5f)
            assertTrue(kotlin.math.abs(mid.u-start.u)<=.4f)
        }
    }

    @Test fun kimiApprovedAtlasHasThreeDistinctUncroppedTransparentTransitions() {
        val root=File("../art/edition/packed")
        val png=ImageIO.read(root.resolve("kimi-cast.png"))
        val index=JsonReader().parse(root.resolve("kimi-cast.json").readText())
        assertEquals(3,index.size)
        assertTrue(png.colorModel.hasAlpha())
        val signatures=mutableSetOf<Int>()
        for(i in 0 until index.size) {
            val (x,y,w,h)=index.get(i).asIntArray()
            assertTrue(x>0 && y>0 && x+w<png.width && y+h<png.height)
            assertTrue(w>=150 && h>=270)
            val pixels=png.getRGB(x,y,w,h,null,0,w)
            assertTrue(pixels.any { it ushr 24 > 220 })
            assertTrue(pixels.any { it ushr 24 == 0 })
            signatures.add(pixels.contentHashCode())
        }
        assertEquals(3,signatures.size)
    }
}
