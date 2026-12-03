package com.first.fileexplorer.util

/**
 * 漫画的一章，[start] / [end] 是分镜列表中的下标闭区间。
 */
data class ComicChapter(
    val start: Int,
    val end: Int,
) {
    val pageCount: Int get() = end - start + 1
}

/**
 * 按每章 [pagesPerChapter] 页切分章节。
 *
 * [pagesPerChapter] <= 0 表示不分章，整篇作为一章；最后一章不足页数时按实际数量收尾。
 */
fun buildChapters(total: Int, pagesPerChapter: Int): List<ComicChapter> {
    if (total <= 0) return emptyList()
    val size = if (pagesPerChapter <= 0) total else pagesPerChapter.coerceIn(1, total)
    val chapters = ArrayList<ComicChapter>((total + size - 1) / size)
    var start = 0
    while (start < total) {
        chapters += ComicChapter(start, minOf(start + size - 1, total - 1))
        start += size
    }
    return chapters
}

/** 某一页所在的章节下标；超出范围时回到第一章，避免 UI 取不到值。 */
fun chapterIndexOf(page: Int, chapters: List<ComicChapter>): Int {
    val index = chapters.indexOfFirst { page in it.start..it.end }
    return if (index >= 0) index else 0
}
