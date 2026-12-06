package com.lecrit.frenchreader.util

import org.junit.Assert.assertEquals
import org.junit.Test

class EInkPaginationTest {

    @Test
    fun `page step keeps 88 percent overlap and clamps next and prev offsets`() {
        val viewport = 1000
        assertEquals(880, EInkPagination.computePageStep(viewport))

        val maxOffset = 2000
        assertEquals(880, EInkPagination.computeNextOffset(0, maxOffset, viewport))
        assertEquals(1760, EInkPagination.computeNextOffset(880, maxOffset, viewport))
        assertEquals(2000, EInkPagination.computeNextOffset(1760, maxOffset, viewport))

        assertEquals(880, EInkPagination.computePrevOffset(1760, viewport))
        assertEquals(0, EInkPagination.computePrevOffset(500, viewport))
    }

    @Test
    fun `computePageInfo reports accurate 1-based page numbers`() {
        val viewport = 1000
        val maxOffset = 2000 // step = 880 -> ceil(2000/880)=3 -> total 4 pages

        assertEquals(1 to 4, EInkPagination.computePageInfo(0, maxOffset, viewport))
        assertEquals(2 to 4, EInkPagination.computePageInfo(880, maxOffset, viewport))
        assertEquals(3 to 4, EInkPagination.computePageInfo(1760, maxOffset, viewport))
        assertEquals(4 to 4, EInkPagination.computePageInfo(2000, maxOffset, viewport))
        assertEquals(1 to 1, EInkPagination.computePageInfo(0, 0, viewport))
    }

    @Test
    fun `list pagination slices items cleanly per page`() {
        val items = (1..12).toList()
        assertEquals(3, EInkPagination.totalListPages(items.size, 5))
        assertEquals(listOf(1, 2, 3, 4, 5), EInkPagination.slicePage(items, 0, 5))
        assertEquals(listOf(6, 7, 8, 9, 10), EInkPagination.slicePage(items, 1, 5))
        assertEquals(listOf(11, 12), EInkPagination.slicePage(items, 2, 5))
        assertEquals(listOf(11, 12), EInkPagination.slicePage(items, 99, 5))
    }
}
