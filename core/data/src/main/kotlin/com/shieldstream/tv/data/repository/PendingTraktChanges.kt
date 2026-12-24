package com.shieldstream.tv.data.repository

import android.content.SharedPreferences
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Un cambio hecho en la tele que Trakt aún no ha confirmado. [at]: cuándo se hizo (no cuándo se envía). */
@Serializable
internal data class PendingTraktChange(
    val kind: Kind,
    /** Clave de Mi lista («MOVIE_1») o de progreso («movie:1», «tv:1:2:3»), según [kind]. */
    val key: String,
    val at: Long,
    val percent: Float = 0f,
) {
    @Serializable
    enum class Kind { LIST_ADD, LIST_REMOVE, HISTORY_ADD, HISTORY_REMOVE, PLAYBACK_REMOVE, PROGRESS }

    /** Del mismo asunto solo cuenta lo último: quitar algo de Mi lista anula el «añadir» que estaba en cola. */
    val slot: String
        get() = when (kind) {
            Kind.LIST_ADD, Kind.LIST_REMOVE -> "list"
            Kind.HISTORY_ADD, Kind.HISTORY_REMOVE -> "history"
            Kind.PLAYBACK_REMOVE, Kind.PROGRESS -> "playback"
        } + "|" + key
}

/** Cola en disco de cambios para Trakt, por perfil: lo hecho sin conexión no se pierde al cerrar la app. */
internal class PendingTraktChanges(private val prefs: SharedPreferences, private val json: Json) {
    private val serializer = ListSerializer(PendingTraktChange.serializer())

    @Synchronized
    fun all(profileId: String): List<PendingTraktChange> = prefs.getString(prefKey(profileId), null)
        ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }
        .orEmpty()

    @Synchronized
    fun add(profileId: String, changes: List<PendingTraktChange>) {
        if (changes.isEmpty()) return
        val slots = changes.map { it.slot }.toSet()
        store(profileId, all(profileId).filterNot { it.slot in slots } + changes)
    }

    /** Quita solo esos cambios exactos: si mientras se enviaban llegó otro más nuevo, se queda. */
    @Synchronized
    fun remove(profileId: String, done: Collection<PendingTraktChange>) {
        val sent = done.toSet()
        store(profileId, all(profileId).filterNot { it in sent })
    }

    /** Olvida los «a medias» pendientes de estos títulos (ya se vieron, o se marcó otra cosa después). */
    @Synchronized
    fun dropPlayback(profileId: String, keys: Collection<String>) {
        val slots = keys.map { "playback|$it" }.toSet()
        store(profileId, all(profileId).filterNot { it.slot in slots })
    }

    private fun store(profileId: String, changes: List<PendingTraktChange>) {
        if (changes == all(profileId)) return
        prefs.edit().apply {
            if (changes.isEmpty()) {
                remove(prefKey(profileId))
            } else {
                putString(prefKey(profileId), json.encodeToString(serializer, changes.takeLast(MAX_CHANGES)))
            }
        }.apply()
    }

    companion object {
        fun prefKey(profileId: String) = "pending_$profileId"
        private const val MAX_CHANGES = 2_000
    }
}
