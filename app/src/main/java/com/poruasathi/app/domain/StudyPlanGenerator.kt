package com.poruasathi.app.domain

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Creates a balanced daily study schedule leading up to an exam date.
 */
object StudyPlanGenerator {

    data class PlannedTaskDraft(
        val subjectId: String,
        val topic: String,
        val scheduledDate: String,
        val durationMinutes: Int
    )

    fun generateDailySchedule(
        examDateIso: String,
        subjects: List<String>,
        today: LocalDate = LocalDate.now(),
        dailySlots: Int = 2,
        minutesPerSlot: Int = 45
    ): List<PlannedTaskDraft> {
        if (subjects.isEmpty()) return emptyList()
        val examDate = runCatching { LocalDate.parse(examDateIso) }.getOrNull() ?: return emptyList()
        val daysUntil = ChronoUnit.DAYS.between(today, examDate).toInt().coerceIn(1, 30)

        val tasks = mutableListOf<PlannedTaskDraft>()
        var subjectCursor = 0
        for (dayOffset in 0 until daysUntil) {
            val dateStr = today.plusDays(dayOffset.toLong()).toString()
            val isRevisionDay = (dayOffset == daysUntil - 1) || (dayOffset > 0 && (dayOffset + 1) % 7 == 0)
            for (slot in 0 until dailySlots) {
                val subjectId = subjects[subjectCursor % subjects.size]
                subjectCursor++
                val topic = when {
                    isRevisionDay -> "Revision & Practice Quiz"
                    slot == 0 -> "Chapter Reading & Notes"
                    else -> "Flashcards & Problem Solving"
                }
                tasks.add(
                    PlannedTaskDraft(
                        subjectId = subjectId,
                        topic = topic,
                        scheduledDate = dateStr,
                        durationMinutes = minutesPerSlot
                    )
                )
            }
        }
        return tasks
    }
}
