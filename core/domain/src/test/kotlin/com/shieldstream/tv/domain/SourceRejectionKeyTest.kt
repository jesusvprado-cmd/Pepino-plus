package com.shieldstream.tv.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceRejectionKeyTest {
    @Test
    fun `movies keep their key and episodes share the show key`() {
        assertEquals("movie:42", SourceRejectionRepository.titleKeyOf("movie:42"))
        assertEquals("tv:7", SourceRejectionRepository.titleKeyOf("tv:7:2:5"))
    }
}
