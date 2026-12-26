package com.shieldstream.tv.domain

/**
 * Recuerda la pista de audio y el subtítulo elegidos a mano para cada serie/película, por perfil.
 * En subtítulos, [SUBTITLES_OFF] significa que el usuario los apagó expresamente.
 */
interface TrackMemoryRepository {
    fun audio(mediaKey: String): String?

    fun subtitle(mediaKey: String): String?

    fun saveAudio(mediaKey: String, language: String)

    fun saveSubtitle(mediaKey: String, language: String)

    fun saveSubtitlesOff(mediaKey: String)

    /** Ajuste de sincronización del subtítulo descargado (texto opaco del reproductor), o null para olvidarlo. */
    fun subtitleTiming(mediaKey: String): String?

    fun saveSubtitleTiming(mediaKey: String, value: String?)

    companion object {
        const val SUBTITLES_OFF = "off"
    }
}
