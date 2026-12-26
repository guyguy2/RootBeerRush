package com.happypuppy.rootbeerrush.render

import com.happypuppy.rootbeerrush.sim.TapperHudSnapshot
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.ui.ReducedMotionUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards F4 (allocation-free render loop & event-driven safe insets) and F6 (Reduced Motion).
 */
class RenderAllocationAndReducedMotionGuardTest {

    private fun resolveRepoFile(relPath: String): File {
        val candidates = listOf(File(relPath), File("../$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    private fun stripInitAndCompanion(source: String): String {
        val companionIdx = source.indexOf("companion object")
        val withoutCompanion = if (companionIdx >= 0) source.substring(0, companionIdx) else source
        // Only check function bodies (from first `fun ` onward) so class field initializers are excluded
        val firstFunIdx = withoutCompanion.indexOf("    fun ")
        return if (firstFunIdx >= 0) withoutCompanion.substring(firstFunIdx) else withoutCompanion
    }

    @Test
    fun venueArtAndTapperRendererAvoidPerFrameColorAllocationsInDrawMethods() {
        val colorAllocRegex = Regex("""\bColor(\s*\(|\s*\.\s*valueOf\s*\()""")

        val venueMethods = stripInitAndCompanion(
            resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/render/VenueArtRenderer.kt").readText(),
        )
        assertFalse(
            "VenueArtRenderer draw methods must not allocate Color instances per frame",
            colorAllocRegex.containsMatchIn(venueMethods),
        )

        val rendererMethods = stripInitAndCompanion(
            resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/render/TapperRenderer.kt").readText(),
        )
        assertFalse(
            "TapperRenderer draw methods must not allocate Color instances per frame",
            colorAllocRegex.containsMatchIn(rendererMethods),
        )

        val inputMethods = stripInitAndCompanion(
            resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/input/TapperInputController.kt").readText(),
        )
        assertFalse(
            "TapperInputController methods must not allocate Color instances per frame",
            colorAllocRegex.containsMatchIn(inputMethods),
        )
    }

    @Test
    fun renderLoopGatesSafeInsetsBehindDirtyFlagAndReusesHudSnapshot() {
        val gameSrc = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/RootBeerRushGdxGame.kt").readText()
        val renderStart = gameSrc.indexOf("override fun render()")
        assertTrue("render() must exist", renderStart >= 0)
        val renderBody = gameSrc.substring(renderStart, gameSrc.indexOf("override fun pause()", renderStart))

        assertTrue(
            "render() must gate applySafeInsets() behind safeInsetsDirty",
            renderBody.contains("if (safeInsetsDirty)"),
        )
        assertTrue(
            "render() must reuse scratchHudSnapshot via fillHudSnapshot",
            renderBody.contains("simulation.fillHudSnapshot(scratchHudSnapshot)"),
        )
        assertFalse(
            "render() must not call allocating simulation.hudSnapshot()",
            renderBody.contains("simulation.hudSnapshot()"),
        )
        assertTrue(
            "render() must forward effectiveReducedMotion into renderer.render",
            renderBody.contains("reducedMotion = effectiveReducedMotion"),
        )
        assertFalse(
            "render() must not call repository.saveHighScore directly",
            renderBody.contains("repository.saveHighScore"),
        )
    }

    @Test
    fun fillHudSnapshotReusesTargetInstanceInPlace() {
        val sim = TapperSimulation(initialHighScore = 250)
        sim.startNewGame()
        val target = TapperHudSnapshot()
        val returned = sim.fillHudSnapshot(target)
        assertSame(target, returned)
        assertEquals(sim.phase, target.phase)
        assertEquals(sim.score, target.score)
        assertEquals(250, target.highScore)
        assertEquals(sim.stageNumber, target.stageNumber)
    }

    @Test
    fun reducedMotionUiStateReflectsSystemOverrideAndLocksToggle() {
        assertFalse(ReducedMotionUiState.isEffective(userPref = false, systemEnabled = false))
        assertEquals("OFF", ReducedMotionUiState.displayValue(userPref = false, systemEnabled = false))
        assertTrue(ReducedMotionUiState.canToggle(systemEnabled = false))

        assertTrue(ReducedMotionUiState.isEffective(userPref = true, systemEnabled = false))
        assertEquals("ON", ReducedMotionUiState.displayValue(userPref = true, systemEnabled = false))

        assertTrue(ReducedMotionUiState.isEffective(userPref = false, systemEnabled = true))
        assertEquals("ON (SYSTEM)", ReducedMotionUiState.displayValue(userPref = false, systemEnabled = true))
        assertEquals("ON (SYSTEM)", ReducedMotionUiState.displayValue(userPref = true, systemEnabled = true))
        assertFalse(ReducedMotionUiState.canToggle(systemEnabled = true))
    }
}
