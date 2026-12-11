package com.shieldstream.tv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HoldSeekStepTest {
    @Test
    fun `a tap moves ten seconds`() {
        assertEquals(10_000L, holdSeekStepMs(repeatCount = 0, heldMs = 0, sinceLastMs = 5_000))
    }

    @Test
    fun `holding moves smoothly and speeds up with time`() {
        val early = holdSeekStepMs(repeatCount = 3, heldMs = 600, sinceLastMs = 50)
        val late = holdSeekStepMs(repeatCount = 200, heldMs = 10_000, sinceLastMs = 50)
        assertEquals(1_500L, early) // 30 s de película por segundo
        assertEquals(15_000L, late) // 300 s por segundo
        assertTrue(early < late)
    }
}
