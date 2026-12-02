package com.happypuppy.rootbeerrush.sim

data class StageConfig(
    val stageNumber: Int,
    val venue: VenueTheme,
    val waveInVenue: Int,
    val totalPatrons: Int,
    val spawnIntervalSec: Float,
    val maxConcurrentPatrons: Int,
    val patronSpeed: Float,
    val pushbackDist: Float,
    val drinkDurationSec: Float,
    val emptyMugSpeed: Float,
    val tipChance: Float,
    val triggersBonusAfter: Boolean,
)

object VenueCatalog {
    private val VENUES = VenueTheme.entries

    fun forStage(stageNumber: Int): StageConfig {
        val safeStage = stageNumber.coerceAtLeast(1)
        val zeroBased = safeStage - 1
        val loop = zeroBased / 8
        val indexInLoop = zeroBased % 8
        val venueIndex = indexInLoop / 2
        val waveInVenue = (indexInLoop % 2) + 1
        val venue = VENUES[venueIndex]

        val loopSpeedScale = (1f + loop * 0.12f).coerceAtMost(1.65f)
        val basePatrons = 10 + indexInLoop * 2 + loop * 3
        val totalPatrons = basePatrons.coerceAtMost(32)
        val spawnInterval = (2.15f - indexInLoop * 0.12f - loop * 0.14f).coerceAtLeast(0.85f)
        val maxConcurrent = (5 + indexInLoop / 2 + loop).coerceAtMost(11)
        val patronSpeed = (0.044f + venueIndex * 0.006f + (waveInVenue - 1) * 0.004f) * loopSpeedScale
        val pushbackDist = (0.34f - venueIndex * 0.015f).coerceAtLeast(0.27f)
        val drinkDuration = (1.65f - indexInLoop * 0.06f - loop * 0.08f).coerceAtLeast(0.95f)
        val emptyMugSpeed = (0.38f + venueIndex * 0.03f + loop * 0.03f).coerceAtMost(0.58f)
        val tipChance = (0.28f + venueIndex * 0.02f).coerceAtMost(0.36f)
        val triggersBonusAfter = (waveInVenue == 2)

        return StageConfig(
            stageNumber = safeStage,
            venue = venue,
            waveInVenue = waveInVenue,
            totalPatrons = totalPatrons,
            spawnIntervalSec = spawnInterval,
            maxConcurrentPatrons = maxConcurrent,
            patronSpeed = patronSpeed,
            pushbackDist = pushbackDist,
            drinkDurationSec = drinkDuration,
            emptyMugSpeed = emptyMugSpeed,
            tipChance = tipChance,
            triggersBonusAfter = triggersBonusAfter,
        )
    }
}
