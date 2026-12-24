package com.shieldstream.tv.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackRecoveryTest {

    private val network = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED

    @Test
    fun `network cuts keep the link twice and then ask for a new one`() {
        val recovery = PlaybackRecovery()

        assertEquals(listOf(false, false, true, true, true), List(5) { recovery.next(network, 1_000)?.refreshLink })
        assertNull(recovery.next(network, 1_000))
    }

    @Test
    fun `a refused link is renewed at once`() {
        assertEquals(true, PlaybackRecovery().next(PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, 0)?.refreshLink)
    }

    @Test
    fun `attempts start over only after playback moves on`() {
        val recovery = PlaybackRecovery()
        repeat(5) { recovery.next(network, 1_000) }

        assertNull(recovery.next(network, 5_000))
        assertNotNull(recovery.next(network, 60_000))
    }
}
