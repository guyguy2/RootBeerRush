package com.happypuppy.rootbeerrush.ui

import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.g2d.BitmapFont
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs

/**
 * Verifies that `arcade_ui.fnt` + `arcade_ui.png` have tight vertical glyph bounds with 1px
 * transparent top/bottom filter padding so `BitmapFontData.capHeight` reflects actual capital ink
 * and `drawY = centerY + layout.height * 0.5f` optically centers labels across all screens.
 */
class ArcadeFontOpticalCenteringTest {

    private fun assetFile(relPath: String): File {
        val candidates = listOf(
            File("app/src/main/assets/$relPath"),
            File("../app/src/main/assets/$relPath"),
            File("src/main/assets/$relPath"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    @Test
    fun capInkIsOpticallyCenteredWhenDrawnAtCenterYPlusHalfCapHeight() {
        val fntFile = assetFile("fonts/arcade_ui.fnt")
        val pngFile = assetFile("fonts/arcade_ui.png")
        val data = BitmapFont.BitmapFontData(FileHandle(fntFile), false)
        val image = ImageIO.read(pngFile)
        assertNotNull("arcade_ui.png must be readable", image)

        assertEquals(UiTypography.ARCADE_FONT_CAP_HEIGHT, data.capHeight, 0.5f)
        assertEquals(-UiTypography.ARCADE_FONT_DESCENT, data.descent, 0.5f)
        assertTrue(
            "xHeight (${data.xHeight}) must be strictly smaller than capHeight (${data.capHeight})",
            data.xHeight < data.capHeight,
        )
        assertEquals(10f, data.spaceXadvance, 0.01f)

        val centerY = 100f
        val drawY = centerY + data.capHeight * 0.5f
        val yAfterAscent = drawY + data.ascent

        val capsAndDigits = ('A'..'Z') + ('0'..'9')
        for (ch in capsAndDigits) {
            val g = data.getGlyph(ch)
            assertNotNull("Missing glyph '$ch'", g)
            val solidRows = (0 until g.height).filter { ry ->
                (0 until g.width).any { rx ->
                    val argb = image.getRGB(g.srcX + rx, g.srcY + ry)
                    ((argb ushr 24) and 0xFF) >= 128
                }
            }
            assertTrue("Glyph '$ch' must contain visible ink", solidRows.isNotEmpty())
            val inkTopOffset = solidRows.first().toFloat()
            val inkBotOffset = (solidRows.last() + 1).toFloat()

            val quadBot = yAfterAscent + g.yoffset
            val quadTop = quadBot + g.height
            val inkTopY = quadTop - inkTopOffset
            val inkBotY = quadTop - inkBotOffset
            val inkMidY = (inkTopY + inkBotY) * 0.5f

            assertTrue(
                "Cap '$ch' ink mid ($inkMidY) must be within 1.0 atlas px of centerY ($centerY); " +
                    "error=${inkMidY - centerY} (capHeight=${data.capHeight}, ascent=${data.ascent}, yoffset=${g.yoffset})",
                abs(inkMidY - centerY) <= 1.0f,
            )
        }
    }

    @Test
    fun allVisibleGlyphsPreserveFullInkWithOnePixelVerticalFilterPadding() {
        val fntFile = assetFile("fonts/arcade_ui.fnt")
        val pngFile = assetFile("fonts/arcade_ui.png")
        val data = BitmapFont.BitmapFontData(FileHandle(fntFile), false)
        val image = ImageIO.read(pngFile)

        assertEquals(1f, data.padTop, 0.01f)
        assertEquals(1f, data.padBottom, 0.01f)
        assertEquals(0f, data.padLeft, 0.01f)
        assertEquals(0f, data.padRight, 0.01f)

        for (id in 33..126) {
            val ch = id.toChar()
            val g = data.getGlyph(ch)
            assertNotNull("Missing ASCII glyph '$ch' ($id)", g)
            assertTrue("Glyph '$ch' height must be > 2", g.height > 2)
            assertTrue("Glyph '$ch' srcY in bounds", g.srcY >= 0 && g.srcY + g.height <= image.height)

            val topRowMaxAlpha = (0 until g.width).maxOf { rx ->
                (image.getRGB(g.srcX + rx, g.srcY) ushr 24) and 0xFF
            }
            val botRowMaxAlpha = (0 until g.width).maxOf { rx ->
                (image.getRGB(g.srcX + rx, g.srcY + g.height - 1) ushr 24) and 0xFF
            }
            assertEquals("Glyph '$ch' top padding row must be transparent", 0, topRowMaxAlpha)
            assertEquals("Glyph '$ch' bottom padding row must be transparent", 0, botRowMaxAlpha)

            val innerTopMaxAlpha = (0 until g.width).maxOf { rx ->
                (image.getRGB(g.srcX + rx, g.srcY + 1) ushr 24) and 0xFF
            }
            val innerBotMaxAlpha = (0 until g.width).maxOf { rx ->
                (image.getRGB(g.srcX + rx, g.srcY + g.height - 2) ushr 24) and 0xFF
            }
            assertTrue("Glyph '$ch' row inside top pad should have ink", innerTopMaxAlpha > 0)
            assertTrue("Glyph '$ch' row inside bottom pad should have ink", innerBotMaxAlpha > 0)
        }

        val digitAdvances = ('0'..'9').map { data.getGlyph(it).xadvance }.toSet()
        assertEquals("Digits 0-9 must share a uniform xadvance", 1, digitAdvances.size)
    }

    @Test
    fun descendersRemainBelowCapBaselineByExpectedAmount() {
        val fntFile = assetFile("fonts/arcade_ui.fnt")
        val data = BitmapFont.BitmapFontData(FileHandle(fntFile), false)
        val capH = data.getGlyph('H')
        val descG = data.getGlyph('g')
        val descentBelowCap = capH.yoffset - descG.yoffset
        assertTrue(
            "Descender 'g' should extend 6..10 atlas px below 'H' baseline, got $descentBelowCap",
            descentBelowCap in 6..10,
        )
    }
}
