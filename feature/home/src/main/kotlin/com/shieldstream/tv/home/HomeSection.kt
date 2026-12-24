package com.shieldstream.tv.home

import com.shieldstream.tv.model.CatalogRow
import com.shieldstream.tv.model.RowStyle
import com.shieldstream.tv.strings.R as StringsR

/**
 * Apartados de la ruleta del Inicio (en lugar de los géneros, que quedan en Películas y Series). Cada uno abre sus
 * filas en una pantalla como la de las categorías; los que no tienen nada (no hay nada a medias, Trakt sin
 * conectar…) no salen en la ruleta.
 */
internal enum class HomeSection(val label: Int, private val matches: (CatalogRow) -> Boolean) {
    CONTINUE(StringsR.string.home_section_continue, { it.style == RowStyle.CONTINUE || it.style == RowStyle.UP_NEXT }),
    NEW_EPISODES(StringsR.string.home_section_new_episodes, { it.style == RowStyle.NEW_EPISODES }),
    FOR_YOU(StringsR.string.home_section_for_you, { it.id == HomeViewModel.RECOMMENDATIONS_ROW_ID }),
    IN_THEATERS(StringsR.string.home_section_in_theaters, ids("now_playing")),
    NEW_MOVIES(StringsR.string.home_section_new_movies, ids("new_movies")),
    NEW_SHOWS(StringsR.string.home_section_new_shows, ids("new_tv")),
    TOP_MOVIES(StringsR.string.home_section_top_movies, ids("top10_movies", "popular_movies", "top_movies")),
    TOP_SHOWS(StringsR.string.home_section_top_shows, ids("top10_tv", "popular_tv", "top_tv")),
    ;

    /** Filas del apartado, en el orden en que llegan. */
    fun rows(all: List<CatalogRow>): List<CatalogRow> = all.filter { matches(it) && it.items.isNotEmpty() }

    /**
     * Todas como en las categorías: la carátula con el cursor centrada y a 1,22×. Seguir viendo y Nuevos episodios
     * iban sin centrar y a 1,12×, y sus carátulas parecían más pequeñas que en el resto (lo notó el dueño).
     */
    val centeredFocus: Boolean get() = true

    companion object {
        /** Los apartados que tienen algo que enseñar, en el orden de la ruleta. */
        fun available(all: List<CatalogRow>): List<HomeSection> = entries.filter { it.rows(all).isNotEmpty() }
    }
}

private fun ids(vararg ids: String): (CatalogRow) -> Boolean = { it.id in ids }
