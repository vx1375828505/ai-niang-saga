package com.aitrainer.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 验证纯 Kotlin 领域层 WildRules 与兼容门面 Wild 行为一致、旧档编解码无损。 */
class WildRulesTest {
    @Test
    fun specCatalogMatchesWildFacade() {
        assertEquals(Wild.all.size, WildRules.all.size)
        for (i in WildRules.all.indices) {
            val spec = WildRules.all[i]
            val beast = Wild.all[i]
            assertEquals(spec.id, beast.id)
            assertEquals(spec.x, beast.x)
            assertEquals(spec.y, beast.y)
            assertEquals(spec.type, beast.type)
            assertEquals(spec.strength, beast.strength)
            assertEquals(spec.fx, beast.fx)
            assertEquals(spec.level(1), beast.level(1))
            assertEquals(spec.level(10), beast.level(10))
        }
    }

    @Test
    fun fieldStateCooldownEncodeRestoreParity() {
        val pure = WildRules.FieldState()
        val facade = Wild.Field()
        val first = Wild.all.first()

        pure.defeat(first.id)
        pure.defeat(first.id)
        facade.defeat(first)
        facade.defeat(first)

        assertEquals(1, pure.wins)
        assertEquals(facade.wins, pure.wins)
        assertEquals(WildRules.RESPAWN_STEPS, pure.remaining(first.id))
        assertEquals(facade.encode(), pure.encode())

        repeat(23) {
            pure.step()
            facade.step()
        }
        assertFalse(pure.available(first.id))
        assertEquals(1, pure.remaining(first.id))

        val restored = WildRules.FieldState()
        restored.restore(pure.encode())
        assertEquals(pure.encode(), restored.encode())
        restored.step()
        assertTrue(restored.available(first.id))

        restored.restore("99999999,-5,999,abc")
        assertEquals(WildRules.MAX_WINS, restored.wins)
        assertEquals(0, restored.remaining(WildRules.all[0].id))
        assertEquals(WildRules.RESPAWN_STEPS, restored.remaining(WildRules.all[1].id))
        assertEquals(0, restored.remaining(WildRules.all[2].id))
    }
}
