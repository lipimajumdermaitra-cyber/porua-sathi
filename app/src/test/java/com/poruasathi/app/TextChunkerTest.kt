package com.poruasathi.app

import com.poruasathi.app.domain.TextChunker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextChunkerTest {

    private val chunker = TextChunker(targetTokens = 60, maxTokens = 90, overlapTokens = 15)

    @Test
    fun cleanText_normalizesWhitespace() {
        val raw = "  জীবন   বিজ্ঞান\r\n\r\n\r\nকোষ হলো   জীবের একক।  "
        val cleaned = chunker.cleanText(raw)
        assertEquals("জীবন বিজ্ঞান\n\nকোষ হলো জীবের একক।", cleaned)
    }

    @Test
    fun needsOcr_detectsEmptyAndShortPages() {
        assertTrue(chunker.needsOcr(""))
        assertTrue(chunker.needsOcr("  12  \n  "))
        assertFalse(
            chunker.needsOcr(
                "কোষ হলো সকল জীবদেহের গঠনগত ও কার্যগত একক। প্রতিটি জীব এক বা একাধিক কোষ দ্বারা গঠিত।"
            )
        )
    }

    @Test
    fun detectChapterHeading_findsBengaliHeading() {
        val page = "অধ্যায় ১: জীবন ও তার বৈচিত্র্য\nজীবের প্রধান বৈশিষ্ট্যসমূহ নিচে আলোচনা করা হলো।"
        val heading = chunker.detectChapterHeading(page, "Fallback")
        assertEquals("অধ্যায় ১: জীবন ও তার বৈচিত্র্য", heading)
    }

    @Test
    fun chunkPage_preservesMetadataAndSplitsLongBengaliText() {
        val sentence = "সালোকসংশ্লেষ প্রক্রিয়ায় সবুজ উদ্ভিদ সূর্যালোকের উপস্থিতিতে খাদ্য তৈরি করে। "
        val longText = sentence.repeat(18)
        val chunks = chunker.chunkPage(
            subjectId = "life_science",
            bookName = "জীবন বিজ্ঞান ও পরিবেশ",
            chapter = "অধ্যায় ৩",
            pageNumber = 42,
            rawText = longText
        )
        assertTrue("Expected multiple chunks, got ${chunks.size}", chunks.size >= 2)
        assertTrue(chunks.all { it.subjectId == "life_science" })
        assertTrue(chunks.all { it.pageNumber == 42 })
        assertTrue(chunks.all { it.chapter == "অধ্যায় ৩" })
    }
}
