package com.shieldstream.tv.domain

/**
 * Fuentes que el perfil dejó por otra en cada película o serie (guardadas como `SourcePick`), para no volver a
 * proponerlas primero. En las series vale para toda la serie: un pack de temporada es el mismo torrent.
 */
interface SourceRejectionRepository {
    fun rejected(titleKey: String): List<String>

    fun setRejected(titleKey: String, picks: List<String>)

    companion object {
        /** «movie:1» se queda igual; «tv:serie:1:2» (episodio) pasa a «tv:serie». */
        fun titleKeyOf(progressKey: String): String =
            if (progressKey.startsWith("tv:")) progressKey.split(":").take(2).joinToString(":") else progressKey
    }
}
