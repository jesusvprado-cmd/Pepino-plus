package com.shieldstream.tv.watchnext

import android.content.Intent
import android.os.SystemClock
import com.shieldstream.tv.domain.EpisodeTarget
import com.shieldstream.tv.model.MediaType

data class WatchNextRequest(
    val profileId: String,
    val type: MediaType,
    val mediaId: String,
    val target: EpisodeTarget?,
    val requestedAtNs: Long = SystemClock.elapsedRealtimeNanos(),
) {
    /** Pasó demasiado tiempo desde que se pulsó en el inicio de Android TV: ya no se espera que empiece nada solo. */
    fun isStale(nowNs: Long = SystemClock.elapsedRealtimeNanos()): Boolean = nowNs - requestedAtNs > MAX_AGE_NS

    private companion object {
        const val MAX_AGE_NS = 2 * 60 * 1_000_000_000L
    }
}

/**
 * Pantallas que se cierran para atender «Seguir viendo» de Android TV: todas las que se abren sobre el Inicio. En las de
 * entrada (primera configuración, «¿Quién está viendo?» y la carga del perfil) se espera a llegar al Inicio. Antes era una
 * lista corta y, desde Descargas o un actor, la reproducción empezaba sola más tarde, al volver al Inicio.
 */
internal fun watchNextInterrupts(route: String?): Boolean = route != null && route !in WATCH_NEXT_WAIT_ROUTES

private val WATCH_NEXT_WAIT_ROUTES = setOf("main", "setup", "phone_setup", "profiles", "profile_loading")

internal fun parseWatchNextRequest(intent: Intent): WatchNextRequest? {
    if (intent.action != Intent.ACTION_VIEW) return null
    // Reabrir la app desde «recientes» repite el intent con que se abrió: no es que se haya vuelto a pulsar.
    if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val uri = intent.data ?: return null
    if (uri.scheme != "shieldstream" || uri.host != "resume") return null

    val path = uri.pathSegments
    if (path.size != 2) return null
    val type = when (path[0].lowercase()) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.TV
        else -> return null
    }
    val mediaId = path[1].takeIf { it.isNotBlank() } ?: return null
    val profileId = uri.getQueryParameter("profile")?.takeIf { it.isNotBlank() } ?: return null

    val season = uri.getQueryParameter("season")?.toIntOrNull()
    val episode = uri.getQueryParameter("episode")?.toIntOrNull()
    val target = when (type) {
        MediaType.MOVIE -> null
        MediaType.TV -> EpisodeTarget(
            season = season?.takeIf { it >= 0 } ?: return null,
            number = episode?.takeIf { it > 0 } ?: return null,
        )
    }

    return WatchNextRequest(profileId, type, mediaId, target)
}
