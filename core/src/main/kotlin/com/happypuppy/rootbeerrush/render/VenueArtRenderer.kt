package com.happypuppy.rootbeerrush.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.sim.VenueTheme
import com.happypuppy.rootbeerrush.ui.GameUiPrimitives
import kotlin.math.max
import kotlin.math.sin

/**
 * Renders the unified high-angle 16-bit venue room backdrop, top marquee & stage show,
 * and chunky 1983-Tapper-proportioned 3D perspective bar counters with right-wall kegs
 * and a clear bartender service aisle.
 */
class VenueArtRenderer {
    data class VenuePalette(
        val barTop: Color,
        val barTopRim: Color,
        val barFront: Color,
        val barPlank: Color,
        val barPlinth: Color,
        val barHighlight: Color,
        val railColor: Color,
        val pedestalWood: Color,
        val neonPrimary: Color,
        val neonSecondary: Color,
    )

    private val palettes = mapOf(
        VenueTheme.SALOON to VenuePalette(
            barTop = Color.valueOf("B45309"),
            barTopRim = Color.valueOf("92400E"),
            barFront = Color.valueOf("5C2809"),
            barPlank = Color.valueOf("431C06"),
            barPlinth = Color.valueOf("261105"),
            barHighlight = Color.valueOf("F59E0B"),
            railColor = Color.valueOf("FBBF24"),
            pedestalWood = Color.valueOf("4A2008"),
            neonPrimary = Color.valueOf("F59E0B"),
            neonSecondary = Color.valueOf("22D3EE"),
        ),
        VenueTheme.SPORTS_DINER to VenuePalette(
            barTop = Color.valueOf("2563EB"),
            barTopRim = Color.valueOf("1D4ED8"),
            barFront = Color.valueOf("11234A"),
            barPlank = Color.valueOf("0B1733"),
            barPlinth = Color.valueOf("070F24"),
            barHighlight = Color.valueOf("38BDF8"),
            railColor = Color.valueOf("CBD5E1"),
            pedestalWood = Color.valueOf("1E293B"),
            neonPrimary = Color.valueOf("22D3EE"),
            neonSecondary = Color.valueOf("F59E0B"),
        ),
        VenueTheme.PUNK_CLUB to VenuePalette(
            barTop = Color.valueOf("7E22CE"),
            barTopRim = Color.valueOf("6B21A8"),
            barFront = Color.valueOf("3B0764"),
            barPlank = Color.valueOf("270445"),
            barPlinth = Color.valueOf("17022B"),
            barHighlight = Color.valueOf("F472B6"),
            railColor = Color.valueOf("C084FC"),
            pedestalWood = Color.valueOf("31104F"),
            neonPrimary = Color.valueOf("EC4899"),
            neonSecondary = Color.valueOf("22D3EE"),
        ),
        VenueTheme.SPACE_CANTINA to VenuePalette(
            barTop = Color.valueOf("0D9488"),
            barTopRim = Color.valueOf("0F766E"),
            barFront = Color.valueOf("083344"),
            barPlank = Color.valueOf("05232E"),
            barPlinth = Color.valueOf("03141B"),
            barHighlight = Color.valueOf("34D399"),
            railColor = Color.valueOf("22D3EE"),
            pedestalWood = Color.valueOf("134E4A"),
            neonPrimary = Color.valueOf("34D399"),
            neonSecondary = Color.valueOf("F59E0B"),
        ),
    )

    private val scratchColor = Color()

    fun paletteFor(venue: VenueTheme): VenuePalette = palettes.getValue(venue)

    fun barCounterFrontY(barY: Float, scale: Float): Float = barY - 8f * scale

    fun barCounterBackY(barY: Float, scale: Float): Float = barY + 14f * scale

    fun barFloorY(barY: Float, scale: Float): Float = barY - 29f * scale

    fun drawBackdrop(
        batch: SpriteBatch,
        sprites: TapperSprites,
        venue: VenueTheme,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        darkenTint: Float = 0.92f,
    ) {
        val tex = sprites.backdropFor(venue) ?: return
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        val drawX = leftX + (worldW - drawW) * 0.5f
        val drawY = bottomY + (worldH - drawH) * 0.5f
        batch.setColor(darkenTint, darkenTint, darkenTint, 1f)
        batch.draw(tex, drawX, drawY, drawW, drawH)
        batch.setColor(1f, 1f, 1f, 1f)
    }

