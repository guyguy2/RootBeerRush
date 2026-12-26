package com.happypuppy.rootbeerrush.ui

import com.happypuppy.rootbeerrush.sim.ControlMode
import com.happypuppy.rootbeerrush.sim.TapperSimulation
import com.happypuppy.rootbeerrush.sim.VenueTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards Ticket #266 typography and layout invariants using real `arcade_ui.fnt` glyph advances:
 * - Every scale token meets target sp ranges and stays `<= 1.00f` (strict atlas downsampling).
 * - Every interactive control across HUD and modals meets the `>= 48` virtual-unit touch target floor.
 * - Every text label fits its container with padding, zero overlap, and card containment inside 960x540.
 */
class UiTypographyAndLayoutTest {

    private class FontMetrics(val advances: Map<Char, Int>, val fixedDigitAdvance: Int)

    private val metrics: FontMetrics by lazy { loadFontMetrics() }
    private val worldBounds = UiRect(0f, 0f, UiTypography.WORLD_W, UiTypography.WORLD_H)

    private fun resolveRepoFile(relPath: String): File {
        val candidates = listOf(File(relPath), File("../$relPath"))
        return candidates.firstOrNull { it.exists() }
            ?: error("$relPath not found from ${File(".").absolutePath}")
    }

    private fun loadFontMetrics(): FontMetrics {
        val fnt = resolveRepoFile("app/src/main/assets/fonts/arcade_ui.fnt")
        val advances = HashMap<Char, Int>()
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            val adv = fields["xadvance"]?.toIntOrNull() ?: return@forEach
            advances[id.toChar()] = adv
        }
        val fixedDigit = ('0'..'9').maxOf { advances[it] ?: 0 }
        return FontMetrics(advances, fixedDigit)
    }

    /** Exact GlyphLayout width in world units: advances plus first/last glyph overhang (+4 atlas px). */
    private fun textWidth(text: String, scale: Float): Float {
        val px = text.sumOf { ch ->
            if (ch.isDigit()) metrics.fixedDigitAdvance
            else metrics.advances[ch] ?: error("Glyph '$ch' missing from arcade_ui.fnt")
        } + 4
        return px * scale
    }

    private fun capHeight(scale: Float): Float = UiTypography.ARCADE_FONT_CAP_HEIGHT * scale

    private fun descentHeight(scale: Float): Float = UiTypography.ARCADE_FONT_DESCENT * scale

    private fun centeredBox(text: String, centerX: Float, centerY: Float, scale: Float): UiRect {
        val w = textWidth(text, scale)
        val capH = capHeight(scale)
        val descH = descentHeight(scale)
        return UiRect(centerX - w * 0.5f, centerY - capH * 0.5f - descH, w, capH + descH)
    }

    private fun leftBox(text: String, leftX: Float, centerY: Float, scale: Float): UiRect {
        val capH = capHeight(scale)
        val descH = descentHeight(scale)
        return UiRect(leftX, centerY - capH * 0.5f - descH, textWidth(text, scale), capH + descH)
    }

    private fun rightBox(text: String, rightX: Float, centerY: Float, scale: Float): UiRect {
        val w = textWidth(text, scale)
        val capH = capHeight(scale)
        val descH = descentHeight(scale)
        return UiRect(rightX - w, centerY - capH * 0.5f - descH, w, capH + descH)
    }

    private fun centeredIconAndTextBox(text: String, centerX: Float, centerY: Float, scale: Float): UiRect {
        val w = UiTypography.BUTTON_ICON_W + UiTypography.BUTTON_ICON_GAP + textWidth(text, scale)
        val capH = capHeight(scale)
        val descH = descentHeight(scale)
        return UiRect(centerX - w * 0.5f, centerY - capH * 0.5f - descH, w, capH + descH)
    }

    private fun overlaps(a: UiRect, b: UiRect): Boolean =
        a.x < b.right && a.right > b.x && a.y < b.top && a.top > b.y

    private fun inside(inner: UiRect, outer: UiRect, padX: Float = 0f, padY: Float = 0f): Boolean =
        inner.x >= outer.x + padX &&
            inner.y >= outer.y + padY &&
            inner.right <= outer.right - padX &&
            inner.top <= outer.top - padY

    private fun assertNoOverlaps(tag: String, boxes: List<Pair<String, UiRect>>) {
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                assertFalse(
                    "$tag: '${boxes[i].first}' ${boxes[i].second} overlaps '${boxes[j].first}' ${boxes[j].second}",
                    overlaps(boxes[i].second, boxes[j].second),
                )
            }
        }
    }

    private fun assertTouchTargets(tag: String, rects: List<UiRect>, card: UiRect? = null) {
        for ((idx, rect) in rects.withIndex()) {
            assertTrue(
                "$tag target[$idx] width ${rect.w} must be >= ${UiTypography.MIN_TOUCH_TARGET}",
                rect.w >= UiTypography.MIN_TOUCH_TARGET,
            )
            assertTrue(
                "$tag target[$idx] height ${rect.h} must be >= ${UiTypography.MIN_TOUCH_TARGET}",
                rect.h >= UiTypography.MIN_TOUCH_TARGET,
            )
            if (card != null) {
                assertTrue(
                    "$tag target[$idx] $rect must sit inside card $card",
                    inside(rect, card, padX = 12f, padY = 12f),
                )
            }
        }
        assertNoOverlaps("$tag touch targets", rects.mapIndexed { i, r -> "target[$i]" to r })
    }

    @Test
    fun typographyTokensMatchTargetRangesAndStayCrisp() {
        val allTokens = mapOf(
            "HUD_SCORE" to UiTypography.HUD_SCORE,
            "HUD_META" to UiTypography.HUD_META,
            "HUD_PAUSE" to UiTypography.HUD_PAUSE,
            "READY_TITLE" to UiTypography.READY_TITLE,
            "GAME_OVER_TITLE" to UiTypography.GAME_OVER_TITLE,
            "PAUSED_TITLE" to UiTypography.PAUSED_TITLE,
            "STAGE_CLEAR_TITLE" to UiTypography.STAGE_CLEAR_TITLE,
            "SETTINGS_TITLE" to UiTypography.SETTINGS_TITLE,
            "ABOUT_TITLE" to UiTypography.ABOUT_TITLE,
            "CONFIRM_RESET_TITLE" to UiTypography.CONFIRM_RESET_TITLE,
            "PRIMARY_CTA" to UiTypography.PRIMARY_CTA,
            "SETTINGS_ROW" to UiTypography.SETTINGS_ROW,
            "SETTINGS_ACTION" to UiTypography.SETTINGS_ACTION,
            "ABOUT_ACTION" to UiTypography.ABOUT_ACTION,
            "SECONDARY_CTA" to UiTypography.SECONDARY_CTA,
            "CONFIRM_ACTION" to UiTypography.CONFIRM_ACTION,
            "SCORE_HIGHLIGHT" to UiTypography.SCORE_HIGHLIGHT,
            "NEW_BEST" to UiTypography.NEW_BEST,
            "HIGH_SCORE_META" to UiTypography.HIGH_SCORE_META,
            "MODAL_BODY" to UiTypography.MODAL_BODY,
            "ABOUT_VERSION" to UiTypography.ABOUT_VERSION,
            "MODAL_TAGLINE" to UiTypography.MODAL_TAGLINE,
            "ABOUT_TRUST" to UiTypography.ABOUT_TRUST,
            "ABOUT_FOOTER" to UiTypography.ABOUT_FOOTER,
            "GAME_OVER_REACHED" to UiTypography.GAME_OVER_REACHED,
            "READY_HINT" to UiTypography.READY_HINT,
            "SPLASH_STUDIO" to UiTypography.SPLASH_STUDIO,
            "SPLASH_PRESENTS" to UiTypography.SPLASH_PRESENTS,
            "SPLASH_TITLE" to UiTypography.SPLASH_TITLE,
            "SPLASH_TAGLINE" to UiTypography.SPLASH_TAGLINE,
            "SPLASH_SKIP" to UiTypography.SPLASH_SKIP,
        )
        for ((name, scale) in allTokens) {
            assertTrue("$name ($scale) must stay <= 1.00f for crisp downsampling", scale in 0.42f..1.00f)
        }

        // Primary CTAs: 0.56-0.60 (15.4-16.5 sp)
        assertTrue(UiTypography.PRIMARY_CTA in 0.56f..0.60f)

        // Settings rows, Reset/About, Privacy/Rate, secondary/ConfirmReset buttons: 0.50-0.54 (13.7-14.8 sp)
        for (scale in listOf(
            UiTypography.SETTINGS_ROW,
            UiTypography.SETTINGS_ACTION,
            UiTypography.ABOUT_ACTION,
            UiTypography.SECONDARY_CTA,
            UiTypography.CONFIRM_ACTION,
        )) {
            assertTrue("Row/secondary scale $scale must be in 0.50..0.54", scale in 0.50f..0.54f)
        }

        // Taglines, hints, footer, version, body, Splash skip/presents: 0.42-0.46 (11.5-12.6 sp)
        for (scale in listOf(
            UiTypography.MODAL_BODY,
            UiTypography.ABOUT_VERSION,
            UiTypography.MODAL_TAGLINE,
            UiTypography.ABOUT_TRUST,
            UiTypography.ABOUT_FOOTER,
            UiTypography.GAME_OVER_REACHED,
            UiTypography.READY_HINT,
            UiTypography.SPLASH_PRESENTS,
            UiTypography.SPLASH_TAGLINE,
            UiTypography.SPLASH_SKIP,
        )) {
            assertTrue("Tagline/hint/footer scale $scale must be in 0.42..0.46", scale in 0.42f..0.46f)
        }
    }

    @Test
    fun settingsModalTouchTargetsAndLabelsFitWithoutOverlap() {
        val l = SettingsModalLayout
        assertTrue("Settings card must fit inside 960x540 world", inside(l.card, worldBounds, padX = 24f, padY = 20f))
        assertTouchTargets("Settings", l.interactiveRects, l.card)

        val rows = listOf(
            Triple(l.soundRow, "SOUND EFFECTS", "OFF"),
            Triple(l.musicRow, "ARCADE MUSIC", "OFF"),
            Triple(l.hapticsRow, "HAPTIC FEEDBACK", "OFF"),
            Triple(l.controlsRow, "TOUCH CONTROLS", ControlMode.DIRECT_TOUCH.label),
            Triple(l.controlsRow, "TOUCH CONTROLS", ControlMode.CLASSIC_PAD.label),
            Triple(l.reducedMotionRow, "REDUCED MOTION", "OFF"),
            Triple(l.reducedMotionRow, "REDUCED MOTION", "ON (SYSTEM)"),
        )
        for ((row, label, value) in rows) {
            val labelBox = leftBox(label, row.x + SettingsModalLayout.ROW_TEXT_INSET, row.centerY, UiTypography.SETTINGS_ROW)
            val valBox = rightBox(value, row.right - SettingsModalLayout.ROW_VALUE_INSET, row.centerY, UiTypography.SETTINGS_ROW)
            assertTrue("'$label' must fit inside row $row", inside(labelBox, row, padX = 12f, padY = 6f))
            assertTrue("'$value' must fit inside row $row", inside(valBox, row, padX = 12f, padY = 6f))
            assertTrue(
                "'$label' (${labelBox.right}) must clear '$value' (${valBox.x}) by >= 24u",
                labelBox.right <= valBox.x - 24f,
            )
        }

        val title = centeredBox("SETTINGS", l.card.centerX, l.titleY, UiTypography.SETTINGS_TITLE)
        val resetLabel = centeredBox("RESET HIGH SCORE", l.resetBestBtn.centerX, l.resetBestBtn.centerY, UiTypography.SETTINGS_ACTION)
        val aboutLabel = centeredIconAndTextBox("ABOUT GAME", l.aboutBtn.centerX, l.aboutBtn.centerY, UiTypography.SETTINGS_ACTION)
        val doneLabel = centeredBox("DONE", l.doneBtn.centerX, l.doneBtn.centerY, UiTypography.PRIMARY_CTA)

        assertTrue("Settings title fits card", inside(title, l.card, padX = 16f, padY = 12f))
        assertTrue("RESET HIGH SCORE fits button", inside(resetLabel, l.resetBestBtn, padX = 10f, padY = 6f))
        assertTrue("ABOUT GAME + icon fits button", inside(aboutLabel, l.aboutBtn, padX = 10f, padY = 6f))
        assertTrue("DONE fits button", inside(doneLabel, l.doneBtn, padX = 12f, padY = 6f))

        assertNoOverlaps(
            "Settings elements",
            listOf(
                "title" to title,
                "close" to l.closeBtn,
                "sound" to l.soundRow,
                "music" to l.musicRow,
                "haptics" to l.hapticsRow,
                "controls" to l.controlsRow,
                "reducedMotion" to l.reducedMotionRow,
                "resetBest" to l.resetBestBtn,
                "about" to l.aboutBtn,
                "done" to l.doneBtn,
            ),
        )
    }

    @Test
    fun aboutModalTouchTargetsAndLabelsFitWithoutOverlap() {
        val l = AboutModalLayout
        assertTrue("About card widened to >= 560", l.card.w >= 560f)
        assertTrue("About buttons widened to >= 232", l.privacyBtn.w >= 232f && l.rateBtn.w >= 232f)
        assertTrue("Trust pill widened to >= 440", l.trustPill.w >= 440f)
        assertTrue("About card fits inside 960x540 world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
        assertTouchTargets("About", l.interactiveRects, l.card)

        val cx = l.card.centerX
        val logoW = AboutModalLayout.LOGO_H * (512f / 341f)
        val logo = UiRect(cx - logoW * 0.5f, l.logoBottomY, logoW, AboutModalLayout.LOGO_H)
        val title = centeredBox("ROOT BEER RUSH", cx, l.titleY, UiTypography.ABOUT_TITLE)
        val version = centeredBox("v10.10.10 (1000)  -  HAPPY PUPPY APPS", cx, l.versionY, UiTypography.ABOUT_VERSION)
        val trust = centeredBox("OFFLINE - AD-FREE - NO DATA COLLECTED", l.trustPill.centerX, l.trustPill.centerY, UiTypography.ABOUT_TRUST)
        val footer = centeredBox("RETRO 80S SODA COUNTER ARCADE ACTION", cx, l.footerY, UiTypography.ABOUT_FOOTER)
        val privacyLabel = centeredIconAndTextBox("PRIVACY POLICY", l.privacyBtn.centerX, l.privacyBtn.centerY, UiTypography.ABOUT_ACTION)
        val ratePlayLabel = centeredIconAndTextBox("RATE ON PLAY", l.rateBtn.centerX, l.rateBtn.centerY, UiTypography.ABOUT_ACTION)
        val rateAppStoreLabel = centeredIconAndTextBox("RATE ON APP STORE", l.rateBtn.centerX, l.rateBtn.centerY, UiTypography.ABOUT_ACTION)
        val backLabel = centeredIconAndTextBox("BACK", l.backBtn.centerX, l.backBtn.centerY, UiTypography.PRIMARY_CTA)

        for ((name, box) in listOf("logo" to logo, "title" to title, "version" to version, "trustPill" to l.trustPill, "footer" to footer)) {
            assertTrue("About $name $box fits card ${l.card}", inside(box, l.card, padX = 16f, padY = 12f))
        }
        assertTrue("Trust label fits pill without auto-shrink", inside(trust, l.trustPill, padX = AboutModalLayout.TRUST_TEXT_INSET, padY = 4f))
        assertTrue("PRIVACY POLICY + icon fits button", inside(privacyLabel, l.privacyBtn, padX = AboutModalLayout.BUTTON_TEXT_INSET, padY = 6f))
        assertTrue("RATE ON PLAY + icon fits button", inside(ratePlayLabel, l.rateBtn, padX = AboutModalLayout.BUTTON_TEXT_INSET, padY = 6f))
        assertTrue("RATE ON APP STORE + icon fits button without auto-shrink", inside(rateAppStoreLabel, l.rateBtn, padX = AboutModalLayout.BUTTON_TEXT_INSET, padY = 6f))
        assertTrue("BACK + icon fits button", inside(backLabel, l.backBtn, padX = 12f, padY = 6f))

        assertNoOverlaps(
            "About elements",
            listOf(
                "logo" to logo,
                "close" to l.closeBtn,
                "title" to title,
                "version" to version,
                "trustPill" to l.trustPill,
                "footer" to footer,
                "privacy" to l.privacyBtn,
                "rate" to l.rateBtn,
                "back" to l.backBtn,
            ),
        )
    }

    @Test
    fun readyPausedStageClearGameOverAndConfirmResetFitWithoutOverlap() {
        // Ready modal
        run {
            val l = ReadyModalLayout
            assertTrue("Ready card widened to >= 500", l.card.w >= 500f)
            assertTrue("Ready card fits world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
            assertTouchTargets("Ready", l.interactiveRects, l.card)
            val cx = l.card.centerX
            val title = centeredBox("ROOT BEER RUSH", cx, l.titleY, UiTypography.READY_TITLE)
            val tagline = centeredBox("POUR FAST. CATCH EMPTIES. WATCH THE SHOW!", cx, l.taglineY, UiTypography.MODAL_TAGLINE)
            val directHint = centeredBox("TAP RIGHT KEGS TO POUR  |  TAP LANES TO DASH", cx, l.hintY, UiTypography.READY_HINT)
            val padHint = centeredBox("CLASSIC PAD: MOVE WITH D-PAD  |  HOLD POUR TO SLIDE", cx, l.hintY, UiTypography.READY_HINT)
            val hiScore = centeredBox("HIGH SCORE: 999999", cx, l.highScoreY, UiTypography.HIGH_SCORE_META)
            val primary = centeredBox("START SHIFT", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA)
            val secondary = centeredIconAndTextBox("SETTINGS & ABOUT", l.secondaryBtn.centerX, l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA)

            for ((name, box) in listOf("title" to title, "tagline" to tagline, "directHint" to directHint, "padHint" to padHint, "hiScore" to hiScore)) {
                assertTrue("Ready $name fits card", inside(box, l.card, padX = 16f, padY = 12f))
            }
            assertTrue("START SHIFT fits button", inside(primary, l.primaryBtn, padX = 12f, padY = 6f))
            assertTrue("SETTINGS & ABOUT fits button", inside(secondary, l.secondaryBtn, padX = 12f, padY = 6f))
            assertNoOverlaps(
                "Ready elements",
                listOf("title" to title, "tagline" to tagline, "hint" to padHint, "hiScore" to hiScore, "primary" to l.primaryBtn, "secondary" to l.secondaryBtn),
            )
        }

        // Paused modal
        run {
            val l = PausedModalLayout
            assertTrue("Paused card fits world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
            assertTouchTargets("Paused", l.interactiveRects, l.card)
            val cx = l.card.centerX
            val title = centeredBox("SHIFT PAUSED", cx, l.titleY, UiTypography.PAUSED_TITLE)
            val sub = centeredBox("SCORE 999999   |   STAGE 99", cx, l.subtitleY, UiTypography.MODAL_BODY)
            val resume = centeredBox("RESUME", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA)
            val settings = centeredIconAndTextBox("SETTINGS", l.secondaryBtn.centerX, l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA)
            val restart = centeredIconAndTextBox("RESTART", l.tertiaryBtn.centerX, l.tertiaryBtn.centerY, UiTypography.SECONDARY_CTA)

            assertTrue("Paused title fits card", inside(title, l.card, padX = 16f, padY = 12f))
            assertTrue("Paused subtitle fits card", inside(sub, l.card, padX = 16f, padY = 12f))
            assertTrue("RESUME fits button", inside(resume, l.primaryBtn, padX = 12f, padY = 6f))
            assertTrue("SETTINGS fits button", inside(settings, l.secondaryBtn, padX = 12f, padY = 6f))
            assertTrue("RESTART fits button", inside(restart, l.tertiaryBtn, padX = 12f, padY = 6f))
            assertNoOverlaps(
                "Paused elements",
                listOf("title" to title, "sub" to sub, "primary" to l.primaryBtn, "secondary" to l.secondaryBtn, "tertiary" to l.tertiaryBtn),
            )
        }

        // Stage Clear banner
        run {
            val l = StageClearLayout
            assertTrue("StageClear card fits world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
            val cx = l.card.centerX
            val title = centeredBox("STAGE 99 CLEAR!", cx, l.titleY, UiTypography.STAGE_CLEAR_TITLE)
            val bonus = centeredBox("SHIFT BONUS +9999", cx, l.bonusY, UiTypography.SCORE_HIGHLIGHT)
            assertTrue("StageClear title fits card", inside(title, l.card, padX = 16f, padY = 12f))
            assertTrue("StageClear bonus fits card", inside(bonus, l.card, padX = 16f, padY = 12f))
            assertNoOverlaps("StageClear elements", listOf("title" to title, "bonus" to bonus))
        }

        // Game Over modal (check all venue display names)
        run {
            val l = GameOverModalLayout
            assertTrue("GameOver card fits world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
            assertTouchTargets("GameOver", l.interactiveRects, l.card)
            val cx = l.card.centerX
            val title = centeredBox("CLOSING TIME!", cx, l.titleY, UiTypography.GAME_OVER_TITLE)
            val newBest = centeredBox("NEW HIGH SCORE!", cx, l.statusY, UiTypography.NEW_BEST)
            val finalScore = centeredBox("FINAL SCORE: 999999", cx, l.finalScoreY, UiTypography.SCORE_HIGHLIGHT)
            val bestScore = centeredBox("BEST: 999999", cx, l.bestScoreY, UiTypography.MODAL_BODY)
            val playAgain = centeredBox("PLAY AGAIN", l.primaryBtn.centerX, l.primaryBtn.centerY, UiTypography.PRIMARY_CTA)
            val mainMenu = centeredIconAndTextBox("MAIN MENU", l.secondaryBtn.centerX, l.secondaryBtn.centerY, UiTypography.SECONDARY_CTA)

            assertTrue("PLAY AGAIN fits button", inside(playAgain, l.primaryBtn, padX = 12f, padY = 6f))
            assertTrue("MAIN MENU fits button", inside(mainMenu, l.secondaryBtn, padX = 12f, padY = 6f))
            assertTrue("NEW HIGH SCORE! fits card", inside(newBest, l.card, padX = 16f, padY = 12f))

            for (venue in VenueTheme.entries) {
                val reached = centeredBox("REACHED STAGE 99 (${venue.displayName})", cx, l.statusY, UiTypography.GAME_OVER_REACHED)
                assertTrue("GameOver reached (${venue.displayName}) fits card", inside(reached, l.card, padX = 16f, padY = 12f))
                assertNoOverlaps(
                    "GameOver (${venue.displayName})",
                    listOf("title" to title, "reached" to reached, "finalScore" to finalScore, "bestScore" to bestScore, "primary" to l.primaryBtn, "secondary" to l.secondaryBtn),
                )
            }
        }

        // Confirm Reset modal
        run {
            val l = ConfirmResetModalLayout
            assertTrue("ConfirmReset card fits world", inside(l.card, worldBounds, padX = 24f, padY = 24f))
            assertTouchTargets("ConfirmReset", l.interactiveRects, l.card)
            val cx = l.card.centerX
            val title = centeredBox("RESET HIGH SCORE?", cx, l.titleY, UiTypography.CONFIRM_RESET_TITLE)
            val body = centeredBox("THIS CLEARS YOUR SAVED BEST SCORE.", cx, l.bodyY, UiTypography.MODAL_BODY)
            val cancel = centeredBox("CANCEL", l.cancelBtn.centerX, l.cancelBtn.centerY, UiTypography.CONFIRM_ACTION)
            val reset = centeredBox("RESET", l.resetBtn.centerX, l.resetBtn.centerY, UiTypography.CONFIRM_ACTION)

            assertTrue("ConfirmReset title fits card", inside(title, l.card, padX = 16f, padY = 12f))
            assertTrue("ConfirmReset body fits card", inside(body, l.card, padX = 16f, padY = 12f))
            assertTrue("CANCEL fits button", inside(cancel, l.cancelBtn, padX = 12f, padY = 6f))
            assertTrue("RESET fits button", inside(reset, l.resetBtn, padX = 12f, padY = 6f))
            assertNoOverlaps(
                "ConfirmReset elements",
                listOf("title" to title, "body" to body, "cancel" to l.cancelBtn, "reset" to l.resetBtn),
            )
        }
    }

    @Test
    fun hudBarAndSplashElementsFitWithoutOverlap() {
        // HUD bar
        val hudY = UiTypography.WORLD_H - UiTypography.HUD_HEIGHT
        val safeLeft = 24f
        val safeRight = UiTypography.WORLD_W - 24f
        val pauseBtn = HudBarLayout.pauseButton(safeRight, hudY)
        assertTouchTargets("HUD", listOf(pauseBtn))

        val hudCenterY = hudY + 28f
        val scoreBox = leftBox("SCORE 999999", safeLeft, hudCenterY, UiTypography.HUD_SCORE)
        val bestBox = leftBox("BEST 999999", safeLeft + HudBarLayout.BEST_OFFSET_X, hudCenterY, UiTypography.HUD_META)
        val stageBox = leftBox("STAGE 99", HudBarLayout.STAGE_X, hudCenterY, UiTypography.HUD_META)
        val livesW = (TapperSimulation.MAX_LIVES - 1) * HudBarLayout.LIFE_STEP_X + 13f
        val livesBox = UiRect(HudBarLayout.LIVES_START_X - 1f, hudY + 17f, livesW, 18f)
        assertNoOverlaps(
            "HUD bar",
            listOf("score" to scoreBox, "best" to bestBox, "stage" to stageBox, "lives" to livesBox, "pause" to pauseBtn),
        )

        // Splash screen
        val cx = UiTypography.WORLD_W * 0.5f
        val mascotH = SplashLayout.MASCOT_W / (512f / 341f)
        val mascot = UiRect(cx - SplashLayout.MASCOT_W * 0.5f, SplashLayout.MASCOT_Y - mascotH * 0.5f, SplashLayout.MASCOT_W, mascotH)
        val studio = centeredBox("HAPPY PUPPY APPS", cx, SplashLayout.STUDIO_TITLE_Y, UiTypography.SPLASH_STUDIO)
        val presents = centeredBox("PRESENTS", cx, SplashLayout.PRESENTS_Y, UiTypography.SPLASH_PRESENTS)
        val divider = UiRect(cx - 32f, SplashLayout.DIVIDER_Y - 1.5f, 64f, 3f)
        val title = centeredBox("ROOT BEER RUSH", cx, SplashLayout.GAME_TITLE_Y, UiTypography.SPLASH_TITLE)
        val tagline = centeredBox("POUR FAST. CATCH EMPTIES. WATCH THE SHOW.", cx, SplashLayout.TAGLINE_Y, UiTypography.SPLASH_TAGLINE)
        val bar = UiRect(cx - SplashLayout.BAR_W * 0.5f, SplashLayout.BAR_Y, SplashLayout.BAR_W, SplashLayout.BAR_H)
        val skip = centeredBox("TAP TO SKIP", cx, SplashLayout.SKIP_HINT_Y, UiTypography.SPLASH_SKIP)

        val splashBoxes = listOf(
            "mascot" to mascot,
            "studio" to studio,
            "presents" to presents,
            "divider" to divider,
            "title" to title,
            "tagline" to tagline,
            "bar" to bar,
            "skip" to skip,
        )
        for ((name, box) in splashBoxes) {
            assertTrue("Splash $name $box fits 960x540 world", inside(box, worldBounds, padX = 24f, padY = 24f))
        }
        assertNoOverlaps("Splash", splashBoxes)
    }

    @Test
    fun typographyFileIsPureKotlinAndFontConfigDisablesIntegerPositions() {
        val typoSrc = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/ui/UiTypographyAndLayout.kt").readText()
        assertFalse("UiTypographyAndLayout must not import libGDX", typoSrc.contains("com.badlogic.gdx"))
        assertFalse("UiTypographyAndLayout must not import Android", typoSrc.contains("android."))

        val gameSrc = resolveRepoFile("core/src/main/kotlin/com/happypuppy/rootbeerrush/RootBeerRushGdxGame.kt").readText()
        assertTrue(
            "RootBeerRushGdxGame must configure Linear texture filtering on font",
            gameSrc.contains("Texture.TextureFilter.Linear, Texture.TextureFilter.Linear"),
        )
        assertTrue(
            "RootBeerRushGdxGame must call setUseIntegerPositions(false) on font",
            gameSrc.contains("setUseIntegerPositions(false)"),
        )
    }
}
