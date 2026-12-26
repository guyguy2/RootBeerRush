package com.happypuppy.rootbeerrush.data

import com.happypuppy.rootbeerrush.sim.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HighScorePersistenceTrackerTest {

    private class FakeHighScoreStore(initial: Int = 0) : HighScoreStore {
        var persisted: Int = initial
        var saveCalls: Int = 0

        override fun loadHighScore(): Int = persisted

        override fun saveHighScore(score: Int) {
            persisted = score
            saveCalls++
        }
    }

    @Test
    fun repeatedScoringDuringPlayingDoesNotFlushUntilSafeBoundary() {
        val store = FakeHighScoreStore(initial = 500)
        val tracker = HighScorePersistenceTracker(store)

        tracker.onFrame(500, GamePhase.PLAYING)
        // Multiple scoring ticks past best during active play
        for (score in listOf(550, 600, 700, 2_200, 2_350)) {
            tracker.onFrame(score, GamePhase.PLAYING)
        }
        assertEquals(0, store.saveCalls)
        assertEquals(2_350, tracker.savedBestScore)
        assertTrue(tracker.isDirty)

        // Transition to GAME_OVER flushes once with latest score
        tracker.onFrame(2_350, GamePhase.GAME_OVER)
        assertEquals(1, store.saveCalls)
        assertEquals(2_350, store.persisted)
        assertFalse(tracker.isDirty)

        // Staying in GAME_OVER does not flush again
        tracker.onFrame(2_350, GamePhase.GAME_OVER)
        assertEquals(1, store.saveCalls)
    }

    @Test
    fun flushesOnPauseLifeLostStageClearAndBonusExit() {
        val store = FakeHighScoreStore(initial = 100)
        val tracker = HighScorePersistenceTracker(store)

        tracker.onFrame(200, GamePhase.PLAYING)
        assertEquals(0, store.saveCalls)
        tracker.onFrame(200, GamePhase.PAUSED)
        assertEquals(1, store.saveCalls)
        assertEquals(200, store.persisted)

        tracker.onFrame(300, GamePhase.PLAYING)
        tracker.onFrame(300, GamePhase.LIFE_LOST)
        assertEquals(2, store.saveCalls)
        assertEquals(300, store.persisted)

        tracker.onFrame(400, GamePhase.PLAYING)
        tracker.onFrame(400, GamePhase.STAGE_CLEAR)
        assertEquals(3, store.saveCalls)
        assertEquals(400, store.persisted)

        // Bonus round win persists when leaving BONUS_ROUND
        tracker.onFrame(400, GamePhase.BONUS_ROUND)
        tracker.onFrame(3_400, GamePhase.BONUS_ROUND)
        assertEquals(3, store.saveCalls)
        tracker.onFrame(3_400, GamePhase.PLAYING)
        assertEquals(4, store.saveCalls)
        assertEquals(3_400, store.persisted)
    }

    @Test
    fun explicitFlushAndResetWorkCorrectly() {
        val store = FakeHighScoreStore(initial = 1_000)
        val tracker = HighScorePersistenceTracker(store)

        tracker.onFrame(1_500, GamePhase.PLAYING)
        assertEquals(0, store.saveCalls)
        tracker.flushIfDirty()
        assertEquals(1, store.saveCalls)
        assertEquals(1_500, store.persisted)
        tracker.flushIfDirty()
        assertEquals(1, store.saveCalls)

        tracker.resetHighScore()
        assertEquals(2, store.saveCalls)
        assertEquals(0, store.persisted)
        assertEquals(0, tracker.savedBestScore)
        assertFalse(tracker.isDirty)
    }
}
