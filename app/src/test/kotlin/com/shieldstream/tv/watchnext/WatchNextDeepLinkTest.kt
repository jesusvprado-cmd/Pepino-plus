package com.shieldstream.tv.watchnext

import android.content.Intent
import android.net.Uri
import com.shieldstream.tv.domain.EpisodeTarget
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.Profile
import com.shieldstream.tv.model.WatchProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WatchNextDeepLinkTest {

    @Test
    fun `parses a movie resume request`() {
        val request = parse("shieldstream://resume/movie/603?profile=kids")

        assertEquals(MediaType.MOVIE, request?.type)
        assertEquals("603", request?.mediaId)
        assertEquals("kids", request?.profileId)
        assertNull(request?.target)
    }

    @Test
    fun `parses an episode resume request`() {
        val request = parse("shieldstream://resume/tv/1399?profile=default&season=2&episode=7")

        assertEquals(MediaType.TV, request?.type)
        assertEquals("1399", request?.mediaId)
        assertEquals(EpisodeTarget(season = 2, number = 7), request?.target)
    }

    @Test
    fun `rejects a different host`() {
        assertNull(parse("shieldstream://details/movie/603?profile=default"))
    }

    @Test
    fun `rejects a missing profile`() {
        assertNull(parse("shieldstream://resume/movie/603"))
    }

    @Test
    fun `rejects an episode without a complete valid target`() {
        assertNull(parse("shieldstream://resume/tv/1399?profile=default&season=2"))
        assertNull(parse("shieldstream://resume/tv/1399?profile=default&season=-1&episode=7"))
        assertNull(parse("shieldstream://resume/tv/1399?profile=default&season=2&episode=0"))
    }

    @Test
    fun `rejects intents that are not view actions`() {
        val intent = Intent(
            Intent.ACTION_MAIN,
            Uri.parse("shieldstream://resume/movie/603?profile=default"),
        )

        assertNull(parseWatchNextRequest(intent))
    }

    @Test
    fun `ignores the old intent when reopened from recents`() {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("shieldstream://resume/movie/603?profile=default"))
            .addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)

        assertNull(parseWatchNextRequest(intent))
    }

    @Test
    fun `closes any screen opened over home but waits on the entry screens`() {
        listOf("details", "player", "settings", "downloads", "person/{id}", "addons", "profile_edit/{id}").forEach {
            assertEquals(it, true, watchNextInterrupts(it))
        }
        listOf(null, "main", "setup", "phone_setup", "profiles", "profile_loading").forEach {
            assertEquals(it, false, watchNextInterrupts(it))
        }
    }

    @Test
    fun `an old request no longer starts playback`() {
        val request = WatchNextRequest("default", MediaType.MOVIE, "603", null, requestedAtNs = 0L)

        assertEquals(false, request.isStale(nowNs = 60_000_000_000L))
        assertEquals(true, request.isStale(nowNs = 121_000_000_000L))
    }

    @Test
    fun `a profile with pin publishes nothing on the android tv home`() {
        val open = Profile(id = "default", name = "A", avatar = 0)
        val progress = mapOf(
            WatchProgress.movieKey("603") to WatchProgress(600_000L, 6_000_000L, updatedAt = 1L),
        )

        assertEquals(1, WatchNextManager.snapshotOf(open, progress).entries.size)
        assertEquals(0, WatchNextManager.snapshotOf(open.copy(pinHash = "x"), progress).entries.size)
    }

    private fun parse(uri: String): WatchNextRequest? =
        parseWatchNextRequest(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
}
