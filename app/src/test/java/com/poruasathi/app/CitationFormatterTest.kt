package com.poruasathi.app

import com.poruasathi.app.domain.CitationFormatter
import com.poruasathi.app.domain.model.Citation
import org.junit.Assert.assertEquals
import org.junit.Test

class CitationFormatterTest {

    @Test
    fun formatSingle_bengaliAndEnglish() {
        val citation = Citation("জীবন বিজ্ঞান", "অধ্যায় ১", 12)
        assertEquals("[জীবন বিজ্ঞান · অধ্যায় ১ · পৃষ্ঠা 12]", CitationFormatter.formatSingle(citation, isBengali = true))
        assertEquals("[জীবন বিজ্ঞান · অধ্যায় ১ · Page 12]", CitationFormatter.formatSingle(citation, isBengali = false))
    }

    @Test
    fun deduplicate_removesCaseInsensitiveDuplicates() {
        val list = listOf(
            Citation("Life Science", "Ch 1", 5),
            Citation("life science", "ch 1", 5),
            Citation("Life Science", "Ch 1", 6)
        )
        val unique = CitationFormatter.deduplicate(list)
        assertEquals(2, unique.size)
    }
}
