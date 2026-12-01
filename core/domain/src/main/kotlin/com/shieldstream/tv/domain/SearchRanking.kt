package com.shieldstream.tv.domain

import com.shieldstream.tv.model.CatalogItem
import java.text.Normalizer

/**
 * Orden de los resultados de Buscar. TMDB ordena por su relevancia, que pesa mucho la popularidad y los títulos
 * traducidos: con «far», «Spider-Man: Lejos de casa» («Far From Home») salía antes que «Fargo».
 *
 * 1. Títulos que empiezan por lo escrito. 2. Títulos con alguna palabra que empieza por lo escrito. 3. El resto.
 * Dentro de cada grupo, primero lo que el perfil ya conoce ([knownKeys]: Mi lista, lo empezado) y luego el orden de
 * TMDB, que se respeta tal cual (orden estable).
 */
object SearchRanking {
    fun rank(query: String, items: List<CatalogItem>, knownKeys: Set<String> = emptySet()): List<CatalogItem> {
        val q = normalize(query)
        if (q.isEmpty()) return items
        return items.withIndex()
            .sortedWith(
                compareBy<IndexedValue<CatalogItem>>(
                    { tier(q, normalize(it.value.title)) },
                    { if (it.value.key in knownKeys) 0 else 1 },
                    { it.index },
                ),
            )
            .map { it.value }
    }

    private fun tier(query: String, title: String): Int = when {
        title.startsWith(query) -> 0
        title.split(WORD_SEPARATORS).any { it.startsWith(query) } -> 1
        else -> 2
    }

    /** Minúsculas y sin tildes: «Pelé» y «pele» cuentan igual. */
    internal fun normalize(text: String): String =
        Normalizer.normalize(text.trim().lowercase(), Normalizer.Form.NFD).replace(COMBINING_MARKS, "")

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
    private val WORD_SEPARATORS = Regex("[^\\p{L}\\p{N}]+")
}
