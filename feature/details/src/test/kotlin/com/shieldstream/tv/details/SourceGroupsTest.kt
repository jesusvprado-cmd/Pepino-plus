package com.shieldstream.tv.details

import com.shieldstream.tv.model.HdrType
import com.shieldstream.tv.model.Quality
import com.shieldstream.tv.model.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceGroupsTest {

    private fun source(id: String, cached: Boolean = true, seeders: Int = 53, languages: List<String> = listOf("ES")) = StreamSource(
        id = id,
        title = id,
        infoHash = id,
        fileIdx = null,
        magnet = "",
        quality = Quality.entries.first(),
        hdrType = HdrType.SDR,
        sizeBytes = 3_000_000_000,
        seeders = seeders,
        isCached = cached,
        languages = languages,
    )

    @Test
    fun `identical looking sources become one line`() {
        assertEquals(listOf("a", "c", "d"), tidySources(listOf(source("a"), source("b"), source("c", seeders = 9), source("d", languages = listOf("EN")))).map { it.id })
    }

    @Test
    fun `a blocked copy does not hide the one that plays`() {
        assertEquals(listOf("a", "b"), tidySources(listOf(source("a"), source("b"))) { it.id == "a" }.map { it.id })
    }

    @Test
    fun `cached sources go first and keep their order`() {
        val list = listOf(source("a", cached = false), source("b", seeders = 1), source("c", cached = false, seeders = 2), source("d", seeders = 3))
        assertEquals(listOf("b", "d", "a", "c"), tidySources(list).map { it.id })
    }

    @Test
    fun `only the first ones show unless a few are left`() {
        assertEquals(10, shownSources(111, all = false))
        assertEquals(111, shownSources(111, all = true))
        assertEquals(13, shownSources(13, all = false))
        assertEquals(4, shownSources(4, all = false))
    }
}
