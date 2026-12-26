package com.happypuppy.rootbeerrush.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Vector2
import com.happypuppy.rootbeerrush.sim.BonusPhase
import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.LifeLossReason
import com.happypuppy.rootbeerrush.sim.MugEntity
import com.happypuppy.rootbeerrush.sim.MugType
import com.happypuppy.rootbeerrush.sim.PatronEntity
import com.happypuppy.rootbeerrush.sim.PatronState
import com.happypuppy.rootbeerrush.sim.TapperEvent
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.sim.TipEntity
import com.happypuppy.rootbeerrush.sim.VenueTheme
import com.happypuppy.rootbeerrush.ui.GameUiPalette
import com.happypuppy.rootbeerrush.ui.GameUiPrimitives
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Renders the 16-bit arcade sprites, high-angle venue rooms, and row-by-row
 * back-to-front 3D bar counters (patrons stand behind each bar while mugs slide on top).
 */
class TapperRenderer(
    private val sprites: TapperSprites,
) {
    private class Particle {
        var active = false
        var x = 0f
        var y = 0f
        var vx = 0f
        var vy = 0f
        var life = 0f
        var maxLife = 0.5f
        var size = 3f
        val color = Color(Color.WHITE)
    }

    private class FloatingPopup {
        var active = false
        var x = 0f
        var y = 0f
        var life = 0f
        var maxLife = 0.8f
        var text = ""
        val color = Color(Color.WHITE)
    }

    private val venueArt = VenueArtRenderer()
    private val particles = Array(96) { Particle() }
    private val popups = Array(24) { FloatingPopup() }
    private val scratchPos = Vector2()
    private val scratchColor = Color()
    private val vfxRng = Random(1337)
    private var animClock = 0f
    private var cachedVenue: VenueTheme? = null
    private var cachedWaveInVenue: Int = -1
    private var cachedVenueLabel: String = ""

    fun updateVfx(dt: Float, reducedMotion: Boolean) {
        animClock += dt
        for (p in particles) {
            if (!p.active) continue
            p.life -= dt
            if (p.life <= 0f) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= 260f * dt
        }
        for (pop in popups) {
            if (!pop.active) continue
            pop.life -= dt
            if (pop.life <= 0f) {
                pop.active = false
                continue
            }
            if (!reducedMotion) {
                pop.y += 28f * dt
            }
        }
    }

    fun emitFromEvents(events: List<TapperEvent>, reducedMotion: Boolean) {
        for (ev in events) {
            when (ev) {
                is TapperEvent.PatronHit -> {
                    PerspectiveMapper.laneToWorld(ev.barIndex, ev.x, scratchPos)
                    spawnPopup(scratchPos.x, scratchPos.y + 44f, "+${ev.points}", GameUiPalette.ACCENT_WARN)
                }
                is TapperEvent.PatronExited -> {
                    PerspectiveMapper.laneToWorld(ev.barIndex, 0.04f, scratchPos)
                    spawnPopup(scratchPos.x + 12f, scratchPos.y + 42f, "+${ev.points}", GameUiPalette.ACCENT_SUCCESS)
                }
                is TapperEvent.EmptyMugCaught -> {
                    PerspectiveMapper.laneToWorld(ev.barIndex, ev.x, scratchPos)
                    if (!reducedMotion) {
                        spawnBurst(scratchPos.x, scratchPos.y + 14f, 7, GameUiPalette.ACCENT_PRIMARY)
                    }
                    spawnPopup(scratchPos.x, scratchPos.y + 34f, "+${ev.points}", GameUiPalette.ACCENT_PRIMARY)
                }
                is TapperEvent.TipCollected -> {
                    PerspectiveMapper.laneToWorld(ev.barIndex, ev.x, scratchPos)
                    if (!reducedMotion) {
                        spawnBurst(scratchPos.x, scratchPos.y + 18f, 14, GameUiPalette.ACCENT_SUCCESS)
                    }
                    spawnPopup(scratchPos.x, scratchPos.y + 40f, "+${ev.points}", GameUiPalette.ACCENT_SUCCESS)
                }
                is TapperEvent.MugShattered -> {
                    PerspectiveMapper.laneToWorld(ev.barIndex, ev.x, scratchPos)
                    if (!reducedMotion) {
                        spawnBurst(scratchPos.x, scratchPos.y - 4f, 16, COLOR_GLASS)
                        spawnBurst(scratchPos.x, scratchPos.y - 4f, 10, COLOR_FOAM)
                    }
                }
                is TapperEvent.BonusResult -> {
                    val cx = PerspectiveMapper.bonusCanCenterX(ev.slotIndex.toFloat())
                    val cy = PerspectiveMapper.bonusCanCenterY(0f) + 36f
                    if (ev.won) {
                        if (!reducedMotion) spawnBurst(cx, cy, 24, GameUiPalette.ACCENT_WARN)
                        spawnPopup(cx, cy + 32f, "+${ev.points}", GameUiPalette.ACCENT_SUCCESS)
                    } else {
                        if (!reducedMotion) spawnBurst(cx, cy, 24, COLOR_FOAM)
                        spawnPopup(cx, cy + 32f, "FIZZ!", GameUiPalette.ACCENT_DANGER)
                    }
                }
                else -> Unit
            }
        }
    }

    fun render(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        sim: TapperSimulation,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean = false,
    ) {
        if (sim.phase == GamePhase.BONUS_ROUND) {
            renderBonusRound(shapes, batch, font, layout, sim, leftX, bottomY, worldW, worldH, reducedMotion)
            return
        }

        // 1. Unified high-angle venue room backdrop
        batch.begin()
        venueArt.drawBackdrop(batch, sprites, sim.stageConfig.venue, leftX, bottomY, worldW, worldH)
        batch.end()

        // 2. Back wall marquee frame & stage show spotlights
        venueArt.drawBackWallHeaderAndShow(shapes, sim, leftX, bottomY, worldW, worldH, animClock, reducedMotion)

        // 3. Row-by-row back-to-front 3D painter pass (Bar 0 -> Bar 3)
        val bartenderRow = if (sim.phase == GamePhase.LIFE_LOST) sim.lifeLossBar else sim.bartender.barIndex
        val bartenderInAisle = (bartenderRow >= 0 && sim.bartender.x >= 0.92f &&
            !(sim.phase == GamePhase.LIFE_LOST && sim.lifeLossReason == LifeLossReason.PATRON_REACHED_TAP))
        for (bar in 0 until TapperSimulation.BAR_COUNT) {
            // 3a. Floor highlight + recessed doorway shadow
            venueArt.drawBarPreFloorAndDoorShadow(shapes, bar, sim)

            // 3b. Entities standing BEHIND the bar counter: door, advancing patrons, mid-bar bartender
            batch.begin()
            venueArt.drawBarDoorSprite(batch, sprites, bar)
            for (p in sim.patrons) {
                if (p.barIndex == bar) {
                    drawPatronSprite(batch, p, sim.stageConfig.venue, reducedMotion)
                }
            }
            if (bartenderRow == bar && !bartenderInAisle) {
                drawBartenderSprite(batch, sim, inServiceAisle = false, reducedMotion = reducedMotion)
            }
            batch.end()

            // 3c. The 3D Bar Counter itself (wide countertop + front fascia + keg stand)
            venueArt.drawBarCounter3D(shapes, bar, sim, animClock, reducedMotion)

            // 3d. Items riding ON TOP of the bar + bartender standing in right service aisle + keg
            batch.begin()
            venueArt.drawBarKegSprite(batch, sprites, bar)
            if (bartenderRow == bar && bartenderInAisle) {
                drawBartenderSprite(batch, sim, inServiceAisle = true, reducedMotion = reducedMotion)
            }
            for (tip in sim.tips) {
                if (tip.barIndex == bar) {
                    drawTipSprite(batch, tip, reducedMotion)
                }
            }
            for (mug in sim.mugs) {
                if (mug.barIndex == bar) {
                    drawMugSprite(batch, mug)
                }
            }
            for (p in sim.patrons) {
                if (p.barIndex == bar &&
                    (p.state == PatronState.PUSHED_BACK ||
                        p.state == PatronState.DRINKING ||
                        p.state == PatronState.EXITED)
                ) {
                    drawPatronHeldMug(batch, p, reducedMotion)
                }
            }
            batch.end()

            // 3e. Per-bar vector accents (pour stream, pour progress meter, music notes, mug streaks)
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            if (bartenderRow == bar) {
                drawBartenderPourOverlay(shapes, sim)
            }
            drawPatronStateAccentsForBar(shapes, sim, bar, reducedMotion)
            drawMugStreaksForBar(shapes, sim, bar)
            shapes.end()
        }

        // 4. Pooled particles
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawParticles(shapes)
        shapes.end()

        // 5. Venue marquee text, stage show notice, popups, life-loss banner
        batch.begin()
        val venue = sim.stageConfig.venue
        val wave = sim.stageConfig.waveInVenue
        if (venue != cachedVenue || wave != cachedWaveInVenue) {
            cachedVenue = venue
            cachedWaveInVenue = wave
            cachedVenueLabel = "${venue.displayName} - WAVE $wave"
        }
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = layout,
            text = cachedVenueLabel,
            centerX = PerspectiveMapper.WORLD_W * 0.5f,
            centerY = 459f,
            scale = 0.44f,
            color = GameUiPalette.TEXT_PRIMARY,
        )

        if (sim.showTimer > 0f) {
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = layout,
                text = "STAGE SHOW! PATRONS DISTRACTED",
                centerX = PerspectiveMapper.WORLD_W * 0.5f,
                centerY = 431f,
                scale = 0.40f,
                color = GameUiPalette.ACCENT_SUCCESS,
            )
        }

        for (pop in popups) {
            if (!pop.active) continue
            val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            scratchColor.set(pop.color).apply { a = alpha }
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = layout,
                text = pop.text,
                centerX = pop.x,
                centerY = pop.y,
                scale = 0.48f,
                color = scratchColor,
            )
        }

        if (sim.phase == GamePhase.LIFE_LOST) {
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = layout,
                text = sim.lifeLossReason.message,
                centerX = PerspectiveMapper.WORLD_W * 0.5f,
                centerY = 262f,
                scale = 0.72f,
                color = GameUiPalette.ACCENT_DANGER,
            )
        }
        batch.end()
    }

    private fun drawPatronSprite(batch: SpriteBatch, p: PatronEntity, venue: VenueTheme, reducedMotion: Boolean) {
        val tex = sprites.patronFor(venue) ?: return
        PerspectiveMapper.laneToWorld(p.barIndex, p.x, scratchPos)
        val scale = PerspectiveMapper.scaleFor(p.barIndex)
        val bob = if (reducedMotion) {
            0f
        } else {
            when (p.state) {
                PatronState.ADVANCING -> abs(sin(p.stridePhase)) * 3.5f * scale
                PatronState.DISTRACTED -> abs(sin(animClock * 7f + p.id)) * 4.5f * scale
                else -> 0f
            }
        }
        val tilt = if (reducedMotion) {
            0f
        } else {
            when (p.state) {
                PatronState.ADVANCING -> -3.5f * sin(p.stridePhase)
                PatronState.PUSHED_BACK -> 10f
                PatronState.DRINKING -> 8f
                PatronState.DISTRACTED -> 5f * sin(animClock * 8f + p.id)
                PatronState.EXITED -> {
                    val alpha = (p.stateTimer / TapperSimulation.EXIT_FADE_DURATION).coerceIn(0f, 1f)
                    6f * alpha
                }
            }
        }
        val h = 60f * scale
        val w = h * (tex.width.toFloat() / tex.height.toFloat())
        val backY = venueArt.barCounterBackY(scratchPos.y, scale)
        val drawX = scratchPos.x - w * 0.5f
        val drawY = backY - 8f * scale + bob

        if (p.state == PatronState.EXITED) {
            val alpha = (p.stateTimer / TapperSimulation.EXIT_FADE_DURATION).coerceIn(0f, 1f)
            batch.setColor(1f, 1f, 1f, alpha)
            drawScaledRotated(batch, tex, drawX, drawY, w, h, tilt)
            batch.setColor(1f, 1f, 1f, 1f)
        } else {
            drawScaledRotated(batch, tex, drawX, drawY, w, h, tilt)
        }
    }

    private fun drawPatronHeldMug(batch: SpriteBatch, p: PatronEntity, reducedMotion: Boolean) {
        val mugTex = sprites.mugFull ?: return
        PerspectiveMapper.laneToWorld(p.barIndex, p.x, scratchPos)
        val scale = PerspectiveMapper.scaleFor(p.barIndex)
        val backY = venueArt.barCounterBackY(scratchPos.y, scale)
        val mh = 22f * scale
        val mw = mh * (mugTex.width.toFloat() / mugTex.height.toFloat())
        when (p.state) {
            PatronState.PUSHED_BACK -> {
                drawScaledRotated(batch, mugTex, scratchPos.x + 12f * scale, scratchPos.y + 2f * scale, mw, mh, -4f)
            }
            PatronState.DRINKING -> {
                val gulpBob = if (reducedMotion) 0f else sin(animClock * 10f + p.id) * 1.8f * scale
                drawScaledRotated(batch, mugTex, scratchPos.x + 10f * scale, backY + 10f * scale + gulpBob, mw, mh, -14f)
            }
            PatronState.EXITED -> {
                val alpha = (p.stateTimer / TapperSimulation.EXIT_FADE_DURATION).coerceIn(0f, 1f)
                batch.setColor(1f, 1f, 1f, alpha)
                drawScaledRotated(batch, mugTex, scratchPos.x + 12f * scale, scratchPos.y + 2f * scale, mw, mh, -4f)
                batch.setColor(1f, 1f, 1f, 1f)
            }
            else -> Unit
        }
    }

    private fun drawTipSprite(batch: SpriteBatch, tip: TipEntity, reducedMotion: Boolean) {
        val tex = sprites.tipCash ?: return
        PerspectiveMapper.laneToWorld(tip.barIndex, tip.x, scratchPos)
        val scale = PerspectiveMapper.scaleFor(tip.barIndex)
        val pulse = if (reducedMotion) 1f else 1f + 0.10f * sin(animClock * 7f)
        val h = 25f * scale * pulse
        val w = h * (tex.width.toFloat() / tex.height.toFloat())
        val bob = if (reducedMotion) 0f else sin(animClock * 5f + tip.id) * 2.0f * scale
        val counterMidY = scratchPos.y + 1f * scale
        batch.draw(tex, scratchPos.x - w * 0.5f, counterMidY + bob, w, h)
    }

    private fun drawMugSprite(batch: SpriteBatch, mug: MugEntity) {
        val tex = if (mug.type == MugType.FULL) sprites.mugFull else sprites.mugEmpty
        if (tex == null) return
        PerspectiveMapper.laneToWorld(mug.barIndex, mug.x, scratchPos)
        val scale = PerspectiveMapper.scaleFor(mug.barIndex)
        val h = 25f * scale
        val w = h * (tex.width.toFloat() / tex.height.toFloat())
        val counterMidY = scratchPos.y - 1f * scale
        batch.draw(tex, scratchPos.x - w * 0.5f, counterMidY, w, h)
    }

    private fun drawBartenderSprite(
        batch: SpriteBatch,
        sim: TapperSimulation,
        inServiceAisle: Boolean,
        reducedMotion: Boolean,
    ) {
        val b = sim.bartender
        val isTossed = sim.phase == GamePhase.LIFE_LOST && sim.lifeLossReason == LifeLossReason.PATRON_REACHED_TAP
        val bX = if (isTossed) {
            val p = (1f - sim.phaseTimer / TapperSimulation.LIFE_LOST_DELAY_SEC).coerceIn(0f, 1f)
            1.0f - p * 0.92f
        } else {
            b.x
        }
        val barIdx = if (sim.phase == GamePhase.LIFE_LOST) sim.lifeLossBar else b.barIndex
        PerspectiveMapper.laneToWorld(barIdx, bX, scratchPos)
        val scale = PerspectiveMapper.scaleFor(barIdx)

        val tex = if (b.isPouring) (sprites.bartenderPour ?: sprites.bartenderIdle) else sprites.bartenderIdle
        if (tex == null) return

        val h = if (inServiceAisle) 72f * scale else 64f * scale
        val w = h * (tex.width.toFloat() / tex.height.toFloat())
        val runBob = if (!reducedMotion && (abs(b.moveDirX) > 0.05f || b.targetLaneX != null)) {
            abs(sin(b.animTime * 14f)) * 3.5f * scale
        } else {
            0f
        }
        val rot = if (isTossed && !reducedMotion) {
            (1f - sim.phaseTimer / TapperSimulation.LIFE_LOST_DELAY_SEC) * 540f
        } else {
            0f
        }
        val drawY = if (inServiceAisle) {
            venueArt.barFloorY(scratchPos.y, scale) + 4f * scale
        } else {
            venueArt.barCounterBackY(scratchPos.y, scale) - 9f * scale + runBob
        }
        val drawX = if (inServiceAisle) {
            PerspectiveMapper.tapX(barIdx) + 4f * scale - w * 0.35f
        } else {
            scratchPos.x - w * 0.42f
        }

        if (b.flashTimer > 0f) {
            batch.setColor(0.55f, 1f, 1f, 1f)
        }
        drawScaledRotated(batch, tex, drawX, drawY, w, h, rot)
        if (b.flashTimer > 0f) {
            batch.setColor(1f, 1f, 1f, 1f)
        }
    }

    private fun drawScaledRotated(
        batch: SpriteBatch,
        tex: Texture,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        deg: Float,
    ) {
        batch.draw(
            tex,
            x, y,
            w * 0.5f, h * 0.5f,
            w, h,
            1f, 1f,
            deg,
            0, 0,
            tex.width, tex.height,
            false, false,
        )
    }

    private fun drawBartenderPourOverlay(shapes: ShapeRenderer, sim: TapperSimulation) {
        val b = sim.bartender
        if (!b.isPouring) return
        PerspectiveMapper.laneToWorld(b.barIndex, b.x, scratchPos)
        val scale = PerspectiveMapper.scaleFor(b.barIndex)
        val x = scratchPos.x
        val y = scratchPos.y + 8f * scale

        // Foamy root beer pour stream from right-wall tap spout
        val spoutX = PerspectiveMapper.kegX(b.barIndex) - 10f * scale
        shapes.color = COLOR_ROOT_BEER
        shapes.rect(spoutX - 2f * scale, y + 2f * scale, 4f * scale, 18f * scale)
        shapes.color = COLOR_FOAM
        shapes.circle(spoutX, y + 2f * scale, 4.5f * scale, 10)

        // Pour progress gauge above bartender
        val barW = 40f * scale
        val fillW = barW * b.pourProgress.coerceIn(0f, 1f)
        shapes.color = GameUiPalette.SURFACE_CARD
        shapes.rect(x - barW * 0.5f, y + 66f * scale, barW, 8f * scale)
        shapes.color = if (b.pourProgress >= 0.95f) GameUiPalette.ACCENT_SUCCESS else GameUiPalette.ACCENT_WARN
        shapes.rect(x - barW * 0.5f + 1.5f, y + 67.5f * scale, (fillW - 3f).coerceAtLeast(0f), 5f * scale)
    }

    private fun drawPatronStateAccentsForBar(
        shapes: ShapeRenderer,
        sim: TapperSimulation,
        bar: Int,
        reducedMotion: Boolean,
    ) {
        for (p in sim.patrons) {
            if (p.barIndex != bar || p.state != PatronState.DISTRACTED) continue
            PerspectiveMapper.laneToWorld(p.barIndex, p.x, scratchPos)
            val scale = PerspectiveMapper.scaleFor(p.barIndex)
            val noteBob = if (reducedMotion) 0f else sin(animClock * 6f + p.id) * 4f
            val nx = scratchPos.x
            val ny = venueArt.barCounterBackY(scratchPos.y, scale) + 56f * scale + noteBob
            shapes.color = GameUiPalette.ACCENT_SUCCESS
            shapes.circle(nx - 3f * scale, ny, 3.2f * scale, 8)
            shapes.rect(nx - 1f * scale, ny, 2.2f * scale, 10f * scale)
            shapes.rect(nx - 1f * scale, ny + 8f * scale, 6.5f * scale, 2.8f * scale)
        }
    }

    private fun drawMugStreaksForBar(shapes: ShapeRenderer, sim: TapperSimulation, bar: Int) {
        for (mug in sim.mugs) {
            if (mug.barIndex != bar) continue
            PerspectiveMapper.laneToWorld(mug.barIndex, mug.x, scratchPos)
            val scale = PerspectiveMapper.scaleFor(mug.barIndex)
            val dir = if (mug.type == MugType.FULL) 1f else -1f
            shapes.color = if (mug.type == MugType.FULL) {
                COLOR_FULL_MUG_STREAK
            } else {
                COLOR_EMPTY_MUG_STREAK
            }
            shapes.rect(scratchPos.x + dir * 10f * scale, scratchPos.y + 12f * scale, 11f * scale * dir, 2.2f * scale)
            shapes.rect(scratchPos.x + dir * 12f * scale, scratchPos.y + 7f * scale, 7f * scale * dir, 2f * scale)
        }
    }

    private fun renderBonusRound(
        shapes: ShapeRenderer,
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        sim: TapperSimulation,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean,
    ) {
        val br = sim.bonusRound

        // 1. Darkened venue backdrop
        batch.begin()
        venueArt.drawBackdrop(batch, sprites, sim.stageConfig.venue, leftX, bottomY, worldW, worldH, darkenTint = 0.45f)
        batch.end()

        // 2. Spotlight & wooden bonus counter
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = COLOR_BONUS_SPOTLIGHT
        shapes.triangle(PerspectiveMapper.WORLD_W * 0.5f, 480f, 90f, 175f, 870f, 175f)

        shapes.color = COLOR_BONUS_COUNTER_FRONT
        shapes.rect(86f, 112f, 788f, 80f)
        shapes.color = COLOR_BONUS_COUNTER_TOP
        shapes.rect(86f, 192f, 788f, 24f)
        shapes.color = COLOR_BONUS_COUNTER_RIM
        shapes.rect(86f, 212f, 788f, 4f)

        // Selection / glint halo behind cans
        for (can in br.cans) {
            val cx = PerspectiveMapper.bonusCanCenterX(can.visualX)
            val cy = PerspectiveMapper.bonusCanCenterY(can.visualY)
            if (br.phase == BonusPhase.PICKING) {
                shapes.color = COLOR_BONUS_PICK_HALO
                shapes.circle(cx, cy + 44f, 44f, 20)
            } else if (br.phase == BonusPhase.SHAKING && can.isUnshaken) {
                shapes.color = COLOR_BONUS_UNSHAKEN_HALO
                shapes.circle(cx, cy + 44f, 46f, 20)
            } else if (br.phase == BonusPhase.SHAKING && reducedMotion && !can.isUnshaken) {
                // Static indicator badge on shaken cans when high-frequency shake is suppressed
                shapes.color = COLOR_BONUS_SHAKEN_BADGE
                shapes.circle(cx, cy + 78f, 10f, 16)
            }
        }
        shapes.end()

        // 3. Draw 6 crisp soda can sprites
        val canTex = sprites.sodaCan
        batch.begin()
        for (can in br.cans) {
            val cx = PerspectiveMapper.bonusCanCenterX(can.visualX)
            val shakeOffset = if (!reducedMotion && br.phase == BonusPhase.SHAKING && !can.isUnshaken) {
                sin(can.shakePhase) * 10f
            } else {
                0f
            }
            val cy = PerspectiveMapper.bonusCanCenterY(can.visualY) + abs(shakeOffset) * 0.45f - 32f
            val isPicked = (br.phase == BonusPhase.REVEAL && br.pickedSlot == can.slotIndex)
            if (isPicked) {
                if (can.isUnshaken) batch.setColor(0.55f, 1f, 0.72f, 1f)
                else batch.setColor(1f, 0.55f, 0.62f, 1f)
            }
            if (canTex != null) {
                val h = 92f
                val w = h * (canTex.width.toFloat() / canTex.height.toFloat())
                val rot = if (!reducedMotion && br.phase == BonusPhase.SHAKING && !can.isUnshaken) {
                    sin(can.shakePhase) * 8f
                } else {
                    0f
                }
                drawScaledRotated(batch, canTex, cx - w * 0.5f + shakeOffset, cy, w, h, rot)
            }
            batch.setColor(1f, 1f, 1f, 1f)
        }
        batch.end()

        // 4. Particles on reveal
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawParticles(shapes)
        shapes.end()

        // 5. Bonus prompt & popups
        batch.begin()
        val prompt = when (br.phase) {
            BonusPhase.INTRO -> "ROOT BEER BONUS ROUND!"
            BonusPhase.SHAKING -> "WATCH THE UNSHAKEN CAN!"
            BonusPhase.SHUFFLING -> "KEEP YOUR EYES ON IT..."
            BonusPhase.PICKING -> "TAP THE UNSHAKEN CAN! (+3,000)"
            BonusPhase.REVEAL -> if (br.won) "CLEAN POUR! +3,000 PTS!" else "FIZZ EXPLOSION! TRY NEXT TIME!"
        }
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = font,
            layout = layout,
            text = prompt,
            centerX = PerspectiveMapper.WORLD_W * 0.5f,
            centerY = 432f,
            scale = 0.72f,
            color = if (br.phase == BonusPhase.REVEAL && br.won) {
                GameUiPalette.ACCENT_SUCCESS
            } else {
                GameUiPalette.ACCENT_WARN
            },
        )

        for (can in br.cans) {
            val cx = PerspectiveMapper.bonusCanCenterX(can.visualX)
            val cy = PerspectiveMapper.bonusCanCenterY(can.visualY)
            val slotLabel = CAN_SLOT_LABELS.getOrElse(can.slotIndex) { "" }
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = layout,
                text = slotLabel,
                centerX = cx,
                centerY = cy - 48f,
                scale = 0.44f,
                color = GameUiPalette.TEXT_PRIMARY,
            )
        }

        for (pop in popups) {
            if (!pop.active) continue
            val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
            scratchColor.set(pop.color).apply { a = alpha }
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = layout,
                text = pop.text,
                centerX = pop.x,
                centerY = pop.y,
                scale = 0.54f,
                color = scratchColor,
            )
        }
        batch.end()
    }

    private fun drawParticles(shapes: ShapeRenderer) {
        for (p in particles) {
            if (!p.active) continue
            val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
            scratchColor.set(p.color).apply { a = alpha }
            shapes.color = scratchColor
            shapes.circle(p.x, p.y, p.size, 8)
        }
    }

    private fun spawnBurst(x: Float, y: Float, count: Int, color: Color) {
        var spawned = 0
        for (p in particles) {
            if (p.active) continue
            val angle = vfxRng.nextFloat() * 6.283f
            val speed = 65f + vfxRng.nextFloat() * 165f
            p.active = true
            p.x = x
            p.y = y
            p.vx = cos(angle) * speed
            p.vy = sin(angle) * speed + 70f
            p.maxLife = 0.35f + vfxRng.nextFloat() * 0.30f
            p.life = p.maxLife
            p.size = 2.5f + vfxRng.nextFloat() * 2.5f
            p.color.set(color)
            spawned++
            if (spawned >= count) break
        }
    }

    private fun spawnPopup(x: Float, y: Float, text: String, color: Color) {
        for (pop in popups) {
            if (pop.active) continue
            pop.active = true
            pop.x = x
            pop.y = y
            pop.maxLife = 0.85f
            pop.life = pop.maxLife
            pop.text = text
            pop.color.set(color)
            return
        }
    }

    companion object {
        private val COLOR_ROOT_BEER = Color.valueOf("D97706")
        private val COLOR_FOAM = Color.valueOf("F8FAFC")
        private val COLOR_GLASS = Color.valueOf("7DD3FC")
        private val COLOR_FULL_MUG_STREAK = Color(1f, 0.92f, 0.65f, 0.55f)
        private val COLOR_EMPTY_MUG_STREAK = Color(0.35f, 0.88f, 0.98f, 0.55f)
        private val COLOR_BONUS_SPOTLIGHT = Color(0.96f, 0.62f, 0.04f, 0.14f)
        private val COLOR_BONUS_COUNTER_FRONT = Color.valueOf("4A2006")
        private val COLOR_BONUS_COUNTER_TOP = Color.valueOf("92400E")
        private val COLOR_BONUS_COUNTER_RIM = Color.valueOf("F59E0B")
        private val COLOR_BONUS_PICK_HALO = Color(0.13f, 0.83f, 0.93f, 0.22f)
        private val COLOR_BONUS_UNSHAKEN_HALO = Color(0.20f, 0.83f, 0.60f, 0.36f)
        private val COLOR_BONUS_SHAKEN_BADGE = Color(0.98f, 0.44f, 0.52f, 0.85f)
        private val CAN_SLOT_LABELS = arrayOf("1", "2", "3", "4", "5", "6")
    }
}
