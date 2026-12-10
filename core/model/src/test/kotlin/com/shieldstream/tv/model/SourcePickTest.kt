package com.shieldstream.tv.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SourcePickTest {
    private fun source(id: String, title: String, fileName: String? = null, size: Long = 0L) = StreamSource(
        id = id, title = title, infoHash = id, fileIdx = null, magnet = "", quality = Quality.UNKNOWN,
        hdrType = HdrType.SDR, sizeBytes = size, seeders = null, isCached = true, fileName = fileName,
    )

    @Test
    fun `finds the same source by id`() {
        val picked = source("a:0", "Film 1080p")
        val list = listOf(source("b:0", "Other"), picked)
        assertEquals(1, SourcePick.indexIn(SourcePick.encode(picked), list))
    }

    @Test
    fun `finds it by file name when the addon gives it another id`() {
        val picked = source("aio1111", "Film", fileName = "Film.2024.2160p.mkv", size = 20_000)
        val again = listOf(source("aio2222", "Other", "Other.mkv", 5), source("aio3333", "Film", "Film.2024.2160p.mkv", 20_000))
        assertEquals(1, SourcePick.indexIn(SourcePick.encode(picked), again))
    }

    @Test
    fun `old saved ids still work and a missing source gives -1`() {
        val list = listOf(source("a:0", "A"), source("b:0", "B"))
        assertEquals(1, SourcePick.indexIn("b:0", list))
        assertEquals(-1, SourcePick.indexIn("c:0", list))
        assertEquals(-1, SourcePick.indexIn(null, list))
    }
}
