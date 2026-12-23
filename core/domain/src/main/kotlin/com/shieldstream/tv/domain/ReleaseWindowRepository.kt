package com.shieldstream.tv.domain

import com.shieldstream.tv.model.ReleaseWindow
import kotlinx.coroutines.flow.StateFlow

/**
 * Si cada película (por id de TMDB) ya se puede ver en casa o sigue solo en cines, y si cada serie («tv_<id>») ya
 * tiene algún capítulo emitido, para atenuar sus carátulas. Se pregunta a TMDB solo por las carátulas que se ven
 * ([request]) y se guarda.
 */
interface ReleaseWindowRepository {
    val windows: StateFlow<Map<String, ReleaseWindow>>

    fun request(movieId: String)

    /** Lo mismo, esperando la respuesta (lo guardado, si sigue valiendo). Null si no se pudo saber. */
    suspend fun window(movieId: String): ReleaseWindow?
}
