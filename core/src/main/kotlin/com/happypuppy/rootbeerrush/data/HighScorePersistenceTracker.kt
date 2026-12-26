package com.happypuppy.rootbeerrush.data

import com.happypuppy.rootbeerrush.sim.GamePhase

/**
 * Minimal storage contract for high score persistence so flush scheduling
 * can be verified deterministically on the JVM without libGDX Preferences.
 */
interface HighScoreStore {
    fun loadHighScore(): Int
    fun saveHighScore(score: Int)
}

/**
 * Defers synchronous `prefs.flush()` calls out of the hot `render()` loop.
 * Updates the in-memory best score immediately, then flushes once on safe
 * phase boundaries (`LIFE_LOST`, `STAGE_CLEAR`, `GAME_OVER`, `PAUSED`, `READY`,
 * or exiting `BONUS_ROUND`) and lifecycle hooks (`pause()`, `dispose()`).
 */
class HighScorePersistenceTracker(
    private val store: HighScoreStore,
) {
    var savedBestScore: Int = store.loadHighScore().coerceAtLeast(0)
        private set

    var isDirty: Boolean = false
        private set

    private var lastPhase: GamePhase = GamePhase.READY

    fun onFrame(currentHighScore: Int, currentPhase: GamePhase) {
        if (currentHighScore > savedBestScore) {
            savedBestScore = currentHighScore
            isDirty = true
        }
        if (currentPhase != lastPhase) {
            val shouldFlush = lastPhase == GamePhase.BONUS_ROUND || when (currentPhase) {
                GamePhase.LIFE_LOST,
                GamePhase.STAGE_CLEAR,
                GamePhase.GAME_OVER,
                GamePhase.PAUSED,
                GamePhase.READY,
                -> true
                GamePhase.PLAYING,
                GamePhase.BONUS_ROUND,
                -> false
            }
            lastPhase = currentPhase
            if (shouldFlush) {
                flushIfDirty()
            }
        }
    }

    fun flushIfDirty() {
        if (!isDirty) return
        store.saveHighScore(savedBestScore)
        isDirty = false
    }

    fun resetHighScore() {
        savedBestScore = 0
        isDirty = false
        store.saveHighScore(0)
    }
}
