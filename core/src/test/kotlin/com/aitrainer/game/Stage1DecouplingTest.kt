package com.aitrainer.game

import com.aitrainer.game.battle.BattleSetup
import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.director.DirectorConfig
import com.aitrainer.game.director.DirectorSettings
import com.aitrainer.game.director.DirectorUiState
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.WorldState
import com.aitrainer.game.world.WorldTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage1DecouplingTest {

    private fun sampleCards(): Map<String, CardDef> = mapOf(
        "doubao" to CardDef("doubao", "豆包", "流量", "doubao", 400, 100, 80, 60, emptyList()),
        "ernie" to CardDef("ernie", "文心", "文本", "ernie", 420, 96, 84, 58, emptyList())
    )

    @Test
    fun progressRestorerFiltersDedupsAndClampsHp() {
        val cards = sampleCards()
        val seen = mutableSetOf<String>()
        val party = ProgressRestorer.restoreMembersFromProgress(
            raw = "doubao:5:9999|unknown:3:100|doubao:2:50",
            cards = cards,
            previewIds = listOf("doubao", "ernie"),
            teamLv = 1,
            seenIds = seen
        )
        assertEquals(1, party.size)
        assertEquals("doubao", party[0].def.id)
        assertEquals(5, party[0].lv)
        assertEquals(party[0].hpMax, party[0].hp)

        val bench = ProgressRestorer.restoreMembersFromProgress(
            raw = "doubao:5:100|ernie:4:-10",
            cards = cards,
            previewIds = listOf("doubao", "ernie"),
            teamLv = 1,
            seenIds = seen
        )
        assertEquals(1, bench.size)
        assertEquals("ernie", bench[0].def.id)
        assertEquals(0, bench[0].hp)
    }

    @Test
    fun progressRestorerResolvesWorldPositionWithFallback() {
        val plaza = Layouts.of(WorldTree.PLAZA)!!
        val invalidPos = ProgressRestorer.resolveWorldPosition(
            rawWorld = "legacy",
            world = WorldState(currentMapId = WorldTree.PLAZA, mapX = 0, mapY = 0),
            layout = plaza
        )
        assertEquals(plaza.entry.x to plaza.entry.y, invalidPos)

        val validPos = ProgressRestorer.resolveWorldPosition(
            rawWorld = "v1|map=plaza",
            world = WorldState(currentMapId = WorldTree.PLAZA, mapX = plaza.entry.x, mapY = plaza.entry.y),
            layout = plaza
        )
        assertEquals(plaza.entry.x to plaza.entry.y, validPos)
    }

    @Test
    fun battleSetupAppliesDirectorScalingAndPartyRecoveryRules() {
        val cards = sampleCards()
        val world = WorldState()
        val setup = BattleSetup.prepareFoe(
            foeId = "ernie",
            lv = 8,
            fallbackId = null,
            tuning = null,
            bossId = null,
            bossMech = null,
            explicitBossNodeId = null,
            eventId = "arena2023",
            cards = cards,
            world = world,
            teamTotalNano = 0L,
            directorParams = EnemyDirectorParams(hpMul = 1.2f, atkMul = 1.1f, defMul = 1.0f)
        )
        val base = UnitStats.resolveUnit(cards, "ernie", 8)
        assertEquals("normal:ernie", setup.directorEnemyId)
        assertTrue(setup.foe.hpMax > base.hpMax)
        assertTrue(setup.foe.atk >= base.atk)

        val ally = UnitStats.resolveUnit(cards, "doubao", 5)
        ally.hp = 0
        BattleSetup.preparePartyForBattle(listOf(ally), partyAtkMul = 1.2f)
        assertEquals((ally.hpMax * 0.5f).toInt(), ally.hp)
        assertTrue(ally.atk > ally.atk0)

        ally.hp = 0
        BattleSetup.recoverPartyAfterWin(listOf(ally), isAiBossNode = false)
        assertTrue(ally.hp > 0 && ally.hp < ally.hpMax)

        BattleSetup.recoverPartyAfterLoss(listOf(ally), isAiBossNode = true)
        assertEquals(ally.hpMax, ally.hp)

        assertTrue(BattleSetup.isDangerousTurn(2, EnemyDirectorParams(ultPeriodTurns = 3)))
        assertTrue(BattleSetup.isDangerousTurn(0, EnemyDirectorParams(ultPeriodTurns = 1)))
    }

    @Test
    fun directorUiStateHandlesPlaintextConsentAndUrlReset() {
        val remoteHttp = DirectorConfig(
            enabled = false,
            apiBaseUrl = "http://example.com/v1",
            model = "test-model",
            credentialRef = "modelApiKey",
            maxRequestsPerRun = 1,
            maxTokensPerRun = 2000L,
            maxCostMicrosPerRun = 50000L,
            plaintextHttpConsent = false
        )
        val firstTap = DirectorUiState.toggleEnabled(remoteHttp, hasCredential = true, consentPending = false)
        assertFalse(firstTap.config.enabled)
        assertTrue(firstTap.plaintextConsentPending)
        assertEquals("director.plaintextConsentPrompt", firstTap.noticeKey)
        assertFalse(firstTap.shouldSave)

        val secondTap = DirectorUiState.toggleEnabled(firstTap.config, hasCredential = true, consentPending = true)
        assertTrue(secondTap.config.enabled)
        assertTrue(secondTap.config.plaintextHttpConsent)
        assertFalse(secondTap.plaintextConsentPending)
        assertTrue(secondTap.shouldSave)

        val urlChanged = DirectorUiState.onApiUrlChanged(secondTap.config, "https://api.example.com/v1")
        assertFalse(urlChanged.enabled)
        assertFalse(urlChanged.plaintextHttpConsent)
        assertEquals("https://api.example.com/v1", urlChanged.apiBaseUrl)

        val (idx, nextCfg) = DirectorUiState.nextBudgetPreset(urlChanged, 0)
        assertEquals(1, idx)
        assertEquals(DirectorSettings.budgetPresets[1].first, nextCfg.maxRequestsPerRun)

        assertFalse(DirectorUiState.shouldAutoRun(isActive = true, lastAutoRunMs = 1000L, nowMs = 5000L))
        assertTrue(
            DirectorUiState.shouldAutoRun(
                isActive = true,
                lastAutoRunMs = 1000L,
                nowMs = 1000L + DirectorUiState.DEFAULT_AUTO_RUN_INTERVAL_MS
            )
        )
        assertNull(
            DirectorUiState.toggleEnabled(secondTap.config, hasCredential = true, consentPending = false).noticeKey
        )
    }
}
