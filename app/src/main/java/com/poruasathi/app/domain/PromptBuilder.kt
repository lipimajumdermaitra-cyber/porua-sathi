package com.poruasathi.app.domain

import com.poruasathi.app.domain.model.RetrievedChunk

/**
 * Builds strictly grounded system and user prompts for Gemini REST calls.
 */
object PromptBuilder {

    const val STRICT_SYSTEM_PROMPT = """
You are "Porua Sathi" (পড়ুয়া সাথী), a friendly, patient study tutor for West Bengal Board (WBBSE) Class 9 students (age 14–15).

STRICT GROUNDING RULES:
1. Answer ONLY using the provided textbook context chunks below. Do NOT use outside knowledge or invent facts.
2. If the provided context does not contain enough information to answer, clearly state that the answer is not present in the uploaded textbook pages.
3. Always cite the exact source chunks you used in the format: [Book Name · Chapter · Page X].
4. Reply in the SAME language the student used (Bengali if asked in Bengali, English if asked in English).
5. For Mathematics and Science questions, show clear step-by-step working.
6. Use clear, student-friendly language suitable for a 14–15 year old.
"""

    fun buildContextBlock(chunks: List<RetrievedChunk>): String {
        return chunks.mapIndexed { index, item ->
            val c = item.chunk
            """
            --- SOURCE ${index + 1}: [${c.bookName} · ${c.chapter} · Page ${c.pageNumber}] ---
            ${c.content}
            """.trimIndent()
        }.joinToString("\n\n")
    }

    fun buildDoubtPrompt(question: String, chunks: List<RetrievedChunk>): String {
        return """
        TEXTBOOK CONTEXT:
        ${buildContextBlock(chunks)}

        STUDENT QUESTION:
        $question

        Give a clear, step-by-step answer strictly based on the context above and include inline citations.
        """.trimIndent()
    }

    fun buildSummaryPrompt(
        subjectName: String,
        chapterName: String?,
        chunks: List<RetrievedChunk>,
        isBengali: Boolean
    ): String {
        val langInstruction = if (isBengali) "Write the response in Bengali." else "Write the response in English."
        val target = if (!chapterName.isNullOrBlank()) "$subjectName - $chapterName" else subjectName
        return """
        TEXTBOOK CONTEXT:
        ${buildContextBlock(chunks)}

        TASK:
        Create a student-friendly revision summary for: $target
        $langInstruction
        Structure your output exactly with these sections:
        SUMMARY:
        (Bullet-point short notes grounded ONLY in the context, with citations [Book · Chapter · Page X])

        KEY_TERMS:
        - term 1: short definition
        - term 2: short definition
        """.trimIndent()
    }

    fun buildQuizPrompt(
        subjectName: String,
        chapterName: String?,
        chunks: List<RetrievedChunk>,
        isBengali: Boolean
    ): String {
        val langInstruction = if (isBengali) "Write all questions, options, and explanations in Bengali." else "Write all questions, options, and explanations in English."
        val target = if (!chapterName.isNullOrBlank()) "$subjectName - $chapterName" else subjectName
        return """
        TEXTBOOK CONTEXT:
        ${buildContextBlock(chunks)}

        TASK:
        Generate 4 multiple-choice questions (type "MCQ") and 1 short-answer question (type "SHORT") strictly from the context for: $target.
        $langInstruction
        Return ONLY valid JSON array with no markdown fences, matching this schema:
        [
          {
            "question": "...",
            "type": "MCQ",
            "options": ["A", "B", "C", "D"],
            "correctIndex": 0,
            "modelAnswer": "",
            "explanation": "... [Book · Chapter · Page X]",
            "topic": "short topic name",
            "citations": [{"bookName": "...", "chapter": "...", "pageNumber": 1}]
          }
        ]
        """.trimIndent()
    }

    fun isMostlyBengali(text: String): Boolean {
        val letters = text.count { it.isLetter() || it in '\u0980'..'\u09FF' }
        if (letters == 0) return true
        val bn = text.count { it in '\u0980'..'\u09FF' }
        return bn >= letters / 4
    }
}
