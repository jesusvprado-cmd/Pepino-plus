package com.shieldstream.tv.data.repository

import com.shieldstream.tv.model.FeaturedBadge
import com.shieldstream.tv.model.HomeFilter
import com.shieldstream.tv.model.MediaType

/** Un título de la reserva de portadas. [badge] no se enseña: dice de dónde sale (novedad, popular, muy valorada). */
internal data class BillboardPick(val type: MediaType, val id: Int, val badge: FeaturedBadge) {
    val key: String get() = "${type.name}:$id"
}

/** Títulos que salen cada día en la portada de Inicio, Películas y Series. */
internal const val BILLBOARDS_PER_DAY = 5

private typealias Slot = (BillboardPick) -> Boolean

/** La mezcla de cada día: novedades, lo popular y alguna muy valorada. */
private fun slots(filter: HomeFilter): List<Slot> {
    val new: Slot = { it.badge == FeaturedBadge.NEW }
    val popular: Slot = { it.badge != FeaturedBadge.NEW }
    val acclaimed: Slot = { it.badge == FeaturedBadge.ACCLAIMED }
    return when (filter) {
        HomeFilter.ALL -> listOf(new, popular, { it.type == MediaType.TV }, new, acclaimed)
        HomeFilter.MOVIES -> listOf(new, popular, popular, new, acclaimed)
        HomeFilter.TV -> listOf(popular, popular, popular, popular, acclaimed)
    }
}

/**
 * Las portadas de un día. Manda no repetir: primero lo que nunca ha salido y luego lo que salió hace más tiempo
 * ([lastShown], fecha ISO por título); entre iguales, lo que pide la mezcla, y al final el orden de la reserva.
 */
internal fun chooseBillboards(
    pool: List<BillboardPick>,
    filter: HomeFilter,
    lastShown: Map<String, String>,
    blocked: Set<String> = emptySet(),
): List<BillboardPick> {
    val left = pool.filterTo(ArrayList()) { it.key !in blocked }
    return slots(filter).mapNotNull { slot ->
        // minWith devuelve el primero de los empatados: el orden de la reserva.
        left.minWithOrNull(compareBy({ lastShown[it.key].orEmpty() }, { !slot(it) }))?.also { left.remove(it) }
    }
}

/**
 * Las del día para un perfil: las que tiene a medias o vistas ([blocked]) dejan su sitio a otra de la reserva y las
 * demás no se mueven.
 */
internal fun replaceBlocked(
    today: List<BillboardPick>,
    pool: List<BillboardPick>,
    lastShown: Map<String, String>,
    blocked: Set<String>,
): List<BillboardPick> {
    val used = today.mapTo(HashSet()) { it.key }
    val spare = pool.filter { it.key !in used && it.key !in blocked }.sortedBy { lastShown[it.key].orEmpty() }.iterator()
    return today.mapNotNull { pick -> if (pick.key !in blocked) pick else if (spare.hasNext()) spare.next() else null }
}

/** «etiqueta|MOVIE:12:NEW|TV:3:POPULAR». */
internal fun encodePicks(tag: String, picks: List<BillboardPick>): String =
    tag + "|" + picks.joinToString("|") { "${it.type.name}:${it.id}:${it.badge.name}" }

/** La etiqueta (semana o día) y los títulos; null si no hay nada que valga. */
internal fun decodePicks(raw: String?): Pair<String, List<BillboardPick>>? {
    val parts = raw?.split('|') ?: return null
    val picks = parts.drop(1).mapNotNull { token ->
        val (type, id, badge) = token.split(':').takeIf { it.size == 3 } ?: return@mapNotNull null
        BillboardPick(
            type = runCatching { MediaType.valueOf(type) }.getOrNull() ?: return@mapNotNull null,
            id = id.toIntOrNull() ?: return@mapNotNull null,
            badge = runCatching { FeaturedBadge.valueOf(badge) }.getOrNull() ?: return@mapNotNull null,
        )
    }
    return if (picks.isEmpty()) null else parts[0] to picks
}