    fun drawBackWallHeaderAndShow(
        shapes: ShapeRenderer,
        sim: TapperSimulation,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        animClock: Float,
        reducedMotion: Boolean = false,
    ) {
        val pal = paletteFor(sim.stageConfig.venue)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Subtle darkening strip directly under HUD bar
        shapes.color = COLOR_HUD_STRIP
        shapes.rect(leftX, (bottomY + worldH) - PerspectiveMapper.HUD_HEIGHT - 14f, worldW, 14f)

        // Venue marquee pill on the upper back wall
        shapes.color = COLOR_MARQUEE_BG
        shapes.rect(256f, 446f, 448f, 26f)
        shapes.color = pal.neonPrimary
        shapes.rect(256f, 446f, 448f, 2f)
        shapes.rect(256f, 470f, 448f, 2f)

        // Stage show spotlights & dancers when a tip is active
        if (sim.showTimer > 0f) {
            val beamAlpha = if (reducedMotion) 0.22f else 0.24f + 0.08f * sin(animClock * 10f)
            val sway = if (reducedMotion) 0f else sin(animClock * 5.2f) * 44f
            shapes.color = scratchColor.set(pal.neonPrimary.r, pal.neonPrimary.g, pal.neonPrimary.b, beamAlpha)
            shapes.triangle(415f, 476f, 345f + sway, 412f, 460f + sway, 412f)
            shapes.color = scratchColor.set(pal.neonSecondary.r, pal.neonSecondary.g, pal.neonSecondary.b, beamAlpha)
            shapes.triangle(545f, 476f, 500f - sway, 412f, 615f - sway, 412f)

            for (i in 0..2) {
                val dx = 432f + i * 48f
                val bounce = if (reducedMotion) 0f else kotlin.math.abs(sin(animClock * 8f + i * 1.4f)) * 7f
                shapes.color = if (i == 1) pal.neonSecondary else pal.neonPrimary
                shapes.circle(dx, 440f + bounce, 6.5f, 12)
                shapes.rect(dx - 5.5f, 424f + bounce, 11f, 13f)
            }
        }
        shapes.end()
    }

    fun drawBarPreFloorAndDoorShadow(
        shapes: ShapeRenderer,
        bar: Int,
        sim: TapperSimulation,
    ) {
        val pal = paletteFor(sim.stageConfig.venue)
        val y = PerspectiveMapper.barY(bar)
        val dx = PerspectiveMapper.doorX(bar)
        val kx = PerspectiveMapper.kegX(bar)
        val scale = PerspectiveMapper.scaleFor(bar)
        val floorY = barFloorY(y, scale)
        val wallLeftX = PerspectiveMapper.leftWallFloorX(y)
        val barLeft = dx - 4f
        val aisleEnd = kx + 34f * scale

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // Active bar subtle floor highlight spanning bar + service aisle
        if (sim.bartender.barIndex == bar) {
            shapes.color = scratchColor.set(pal.neonSecondary.r, pal.neonSecondary.g, pal.neonSecondary.b, 0.12f)
            shapes.rect(barLeft - 8f, floorY - 4f * scale, (aisleEnd - barLeft) + 12f, 58f * scale)
        }

        // Door threshold shadow & dark recessed opening anchored flush against left wall
        val doorRecessW = 38f * scale
        val doorRecessH = 62f * scale
        shapes.color = COLOR_DOOR_RECESS
        shapes.rect(wallLeftX - doorRecessW * 0.65f, floorY, doorRecessW, doorRecessH)
        shapes.color = COLOR_DOOR_SHADOW
        shapes.triangle(
            wallLeftX - doorRecessW * 0.65f, floorY,
            dx + 4f, floorY,
            dx + 14f, floorY - 6f * scale,
        )

        shapes.end()
    }

    fun drawBarDoorSprite(
        batch: SpriteBatch,
        sprites: TapperSprites,
        bar: Int,
    ) {
        val doorTex = sprites.saloonDoor ?: return
        val y = PerspectiveMapper.barY(bar)
        val wallLeftX = PerspectiveMapper.leftWallFloorX(y)
        val scale = PerspectiveMapper.scaleFor(bar)
        val floorY = barFloorY(y, scale)
        val h = 68f * scale
        val w = h * (doorTex.width.toFloat() / doorTex.height.toFloat())
        batch.draw(doorTex, wallLeftX - w * 0.66f, floorY, w, h)
    }

    fun drawBarCounter3D(
        shapes: ShapeRenderer,
        bar: Int,
        sim: TapperSimulation,
        animClock: Float,
        reducedMotion: Boolean = false,
    ) {
        val pal = paletteFor(sim.stageConfig.venue)
        val y = PerspectiveMapper.barY(bar)
        val dx = PerspectiveMapper.doorX(bar)
        val tx = PerspectiveMapper.tapX(bar)
        val kx = PerspectiveMapper.kegX(bar)
        val scale = PerspectiveMapper.scaleFor(bar)
        val isBartenderBar = sim.bartender.barIndex == bar

        val frontY = barCounterFrontY(y, scale)
        val backY = barCounterBackY(y, scale)
        val floorY = barFloorY(y, scale)
        val frontH = frontY - floorY

        // Bar counter ends cleanly BEFORE the bartender service aisle
        val frontL = dx - 4f
        val frontR = tx - 10f * scale
        val backL = frontL + 7f * scale
        val backR = frontR - 7f * scale
        val frontW = frontR - frontL

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)

        // 1. Soft floor contact shadow cast beneath the bar
        shapes.color = COLOR_BAR_SHADOW
        shapes.rect(frontL + 2f, floorY - 7f * scale, frontW + 4f, 8f * scale)

