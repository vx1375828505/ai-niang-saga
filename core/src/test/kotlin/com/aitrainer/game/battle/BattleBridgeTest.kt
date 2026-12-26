package com.aitrainer.game.battle

import com.aitrainer.game.CardDef
import com.aitrainer.game.Mon
import org.junit.Assert.assertEquals
import org.junit.Test

class BattleBridgeTest {
    private fun mon(id: String, hp: Int) =
        Mon(CardDef(id, id, "代码", "", 100, 20, 15, 10, emptyList()), 5, hp, 100, 20, 15)

    @Test
    fun snapshotAndWriteBackKeepBattleStats() {
        val ally = mon("gpt", 80)
        val foe = mon("rival", 60)
        val shot = BattleBridge.fighter(ally)
        assertEquals("gpt", shot.id)
        assertEquals(80, shot.hp)
        assertEquals(20, shot.atk)

        val state = BattleState(
            party = listOf(shot.copy(hp = 55, atk = 22, df = 16, status = "burn", statusTurn = 2)),
            active = 0,
            foe = BattleBridge.fighter(foe).copy(hp = 12, status = "stun", statusTurn = 1)
        )
        BattleBridge.applyParty(listOf(ally), state)
        BattleBridge.applyFoe(foe, state)
        assertEquals(55, ally.hp)
        assertEquals(22, ally.atk)
        assertEquals("burn", ally.status)
        assertEquals(2, ally.statusTurn)
        assertEquals(12, foe.hp)
        assertEquals("stun", foe.status)
    }

    @Test
    fun mismatchedPartyIdIsLeftAlone() {
        val ally = mon("gpt", 80)
        val state = BattleState(
            party = listOf(BattleBridge.fighter(mon("claude", 10))),
            active = 0,
            foe = BattleBridge.fighter(mon("rival", 60))
        )
        BattleBridge.applyParty(listOf(ally), state)
        assertEquals(80, ally.hp)
    }
}
