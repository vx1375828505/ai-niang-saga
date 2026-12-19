package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * staging.json 补充引用校验：确保演员表与 cards.json 严格一一对应、
 * ultBeats 全部为正数、ult 名称非空、且 target（若填写）为合法值。
 */
class StagingValidationTest {
    private fun content(name: String) = File("../content/$name.json").readText()

    @Test fun stagingActorsAndSkillsMatchCardsAndHaveValidMetadata() {
        val staging = Staging(content("staging"))
        val cards = JsonReader().parse(content("cards")).get("cards")
        val cardIds = cards.map { it.getString("id") }.toSet()
        assertEquals("staging actors 必须与 cards.json 完全一致", cardIds, staging.actors.keys)

        // 大招节奏帧时长必须全部 > 0
        with(staging.beats) {
            assertTrue("windup=$windup", windup > 0f)
            assertTrue("charge=$charge", charge > 0f)
            assertTrue("cutin=$cutin", cutin > 0f)
            assertTrue("release=$release", release > 0f)
            assertTrue("recover=$recover", recover > 0f)
        }

        val allowedTargets = setOf("foe", "self")
        for (card in cards) {
            val id = card.getString("id")
            val actor = staging.actors[id]
            assertNotNull("missing actor: $id", actor)
            assertTrue("blank ult name: $id", !actor!!.ult.isNullOrBlank())

            val skillIds = card.get("skills").map { it.getString("id") }.toSet()
            assertEquals("skill mismatch for $id", skillIds, actor.skills.keys)

            for ((skillId, cast) in actor.skills) {
                cast.target?.let { target ->
                    assertTrue("invalid target '$target' at $id/$skillId", target in allowedTargets)
                }
            }
        }
    }
}
