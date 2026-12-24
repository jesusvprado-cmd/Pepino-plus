package com.shieldstream.tv.player

import androidx.media3.common.PlaybackException
import kotlin.math.abs

/** Siguiente intento tras un corte: cuánto esperar y si hay que pedir otro enlace de la misma fuente. */
internal data class RecoveryStep(val delayMs: Long, val refreshLink: Boolean)

/**
 * Cuántas veces y a qué ritmo se reintenta una reproducción que ya iba bien y se corta. Los intentos solo empiezan de
 * cero si la reproducción ha avanzado desde el último corte: un archivo dañado, que falla siempre en el mismo punto,
 * no se reintenta sin fin.
 */
internal class PlaybackRecovery {
    private var attempts = 0
    private var lastErrorPositionMs: Long? = null

    /** Null cuando ya no quedan intentos. */
    fun next(errorCode: Int, positionMs: Long): RecoveryStep? {
        val last = lastErrorPositionMs
        if (last == null || abs(positionMs - last) > PROGRESS_MS) attempts = 0
        lastErrorPositionMs = positionMs
        val delayMs = DELAYS_MS.getOrNull(attempts) ?: return null
        attempts++
        // Un corte de red suele arreglarse con el mismo enlace; si no, o si el servidor lo rechaza, ha caducado.
        val network = errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
            errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT
        return RecoveryStep(delayMs, refreshLink = !network || attempts > SAME_LINK_ATTEMPTS)
    }

    fun reset() {
        attempts = 0
        lastErrorPositionMs = null
    }

    private companion object {
        val DELAYS_MS = listOf(500L, 2_000L, 5_000L, 10_000L, 20_000L)
        const val SAME_LINK_ATTEMPTS = 2
        const val PROGRESS_MS = 10_000L
    }
}
