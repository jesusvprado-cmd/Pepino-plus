package com.shieldstream.tv.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class AvoidSameFirstTest {

    @Test
    fun `the shared first item moves to the end`() {
        assertEquals(listOf(2, 3, 1), avoidSameFirst(listOf(1, 2, 3), 1) { a, b -> a == b })
    }

    @Test
    fun `different first, single item or no reference keep the order`() {
        assertEquals(listOf(1, 2, 3), avoidSameFirst(listOf(1, 2, 3), 9) { a, b -> a == b })
        assertEquals(listOf(1), avoidSameFirst(listOf(1), 1) { a, b -> a == b })
        assertEquals(listOf(1, 2), avoidSameFirst(listOf(1, 2), null) { a, b -> a == b })
    }
}
