package com.poruasathi.app

import com.poruasathi.app.domain.StudyPlanGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class StudyPlanGeneratorTest {

    @Test
    fun generateDailySchedule_createsBalancedTasksUntilExam() {
        val today = LocalDate.of(2026, 12, 1)
        val tasks = StudyPlanGenerator.generateDailySchedule(
            examDateIso = "2026-12-06",
            subjects = listOf("life_science", "mathematics", "history"),
            today = today,
            dailySlots = 2
        )
        assertEquals(10, tasks.size)
        assertTrue(tasks.any { it.subjectId == "life_science" })
        assertTrue(tasks.any { it.subjectId == "mathematics" })
        assertTrue(tasks.any { it.subjectId == "history" })
    }
}
