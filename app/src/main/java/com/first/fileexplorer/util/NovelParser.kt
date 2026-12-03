package com.first.fileexplorer.util

sealed interface NovelBlock {
    data class Text(val value: String) : NovelBlock
    data class Image(val id: String) : NovelBlock
}

data class NovelChapter(
    val title: String,
    val blocks: List<NovelBlock>,
)

/** 把随手写的文本整理成适合小说阅读器展示的章节与正文块。 */
object NovelParser {
    private val chapterPattern = Regex(
        """^\s*(?:#{1,3}\s*)?(?:第[〇零一二三四五六七八九十百千万两\d]+[章节回卷篇部折集][^\n]{0,30}|Chapter\s+\d+[^\n]{0,30})\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val imagePattern = Regex("""^\s*\[\[img:([^\]\s]+)\]\]\s*$""")
    private val markerPattern = Regex("""\[\[img:[^\]\s]+\]\]""")

    fun parse(text: String): List<NovelChapter> {
        val chapters = mutableListOf<ChapterBuilder>()
        var paragraph = StringBuilder()

        fun currentChapter() = chapters.lastOrNull()

        fun flushParagraph() {
            val value = paragraph.toString().trim()
            if (value.isNotBlank()) currentChapter()?.blocks?.add(NovelBlock.Text(value))
            paragraph.setLength(0)
        }

        fun appendImage(id: String) {
            flushParagraph()
            currentChapter()?.blocks?.add(NovelBlock.Image(id))
        }

        fun startChapter(title: String) {
            flushParagraph()
            chapters.add(ChapterBuilder(title))
        }

        startChapter("正文")
        text.replace("\r\n", "\n").split("\n").forEach { rawLine ->
            val line = rawLine.trim()
            val imageMatch = imagePattern.matchEntire(line)
            when {
                chapterPattern.matches(line) -> startChapter(line)
                imageMatch != null -> appendImage(imageMatch.groupValues[1])
                line.isEmpty() -> flushParagraph()
                else -> {
                    if (paragraph.isNotEmpty()) paragraph.append('\n')
                    paragraph.append(line)
                }
            }
        }
        flushParagraph()
        return chapters.map { NovelChapter(it.title, it.blocks.toList()) }
            .filter { it.blocks.isNotEmpty() }
            .ifEmpty { listOf(NovelChapter("正文", listOf(NovelBlock.Text("（还没有正文，去写点什么吧。）")))) }
    }

    private class ChapterBuilder(val title: String) {
        val blocks = mutableListOf<NovelBlock>()
    }

    fun wordCount(text: String): Int =
        markerPattern.replace(text, "").count { !it.isWhitespace() }

    fun hasInlineImages(text: String): Boolean = markerPattern.containsMatchIn(text)

    /** 没有手写简介时，用正文开头自动生成一段摘要。 */
    fun excerpt(text: String, maxChars: Int = 120): String {
        val plain = markerPattern.replace(text, " ")
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
        if (plain.length <= maxChars) return plain
        return plain.take(maxChars).trimEnd() + "…"
    }
}
