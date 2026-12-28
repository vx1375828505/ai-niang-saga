package com.aitrainer.game

import com.aitrainer.game.battle.BattleBilling
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.MapStepResolver
import com.aitrainer.game.world.WorldTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第一阶段第二批纯领域解耦回归测试：覆盖 BattleBilling、MapStepResolver 与 PartyRoster。
 */
class Stage1Batch2DecouplingTest {

    private fun sampleCard(id: String): CardDef = CardDef(
        id = id,
        name = id.uppercase(),
        type = "全能",
        art = id,
        hp = 100,
        atk = 40,
        df = 25,
        spd = 20,
        skills = emptyList()
    )

    private fun sampleMon(id: String, lv: Int = 5, hp: Int = 100, hpMax: Int = 100): Mon =
        Mon(sampleCard(id), lv, hp, hpMax, atk = 40, df = 25, atk0 = 40)

    @Test
    fun battleBillingAccumulatesNanoUsdAndDetectsBudgetCap() {
        val rem = BattleBilling.remainingNano(budgetCap = 100, totalSpend = 10, fraction = 250_000_000L)
        assertEquals(89_750_000_000L, rem)

        val s1 = BattleBilling.applySpend(
            totalSpend = 99,
            fraction = 600_000_000L,
            amountNano = 500_000_000L,
            budgetCap = 100
        )
        assertEquals(100, s1.totalSpend)
        assertEquals(100_000_000L, s1.fraction)
        assertTrue(s1.exceeded)

        val s2 = BattleBilling.applySpend(
            totalSpend = 10,
            fraction = 200_000_000L,
            amountNano = 300_000_000L,
            budgetCap = 100
        )
        assertEquals(10, s2.totalSpend)
        assertEquals(500_000_000L, s2.fraction)
        assertFalse(s2.exceeded)
    }

    @Test
    fun battleBillingCampHealAndBossRefundPreserveExactRules() {
        val m1 = sampleMon("gpt", hp = 100, hpMax = 100)
        val m2 = sampleMon("claude", hp = 35, hpMax = 100)
        val m3 = sampleMon("gemini", hp = 10, hpMax = 100)

        val full = BattleBilling.applyCampHeal(listOf(m1), totalSpend = 50, budgetCap = 200)
        assertEquals(0, full.healedCount)
        assertEquals(0, full.cost)
        assertEquals(50, full.totalSpend)
        assertFalse(full.exceeded)

        val healed = BattleBilling.applyCampHeal(listOf(m1, m2, m3), totalSpend = 150, budgetCap = 200)
        assertEquals(2, healed.healedCount)
        assertEquals(60, healed.cost)
        assertEquals(210, healed.totalSpend)
        assertTrue(healed.exceeded)
        assertEquals(100, m2.hp)
        assertEquals(100, m3.hp)

        val r1 = BattleBilling.applyBossRefund(totalSpend = 120, fraction = 456L, refund = 50)
        assertEquals(70, r1.totalSpend)
        assertEquals(456L, r1.fraction)

        val r2 = BattleBilling.applyBossRefund(totalSpend = 30, fraction = 999L, refund = 50)
        assertEquals(0, r2.totalSpend)
        assertEquals(0L, r2.fraction)
    }

    @Test
    fun battleBillingFeedbackAndIntentMappingMatchRules() {
        assertTrue(BattleBilling.canStartProject(projectFits = true, projectUsed = false, actorStatus = null))
        assertFalse(BattleBilling.canStartProject(projectFits = true, projectUsed = true, actorStatus = null))
        assertFalse(BattleBilling.canStartProject(projectFits = true, projectUsed = false, actorStatus = "ban"))
        assertFalse(BattleBilling.canStartProject(projectFits = false, projectUsed = false, actorStatus = null))

        val normal = BattleBilling.hitFeedbackSpec(effort = 1, isUlt = false, soft = false, fast = false, motion = true)
        assertEquals(0.045f, normal.hitStopT, 1e-5f)
        assertEquals(0.50f, normal.flash, 1e-5f)
        assertEquals(0.12f, normal.shakeDur, 1e-5f)
        assertEquals(3.2f, normal.shakeAmp, 1e-5f)

        val ultSoftFastNoMotion = BattleBilling.hitFeedbackSpec(effort = 0, isUlt = true, soft = true, fast = true, motion = false)
        assertEquals(0.0475f, ultSoftFastNoMotion.hitStopT, 1e-5f)
        assertEquals(0.85f * 0.55f, ultSoftFastNoMotion.flash, 1e-5f)
        assertEquals(0f, ultSoftFastNoMotion.shakeDur, 1e-5f)
        assertEquals(0f, ultSoftFastNoMotion.shakeAmp, 1e-5f)

        assertEquals("wave", BattleBilling.resolveEnemyFxKey("pulse", "wave"))
        assertEquals("pages", BattleBilling.resolveEnemyFxKey("keynote", null))
        assertEquals("burst", BattleBilling.resolveEnemyFxKey("ult", null))
        assertEquals("seal", BattleBilling.resolveEnemyFxKey("unknown", null))

        assertEquals("combat.silence", BattleBilling.incomingIntentKey(true, 50, null, true))
        assertEquals("combat.heal", BattleBilling.incomingIntentKey(false, 0, "heal", false))
        assertEquals("combat.guard", BattleBilling.incomingIntentKey(false, 0, null, false))
        assertEquals("combat.ult", BattleBilling.incomingIntentKey(false, 90, BattleEngine.ULT, false))
        assertEquals("combat.heavy", BattleBilling.incomingIntentKey(false, 50, null, true))
        assertEquals("combat.normal", BattleBilling.incomingIntentKey(false, 50, null, false))
    }

