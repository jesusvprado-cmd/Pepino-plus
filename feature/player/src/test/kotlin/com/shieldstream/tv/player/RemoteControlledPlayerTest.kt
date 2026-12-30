package com.shieldstream.tv.player

import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Lo que el Asistente o el móvil pueden hacer con lo que suena. */
@RunWith(RobolectricTestRunner::class)
class RemoteControlledPlayerTest {
    private val inner = FakePlayer()
    private var nexts = 0
    private var stops = 0

    private fun remote(hasNext: Boolean = true) =
        RemoteControlledPlayer(inner, onNext = if (hasNext) ({ nexts++; Unit }) else null, onStop = { stops++ })

    @Test
    fun `pause and seek reach the player`() {
        val remote = remote()
        remote.pause()
        assertFalse(inner.playWhenReady)
        remote.seekTo(90_000L)
        assertEquals(90_000L, inner.soughtTo)
    }

    @Test
    fun `next opens the next episode as the app does`() {
        val remote = remote()
        assertTrue(remote.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT))
        remote.seekToNext()
        assertEquals(1, nexts)
    }

    @Test
    fun `without a next episode next is not offered`() {
        val remote = remote(hasNext = false)
        assertFalse(remote.isCommandAvailable(Player.COMMAND_SEEK_TO_NEXT))
        remote.seekToNext()
        assertEquals(0, nexts)
    }

    @Test
    fun `stop closes the screen instead of leaving it black`() {
        remote().stop()
        assertEquals(1, stops)
        assertEquals(Player.STATE_READY, inner.playbackState)
    }

    @Test
    fun `nobody outside can change what is playing or its speed`() {
        val remote = remote()
        assertFalse(remote.isCommandAvailable(Player.COMMAND_SET_MEDIA_ITEM))
        assertFalse(remote.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS))
        assertFalse(remote.isCommandAvailable(Player.COMMAND_SET_SPEED_AND_PITCH))
        assertFalse(remote.isCommandAvailable(Player.COMMAND_SET_TRACK_SELECTION_PARAMETERS))
    }

    private class FakePlayer : SimpleBasePlayer(Looper.getMainLooper()) {
        private var playing = true
        var soughtTo = 0L

        override fun getState(): State = State.Builder()
            .setAvailableCommands(Player.Commands.Builder().addAllCommands().build())
            .setPlaylist(
                listOf(
                    MediaItemData.Builder("uid").setMediaItem(MediaItem.EMPTY).setDurationUs(600_000_000L).setIsSeekable(true).build(),
                ),
            )
            .setPlaybackState(Player.STATE_READY)
            .setPlayWhenReady(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs(soughtTo)
            .build()

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            playing = playWhenReady
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
            soughtTo = positionMs
            return Futures.immediateVoidFuture()
        }
    }
}
