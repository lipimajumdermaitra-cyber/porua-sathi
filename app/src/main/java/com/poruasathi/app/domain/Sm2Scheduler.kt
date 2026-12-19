package com.poruasathi.app.domain

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * SM-2 spaced repetition algorithm for flashcards.
 * Quality ratings:
 * - AGAIN = 0 (forgot, reset repetition)
 * - HARD  = 3
 * - GOOD  = 4
 * - EASY  = 5
 */
object Sm2Scheduler {

    const val QUALITY_AGAIN = 0
    const val QUALITY_HARD = 3
    const val QUALITY_GOOD = 4
    const val QUALITY_EASY = 5

    private const val DAY_MS = 24L * 60L * 60L * 1000L

    data class ReviewState(
        val repetitions: Int,
        val intervalDays: Int,
        val easeFactor: Float,
        val nextReviewAtMillis: Long
    )

    fun review(
        currentRepetitions: Int,
        currentIntervalDays: Int,
        currentEaseFactor: Float,
        quality: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): ReviewState {
        val q = quality.coerceIn(0, 5)
        val newEase = max(
            1.3f,
            currentEaseFactor + (0.1f - (5 - q) * (0.08f + (5 - q) * 0.02f))
        )

        val newReps: Int
        val newInterval: Int
        if (q < 3) {
            newReps = 0
            newInterval = 1
        } else {
            newReps = currentRepetitions + 1
            newInterval = when (currentRepetitions) {
                0 -> 1
                1 -> 6
                else -> (currentIntervalDays * newEase).roundToInt().coerceAtLeast(1)
            }
        }

        val bonusDays = if (q == QUALITY_EASY && newReps > 1) {
            (newInterval * 0.3f).roundToInt()
        } else {
            0
        }
        val finalInterval = newInterval + bonusDays

        return ReviewState(
            repetitions = newReps,
            intervalDays = finalInterval,
            easeFactor = newEase,
            nextReviewAtMillis = nowMillis + finalInterval * DAY_MS
        )
    }
}
