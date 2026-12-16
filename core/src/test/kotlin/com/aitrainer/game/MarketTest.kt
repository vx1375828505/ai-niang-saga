package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.io.File
import org.junit.Test
import org.junit.Assert.*

class MarketTest {
    private fun content(name: String) = File("../content/$name.json").readText()
    private val market = Market(content("market"))

    @Test fun versionBook() {
        val strings = JsonReader().parse(content("lang/zh-Hans"))
        val roster = market.profiles.filterValues { it.skills.isNotEmpty() }
        assertEquals(29,roster.size)
        for ((id,p) in roster) {
            assertEquals(12,(0..11).map { strings.getString("art.$id.$it") }.distinct().size)
            val moves = (0..11).map { market.quote(id,"art.$it",it).move }
            assertEquals(12,moves.map { it.fx }.distinct().size)
            assertEquals(12,moves.map { it.effect }.distinct().size)
            for (rank in 0..11) {
                for (learned in 0..rank) for (effort in 0..3) {
                    market.effort = effort
                    val q = market.quote(id,"art.$learned",rank)
                    assertEquals(moves[learned],q.move)
                    assertEquals(p.models[rank*p.models.lastIndex/11].name,q.model)
                    assertEquals(id in Support.ids,q.fee==0L)
                }
                assertTrue(runCatching { market.quote(id,"art.${rank+1}",rank) }.isFailure)
            }
        }
    }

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
        assertEquals(96, count)
    }

    @Test fun supportIsFreeAndScalesWithTeam() {
        assertEquals(0, Support.rank(6))
        assertEquals(11, Support.rank(24))
        for (id in Support.ids) {
            market.charge(id, Market.USD)
            assertEquals(0L, market.spent(id))
            for (sk in market.profiles.getValue(id).skills.keys) {
                val q = market.quote(id, sk, 11)
                assertTrue(q.local)
                assertEquals(0L, q.fee)
                assertEquals(0, q.input + q.output)
            }
        }
        val front = market.quote("gpt", "all", 11, optimize = true)
        assertEquals(7200, front.input)
        assertEquals(2000, front.output)
        assertEquals(137_600_000L, front.fee)
        assertEquals(80_000_000L, market.quote("stability", "brush", optimize = true).fee)
        val team = Support.ids
        assertFalse(Support.silence(team, 2))
        assertTrue(Support.silence(team, 3))
        assertEquals(0, Support.heal(team, 2, 0, 100))
        assertEquals(1, Support.heal(team, 2, 99, 100))
        assertEquals(5, Support.heal(team, 2, 50, 100))
        assertEquals(.72f, Support.bonus(team, 10, true, 2, true), .0001f)
        assertEquals(0f, Support.bonus(emptySet(), 10, true, 2, true), .0001f)
    }

    @Test fun forecastsUseTheSelectedMoveAndRemainingBalance() {
        val gpt = market.quote("gpt","signature")
        assertEquals(1250L, market.castsToNext("gpt",gpt)!!)
        market.charge("gpt", 9999 * Market.USD)
        assertEquals(1L, market.castsToNext("gpt",gpt)!!)
        assertEquals(278L, market.castsToNext("claude",market.quote("claude","signature"))!!)
        assertNull(market.castsToNext("gpt",market.quote("gpt","all",11)))
        assertNull(market.castsToNext("suno",market.quote("suno","song")))
    }

    @Test fun impactOccursOnceBeforeRecovery() {
        for (signature in listOf(null, "gpt", "claude")) {
            var hits = 0
            val q = market.quote("gpt", "signature")
            val fx = SkillFx(q.move, market.profiles.getValue("gpt").color, false, 10, { hits++ }, {}, signature)
            assertFalse(fx.advance(fx.duration * .6f))
            assertEquals(0, hits)
            assertFalse(fx.advance(.08f))
            assertEquals(1, hits)
            assertTrue(fx.advance(1f))
            assertEquals(1, hits)
        }
    }
}
