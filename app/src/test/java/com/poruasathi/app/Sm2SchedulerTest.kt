package com.poruasathi.app

import com.poruasathi.app.domain.Sm2Scheduler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Sm2SchedulerTest {

    @Test
    fun review_goodProgressesIntervalFrom1To6ToHigher() {
        val now = 1_000_000L
        val r1 = Sm2Scheduler.review(0, 0, 2.5f, Sm2Scheduler.QUALITY_GOOD, now)
        assertEquals(1, r1.repetitions)
        assertEquals(1, r1.intervalDays)

        val r2 = Sm2Scheduler.review(r1.repetitions, r1.intervalDays, r1.easeFactor, Sm2Scheduler.QUALITY_GOOD, now)
        assertEquals(2, r2.repetitions)
        assertEquals(6, r2.intervalDays)

        val r3 = Sm2Scheduler.review(r2.repetitions, r2.intervalDays, r2.easeFactor, Sm2Scheduler.QUALITY_GOOD, now)
        assertEquals(3, r3.repetitions)
        assertTrue(r3.intervalDays > 6)
    }

    @Test
    fun review_againResetsRepetitionsAndClampsEase() {
        val r = Sm2Scheduler.review(4, 20, 1.35f, Sm2Scheduler.QUALITY_AGAIN, 0L)
        assertEquals(0, r.repetitions)
        assertEquals(1, r.intervalDays)
        assertTrue(r.easeFactor >= 1.3f)
    }
}
