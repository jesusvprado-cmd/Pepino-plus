package com.shieldstream.tv.home

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class MyListGridTest {

    @Test
    fun `columns follow the adaptive grid rule`() {
        assertEquals(1, gridColumns(100.dp, 140.dp, 18.dp))
        assertEquals(2, gridColumns(298.dp, 140.dp, 18.dp))
        assertEquals(1, gridColumns(297.dp, 140.dp, 18.dp))
    }

    @Test
    fun `row edges include the last poster of a partial row`() {
        assertEquals(GridEdge(first = true, last = false), gridEdge(index = 0, count = 2, columns = 10))
        assertEquals(GridEdge(first = false, last = true), gridEdge(index = 1, count = 2, columns = 10))
        assertEquals(GridEdge(first = false, last = true), gridEdge(index = 9, count = 12, columns = 10))
        assertEquals(GridEdge(first = true, last = false), gridEdge(index = 10, count = 12, columns = 10))
        assertEquals(GridEdge(first = true, last = true), gridEdge(index = 0, count = 1, columns = 10))
    }
}
