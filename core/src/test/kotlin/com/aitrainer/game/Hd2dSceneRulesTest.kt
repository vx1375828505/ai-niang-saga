package com.aitrainer.game

import com.aitrainer.game.world.Hd2dSceneRules
import com.aitrainer.game.world.MapLayouts
import com.aitrainer.game.world.WorldTree
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Hd2dSceneRulesTest {
    @Test
    fun fullMapToggleEnablesAllWorldTreeMapsAndRejectsUnknownIds() {
        assertTrue(Hd2dSceneRules.isHd2dSampleMap(WorldTree.PLAZA))
        assertFalse(Hd2dSceneRules.isHd2dSampleMap("launch"))

        assertEquals(32, WorldTree.WORLD.size)
        for (node in WorldTree.WORLD) {
            assertTrue("Expected HD-2D enabled for ${node.id}", Hd2dSceneRules.isHd2dEnabled(node.id))
            val profile = Hd2dSceneRules.profileForBranch(node.branch)
            assertTrue("Shadow alpha out of range for ${node.branch}", profile.shadowAlpha in 0.1f..0.8f)
            assertTrue("Oblique alpha out of range for ${node.branch}", profile.obliqueLightAlpha in 0.01f..0.3f)
        }
        assertFalse(Hd2dSceneRules.isHd2dEnabled("nonexistent_future_map"))
    }

    @Test
    fun fullMapAssetResolutionChainsPreserveP0PathsAndFallbackOrder() {
        assertEquals(
            listOf(
                "art/world/hd2d/maps/plaza/tree_trunk.png",
                "art/world/hd2d/branches/hub/tree_trunk.png",
                "art/world/hd2d/plaza/tree_trunk.png"
            ),
            Hd2dSceneRules.treeTrunkCandidates(WorldTree.PLAZA, "hub")
        )
        assertEquals(
            listOf(
                "art/world/hd2d/maps/launch/tree_canopy.png",
                "art/world/hd2d/branches/openai/tree_canopy.png",
                "art/world/hd2d/plaza/tree_canopy.png"
            ),
            Hd2dSceneRules.treeCanopyCandidates("launch", "openai")
        )
        assertEquals(
            listOf(
                "art/world/hd2d/plaza/association_eaves.png",
                "art/world/hd2d/buildings/association/eaves.png",
                "art/world/hd2d/maps/plaza/eaves.png",
                "art/world/hd2d/branches/hub/eaves.png"
            ),
            Hd2dSceneRules.buildingEavesCandidates("association", WorldTree.PLAZA, "hub")
        )
        assertEquals(
            listOf(
                "art/world/hd2d/buildings/hq/eaves.png",
                "art/world/hd2d/maps/hq/eaves.png",
                "art/world/hd2d/branches/openai/eaves.png"
            ),
            Hd2dSceneRules.buildingEavesCandidates("hq", "hq", "openai")
        )
    }

    @Test
    fun lruKeyTrackerAndMapScopedClassificationPreventVramBloat() {
        assertTrue(Hd2dSceneRules.isMapScopedAsset("art/world/hd2d/maps/hq/tree_canopy.png"))
        assertTrue(Hd2dSceneRules.isMapScopedAsset("art/world/hd2d/buildings/hq/eaves.png"))
        assertFalse(Hd2dSceneRules.isMapScopedAsset("art/world/hd2d/branches/openai/tree_canopy.png"))
        assertFalse(Hd2dSceneRules.isMapScopedAsset("art/world/hd2d/plaza/tree_canopy.png"))
        assertFalse(Hd2dSceneRules.isMapScopedAsset("art/world/hd2d/chars/claude/walk_down_00.png"))

        val lru = Hd2dSceneRules.LruKeyTracker(capacity = 3)
        assertTrue(lru.touch("a").isEmpty())
        assertTrue(lru.touch("b").isEmpty())
        assertTrue(lru.touch("c").isEmpty())
        assertTrue(lru.touch("a").isEmpty()) // a 刷新到最新，最旧为 b
        assertEquals(listOf("b"), lru.touch("d"))
        assertEquals(3, lru.size)
        lru.remove("c")
        assertEquals(2, lru.size)
    }

    @Test
    fun cameraClampProducesValidBoundsAcrossAll32MapLayouts() {
        assertEquals(32, MapLayouts.ALL.size)
        for (layout in MapLayouts.ALL) {
            val topLeft = Hd2dSceneRules.snapCamera(0f, 0f, layout.w, layout.h)
            val bottomRight = Hd2dSceneRules.snapCamera(layout.w.toFloat(), layout.h.toFloat(), layout.w, layout.h)
            assertTrue("Invalid X on ${layout.id}", topLeft.x >= 0f && topLeft.x <= layout.w.toFloat())
            assertTrue("Invalid Y on ${layout.id}", topLeft.y >= 0f && topLeft.y <= layout.h.toFloat())
            assertTrue("Invalid X2 on ${layout.id}", bottomRight.x >= topLeft.x)
            assertTrue("Invalid Y2 on ${layout.id}", bottomRight.y >= topLeft.y)
        }
    }

    @Test
    fun sortByDepthDrawsHigherScreenYFirstAndBreaksTiesByStableId() {
        val items = listOf(
            Hd2dSceneRules.DepthSortable("tree_b", 120f, "B"),
            Hd2dSceneRules.DepthSortable("tree_a", 120f, "A"),
            Hd2dSceneRules.DepthSortable("hero", 90f, "H"),
            Hd2dSceneRules.DepthSortable("fountain", 240f, "F")
        )
        val sorted = Hd2dSceneRules.sortByDepth(items)
        assertEquals(listOf("fountain", "tree_a", "tree_b", "hero"), sorted.map { it.stableId })
    }

    @Test
    fun canopyOcclusionFadesTo30PercentIn120msAndDelaysRecoveryBy100ms() {
        assertTrue(Hd2dSceneRules.isPlayerOccludedByCanopy(10f, 9f, 10f, 10f))
        assertFalse(Hd2dSceneRules.isPlayerOccludedByCanopy(10f, 11f, 10f, 10f))

        var state = Hd2dSceneRules.OcclusionFadeState()
        state = Hd2dSceneRules.stepOcclusionFade(state, occluded = true, dtSec = 0.06f)
        assertEquals(0.65f, state.alpha, 0.01f)

        state = Hd2dSceneRules.stepOcclusionFade(state, occluded = true, dtSec = 0.06f)
        assertEquals(Hd2dSceneRules.OCCLUSION_MIN_ALPHA, state.alpha, 0.001f)

        // 离开遮挡后前 80ms 仍处于 100ms 延迟窗口内，保持 0.30 不闪烁
        state = Hd2dSceneRules.stepOcclusionFade(state, occluded = false, dtSec = 0.08f)
        assertEquals(Hd2dSceneRules.OCCLUSION_MIN_ALPHA, state.alpha, 0.001f)

        // 再过 80ms（累计 160ms，其中 60ms 真正恢复），不透明度应回升约一半
        state = Hd2dSceneRules.stepOcclusionFade(state, occluded = false, dtSec = 0.08f)
        assertEquals(0.65f, state.alpha, 0.02f)

        // 再过 100ms 恢复满不透明
        state = Hd2dSceneRules.stepOcclusionFade(state, occluded = false, dtSec = 0.10f)
        assertEquals(1f, state.alpha, 0.001f)
    }

    @Test
    fun cameraFollowRespectsDeadzoneEasingAndMapBounds() {
        val start = Hd2dSceneRules.snapCamera(14f, 14f, mapWidth = 30, mapHeight = 36)
        assertEquals(14f, start.x, 0.001f)
        assertEquals(14f, start.y, 0.001f)

        // 死区内微动不触发额外前瞻
        val inDeadzone = Hd2dSceneRules.stepCameraFollow(start, 14.2f, 14.1f, dtSec = 0.18f, mapWidth = 30, mapHeight = 36)
        assertEquals(14f, inDeadzone.x, 0.001f)
        assertEquals(14f, inDeadzone.y, 0.001f)

        // 走出死区后向目标缓动
        val moved = Hd2dSceneRules.stepCameraFollow(start, 18f, 14f, dtSec = 0.18f, mapWidth = 30, mapHeight = 36)
        assertTrue(moved.x > 15.5f && moved.x < 17.7f)

        // 边界钳制不露黑边
        val clamped = Hd2dSceneRules.snapCamera(0f, 0f, mapWidth = 30, mapHeight = 36)
        assertEquals(5.6f, clamped.x, 0.001f)
        assertEquals(10.0f, clamped.y, 0.001f)
    }

    @Test
    fun reducedMotionZeroesHudParallaxAndQualityTiersMatchSpec() {
        assertEquals(0f, Hd2dSceneRules.MotionConfig(reducedMotion = true).hudParallaxOffset(6f), 0.001f)
        assertEquals(6f, Hd2dSceneRules.MotionConfig(reducedMotion = false).hudParallaxOffset(6f), 0.001f)
        assertEquals(30, Hd2dSceneRules.QualityTier.LOW.targetFps)
        assertEquals(60, Hd2dSceneRules.QualityTier.MID.targetFps)
        assertEquals(1080, Hd2dSceneRules.QualityTier.HIGH.targetShortSidePx)
    }

    @Test
    fun characterMotionCoversIdleWalkRunAndReducedMotion() {
        assertEquals(Hd2dSceneRules.FacingDir.NORTH, Hd2dSceneRules.resolveFacing(0, -1, Hd2dSceneRules.FacingDir.SOUTH))
        assertEquals(Hd2dSceneRules.FacingDir.WEST, Hd2dSceneRules.resolveFacing(-1, 0, Hd2dSceneRules.FacingDir.SOUTH))

        val walk = Hd2dSceneRules.sampleCharacterMotion(
            timeSec = 1f,
            stepProgress = 0.5f,
            isMoving = true,
            isRunning = false,
            facing = Hd2dSceneRules.FacingDir.EAST
        )
        assertEquals(Hd2dSceneRules.LocomotionState.WALK, walk.state)
        assertTrue(walk.bobY > 2.0f)
        assertTrue(walk.shadowScaleX < 0.95f)

        val run = Hd2dSceneRules.sampleCharacterMotion(
            timeSec = 1f,
            stepProgress = 0.5f,
            isMoving = true,
            isRunning = true,
            facing = Hd2dSceneRules.FacingDir.WEST
        )
        assertEquals(Hd2dSceneRules.LocomotionState.RUN, run.state)
        assertTrue(run.bobY > walk.bobY)
        assertTrue(run.flipX)

        val reduced = Hd2dSceneRules.sampleCharacterMotion(
            timeSec = 1f,
            stepProgress = 0.5f,
            isMoving = true,
            isRunning = true,
            facing = Hd2dSceneRules.FacingDir.SOUTH,
            reducedMotion = true
        )
        assertEquals(0f, reduced.bobY, 0.001f)
        assertEquals(1f, reduced.shadowScaleX, 0.001f)

        assertTrue(Hd2dSceneRules.isCanopyInFrontOfPlayer(playerRow = 10f, canopyRow = 11f))
        assertFalse(Hd2dSceneRules.isCanopyInFrontOfPlayer(playerRow = 10f, canopyRow = 10f))
    }

    @Test
    fun buildingEavesOcclusionAndFramePerfSamplerWorkDeterministically() {
        assertTrue(
            Hd2dSceneRules.isPlayerUnderBuildingEaves(
                playerCol = 14f, playerRow = 12f,
                doorCol = 14, doorRow = 12,
                rectX = 12, rectY = 9, rectW = 5, rectH = 3
            )
        )
        assertFalse(
            Hd2dSceneRules.isPlayerUnderBuildingEaves(
                playerCol = 20f, playerRow = 20f,
                doorCol = 14, doorRow = 12,
                rectX = 12, rectY = 9, rectW = 5, rectH = 3
            )
        )

        val sampler = Hd2dSceneRules.FramePerfSampler(capacity = 4)
        assertEquals(0, sampler.snapshot().sampleCount)
        sampler.record(0.016f)
        sampler.record(0.016f)
        sampler.record(0.020f)
        sampler.record(0.016f)
        sampler.record(0.025f) // 覆盖第一条，保留 16, 20, 16, 25
        val snap = sampler.snapshot()
        assertEquals(4, snap.sampleCount)
        assertEquals(25f, snap.maxFrameMs, 0.01f)
        assertTrue(snap.avgFps in 45f..60f)
        assertTrue(snap.p95FrameMs >= 20f)
    }

    @Test
    fun p0WalkSpritePathsFrameIndexAndCanopyLayerRulesMatchSpec() {
        assertEquals("down", Hd2dSceneRules.facingDirKey(Hd2dSceneRules.FacingDir.SOUTH))
        assertEquals("up", Hd2dSceneRules.facingDirKey(Hd2dSceneRules.FacingDir.NORTH))
        assertEquals("left", Hd2dSceneRules.facingDirKey(Hd2dSceneRules.FacingDir.WEST))
        assertEquals("right", Hd2dSceneRules.facingDirKey(Hd2dSceneRules.FacingDir.EAST))

        assertEquals(
            "art/world/hd2d/chars/trainer/walk_down_00.png",
            Hd2dSceneRules.walkSpritePath("trainer", Hd2dSceneRules.FacingDir.SOUTH, 0)
        )
        assertEquals(
            "art/world/hd2d/chars/kimi/walk_left_05.png",
            Hd2dSceneRules.walkSpritePath("kimi", Hd2dSceneRules.FacingDir.WEST, 99)
        )
        assertEquals(
            "art/world/hd2d/chars/doubao/walk_up_02.png",
            Hd2dSceneRules.walkSpritePath("doubao", Hd2dSceneRules.FacingDir.NORTH, 2)
        )

        assertEquals(0, Hd2dSceneRules.resolveWalkFrameIndex(0.5f, isMoving = false, isRunning = false))
        assertEquals(0, Hd2dSceneRules.resolveWalkFrameIndex(0.5f, isMoving = true, isRunning = true, reducedMotion = true))
        assertEquals(3, Hd2dSceneRules.resolveWalkFrameIndex(0.5f, isMoving = true, isRunning = false))
        assertEquals(0, Hd2dSceneRules.resolveWalkFrameIndex(0.5f, isMoving = true, isRunning = true))

        assertFalse(Hd2dSceneRules.shouldDrawPlazaCanopyLayer(hasCustomBg = true, hasHd2dCanopyTex = false, hasHd2dEavesTex = false))
        assertTrue(Hd2dSceneRules.shouldDrawPlazaCanopyLayer(hasCustomBg = true, hasHd2dCanopyTex = true, hasHd2dEavesTex = false))
        assertTrue(Hd2dSceneRules.shouldDrawPlazaCanopyLayer(hasCustomBg = true, hasHd2dCanopyTex = false, hasHd2dEavesTex = true))
        assertTrue(Hd2dSceneRules.shouldDrawPlazaCanopyLayer(hasCustomBg = false, hasHd2dCanopyTex = false, hasHd2dEavesTex = false))
        assertFalse(Hd2dSceneRules.shouldDrawForegroundLayer(hasCustomBg = true, hasHd2dCanopyTex = false, hasHd2dEavesTex = false))
        assertTrue(Hd2dSceneRules.shouldDrawForegroundLayer(hasCustomBg = true, hasHd2dCanopyTex = true, hasHd2dEavesTex = false))
    }
}
