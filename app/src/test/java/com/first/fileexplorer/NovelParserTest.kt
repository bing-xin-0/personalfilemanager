package com.first.fileexplorer

import com.first.fileexplorer.util.NovelBlock
import com.first.fileexplorer.util.NovelParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NovelParserTest {
    @Test
    fun splitsChineseChaptersAndParagraphs() {
        val chapters = NovelParser.parse(
            """
            第一章 初见
            今天天气很好。

            我们出门了。
            第二章 再会
            后来又见面。
            """.trimIndent(),
        )
        assertEquals(2, chapters.size)
        assertEquals("第一章 初见", chapters[0].title)
        assertEquals(2, chapters[0].blocks.size)
        assertEquals(NovelBlock.Text("今天天气很好。"), chapters[0].blocks[0])
        assertEquals(NovelBlock.Text("我们出门了。"), chapters[0].blocks[1])
        assertEquals("第二章 再会", chapters[1].title)
    }

    @Test
    fun keepsInlineImagesInOrder() {
        val chapters = NovelParser.parse(
            """
            正文前
            [[img:image-1]]
            正文后
            [[img:image-2]]
            """.trimIndent(),
        )
        val blocks = chapters.single().blocks
        assertEquals(4, blocks.size)
        assertEquals(NovelBlock.Text("正文前"), blocks[0])
        assertEquals(NovelBlock.Image("image-1"), blocks[1])
        assertEquals(NovelBlock.Text("正文后"), blocks[2])
        assertEquals(NovelBlock.Image("image-2"), blocks[3])
    }

    @Test
    fun recognizesMarkdownAndEnglishChapterHeadings() {
        val chapters = NovelParser.parse(
            """
            # Chapter 1
            A short line.
            ## 第三章 归来
            回到这里。
            """.trimIndent(),
        )
        assertEquals(2, chapters.size)
        assertEquals("# Chapter 1", chapters[0].title)
        assertEquals("## 第三章 归来", chapters[1].title)
    }

    @Test
    fun wordCountIgnoresImageMarkersAndWhitespace() {
        val text = "第一章\n你好 世界\n[[img:image-1]]\n再见"
        assertEquals(9, NovelParser.wordCount(text))
        assertTrue(NovelParser.hasInlineImages(text))
        assertFalse(NovelParser.hasInlineImages("没有插图"))
    }

    @Test
    fun emptyTextFallsBackToPlaceholder() {
        val chapters = NovelParser.parse("  \n\n  ")
        assertEquals(1, chapters.size)
        assertEquals("正文", chapters[0].title)
        assertEquals(
            "（还没有正文，去写点什么吧。）",
            (chapters[0].blocks.single() as NovelBlock.Text).value,
        )
    }

    @Test
    fun excerptStripsMarkersAndCollapsesWhitespace() {
        val text = "第一章 初见\n\n今天  天气很好。\n[[img:image-1]]\n我们出门了。"
        assertEquals("第一章 初见 今天 天气很好。 我们出门了。", NovelParser.excerpt(text))
    }

    @Test
    fun excerptTruncatesLongText() {
        val excerpt = NovelParser.excerpt("一".repeat(200), maxChars = 10)
        assertEquals("一".repeat(10) + "…", excerpt)
    }
}
