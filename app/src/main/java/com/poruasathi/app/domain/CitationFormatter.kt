package com.poruasathi.app.domain

import com.poruasathi.app.domain.model.Citation

object CitationFormatter {

    fun formatSingle(citation: Citation, isBengali: Boolean): String {
        return if (isBengali) {
            "[${citation.bookName} · ${citation.chapter} · পৃষ্ঠা ${citation.pageNumber}]"
        } else {
            "[${citation.bookName} · ${citation.chapter} · Page ${citation.pageNumber}]"
        }
    }

    fun formatList(citations: List<Citation>, isBengali: Boolean): String {
        val unique = deduplicate(citations)
        if (unique.isEmpty()) return ""
        return unique.joinToString("\n") { "• ${formatSingle(it, isBengali)}" }
    }

    fun deduplicate(citations: List<Citation>): List<Citation> {
        return citations.distinctBy {
            "${it.bookName.trim().lowercase()}|${it.chapter.trim().lowercase()}|${it.pageNumber}"
        }
    }
}
