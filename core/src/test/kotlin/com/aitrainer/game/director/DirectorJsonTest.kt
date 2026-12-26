package com.aitrainer.game.director

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Strict JSON parser: the escaped-content shape libGDX misparses. */
class DirectorJsonTest {

    @Test fun escapedJsonInContentString() {
        val proposal =
            """{"changes":[{"entryId":"enemy.fickleUltChance","targetId":"boss-a","from":0.35,"to":0.5}]}"""
        val escaped = proposal.replace("\\", "\\\\").replace("\"", "\\\"")
        val body = """{"choices":[{"message":{"content":"$escaped"}}]}"""
        val root = DirectorJson.parse(body) as DirectorJson.Obj
        val content = ((root["choices"] as DirectorJson.Arr).items[0] as DirectorJson.Obj)
            .let { (it["message"] as DirectorJson.Obj)["content"] as DirectorJson.Str }
        assertEquals(proposal, content.value)
        // And the proposal itself parses.
        assertTrue(DirectorJson.parse(content.value) is DirectorJson.Obj)
    }

    @Test fun scalarsAndEscapes() {
        val root = DirectorJson.parse(
            """{"s":"a\nbé😀","n":-1.5e2,"b":true,"z":null,"a":[1,"x"]}"""
        ) as DirectorJson.Obj
        assertEquals("a\nbé😀", (root["s"] as DirectorJson.Str).value)
        assertEquals(-150.0, (root["n"] as DirectorJson.Num).value, 0.0)
        assertEquals(true, (root["b"] as DirectorJson.Bool).value)
        assertEquals(DirectorJson.Null, root["z"])
        assertEquals(2, (root["a"] as DirectorJson.Arr).items.size)
    }

    @Test fun rejectsMalformed() {
        for (bad in listOf(
            "", "{", """{"a":}""", """{"a":1,}""", "{a:1}", """{"a":01}""",
            """{"a":NaN}""", """{"a":"unterminated}""", """{"a":"bad\q"}""",
            "[1,2", """{"a":1} extra""", "tru", """{"a":1e}""", "\"ctrl\""
        )) {
            assertNull("should reject: $bad", DirectorJson.parse(bad))
        }
    }

    @Test fun depthCap() {
        val deep = "[".repeat(200) + "]".repeat(200)
        assertNull(DirectorJson.parse(deep))
    }
}
