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
        val totalPatrons: Int
        val spawnInterval: Float
        val maxConcurrent: Int
        val patronSpeed: Float
        val pushbackDist: Float
        val drinkDuration: Float
        val emptyMugSpeed: Float

        when (safeStage) {
            1 -> {
                totalPatrons = 6
                spawnInterval = 3.00f
                maxConcurrent = 3
                patronSpeed = 0.045f
                pushbackDist = 0.24f
                drinkDuration = 1.40f
                emptyMugSpeed = 0.26f
            }
            2 -> {
                totalPatrons = 9
                spawnInterval = 2.45f
                maxConcurrent = 4
                patronSpeed = 0.054f
                pushbackDist = 0.17f
                drinkDuration = 1.35f
                emptyMugSpeed = 0.32f
            }
            else -> {
                val basePatrons = 10 + indexInLoop * 2 + loop * 3
                totalPatrons = basePatrons.coerceAtMost(32)
                spawnInterval = (2.15f - indexInLoop * 0.12f - loop * 0.14f).coerceAtLeast(0.85f)
                maxConcurrent = (5 + indexInLoop / 2 + loop).coerceAtMost(11)
                patronSpeed = (0.056f + venueIndex * 0.007f + (waveInVenue - 1) * 0.004f) * loopSpeedScale
                pushbackDist = (0.12f - venueIndex * 0.01f).coerceAtLeast(0.09f)
                drinkDuration = (1.40f - indexInLoop * 0.05f - loop * 0.07f).coerceAtLeast(0.85f)
                emptyMugSpeed = (0.38f + venueIndex * 0.03f + loop * 0.03f).coerceAtMost(0.58f)
            }
        }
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
