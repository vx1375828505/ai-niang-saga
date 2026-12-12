package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class MarketTest {
    private fun content(name: String) = File("../content/$name.json").readText()
    private val market = Market(content("market"))

    @Test fun onePlayerBills() {
        val front = market.quote("gpt", "all", 11)
        assertEquals("0.144", Market.money(front.fee))
        val mesh = market.quote("gpt", "signature", 11)
        val plan = market.quote("claude", "signature", 11)
        assertEquals(50_000_000, mesh.input + mesh.output)
        assertEquals(500_000_000, plan.input + plan.output)
        assertEquals(720L * Market.USD, mesh.fee)
        assertEquals(7200L * Market.USD, plan.fee)
        assertEquals("mesh", mesh.move.fx)
        assertEquals("plan", plan.move.fx)
        assertEquals(57_000_000L, market.quote("gpt", "guard").fee)
        assertEquals(80_000_000L, market.quote("stability", "brush").fee)
    }

    @Test fun gatesArePersonalAndExact() {
        for (i in 1..11) {
            val target = Market.gates[i] * Market.USD
            market.charge("gpt", target - 1 - market.spent("gpt"))
            assertEquals(i-1, market.tier("gpt"))
            market.charge("gpt", 1L)
            val encoded = market.encode()
            market.restore("")
            market.restore(encoded)
            assertEquals(i, market.tier("gpt"))
            assertEquals(0, market.tier("claude"))
        }
        assertEquals("GPT-6.3 Astra", market.quote("gpt", "all").model)
    }

    @Test fun everySkillHasAnEffect() {
        var count = 0
        for (card in JsonReader().parse(content("cards")).get("cards")) {
            val id = card.getString("id")
            val profile = market.profiles.getValue(id)
            assertEquals(12, profile.titles.distinct().size)
            val skills = card.get("skills").map { it.getString("id") }
            count += skills.size
            for (rank in 0..11) for (sk in skills + "signature") {
                var previous = 0f
                for (effort in 0..3) {
                    market.effort = effort
                    val q = market.quote(id, sk, rank)
                    assertTrue(q.move.fx in listOf("pages","node","wave","frame","star","seal",
                        "burst","orbit","cut","mesh","plan","prism"))
                    assertTrue(q.power > previous)
                    assertTrue(q.fee >= 0L)
                    previous = q.power
                }
            }
        }
        assertEquals(93, count)
    }
}
