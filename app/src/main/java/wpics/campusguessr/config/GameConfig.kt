package wpics.campusguessr.config

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

object GameConfig {
    const val ROUNDS_PER_GAME = 3
    const val FULL_SCORE_RADIUS_M = 15.0
    const val MAX_SCORE = 5000
    const val DECAY_CONSTANT = 0.014

    fun calculateScore(distanceMeters: Double): Int {
        val effectiveDistance = max(0.0, distanceMeters - FULL_SCORE_RADIUS_M)
        return (MAX_SCORE * exp(-DECAY_CONSTANT * effectiveDistance)).roundToInt()
    }
}