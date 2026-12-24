package com.shieldstream.tv.downloads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class DownloadSpaceTest {

    private val gb = 1024L * 1024 * 1024

    @Test
    fun `only what is left to download has to fit, plus the margin`() {
        assertTrue(fitsOnDisk(totalBytes = 10 * gb, haveBytes = 8 * gb, freeBytes = 3 * gb))
        assertFalse(fitsOnDisk(totalBytes = 10 * gb, haveBytes = 0, freeBytes = 3 * gb))
        assertFalse(fitsOnDisk(totalBytes = 2 * gb, haveBytes = 0, freeBytes = 2 * gb))
        assertTrue(fitsOnDisk(totalBytes = 0, haveBytes = 0, freeBytes = 0))
    }

    @Test
    fun `a full disk is told apart from a network cut`() {
        assertTrue(isDiskFull(IOException("write failed", IOException("write failed: ENOSPC (No space left on device)"))))
        assertFalse(isDiskFull(IOException("Connection reset")))
    }
}