    @Test
    fun mapStepResolverHandlesPlazaEventsAndRivalVisibility() {
        val plaza = Layouts.of(WorldTree.PLAZA)!!
        val rival = plaza.npcs.first { it.id == "rival" }
        assertNull(MapStepResolver.npcAt(plaza, rival.at.x, rival.at.y, currentQuestId = "join"))
        assertNotNull(MapStepResolver.npcAt(plaza, rival.at.x, rival.at.y, currentQuestId = "arena2023"))

        val joinQuest = Story.QUESTS.first { it.id == "join" }
        val assocDoor = plaza.assoc!!.door
        val joinEvent = MapStepResolver.resolveArrival(
            layout = plaza,
            x = assocDoor.x,
            y = assocDoor.y,
            pathEmpty = true,
            currentQuest = joinQuest,
            autoQuestId = null,
            partyEmpty = true,
            spawnCooldowns = emptyMap(),
            spawnPicks = emptyMap()
        )
        assertTrue(joinEvent is MapStepResolver.ArrivalEvent.QuestJoinCard)

        val boardUse = plaza.board!!.use
        val boardEvent = MapStepResolver.resolveArrival(
            layout = plaza,
            x = boardUse.x,
            y = boardUse.y,
            pathEmpty = true,
            currentQuest = null,
            autoQuestId = null,
            partyEmpty = false,
            spawnCooldowns = emptyMap(),
            spawnPicks = emptyMap()
        )
        assertEquals(MapStepResolver.ArrivalEvent.OpenPlazaBoard, boardEvent)

        val camp = plaza.camp!!
        val campEvent = MapStepResolver.resolveArrival(
            layout = plaza,
            x = camp.x,
            y = camp.y,
            pathEmpty = false,
            currentQuest = null,
            autoQuestId = null,
            partyEmpty = false,
            spawnCooldowns = emptyMap(),
            spawnPicks = emptyMap()
        )
        assertEquals(MapStepResolver.ArrivalEvent.CampHeal, campEvent)
    }

    @Test
    fun partyRosterHandlesStartersRecruitLevelUpAndSwaps() {
        val ids = listOf("a", "b", "c", "d", "e", "f", "g")
        val cards = ids.associateWith { sampleCard(it) }
        val factory: (String, Int) -> Mon = { id, lv -> sampleMon(id, lv = lv, hp = 100 + lv, hpMax = 100 + lv) }

        val party = PartyRoster.buildStarterParty("b", listOf("a", "b", "c"), teamLv = 5, unitFactory = factory).toMutableList()
        val bench = mutableListOf<Mon>()
        assertEquals(listOf("b", "a", "c"), party.map { it.def.id })

        assertEquals(
            PartyRoster.RecruitOutcome.ALREADY_OR_INVALID,
            PartyRoster.recruitPartner("a", cards, party, bench, 5, factory)
        )
        assertEquals(
            PartyRoster.RecruitOutcome.ALREADY_OR_INVALID,
            PartyRoster.recruitPartner("missing", cards, party, bench, 5, factory)
        )
        assertEquals(PartyRoster.RecruitOutcome.JOINED_PARTY, PartyRoster.recruitPartner("d", cards, party, bench, 5, factory))
        assertEquals(PartyRoster.RecruitOutcome.JOINED_PARTY, PartyRoster.recruitPartner("e", cards, party, bench, 5, factory))
        assertEquals(PartyRoster.RecruitOutcome.JOINED_PARTY, PartyRoster.recruitPartner("f", cards, party, bench, 5, factory))
        assertEquals(PartyRoster.RecruitOutcome.JOINED_BENCH, PartyRoster.recruitPartner("g", cards, party, bench, 5, factory))
        assertEquals(6, party.size)
        assertEquals(listOf("g"), bench.map { it.def.id })

        PartyRoster.levelUpRoster(party, bench, newLv = 7, unitFactory = factory)
        assertTrue(party.all { it.lv == 7 })
        assertTrue(bench.all { it.lv == 7 })

        val fullRes = PartyRoster.swapOrPromoteBench(party, bench, selectedPartyIdx = -1, benchMember = bench.first())
        assertEquals(PartyRoster.BenchActionResult.PartyFull, fullRes)

        val swapRes = PartyRoster.swapOrPromoteBench(party, bench, selectedPartyIdx = 0, benchMember = bench.first())
        assertTrue(swapRes is PartyRoster.BenchActionResult.Swapped)
        assertEquals("g", party[0].def.id)
        assertEquals("b", bench[0].def.id)

        val moved = PartyRoster.movePartyToBench(party, bench, selectedPartyIdx = 5)
        assertTrue(moved is PartyRoster.MoveToBenchResult.Moved)
        assertEquals(5, party.size)

        val promoted = PartyRoster.swapOrPromoteBench(party, bench, selectedPartyIdx = -1, benchMember = bench.first())
        assertTrue(promoted is PartyRoster.BenchActionResult.Promoted)
        assertEquals(6, party.size)

        val singleParty = mutableListOf(sampleMon("a", hp = 0), sampleMon("b", hp = 50))
        assertEquals(1, PartyRoster.firstAliveIndex(singleParty, preferredIdx = 0))
        val oneLeft = mutableListOf(sampleMon("a"))
        assertEquals(PartyRoster.MoveToBenchResult.LastMember, PartyRoster.movePartyToBench(oneLeft, mutableListOf(), 0))
    }
}
