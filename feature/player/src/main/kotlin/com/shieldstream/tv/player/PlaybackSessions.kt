package com.shieldstream.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sesión multimedia de lo que suena: con ella el Asistente («pausa», «avanza dos minutos», «siguiente») y el mando del
 * móvil controlan el reproductor. Dura lo que dura cada ExoPlayer y se cierra antes que él.
 */
@Singleton
class PlaybackSessions @Inject constructor(@ApplicationContext private val context: Context) {
    private val ids = AtomicInteger()

    /** [onNext]: null si no hay episodio siguiente. Devuelve cómo cerrarla. */
    @OptIn(UnstableApi::class)
    fun open(player: Player, onNext: (() -> Unit)?, onStop: () -> Unit): () -> Unit {
        // Cada una con su nombre: al pasar de episodio la nueva puede abrirse antes de cerrarse la anterior.
        val session = MediaSession.Builder(context, RemoteControlledPlayer(player, onNext, onStop))
            .setId("pepino-${ids.incrementAndGet()}")
            .build()
        return session::release
    }
}

/**
 * Lo que se deja hacer desde fuera: pausar, seguir, moverse, pasar de episodio y parar. Nada de cambiar qué suena, las
 * pistas o la velocidad, que llevan su propia lógica en [PlayerViewModel].
 */
@OptIn(UnstableApi::class)
internal class RemoteControlledPlayer(
    player: Player,
    private val onNext: (() -> Unit)?,
    private val onStop: () -> Unit,
) : ForwardingSimpleBasePlayer(player) {

    private val commands = Player.Commands.Builder()
        .addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_STOP,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA,
        )
        .addIf(Player.COMMAND_SEEK_TO_NEXT, onNext != null)
        .addIf(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM, onNext != null)
        .build()

    override fun getState(): State = super.getState().buildUpon().setAvailableCommands(commands).build()

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        if (seekCommand != Player.COMMAND_SEEK_TO_NEXT && seekCommand != Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM) {
            return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
        }
        onNext?.invoke()
        return Futures.immediateVoidFuture()
    }

    /** Parar de verdad dejaba la pantalla en negro: se sale del reproductor, como con el botón ■ del mando. */
    override fun handleStop(): ListenableFuture<*> {
        onStop()
        return Futures.immediateVoidFuture()
    }
}
