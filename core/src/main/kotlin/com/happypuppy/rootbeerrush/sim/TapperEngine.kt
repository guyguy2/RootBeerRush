package com.happypuppy.rootbeerrush.sim

/**
 * Fixed-timestep (60 Hz) accumulator wrapper around [TapperSimulation].
 */
class TapperEngine(
    val simulation: TapperSimulation = TapperSimulation(),
) {
    companion object {
        const val STEP = 1f / 60f
        const val MAX_DT = 0.05f
        const val MAX_SUBSTEPS = 4
    }

    private var accumulator = 0f

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, MAX_DT)
        if (simulation.phase == GamePhase.PAUSED ||
            simulation.phase == GamePhase.READY ||
            simulation.phase == GamePhase.GAME_OVER
        ) {
            accumulator = 0f
            return
        }
        accumulator += dt
        var substeps = 0
        while (accumulator >= STEP && substeps < MAX_SUBSTEPS) {
            simulation.step(STEP)
            accumulator -= STEP
            substeps++
        }
        if (substeps == MAX_SUBSTEPS && accumulator > STEP) {
            accumulator = 0f
        }
    }
}
