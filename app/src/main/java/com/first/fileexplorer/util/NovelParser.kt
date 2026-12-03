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
        val chapters = mutableListOf<NovelChapter>()
        var paragraph = StringBuilder()

        fun flushParagraph() {
            val value = paragraph.toString().trim()
            if (value.isNotBlank()) chapters.lastOrNull()?.let { current ->
                chapters[chapters.lastIndex] = current.copy(
                    blocks = current.blocks + NovelBlock.Text(value),
                )
            }
            paragraph.setLength(0)
        }

        fun appendImage(id: String) {
            flushParagraph()
            if (chapters.isNotEmpty()) {
                val current = chapters.last()
                chapters[chapters.lastIndex] = current.copy(
                    blocks = current.blocks + NovelBlock.Image(id),
                )
            }
        }

        fun startChapter(title: String) {
            flushParagraph()
            chapters.add(NovelChapter(title, emptyList()))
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
        return chapters.filter { it.blocks.isNotEmpty() }
            .ifEmpty { listOf(NovelChapter("正文", listOf(NovelBlock.Text("（还没有正文，去写点什么吧。）")))) }
    }

    fun wordCount(text: String): Int =
        markerPattern.replace(text, "").count { !it.isWhitespace() }

    fun hasInlineImages(text: String): Boolean = markerPattern.containsMatchIn(text)
}
