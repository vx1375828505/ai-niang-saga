package com.aitrainer.game.world

import org.junit.Assert.*
import org.junit.Test

class BossBoardUiTest {
    @Test fun leaderboardSlicesAll26BossesAndTracksOwnershipAndAssets() {
        val baseWorld = WorldState()
        val rows0 = AiBosses.leaderboard(questIdx = 1, totalNano = 0L, w = baseWorld)
        assertEquals(26, rows0.size)

        val p0 = BossBoardLogic.sliceLeaderboard(rows0, 0)
        val p4 = BossBoardLogic.sliceLeaderboard(rows0, 4)
        val pOver = BossBoardLogic.sliceLeaderboard(rows0, 99)
        assertEquals(5, p0.pageCount)
        assertEquals(6, p0.rows.size)
        assertEquals(2, p4.rows.size)
        assertEquals(p4.page, pOver.page)
        assertEquals(0, p0.heldCount)

        // Defeating Altman enables capital awakening; beating Meta captures Meta cap into assets
        val afterWin = baseWorld.beatBoss("hq").beatBoss("meta")
        val rows1 = AiBosses.leaderboard(questIdx = 9, totalNano = 1_000_000L * 1_000_000_000L, w = afterWin)
        val metaRow = rows1.first { it.boss.nodeId == "meta" }
        assertTrue(metaRow.playerHolds)
        assertTrue(metaRow.capturedCap)
        assertTrue(AiBosses.assetsUsd(afterWin) >= AiBosses.of("meta")!!.companyCapUsd)
    }

    @Test fun weakSquadRiskDetectsOneShotAndSkipsTutorial() {
        val w = WorldState()
        val launchRisk = BossBoardLogic.assessRisk("launch", w, listOf(6, 6, 6), 0L)
        assertFalse("Novice ChatGPT battle should not pop weak warning", launchRisk.isWeak)

        val muskRisk = BossBoardLogic.assessRisk("xhq", w, listOf(18, 18, 18), 0L)
        assertTrue("Musk 400% hit / 115% ult must trigger weak-squad warning", muskRisk.isWeak)
    }

    @Test fun signageSafeBoxMatchesGptSpecAndMoneyBarJumpsAtAwakening() {
        val box = BossBoardLogic.signSafeBox(0f, 0f, 768f, 136f, hasBuildingSign = true)
        assertEquals(182f, box.x, 0.5f)
        assertEquals(403f, box.w, 0.5f)
        assertEquals(49f, box.y, 0.5f)
        assertEquals(33f, box.h, 0.5f)

        val pre = AiBosses.moneyBar("exchange", hp = 20, hpMax = 100, awakened = false)
        val post = AiBosses.moneyBar("exchange", hp = 20, hpMax = 100, awakened = true)
        assertTrue("Money bar should jump substantially once company cap awakens", post > pre * 5)
    }
}
