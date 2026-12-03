package com.first.fileexplorer

import com.first.fileexplorer.util.buildChapters
import com.first.fileexplorer.util.chapterIndexOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ComicChaptersTest {
    @Test
    fun noPanelsHasNoChapters() {
        assertTrue(buildChapters(0, 10).isEmpty())
    }

    @Test
    fun zeroPagesPerChapterKeepsSingleChapter() {
        val chapters = buildChapters(12, 0)
        assertEquals(1, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(11, chapters[0].end)
        assertEquals(12, chapters[0].pageCount)
    }

    @Test
    fun exactDivision() {
        val chapters = buildChapters(10, 5)
        assertEquals(2, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(4, chapters[0].end)
        assertEquals(5, chapters[1].start)
        assertEquals(9, chapters[1].end)
    }

    @Test
    fun lastChapterKeepsRemainder() {
        val chapters = buildChapters(10, 3)
        assertEquals(4, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(2, chapters[0].end)
        assertEquals(3, chapters[1].start)
        assertEquals(5, chapters[1].end)
        assertEquals(6, chapters[2].start)
        assertEquals(8, chapters[2].end)
        assertEquals(9, chapters[3].start)
        assertEquals(9, chapters[3].end)
        assertEquals(1, chapters[3].pageCount)
    }

    @Test
    fun pagesPerChapterLargerThanTotalGivesOneChapter() {
        val chapters = buildChapters(7, 50)
        assertEquals(1, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(6, chapters[0].end)
    }

    @Test
    fun chapterIndexForPage() {
        val chapters = buildChapters(10, 3)
        assertEquals(0, chapterIndexOf(0, chapters))
        assertEquals(0, chapterIndexOf(2, chapters))
        assertEquals(1, chapterIndexOf(3, chapters))
        assertEquals(3, chapterIndexOf(9, chapters))
        // 越界时回到第一章，避免 UI 取不到章节。
        assertEquals(0, chapterIndexOf(99, chapters))
    }
}
