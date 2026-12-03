package com.first.fileexplorer

import com.first.fileexplorer.util.buildChapters
import com.first.fileexplorer.util.buildManualChapters
import com.first.fileexplorer.util.chapterIndexOf
import com.first.fileexplorer.util.chaptersFor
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

    @Test
    fun manualChaptersSplitBySizes() {
        val chapters = buildManualChapters(5, listOf(2, 3))
        assertEquals(2, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(1, chapters[0].end)
        assertEquals(2, chapters[1].start)
        assertEquals(4, chapters[1].end)
    }

    @Test
    fun manualChaptersSkipEmptyChapter() {
        // 刚添加、还没放图片的章节不应该出现在阅读页。
        val chapters = buildManualChapters(4, listOf(2, 0, 2))
        assertEquals(2, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(2, chapters[1].start)
        assertEquals(3, chapters[1].end)
    }

    @Test
    fun manualChaptersAbsorbRemainingPages() {
        val chapters = buildManualChapters(6, listOf(2, 2))
        assertEquals(2, chapters.size)
        assertEquals(2, chapters[1].start)
        assertEquals(5, chapters[1].end)
        assertEquals(4, chapters[1].pageCount)
    }

    @Test
    fun manualChaptersClampWhenSizesExceedTotal() {
        val chapters = buildManualChapters(3, listOf(2, 5))
        assertEquals(2, chapters.size)
        assertEquals(0, chapters[0].start)
        assertEquals(1, chapters[0].end)
        assertEquals(2, chapters[1].start)
        assertEquals(2, chapters[1].end)
    }

    @Test
    fun manualSizesTakePriorityOverPagesPerChapter() {
        val manual = chaptersFor(10, 4, listOf(7, 3))
        assertEquals(2, manual.size)
        assertEquals(10, manual.sumOf { it.pageCount })
        // 没有手动章节时仍按每章页数均分。
        val auto = chaptersFor(10, 4, emptyList())
        assertEquals(3, auto.size)
    }
}
