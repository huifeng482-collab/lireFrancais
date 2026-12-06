package com.lecrit.frenchreader.util

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 墨水屏离散翻页计算工具（参考 EinkBro / KOReader 翻页策略）：
 * 每次翻页移动可视区域高度的 88%，保留约 1~2 行上下文重叠，防止跨页断行丢失视觉焦点。
 */
object EInkPagination {

    const val OVERLAP_RATIO = 0.88f

    fun computePageStep(viewportHeightPx: Int): Int {
        if (viewportHeightPx <= 0) return 1
        return max(1, (viewportHeightPx * OVERLAP_RATIO).roundToInt())
    }

    fun computeNextOffset(currentOffset: Int, maxOffset: Int, viewportHeightPx: Int): Int {
        if (maxOffset <= 0) return 0
        val step = computePageStep(viewportHeightPx)
        return (currentOffset + step).coerceIn(0, maxOffset)
    }

    fun computePrevOffset(currentOffset: Int, viewportHeightPx: Int): Int {
        if (currentOffset <= 0) return 0
        val step = computePageStep(viewportHeightPx)
        return (currentOffset - step).coerceAtLeast(0)
    }

    fun computePageInfo(currentOffset: Int, maxOffset: Int, viewportHeightPx: Int): Pair<Int, Int> {
        if (maxOffset <= 0 || viewportHeightPx <= 0) return 1 to 1
        val step = computePageStep(viewportHeightPx)
        val totalPages = 1 + ceil(maxOffset.toDouble() / step.toDouble()).toInt()
        val currentPage = if (currentOffset >= maxOffset) {
            totalPages
        } else {
            (1 + (currentOffset + step / 2) / step).coerceIn(1, totalPages)
        }
        return currentPage to totalPages
    }

    fun totalListPages(itemCount: Int, pageSize: Int): Int {
        if (itemCount <= 0 || pageSize <= 0) return 1
        return ceil(itemCount.toDouble() / pageSize.toDouble()).toInt().coerceAtLeast(1)
    }

    fun <T> slicePage(items: List<T>, pageIndex: Int, pageSize: Int): List<T> {
        if (items.isEmpty() || pageSize <= 0) return emptyList()
        val total = totalListPages(items.size, pageSize)
        val safePage = pageIndex.coerceIn(0, total - 1)
        val from = safePage * pageSize
        val to = (from + pageSize).coerceAtMost(items.size)
        return items.subList(from, to)
    }
}
