package com.poruasathi.app.domain

import com.poruasathi.app.domain.model.TextChunkDraft
import java.text.Normalizer

/**
 * Cleans extracted/OCR'd Bengali and English textbook text and splits it into
 * overlapping chunks suitable for Gemini embeddings (~300-500 tokens).
 */
class TextChunker(
    private val targetTokens: Int = 380,
    private val maxTokens: Int = 500,
    private val overlapTokens: Int = 60
) {
    private val chapterHeadingRegex = Regex(
        pattern = """^(?:অধ্যায়|অধ্যায়|Chapter|CHAPTER|Unit|UNIT|একক|পাঠ)\s*[-:.]?\s*[0-9০-৯]+.*$""",
        option = RegexOption.IGNORE_CASE
    )

    private val whitespaceRegex = Regex("""[ \t\u00A0]+""")
    private val multipleNewlinesRegex = Regex("""\n{3,}""")

    fun cleanText(raw: String): String {
        if (raw.isBlank()) return ""
        val normalized = Normalizer.normalize(raw, Normalizer.Form.NFC)
        return normalized
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .lines()
            .joinToString("\n") { line ->
                line.replace(whitespaceRegex, " ").trim()
            }
            .replace(multipleNewlinesRegex, "\n\n")
            .trim()
    }

    /**
     * Heuristic to decide if a PDF page has usable selectable text or needs Bengali OCR.
     */
    fun needsOcr(extractedText: String, minMeaningfulChars: Int = 40): Boolean {
        val cleaned = cleanText(extractedText)
        if (cleaned.length < minMeaningfulChars) return true
        val meaningful = cleaned.count { ch ->
            ch.isLetterOrDigit() || ch in '\u0980'..'\u09FF'
        }
        return meaningful < minMeaningfulChars
    }

    /**
     * Approximate token count: Bengali words tend to use more tokens per word than English.
     * Roughly 1.4x whitespace-separated words for mixed Bengali/English text.
     */
    fun estimateTokens(text: String): Int {
        val words = text.split(Regex("""\s+""")).count { it.isNotBlank() }
        val bengaliChars = text.count { it in '\u0980'..'\u09FF' }
        return if (bengaliChars > text.length / 4) {
            (words * 1.6f).toInt().coerceAtLeast(1)
        } else {
            (words * 1.3f).toInt().coerceAtLeast(1)
        }
    }

    fun detectChapterHeading(pageText: String, fallbackChapter: String): String {
        val firstLines = cleanText(pageText).lines().take(6)
        for (line in firstLines) {
            if (line.length in 4..80 && chapterHeadingRegex.matches(line)) {
                return line
            }
        }
        return fallbackChapter
    }

    fun chunkPage(
        subjectId: String,
        bookName: String,
        chapter: String,
        pageNumber: Int,
        rawText: String,
        startingIndex: Int = 0
    ): List<TextChunkDraft> {
        val cleaned = cleanText(rawText)
        if (cleaned.isBlank()) return emptyList()

        val sentences = splitIntoSentences(cleaned)
        if (sentences.isEmpty()) return emptyList()

        val chunks = mutableListOf<TextChunkDraft>()
        val buffer = mutableListOf<String>()
        var bufferTokens = 0
        var chunkIdx = startingIndex

        fun flushBuffer() {
            val text = buffer.joinToString(" ").trim()
            if (text.isNotBlank()) {
                chunks.add(
                    TextChunkDraft(
                        subjectId = subjectId,
                        bookName = bookName,
                        chapter = chapter,
                        pageNumber = pageNumber,
                        chunkIndex = chunkIdx++,
                        content = text,
                        tokenEstimate = estimateTokens(text)
                    )
                )
            }
        }

        for (sentence in sentences) {
            val sTokens = estimateTokens(sentence)
            if (buffer.isNotEmpty() && bufferTokens + sTokens > maxTokens) {
                flushBuffer()
                // Keep trailing sentences as small overlap
                val overlapList = mutableListOf<String>()
                var overlapCount = 0
                for (prev in buffer.asReversed()) {
                    val pTokens = estimateTokens(prev)
                    if (overlapCount + pTokens <= overlapTokens) {
                        overlapList.add(0, prev)
                        overlapCount += pTokens
                    } else {
                        break
                    }
                }
                buffer.clear()
                buffer.addAll(overlapList)
                bufferTokens = overlapCount
            }

            buffer.add(sentence)
            bufferTokens += sTokens

            if (bufferTokens >= targetTokens) {
                flushBuffer()
                val overlapList = mutableListOf<String>()
                var overlapCount = 0
                for (prev in buffer.asReversed()) {
                    val pTokens = estimateTokens(prev)
                    if (overlapCount + pTokens <= overlapTokens) {
                        overlapList.add(0, prev)
                        overlapCount += pTokens
                    } else {
                        break
                    }
                }
                buffer.clear()
                buffer.addAll(overlapList)
                bufferTokens = overlapCount
            }
        }

        // Flush remaining content only if it's meaningful or we have no chunks yet
        if (buffer.isNotEmpty() && (chunks.isEmpty() || bufferTokens > overlapTokens)) {
            flushBuffer()
        }

        return chunks
    }

    private fun splitIntoSentences(text: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        for (ch in text) {
            sb.append(ch)
            if (ch == '।' || ch == '.' || ch == '?' || ch == '!' || ch == '\n') {
                val candidate = sb.toString().trim()
                if (candidate.isNotBlank()) {
                    result.add(candidate)
                }
                sb.clear()
            }
        }
        val tail = sb.toString().trim()
        if (tail.isNotBlank()) result.add(tail)
        return result
    }
}