        // 2. Chunky vertical wood front fascia + plank grooves + kickplate plinth
        shapes.color = pal.barFront
        shapes.rect(frontL, floorY, frontW, frontH)
        shapes.color = pal.barPlank
        var px = frontL + 38f * scale
        while (px < frontR - 14f) {
            shapes.rect(px, floorY, 2.4f * scale, frontH)
            px += 48f * scale
        }
        shapes.color = pal.barPlinth
        shapes.rect(frontL, floorY, frontW, 5f * scale)

        // 3. Brass foot rail with specular shine
        val railY = floorY + 7f * scale
        shapes.color = pal.railColor
        shapes.rect(frontL + 6f, railY, frontW - 12f, 2.8f * scale)
        shapes.color = COLOR_RAIL_SHINE
        shapes.rect(frontL + 8f, railY + 1.8f * scale, frontW - 16f, 1f * scale)

        // 4. Wide 3D high-angle perspective countertop trapezoid
        shapes.color = pal.barTop
        shapes.triangle(frontL, frontY, backL, backY, backR, backY)
        shapes.triangle(frontL, frontY, backR, backY, frontR, frontY)

        // End cap bevel on right edge of bar facing the bartender service aisle
        shapes.color = pal.barTopRim
        shapes.triangle(frontR, floorY, frontR, frontY, backR, backY)
        shapes.triangle(frontR, floorY, backR, backY, backR, floorY + 8f * scale)

        // Glossy mid-surface sheen & rear trim lip
        val midY = (frontY + backY) * 0.5f
        val midL = (frontL + backL) * 0.5f + 4f
        val midR = (frontR + backR) * 0.5f - 4f
        shapes.color = COLOR_COUNTER_SHEEN
        shapes.rect(midL, midY - 1.5f * scale, midR - midL, 3f * scale)

        // Rear subtle rim & crisp front beveled lip
        shapes.color = pal.barTopRim
        shapes.rect(backL, backY - 2.5f * scale, backR - backL, 2.5f * scale)
        shapes.color = pal.barHighlight
        shapes.rect(frontL, frontY - 2.5f * scale, frontW, 3f * scale)

        // 5. Right-wall Keg Pedestal / Stand anchored against angled right wall
        val pedX = kx - 12f * scale
        val pedW = 44f * scale
        val pedTopY = frontY - 2f * scale
        val pedH = (pedTopY - floorY).coerceAtLeast(10f * scale)
        shapes.color = COLOR_PEDESTAL_SHADOW
        shapes.rect(pedX + 2f, floorY - 6f * scale, pedW, 6f * scale)
        shapes.color = pal.pedestalWood
        shapes.rect(pedX, floorY, pedW, pedH)
        shapes.color = pal.barHighlight
        shapes.rect(pedX - 2f, pedTopY - 2f * scale, pedW + 4f, 3f * scale)

        // 6. Tap station pulsing target halo around right-wall keg
        val kegCenterX = kx + 10f * scale
        val kegCenterY = frontY + 18f * scale
        val pulse = if (reducedMotion) 0.24f else 0.20f + 0.10f * sin(animClock * 4.5f + bar)
        shapes.color = if (isBartenderBar) {
            scratchColor.set(pal.neonSecondary.r, pal.neonSecondary.g, pal.neonSecondary.b, 0.36f)
        } else {
            scratchColor.set(pal.neonPrimary.r, pal.neonPrimary.g, pal.neonPrimary.b, pulse)
        }
        shapes.circle(kegCenterX, kegCenterY, 28f * scale, 22)

        shapes.end()
    }

    fun drawBarKegSprite(
        batch: SpriteBatch,
        sprites: TapperSprites,
        bar: Int,
    ) {
        val kegTex = sprites.kegTap ?: return
        val y = PerspectiveMapper.barY(bar)
        val kx = PerspectiveMapper.kegX(bar)
        val scale = PerspectiveMapper.scaleFor(bar)
        val pedTopY = barCounterFrontY(y, scale) - 2f * scale
        val h = 62f * scale
        val w = h * (kegTex.width.toFloat() / kegTex.height.toFloat())
        batch.draw(kegTex, kx - w * 0.28f, pedTopY, w, h)
    }

    companion object {
        private val COLOR_HUD_STRIP = Color(0f, 0f, 0f, 0.28f)
        private val COLOR_MARQUEE_BG = Color(0.05f, 0.07f, 0.14f, 0.86f)
        private val COLOR_DOOR_RECESS = Color(0.02f, 0.02f, 0.04f, 0.76f)
        private val COLOR_DOOR_SHADOW = Color(0f, 0f, 0f, 0.45f)
        private val COLOR_BAR_SHADOW = Color(0f, 0f, 0f, 0.52f)
        private val COLOR_RAIL_SHINE = Color(1f, 1f, 1f, 0.35f)
        private val COLOR_COUNTER_SHEEN = Color(1f, 1f, 1f, 0.14f)
        private val COLOR_PEDESTAL_SHADOW = Color(0f, 0f, 0f, 0.48f)
    }
}
