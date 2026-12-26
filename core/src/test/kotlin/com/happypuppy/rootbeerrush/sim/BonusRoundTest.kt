package com.happypuppy.rootbeerrush.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class BonusRoundTest {

    private fun enterBonusRound(seed: Int = 7): TapperSimulation {
        val sim = TapperSimulation(random = Random(seed))
        sim.startNewGame()
        // Advance to stage 2 (triggers bonus after stage 2)
        sim.setPatronsExitedForTest(sim.stageConfig.totalPatrons)
        sim.step(1f / 60f)
        repeat(120) { sim.step(1f / 60f) }
        assertEquals(2, sim.stageNumber)

        sim.setPatronsExitedForTest(sim.stageConfig.totalPatrons)
        sim.step(1f / 60f)
        repeat(120) { sim.step(1f / 60f) }
        assertEquals(GamePhase.BONUS_ROUND, sim.phase)
        return sim
    }

    private fun advanceToPicking(sim: TapperSimulation) {
        var guard = 0
        while (sim.bonusRound.phase != BonusPhase.PICKING && guard < 1200) {
            sim.step(1f / 60f)
            guard++
        }
        assertEquals(BonusPhase.PICKING, sim.bonusRound.phase)
    }

    @Test
    fun bonusRoundHasExactlyOneUnshakenCanBeforeAndAfterShuffle() {
        val sim = enterBonusRound()
        assertEquals(TapperSimulation.BONUS_CAN_COUNT, sim.bonusRound.cans.size)
        assertEquals(1, sim.bonusRound.cans.count { it.isUnshaken })

        advanceToPicking(sim)
        assertEquals(TapperSimulation.BONUS_CAN_COUNT, sim.bonusRound.cans.size)
        assertEquals(1, sim.bonusRound.cans.count { it.isUnshaken })
        val distinctSlots = sim.bonusRound.cans.map { it.slotIndex }.toSet()
        assertEquals((0 until TapperSimulation.BONUS_CAN_COUNT).toSet(), distinctSlots)
    }

    @Test
    fun pickingUnshakenCanAwardsThreeThousandPointsAndAdvancesToNextVenue() {
        val sim = enterBonusRound()
        advanceToPicking(sim)
        val scoreBefore = sim.score
        val unshakenSlot = sim.bonusRound.cans.first { it.isUnshaken }.slotIndex

        assertTrue(sim.pickBonusCan(unshakenSlot))
        assertTrue(sim.bonusRound.won)
        assertEquals(BonusPhase.REVEAL, sim.bonusRound.phase)
        assertEquals(scoreBefore + TapperSimulation.BONUS_ROUND_POINTS, sim.score)

        // Advance through reveal -> stage 3 (Sports Diner)
        repeat(130) { sim.step(1f / 60f) }
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(3, sim.stageNumber)
        assertEquals(VenueTheme.SPORTS_DINER, sim.stageConfig.venue)
    }

    @Test
    fun pickingShakenCanAwardsZeroPointsAndCostsZeroLives() {
        val sim = enterBonusRound()
        advanceToPicking(sim)
        val livesBefore = sim.lives
        val scoreBefore = sim.score
        val shakenSlot = sim.bonusRound.cans.first { !it.isUnshaken }.slotIndex

        assertTrue(sim.pickBonusCan(shakenSlot))
        assertFalse(sim.bonusRound.won)
        assertEquals(scoreBefore, sim.score)
        assertEquals(livesBefore, sim.lives)
    }

    @Test
    fun pickIsIgnoredBeforePickingPhase() {
        val sim = enterBonusRound()
        assertEquals(BonusPhase.INTRO, sim.bonusRound.phase)
        assertFalse(sim.pickBonusCan(0))
    }

    @Test
    fun pauseAndResumeDuringBonusRoundFreezesTimerAndRestoresBonusPhase() {
        val sim = enterBonusRound()
        advanceToPicking(sim)
        val timerBeforePause = sim.bonusRound.phaseTimer

        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)

        repeat(60) { sim.step(1f / 60f) }
        assertEquals(GamePhase.PAUSED, sim.phase)
        assertEquals(timerBeforePause, sim.bonusRound.phaseTimer, 0.0001f)

        sim.resumeGame()
        assertEquals(GamePhase.BONUS_ROUND, sim.phase)
        sim.step(0.5f)
        assertTrue(sim.bonusRound.phaseTimer < timerBeforePause)
    }

    @Test
    fun startNewGameAfterBonusPauseResetsResumeTargetToPlaying() {
        val sim = enterBonusRound()
        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)

        sim.startNewGame()
        assertEquals(GamePhase.PLAYING, sim.phase)
        sim.pauseGame()
        sim.resumeGame()
        assertEquals(GamePhase.PLAYING, sim.phase)
    }
}
