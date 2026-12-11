package com.bodymetrics.app.domain.calc

import kotlin.math.abs

/** Progress of a weight goal from an optional starting weight to a target. */
data class GoalProgress(
    val current: Double,
    val target: Double,
    val start: Double?,
    val fraction: Float?,
    val reached: Boolean,
)

object GoalProgressCalculator {

    private const val REACHED_TOLERANCE_KG = 0.05

    fun calculate(current: Double?, target: Double?, start: Double?): GoalProgress? {
        if (current == null || target == null) return null
        val direction = target - (start ?: current)
        val reached = when {
            direction > 0 -> current >= target - REACHED_TOLERANCE_KG
            direction < 0 -> current <= target + REACHED_TOLERANCE_KG
            else -> abs(current - target) <= REACHED_TOLERANCE_KG
        }
        val fraction = if (start != null && target != start) {
            ((current - start) / (target - start)).toFloat().coerceIn(0f, 1f)
        } else {
            null
        }
        return GoalProgress(
            current = current,
            target = target,
            start = start,
            fraction = if (reached) 1f else fraction,
            reached = reached,
        )
    }
}
