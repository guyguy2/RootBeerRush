package com.happypuppy.rootbeerrush.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards F5 (>= 64u / >= 48dp touch targets on Pixel 10 across HUD, modals, Settings, Classic Pad)
 * and F7 (Classic Arcade Pad safe-area inset positioning across 16:9, 20:9, and 4:3 viewports).
 */
class UiControlSpecsTest {

    private fun overlaps(a: UiRect, b: UiRect): Boolean =
        a.x < b.right && a.right > b.x && a.y < b.top && a.top > b.y

    private fun assertTargetGroup(tag: String, rects: List<UiRect>) {
        for ((idx, r) in rects.withIndex()) {
            assertTrue(
                "$tag[$idx] width ${r.w}u must be >= 64u (>= 48.7dp on Pixel 10)",
                r.w >= 64f,
            )
            assertTrue(
                "$tag[$idx] height ${r.h}u must be >= 64u (>= 48.7dp on Pixel 10)",
                r.h >= 64f,
            )
            val physicalDpW = r.w * (411.4f / UiTypography.WORLD_H)
            val physicalDpH = r.h * (411.4f / UiTypography.WORLD_H)
            assertTrue("$tag[$idx] physical width ${physicalDpW}dp must be >= 48dp", physicalDpW >= 48f)
            assertTrue("$tag[$idx] physical height ${physicalDpH}dp must be >= 48dp", physicalDpH >= 48f)
        }
        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                assertFalse(
                    "$tag[$i] ${rects[i]} must not overlap $tag[$j] ${rects[j]}",
                    overlaps(rects[i], rects[j]),
                )
            }
        }
    }

    @Test
    fun allInteractiveControlsMeetSixtyFourWorldUnitTouchFloorWithoutOverlap() {
        val hudY = UiTypography.WORLD_H - UiTypography.HUD_HEIGHT
        assertTargetGroup("HUD", listOf(HudBarLayout.pauseButton(UiTypography.WORLD_W - 24f, hudY)))
        assertTargetGroup("Ready", ReadyModalLayout.interactiveRects)
        assertTargetGroup("Paused", PausedModalLayout.interactiveRects)
        assertTargetGroup("GameOver", GameOverModalLayout.interactiveRects)
        assertTargetGroup("Settings", SettingsModalLayout.interactiveRects)
        assertTargetGroup("About", AboutModalLayout.interactiveRects)
        assertTargetGroup("ConfirmReset", ConfirmResetModalLayout.interactiveRects)

        val pad = ClassicPadLayout.defaultGeometry
        assertTargetGroup("ClassicPad", pad.directionalRects + pad.pourHitBounds)
    }

    @Test
    fun classicPadStaysStrictlyWithinSafeAreasAcrossAspectRatios() {
        data class ViewportCase(
            val name: String,
            val leftX: Float,
            val bottomY: Float,
            val worldW: Float,
            val worldH: Float,
            val safeLeft: Float,
            val safeRight: Float,
            val safeBottom: Float,
        )

        val cases = listOf(
            // 16:9 phone with left camera cutout + right gesture inset + bottom home bar
            ViewportCase("16:9 cutout", 0f, 0f, 960f, 540f, 56f, 24f, 34f),
            // 20:9 Pixel_10 landscape with left punch-hole cutout + bottom nav bar
            ViewportCase("20:9 Pixel_10", -120f, 0f, 1200f, 540f, 64f, 0f, 28f),
            // 20:9 Pixel_10 rotated (right cutout + bottom nav bar)
            ViewportCase("20:9 Pixel_10 flipped", -120f, 0f, 1200f, 540f, 0f, 64f, 28f),
            // 4:3 iPad landscape (ExtendViewport extends vertically: 960x720)
            ViewportCase("4:3 iPad", 0f, -90f, 960f, 720f, 0f, 0f, 24f),
            // iPhone 15 Pro landscape (~19.5:9 with Dynamic Island left + home indicator bottom)
            ViewportCase("19.5:9 iPhone", -105f, 0f, 1170f, 540f, 78f, 78f, 28f),
        )

        for (c in cases) {
            val geom = ClassicPadLayout.compute(
                visibleLeftX = c.leftX,
                visibleBottomY = c.bottomY,
                worldW = c.worldW,
                worldH = c.worldH,
                safeLeft = c.safeLeft,
                safeRight = c.safeRight,
                safeBottom = c.safeBottom,
            )
            val minX = c.leftX + c.safeLeft
            val maxX = c.leftX + c.worldW - c.safeRight
            val minY = c.bottomY + c.safeBottom
            val maxY = c.bottomY + c.worldH - UiTypography.HUD_HEIGHT

            val allButtons = geom.directionalRects + geom.pourVisualBounds
            for (rect in allButtons) {
                assertTrue("${c.name}: $rect left >= $minX", rect.x >= minX)
                assertTrue("${c.name}: $rect right <= $maxX", rect.right <= maxX)
                assertTrue("${c.name}: $rect bottom >= $minY", rect.y >= minY)
                assertTrue("${c.name}: $rect top <= $maxY", rect.top <= maxY)
            }
            // D-pad and POUR must not overlap
            assertTrue(
                "${c.name}: D-pad right (${geom.padRight.right}) must clear POUR left (${geom.pourHitBounds.x})",
                geom.padRight.right < geom.pourHitBounds.x,
            )
        }
    }
}
