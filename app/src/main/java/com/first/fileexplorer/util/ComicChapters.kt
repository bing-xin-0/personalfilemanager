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

/**
 * 手动分章：按 [sizes] 里每章的页数依次切分。
 *
 * 0 页的章节会被跳过；页数总和与 [total] 不一致时按实际数量截断，多出来的页数并入最后一章。
 */
fun buildManualChapters(total: Int, sizes: List<Int>): List<ComicChapter> {
    if (total <= 0) return emptyList()
    val chapters = ArrayList<ComicChapter>(sizes.size)
    var start = 0
    for (size in sizes) {
        if (start >= total) break
        if (size <= 0) continue
        val end = minOf(start + size, total) - 1
        chapters += ComicChapter(start, end)
        start = end + 1
    }
    if (start < total) {
        if (chapters.isEmpty()) {
            chapters += ComicChapter(0, total - 1)
        } else {
            chapters[chapters.lastIndex] = ComicChapter(chapters.last().start, total - 1)
        }
    }
    return chapters
}

/** 漫画实际使用的章节：手动分章的章节优先，否则按每章页数均分。 */
fun chaptersFor(total: Int, pagesPerChapter: Int, chapterSizes: List<Int>): List<ComicChapter> =
    if (chapterSizes.isNotEmpty()) {
        buildManualChapters(total, chapterSizes)
    } else {
        buildChapters(total, pagesPerChapter)
    }
