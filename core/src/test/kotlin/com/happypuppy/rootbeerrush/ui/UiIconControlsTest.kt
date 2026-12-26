package com.happypuppy.rootbeerrush.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UiIconControlsTest {

    private fun resolveRepoFile(relPath: String): File {
        val candidates = listOf(File(relPath), File("../$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    private fun rectGap(a: UiRect, b: UiRect): Float {
        val dx = maxOf(0f, b.x - a.right, a.x - b.right)
        val dy = maxOf(0f, b.y - a.top, a.y - b.top)
        return maxOf(dx, dy)
    }

    @Test
    fun registryIsPureKotlinWithNoAndroidOrGdxImports() {
        val src = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/ui/TapperUiControls.kt").readText()
        assertFalse("TapperUiControls.kt must not import android.*", src.contains("import android."))
        assertFalse("TapperUiControls.kt must not import com.badlogic.gdx.*", src.contains("import com.badlogic.gdx."))
    }

    @Test
    fun allControlsHaveUniqueIdsContentDescriptionsAndTouchTargetFloor() {
        val controls = TapperUiControls.controlsForDefaultWorld()
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        assertTrue("Registry must cover all screens", controls.size >= 18)

        val world = UiRect(0f, 0f, UiTypography.WORLD_W, UiTypography.WORLD_H)
        for (spec in controls) {
            assertTrue("${spec.id} contentDescription must be non-blank", spec.contentDescription.isNotBlank())
            assertTrue("${spec.id} width ${spec.bounds.w} >= ${TapperUiControls.MIN_TOUCH_TARGET}", spec.bounds.w >= TapperUiControls.MIN_TOUCH_TARGET)
            assertTrue("${spec.id} height ${spec.bounds.h} >= ${TapperUiControls.MIN_TOUCH_TARGET}", spec.bounds.h >= TapperUiControls.MIN_TOUCH_TARGET)
            assertTrue("${spec.id} stays inside world bounds", spec.bounds.x >= world.x && spec.bounds.right <= world.right && spec.bounds.y >= world.y && spec.bounds.top <= world.top)
        }
    }

    @Test
    fun toggleRowsDeclareVisualToggleStateAndSiblingControlsMaintain8UnitGap() {
        val controls = TapperUiControls.controlsForDefaultWorld()
        val toggleIds = controls.filter { it.hasToggleVisualState }.map { it.id }.toSet()
        assertEquals(
            setOf("settings_sound", "settings_music", "settings_haptics", "settings_reduced_motion"),
            toggleIds,
        )

        val byScreen = controls.groupBy { it.screen }
        for ((screen, items) in byScreen) {
            for (i in items.indices) {
                for (j in i + 1 until items.size) {
                    val a = items[i]
                    val b = items[j]
                    val gap = rectGap(a.bounds, b.bounds)
                    assertTrue(
                        "$screen: ${a.id} vs ${b.id} gap=$gap must be >= ${TapperUiControls.MIN_GAP}",
                        gap >= TapperUiControls.MIN_GAP - 0.01f,
                    )
                }
            }
        }
    }

    @Test
    fun iconOnlyControlsExcludeRawAsciiFallbackText() {
        val hudSrc = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/ui/TapperHudAndModals.kt").readText()
        val inputSrc = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/input/TapperInputController.kt").readText()
        assertFalse("HUD must draw vector pause icon instead of PAUSE text", hudSrc.contains("\"PAUSE\""))
        assertFalse("Classic pad must draw vector arrows instead of raw ^", inputSrc.contains("\"^\""))
        assertFalse("Classic pad must draw vector arrows instead of raw <", inputSrc.contains("\"<\""))
        assertFalse("Classic pad must draw vector arrows instead of raw >", inputSrc.contains("\">\""))
        assertFalse("Classic pad must draw vector mug icon instead of POUR text", inputSrc.contains("\"POUR\""))
        assertTrue("Classic pad must call TapperUiIcons.drawMugIcon", inputSrc.contains("TapperUiIcons.drawMugIcon"))
    }

    @Test
    fun gameplayPourControlIsRegisteredAsTier1IconOnlyMatchingCircularButton() {
        val controls = TapperUiControls.controlsForDefaultWorld()
        val pour = controls.single { it.id == "gameplay_pour" }
        assertEquals(TapperControlScreen.CLASSIC_PAD, pour.screen)
        assertEquals(TapperControlTier.ICON_ONLY, pour.tier)
        assertTrue("gameplay_pour contentDescription must mention pouring", pour.contentDescription.contains("Pour", ignoreCase = true))
        assertEquals(ClassicPadLayout.defaultGeometry.pourHitBounds, pour.bounds)
    }
}
