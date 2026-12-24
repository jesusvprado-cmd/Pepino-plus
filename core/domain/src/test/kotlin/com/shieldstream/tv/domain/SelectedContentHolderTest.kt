package com.shieldstream.tv.domain

import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.PlaybackMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectedContentHolderTest {

    @Test
    fun `selecting an item replaces details and clears stale playback state`() {
        val holder = SelectedContentHolder()
        val next = NextEpisode("show", 2, 1, "Next")
        holder.prefetchNext(next)
        holder.playQueue(emptyList(), "Old", progressKey = "old")
        val item = item()
        val target = EpisodeTarget(2, 3)

        holder.selectItem(item, target, playImmediately = true)

        val details = holder.details.value
        assertEquals(item, details?.item)
        assertEquals(target, details?.target)
        assertEquals(true, details?.playImmediately)
        assertTrue(details?.requestedAtNs?.let { it != 0L } == true)
        assertNull(holder.playback.value)
        assertNull(holder.prefetch.value)
    }

    @Test
    fun `playback fields are published as one request`() {
        val holder = SelectedContentHolder()
        val media = PlaybackMedia(MediaType.TV, "tt1", "Show", "Show", 2026, season = 2, episode = 3)
        val next = NextEpisode("show", 2, 4, "Next")

        holder.playQueue(
            sources = emptyList(),
            label = "Show S02E03",
            progressKey = "tv:show:2:3",
            fromStart = true,
            media = media,
            next = next,
        )

        val playback = holder.playback.value
        assertEquals("Show S02E03", playback?.label)
        assertEquals("tv:show:2:3", playback?.progressKey)
        assertEquals(true, playback?.fromStart)
        assertEquals(media, playback?.media)
        assertEquals(next, playback?.next)
        assertTrue(playback?.requestedAtNs?.let { it != 0L } == true)
        assertEquals(emptyList<Nothing>(), playback?.sources)
    }

    @Test
    fun `next episode request is consumed once`() {
        val holder = SelectedContentHolder()
        val next = NextEpisode("show", 2, 4, "Next")
        holder.requestNext(next)

        assertEquals(next, holder.consumeNextRequest())
        assertNull(holder.consumeNextRequest())
    }

    @Test
    fun `sleep timer only goes to the episode it was carried to, once and not long after it ran out`() {
        val holder = SelectedContentHolder()
        val next = NextEpisode("show", 2, 4, "Next")
        val timer = CarriedSleepTimer(next, 30, System.nanoTime() + 60_000_000_000L)

        holder.carrySleepTimer(timer)
        assertEquals(timer, holder.consumeSleepTimer(2, 4))
        assertNull(holder.consumeSleepTimer(2, 4))

        holder.carrySleepTimer(timer)
        assertNull(holder.consumeSleepTimer(null, null))

        holder.carrySleepTimer(timer.copy(deadlineNs = System.nanoTime() - 600_000_000_000L))
        assertNull(holder.consumeSleepTimer(2, 4))
    }

    private fun item() = CatalogItem(
        id = "show",
        imdbId = "tt1",
        type = MediaType.TV,
        title = "Show",
        overview = "",
        posterUrl = null,
        backdropUrl = null,
        year = 2026,
        rating = null,
    )
}
