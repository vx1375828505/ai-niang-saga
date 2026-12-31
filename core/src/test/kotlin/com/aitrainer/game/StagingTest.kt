package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class StagingTest {
    private fun content(name: String) = File("../content/$name.json").readText()
    private val staging = Staging(content("staging"))

    @Test fun partialStanceSetsKeepLegacyAttacksAndHits() {
        val dir = "art/edition/stances/minimax_tech_"
        val idle = "${dir}q/m01.png"
        for ((rank, form) in listOf(3 to "q", 4 to "m", 7 to "m", 8 to "l")) {
            assertEquals("$dir$form/c06.png", staging.stancePath("minimax", rank, "c06") { true })
        }
        assertNull(staging.stancePath("minimax", 0, "m02") { false })
        assertEquals(idle, staging.stancePath("minimax", 0, "m02") { it == idle })
        for (key in listOf("m04", "m08", "c01", "c09")) {
            assertNull(staging.stancePath("minimax", 0, key) { it == idle })
        }
        assertNull(staging.stancePath("unknown", 0, "m01") { true })
    }

    @Test fun stanceKeysFollowBattleState() {
        val ready = CastPose.READY
        fun key(skill: String?, pose: CastPose, hurt: Boolean = false, alt: Boolean = false) =
            staging.stance("minimax", skill, pose, hurt, alt)
        assertEquals("m01", key(null, ready))
        assertEquals("m02", key(null, ready, alt = true))
        assertEquals("m08", key(null, ready, hurt = true, alt = true))
        assertEquals("c08", key("signature", CastPose.LIFT))
        assertEquals("c09", key("signature", CastPose.at(SkillFx.CONTACT)))
        assertEquals("m01", key("signature", CastPose.RECOVER))
        assertNull(key("absent", CastPose.RELEASE))
        val keys = staging.actors.flatMap { (id, actor) ->
            actor.skills.keys.map { staging.stance(id, it, CastPose.RELEASE, false, false) }
        }
        assertEquals((1..7).map { "c0$it" }.toSet(), keys.toSet())
    }
    private val sprites = File("../art/vfx/sheets.txt").readText().split(Regex("\\s+")).filter { it.isNotEmpty() }.toSet()

    @Test fun everyCardSkillIsStaged() {
        val cards = JsonReader().parse(content("cards")).get("cards")
        assertEquals(cards.size, staging.actors.size)
        for (card in cards) {
            val id = card.getString("id")
            val actor = staging.actors[id]
            assertNotNull(id, actor)
            val skills = card.get("skills").map { it.getString("id") }
            assertEquals(id, skills.toSet(), actor!!.skills.keys)
            // 同一个 AI 娘的几招不能是同一个动作（主人 12-16：「都是同一个动作丢出去，好傻」）。
            assertEquals(id, skills.size, actor.skills.values.map { it.motion }.distinct().size)
            assertTrue(id, actor.prop.isNotBlank())
            for ((sk, cast) in actor.skills) {
                assertTrue("$id/$sk ${cast.fx}", cast.fx in sprites)
                assertTrue("$id/$sk ${cast.end}", cast.end in sprites)
                assertTrue("$id/$sk", cast.particles.isNotEmpty())
                assertEquals("$id/$sk", cast.pose == Staging.Pose.strike,
                    cast.motion in setOf(Staging.Motion.dash, Staging.Motion.slam, Staging.Motion.sweep))
            }
        }
    }

    @Test fun formImagesExist() {
        for ((id, actor) in staging.actors) {
            for ((form, img) in actor.forms) if (img != null)
                assertTrue("$id $form $img", File("../art/hd/$img.png").isFile)
            assertNotNull("$id 至少要有完整体（现在的战斗形象）", actor.forms[Staging.Form.FULL])
        }
    }

    @Test fun formThresholdsFollowOwnSpend() {
        // 主人 12-16「按建议定」：$300K（第 4 档）中形态，$700K（第 8 档）完整体。
        assertEquals(300_000L, Market.gates[staging.midRank])
        assertEquals(700_000L, Market.gates[staging.fullRank])
        assertEquals((0..3).map { Staging.Form.Q }, (0..3).map(staging::formFor))
        assertEquals((4..7).map { Staging.Form.MID }, (4..7).map(staging::formFor))
        assertEquals((8..11).map { Staging.Form.FULL }, (8..11).map(staging::formFor))
    }

    @Test fun imagesFallBackToCurrentLook() {
        assertEquals("minimax_tech_q", staging.image("minimax", 0, "minimax"))
        assertEquals("minimax_tech_m", staging.image("minimax", 5, "minimax"))
        assertEquals("minimax_tech_l", staging.image("minimax", 11, "minimax"))
        // DeepSeek 还没有中形态：中档先用 Q 版。
        assertEquals("deepseek", staging.image("deepseek", 4, "deepseek_v2"))
        // 只有一张图的角色：没到完整体前用现在的战斗形象。
        assertEquals("ernie", staging.image("ernie", 0, "ernie"))
        assertEquals("ernie", staging.image("ernie", 11, "x"))
        assertEquals("nobody", staging.image("nobody", 11, "nobody"))
        assertNull(staging.cast("kimi", "nope"))
    }

    @Test fun glmIsPlayable() {
        val market = Market(content("market"))
        val glm = market.profiles.getValue("glm")
        assertEquals(setOf("tsinghua", "nap", "autoglm", "signature"), glm.skills.keys)
        assertEquals("全域智能体", staging.actors.getValue("glm").ult)
        assertEquals("搜索", JsonReader().parse(content("cards")).get("cards").first { it.getString("id") == "glm" }.getString("type"))
    }
}
