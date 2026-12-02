package com.happypuppy.rootbeerrush.audio

import com.happypuppy.rootbeerrush.sim.GamePhase
import com.happypuppy.rootbeerrush.sim.LifeLossReason
import com.happypuppy.rootbeerrush.sim.TapperEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TapperAudioControllerTest {

    private data class PlayedCall(
        val name: String,
        val volume: Float,
        val pitch: Float,
        val pan: Float,
    )

    private class FakeAudioBackend : AudioBackend {
        val loadedSoundPaths = mutableListOf<String>()
        val played = mutableListOf<PlayedCall>()
        val vibrations = mutableListOf<Int>()
        var isMusicActive = false
        var stopAllCount = 0
        var nowMillis = 1_000L

        override fun loadSound(path: String): Boolean {
            loadedSoundPaths += path
            return true
        }

        override fun playSound(name: String, volume: Float, pitch: Float, pan: Float) {
            played += PlayedCall(name, volume, pitch, pan)
        }

        override fun stopAllSounds() {
            stopAllCount++
        }

        override fun loadMusic(path: String, volume: Float) = Unit

        override fun setMusicPlaying(playing: Boolean) {
            isMusicActive = playing
        }

        override fun vibrate(ms: Int) {
            vibrations += ms
        }

        override fun nowMs(): Long = nowMillis

        override fun dispose() = Unit
    }

    private fun newController(seed: Int = 7): Pair<TapperAudioController, FakeAudioBackend> {
        val backend = FakeAudioBackend()
        val controller = TapperAudioController(backend, Random(seed)).apply {
            load()
        }
        return controller to backend
    }

    @Test
    fun loadsAllRequiredSfxAssets() {
        val (_, backend) = newController()
        val expectedPaths = TapperAudioController.REQUIRED_SFX_NAMES.map { "sfx/$it.wav" }
        assertEquals(expectedPaths, backend.loadedSoundPaths)
    }

    @Test
    fun fullMugShatterAndLifeLostOnSameFrameDelaysLifeLostUntilShatterLeads() {
        val (controller, backend) = newController()
        controller.handleEvents(
            listOf(
                TapperEvent.MugShattered(barIndex = 0, x = 0.02f),
                TapperEvent.LifeLost(LifeLossReason.FULL_MUG_SHATTERED, barIndex = 0, x = 0.02f),
            )
        )

        assertEquals(1, backend.played.size)
        val first = backend.played.single()
        assertTrue(first.name in TapperAudioController.SHATTER_VARIANTS)
        assertEquals(TapperAudioController.laneXToPan(0.02f), first.pan, 0.0001f)
        assertTrue(backend.played.none { it.name == "life_lost" })

        controller.update(0.20f)
        assertTrue(backend.played.none { it.name == "life_lost" })

        controller.update(0.25f)
        assertEquals(2, backend.played.size)
        assertEquals("life_lost", backend.played[1].name)

        // Subsequent update does not replay life_lost
        controller.update(0.50f)
        assertEquals(2, backend.played.size)
    }

    @Test
    fun emptyMugDroppedDelaysLifeLostUntilShatterLeads() {
        val (controller, backend) = newController()
        controller.handleEvents(
            listOf(
                TapperEvent.MugShattered(barIndex = 2, x = 0.99f),
                TapperEvent.LifeLost(LifeLossReason.EMPTY_MUG_DROPPED, barIndex = 2, x = 0.99f),
            )
        )

        assertEquals(1, backend.played.size)
        assertTrue(backend.played[0].name in TapperAudioController.SHATTER_VARIANTS)
        assertEquals(TapperAudioController.laneXToPan(0.99f), backend.played[0].pan, 0.0001f)

        controller.update(TapperAudioController.SHATTER_TO_LIFE_LOST_DELAY_SEC + 0.02f)
        assertEquals(2, backend.played.size)
        assertEquals("life_lost", backend.played[1].name)
    }

    @Test
    fun stopAllCancelsPendingDelayedLifeLost() {
        val (controller, backend) = newController()
        controller.handleEvents(
            listOf(
                TapperEvent.MugShattered(barIndex = 1, x = 0.02f),
                TapperEvent.LifeLost(LifeLossReason.FULL_MUG_SHATTERED, barIndex = 1, x = 0.02f),
            )
        )
        controller.stopAll()
        controller.update(1.0f)

        assertEquals(1, backend.stopAllCount)
        assertTrue(backend.played.none { it.name == "life_lost" })
    }

    @Test
    fun patronReachedTapPlaysLifeLostImmediately() {
        val (controller, backend) = newController()
        controller.handleEvents(
            listOf(
                TapperEvent.LifeLost(LifeLossReason.PATRON_REACHED_TAP, barIndex = 1, x = 0.95f),
            )
        )

        assertEquals(1, backend.played.size)
        assertEquals("life_lost", backend.played[0].name)
        assertEquals(TapperAudioController.laneXToPan(0.95f), backend.played[0].pan, 0.0001f)
    }

    @Test
    fun consecutiveShatterEventsNeverRepeatSameVariantInARow() {
        val (controller, backend) = newController(seed = 123)
        repeat(15) { i ->
            backend.nowMillis += 200L
            controller.handleEvents(listOf(TapperEvent.MugShattered(barIndex = i % 4, x = 0.02f)))
        }
        assertEquals(15, backend.played.size)
        for (i in 1 until backend.played.size) {
            assertNotEquals(backend.played[i - 1].name, backend.played[i].name)
        }
    }

    @Test
    fun bonusAndProgressionEventsRouteToDistinctCues() {
        val (controller, backend) = newController()
        controller.updateMusicForPhase(GamePhase.PLAYING, modalOpen = false)
        assertTrue(backend.isMusicActive)

        controller.handleEvents(
            listOf(
                TapperEvent.BonusResult(won = false, points = 0, slotIndex = 1),
                TapperEvent.BonusResult(won = true, points = 3000, slotIndex = 2),
                TapperEvent.ExtraLife,
            )
        )
        backend.nowMillis += 150L
        controller.handleEvents(
            listOf(
                TapperEvent.StageCleared(stageNumber = 1, bonusPoints = 1000),
                TapperEvent.GameOver,
            )
        )

        assertEquals(
            listOf("soda_fizz", "stage_clear", "extra_life", "stage_clear", "game_over"),
            backend.played.map { it.name },
        )
        assertFalse(backend.isMusicActive)
    }

    @Test
    fun stereoPanMappingPitchJitterBoundsCooldownAndMute() {
        assertEquals(-0.45f, TapperAudioController.laneXToPan(0.0f), 0.0001f)
        assertEquals(0.0f, TapperAudioController.laneXToPan(0.5f), 0.0001f)
        assertEquals(0.45f, TapperAudioController.laneXToPan(1.0f), 0.0001f)

        val (controller, backend) = newController()
        controller.handleEvents(
            listOf(
                TapperEvent.BonusSwapTick,
                TapperEvent.BonusSwapTick, // within 40ms cooldown -> suppressed
            )
        )
        assertEquals(1, backend.played.size)
        assertTrue(backend.played[0].pitch in 0.5f..2.0f)

        backend.nowMillis += 50L
        controller.soundEnabled = false
        controller.handleEvents(listOf(TapperEvent.PourStart(0)))
        assertEquals(1, backend.played.size)
    }
}
