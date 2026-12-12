package com.manhwatracker.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterRangesTest {
    @Test fun groupsConsecutiveChapters() {
        assertEquals("1–4, 7, 9–10", ChapterRanges.label(listOf(1.0, 2.0, 3.0, 4.0, 7.0, 9.0, 10.0)))
    }

    @Test fun orderAndDuplicatesDoNotMatter() {
        assertEquals("1–3", ChapterRanges.label(listOf(3.0, 1.0, 2.0, 2.0)))
    }

    @Test fun decimalChaptersStandAlone() {
        assertEquals("11, 12.5, 13", ChapterRanges.label(listOf(11.0, 12.5, 13.0)))
    }

    @Test fun emptyAndNegative() {
        assertEquals("", ChapterRanges.label(emptyList()))
        assertEquals("", ChapterRanges.label(listOf(-1.0)))
    }

    @Test fun longListsAreCut() {
        val odd = (1..20).map { (it * 2).toDouble() }
        assertEquals("2, 4, 6, 8, 10, 12…", ChapterRanges.label(odd))
    }
}
