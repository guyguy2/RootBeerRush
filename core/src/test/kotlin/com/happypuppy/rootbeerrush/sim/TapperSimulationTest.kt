package com.happypuppy.rootbeerrush.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TapperSimulationTest {

    private fun newSim(seed: Int = 42, highScore: Int = 0): TapperSimulation =
        TapperSimulation(initialHighScore = highScore, random = Random(seed)).apply {
            startNewGame()
        }

    private fun stepSeconds(sim: TapperSimulation, seconds: Float) {
        val steps = (seconds * 60f).toInt().coerceAtLeast(1)
        repeat(steps) { sim.step(1f / 60f) }
    }

    @Test
    fun verticalMovementWrapsAcrossAllFourBars() {
        val sim = newSim()
        assertEquals(1, sim.bartender.barIndex)
        sim.moveBar(-1)
        assertEquals(0, sim.bartender.barIndex)
        sim.moveBar(-1)
        assertEquals(3, sim.bartender.barIndex)
        sim.moveBar(1)
        assertEquals(0, sim.bartender.barIndex)
        sim.moveBar(-1)
        assertEquals(3, sim.bartender.barIndex)
    }

    @Test
    fun quickSnapToTapFromMidBarStartsPouringAtTap() {
        val sim = newSim()
        sim.bartender.x = 0.42f
        sim.beginPour()
        assertEquals(1.0f, sim.bartender.x, 0.001f)
        assertTrue(sim.bartender.isPouring)
    }

    @Test
    fun quickTapPourLaunchesFullMugAfterFillWindow() {
        val sim = newSim()
        sim.beginPour()
        sim.step(0.01f)
        sim.releasePour() // short tap queued
        assertTrue(sim.bartender.isPouring)
        stepSeconds(sim, 0.20f)
        assertFalse(sim.bartender.isPouring)
        assertEquals(1, sim.mugs.count { it.type == MugType.FULL })
    }

    @Test
    fun jumpToBarAndPourSwitchesLaneAndLaunchesMug() {
        val sim = newSim()
        sim.jumpToBarAndPour(3)
        assertEquals(3, sim.bartender.barIndex)
        stepSeconds(sim, 0.20f)
        sim.releasePour()
        assertEquals(1, sim.mugs.size)
        assertEquals(3, sim.mugs.first().barIndex)
        assertEquals(MugType.FULL, sim.mugs.first().type)
    }

    @Test
    fun fullMugPushesPatronBackAndStartsDrinking() {
        val sim = newSim()
        val patron = sim.spawnPatronForTest(barIndex = 1, x = 0.70f)
        sim.spawnMugForTest(barIndex = 1, x = 0.74f, type = MugType.FULL, speed = -0.86f)
        stepSeconds(sim, 0.20f)
        assertEquals(PatronState.PUSHED_BACK, patron.state)
        stepSeconds(sim, 0.45f)
        assertTrue(patron.x < 0.62f)
        assertEquals(PatronState.DRINKING, patron.state)
        assertEquals(VenueTheme.SALOON.servePoints, sim.score)
    }

    @Test
    fun patronPushedPastDoorExitsAndDecrementsRemaining() {
        val sim = newSim()
        val startRemaining = sim.patronsRemaining
        sim.spawnPatronForTest(barIndex = 2, x = 0.09f)
        sim.spawnMugForTest(barIndex = 2, x = 0.13f, type = MugType.FULL, speed = -0.86f)
        stepSeconds(sim, 0.35f)
        assertTrue(sim.patrons.none { it.barIndex == 2 && it.state != PatronState.EXITED })
        assertEquals(startRemaining - 1, sim.patronsRemaining)
        assertEquals(VenueTheme.SALOON.servePoints * 2, sim.score)
        assertTrue(sim.mugs.none { it.type == MugType.EMPTY })
        stepSeconds(sim, 0.30f)
        assertTrue(sim.patrons.none { it.barIndex == 2 })
    }

    @Test
    fun servedPatronNearDoorExitsWithoutEmptyMugWhileMidBarReturnsEmptyMug() {
        val sim = newSim()
        sim.spawnPatronForTest(barIndex = 0, x = 0.09f)
        sim.spawnMugForTest(barIndex = 0, x = 0.13f, type = MugType.FULL, speed = -0.86f)
        val midPatron = sim.spawnPatronForTest(barIndex = 1, x = 0.45f)
        sim.spawnMugForTest(barIndex = 1, x = 0.49f, type = MugType.FULL, speed = -0.86f)
        stepSeconds(sim, 2.5f)
        assertTrue(sim.mugs.none { it.barIndex == 0 && it.type == MugType.EMPTY })
        assertTrue(sim.mugs.any { it.barIndex == 1 && it.type == MugType.EMPTY })
        assertEquals(PatronState.ADVANCING, midPatron.state)
    }

    @Test
    fun promptlyServedStageOneWavePatronExitsWithoutEmptyMug() {
        val sim = newSim(seed = 42)
        var guard = 0
        while (sim.patrons.isEmpty() && guard < 180) {
            sim.step(1f / 60f)
            guard++
        }
        assertTrue(sim.patrons.isNotEmpty())
        val patron = sim.patrons.first()
        val bar = patron.barIndex

        stepSeconds(sim, 0.35f)
        sim.jumpToBarAndPour(bar)
        stepSeconds(sim, TapperSimulation.POUR_FILL_TIME + 0.02f)
        sim.releasePour()
        sim.moveBar(1)

        stepSeconds(sim, 1.8f)
        assertEquals(PatronState.EXITED, patron.state)
        assertTrue(sim.mugs.none { it.barIndex == bar && it.type == MugType.EMPTY })
        assertEquals(GamePhase.PLAYING, sim.phase)
    }

    @Test
    fun advancedWavePatronDrinksAndReturnsEmptyMug() {
        val sim = newSim(seed = 42)
        var guard = 0
        while (sim.patrons.isEmpty() && guard < 180) {
            sim.step(1f / 60f)
            guard++
        }
        assertTrue(sim.patrons.isNotEmpty())
        val patron = sim.patrons.first()
        val bar = patron.barIndex

        // Let the patron walk past Stage 1's 0.24 pushback threshold before serving
        patron.x = 0.42f
        sim.jumpToBarAndPour(bar)
        stepSeconds(sim, TapperSimulation.POUR_FILL_TIME + 0.02f)
        sim.releasePour()
        sim.moveBar(1)

        var sawDrinking = false
        var sawEmptyMug = false
        repeat(240) {
            sim.step(1f / 60f)
            if (patron.state == PatronState.DRINKING) {
                sawDrinking = true
            }
            if (sim.mugs.any { it.barIndex == bar && it.type == MugType.EMPTY }) {
                sawEmptyMug = true
                return@repeat
            }
        }
        assertTrue(sawDrinking)
        assertTrue(sawEmptyMug)
        assertEquals(GamePhase.PLAYING, sim.phase)
    }

    @Test
    fun doorSnipeRightAtEntryExitsWithoutEmptyMug() {
        val sim = newSim()
        sim.spawnPatronForTest(barIndex = 0, x = TapperSimulation.PATRON_SPAWN_X)
        sim.spawnMugForTest(
            barIndex = 0,
            x = TapperSimulation.PATRON_SPAWN_X + 0.05f,
            type = MugType.FULL,
            speed = TapperSimulation.FULL_MUG_SPEED,
        )
        stepSeconds(sim, 0.40f)
        assertTrue(sim.patrons.none { it.barIndex == 0 && it.state != PatronState.EXITED })
        assertTrue(sim.mugs.none { it.barIndex == 0 && it.type == MugType.EMPTY })
    }

    @Test
    fun drinkingPatronSlidesEmptyMugBackAndBartenderCatchesAtTap() {
        val sim = newSim()
        sim.bartender.barIndex = 1
        sim.bartender.x = 1.0f
        val patron = sim.spawnPatronForTest(barIndex = 1, x = 0.65f, state = PatronState.DRINKING)
        patron.stateTimer = 0.10f
        stepSeconds(sim, 0.20f)
        assertEquals(PatronState.ADVANCING, patron.state)
        assertEquals(1, sim.mugs.count { it.type == MugType.EMPTY })

        // Let empty mug travel to tap end x=1.0
        stepSeconds(sim, 1.5f)
        assertEquals(0, sim.mugs.size)
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(TapperSimulation.EMPTY_MUG_POINTS, sim.score)
    }

    @Test
    fun bartenderCanCatchEmptyMugMidBarByRunningLeft() {
        val sim = newSim()
        sim.bartender.barIndex = 0
        sim.bartender.x = 0.55f
        sim.spawnMugForTest(barIndex = 0, x = 0.48f, type = MugType.EMPTY, speed = 0.40f)
        stepSeconds(sim, 0.20f)
        assertEquals(0, sim.mugs.size)
        assertEquals(TapperSimulation.EMPTY_MUG_POINTS, sim.score)
        assertEquals(GamePhase.PLAYING, sim.phase)
    }

    @Test
    fun patronReachingTapTriggersLifeLoss() {
        val sim = newSim()
        sim.spawnPatronForTest(barIndex = 0, x = 0.92f, speed = 0.20f)
        stepSeconds(sim, 0.30f)
        assertEquals(GamePhase.LIFE_LOST, sim.phase)
        assertEquals(LifeLossReason.PATRON_REACHED_TAP, sim.lifeLossReason)
    }

    @Test
    fun fullMugReachingEmptyDoorShattersAndCostsLife() {
        val sim = newSim()
        sim.spawnMugForTest(barIndex = 0, x = 0.08f, type = MugType.FULL, speed = -0.86f)
        stepSeconds(sim, 0.20f)
        assertEquals(GamePhase.LIFE_LOST, sim.phase)
        assertEquals(LifeLossReason.FULL_MUG_SHATTERED, sim.lifeLossReason)
    }

    @Test
    fun missedEmptyMugTriggersLifeLoss() {
        val sim = newSim()
        sim.bartender.barIndex = 2 // standing on different bar
        sim.spawnMugForTest(barIndex = 0, x = 0.96f, type = MugType.EMPTY, speed = 0.40f)
        stepSeconds(sim, 0.25f)
        assertEquals(GamePhase.LIFE_LOST, sim.phase)
        assertEquals(LifeLossReason.EMPTY_MUG_DROPPED, sim.lifeLossReason)
    }

    @Test
    fun distractedPatronDoesNotCatchFullMugAndMugShatters() {
        val sim = newSim()
        sim.spawnPatronForTest(barIndex = 1, x = 0.40f)
        sim.spawnTipForTest(barIndex = 1, x = 0.65f)
        sim.runToLanePosition(barIndex = 1, targetX = 0.65f)
        stepSeconds(sim, 0.45f)

        // Tip collected -> patron distracted
        assertTrue(sim.showTimer > 0f)
        assertEquals(PatronState.DISTRACTED, sim.patrons.first().state)
        assertEquals(TapperSimulation.TIP_POINTS, sim.score)

        // Serving a mug while patron is distracted passes straight to the door and shatters
        sim.spawnMugForTest(barIndex = 1, x = 0.45f, type = MugType.FULL, speed = -0.86f)
        stepSeconds(sim, 0.70f)
        assertEquals(GamePhase.LIFE_LOST, sim.phase)
        assertEquals(LifeLossReason.FULL_MUG_SHATTERED, sim.lifeLossReason)
    }

    @Test
    fun distractedPatronsResumeAdvancingAfterShowTimerExpires() {
        val sim = newSim()
        val p = sim.spawnPatronForTest(barIndex = 0, x = 0.25f)
        sim.spawnTipForTest(barIndex = 0, x = 0.70f)
        sim.runToLanePosition(0, 0.70f)
        stepSeconds(sim, 0.45f)
        assertEquals(PatronState.DISTRACTED, p.state)

        // Wait past SHOW_DURATION_SEC (4.2s)
        stepSeconds(sim, 4.3f)
        assertEquals(0f, sim.showTimer, 0.001f)
        assertEquals(PatronState.ADVANCING, p.state)
    }

    @Test
    fun losingAllThreeLivesTransitionsToGameOver() {
        val sim = newSim()
        repeat(TapperSimulation.INITIAL_LIVES) {
            sim.spawnMugForTest(barIndex = 0, x = 0.05f, type = MugType.FULL, speed = -0.86f)
            stepSeconds(sim, 0.15f)
            assertEquals(GamePhase.LIFE_LOST, sim.phase)
            stepSeconds(sim, TapperSimulation.LIFE_LOST_DELAY_SEC + 0.1f)
        }
        assertEquals(0, sim.lives)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
    }

    @Test
    fun stageClearAdvancesStageAndTriggersBonusAfterEverySecondStage() {
        val sim = newSim()
        // Complete stage 1 (no bonus yet -> stage 2)
        sim.setPatronsExitedForTest(exited = sim.stageConfig.totalPatrons)
        sim.step(1f / 60f)
        assertEquals(GamePhase.STAGE_CLEAR, sim.phase)
        stepSeconds(sim, TapperSimulation.STAGE_CLEAR_DELAY_SEC + 0.1f)
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(2, sim.stageNumber)

        // Complete stage 2 -> triggers BONUS_ROUND
        sim.setPatronsExitedForTest(exited = sim.stageConfig.totalPatrons)
        sim.step(1f / 60f)
        assertEquals(GamePhase.STAGE_CLEAR, sim.phase)
        stepSeconds(sim, TapperSimulation.STAGE_CLEAR_DELAY_SEC + 0.1f)
        assertEquals(GamePhase.BONUS_ROUND, sim.phase)
    }

    @Test
    fun pauseAndResumePreservePlayingState() {
        val sim = newSim()
        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)
        val beforeTimer = sim.bartender.animTime
        stepSeconds(sim, 0.5f)
        assertEquals(beforeTimer, sim.bartender.animTime, 0.0001f)
        sim.resumeGame()
        assertEquals(GamePhase.PLAYING, sim.phase)
        stepSeconds(sim, 0.2f)
        assertTrue(sim.bartender.animTime > beforeTimer)
    }

    @Test
    fun resetHighScoreWhilePausedPreservesActiveRun() {
        val sim = newSim(highScore = 100)
        // Clear stage 1 to advance into stage 2 with non-zero score and new best
        sim.setPatronsExitedForTest(exited = sim.stageConfig.totalPatrons)
        sim.step(1f / 60f)
        stepSeconds(sim, TapperSimulation.STAGE_CLEAR_DELAY_SEC + 0.1f)
        assertEquals(2, sim.stageNumber)
        assertTrue(sim.score > 100)
        assertTrue(sim.isNewBest)
        val scoreBeforeReset = sim.score
        val livesBeforeReset = sim.lives

        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)

        sim.resetHighScore()
        assertEquals(0, sim.highScore)
        assertFalse(sim.isNewBest)
        assertEquals(GamePhase.PAUSED, sim.phase)
        assertEquals(2, sim.stageNumber)
        assertEquals(scoreBeforeReset, sim.score)
        assertEquals(livesBeforeReset, sim.lives)
    }

    @Test
    fun venueCatalogEscalatesAcrossFourVenuesAndLoops() {
        assertEquals(VenueTheme.SALOON, VenueCatalog.forStage(1).venue)
        assertEquals(VenueTheme.SALOON, VenueCatalog.forStage(2).venue)
        assertEquals(VenueTheme.SPORTS_DINER, VenueCatalog.forStage(3).venue)
        assertEquals(VenueTheme.PUNK_CLUB, VenueCatalog.forStage(5).venue)
        assertEquals(VenueTheme.SPACE_CANTINA, VenueCatalog.forStage(7).venue)
        val loop2 = VenueCatalog.forStage(9)
        assertEquals(VenueTheme.SALOON, loop2.venue)
        assertTrue(loop2.patronSpeed > VenueCatalog.forStage(1).patronSpeed)
    }

    @Test
    fun stageOneWarmUpAndStageTwoBridgeRampSmoothlyIntoStageThree() {
        val s1 = VenueCatalog.forStage(1)
        val s2 = VenueCatalog.forStage(2)
        val s3 = VenueCatalog.forStage(3)

        assertEquals(6, s1.totalPatrons)
        assertEquals(3, s1.maxConcurrentPatrons)
        assertEquals(3.00f, s1.spawnIntervalSec, 0.001f)
        assertEquals(0.045f, s1.patronSpeed, 0.001f)
        assertEquals(0.24f, s1.pushbackDist, 0.001f)
        assertEquals(0.26f, s1.emptyMugSpeed, 0.001f)

        assertEquals(9, s2.totalPatrons)
        assertEquals(4, s2.maxConcurrentPatrons)
        assertEquals(2.45f, s2.spawnIntervalSec, 0.001f)
        assertEquals(0.054f, s2.patronSpeed, 0.001f)
        assertEquals(0.17f, s2.pushbackDist, 0.001f)
        assertEquals(0.32f, s2.emptyMugSpeed, 0.001f)

        assertTrue(s1.totalPatrons < s2.totalPatrons && s2.totalPatrons < s3.totalPatrons)
        assertTrue(s1.maxConcurrentPatrons < s2.maxConcurrentPatrons && s2.maxConcurrentPatrons < s3.maxConcurrentPatrons)
        assertTrue(s1.spawnIntervalSec > s2.spawnIntervalSec && s2.spawnIntervalSec > s3.spawnIntervalSec)
        assertTrue(s1.patronSpeed < s2.patronSpeed && s2.patronSpeed < s3.patronSpeed)
        assertTrue(s1.pushbackDist > s2.pushbackDist && s2.pushbackDist > s3.pushbackDist)
        assertTrue(s1.emptyMugSpeed < s2.emptyMugSpeed && s2.emptyMugSpeed < s3.emptyMugSpeed)
    }
}
