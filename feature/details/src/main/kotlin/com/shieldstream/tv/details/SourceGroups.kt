package com.shieldstream.tv.details

import com.shieldstream.tv.model.StreamSource

/** Fuentes que enseña cada buscador al abrirlo; el resto, con «Ver las demás». */
internal const val FIRST_SOURCES = 10

/** Con dos o tres más no merece la pena esconderlas. */
private const val FEW_MORE = 3

/**
 * Lo que enseña un buscador en «Fuentes»: las repetidas en una sola línea y las que están al instante, delante; dentro de
 * eso, el orden de «Reproducir». Solo cambia lo que se ve: el reproductor sigue teniendo todas las copias de reserva.
 */
internal fun tidySources(sources: List<StreamSource>, isBlocked: (StreamSource) -> Boolean = { false }): List<StreamSource> =
    sources.distinctBy { it.lookKey(isBlocked(it)) }.sortedByDescending { it.isCached }

/** Cuántas se ven de [total] antes de pulsar «Ver las demás». */
internal fun shownSources(total: Int, all: Boolean): Int = if (all || total <= FIRST_SOURCES + FEW_MORE) total else FIRST_SOURCES

/** Dos fuentes con la misma clave se ven iguales en la lista: misma calidad, sonido, tamaño, idiomas, semillas y rayo. */
private fun StreamSource.lookKey(blocked: Boolean): List<Any?> = listOf(
    quality, hdrType, videoCodec, audioCodecs, softwareDecode, formatSize(sizeBytes), languages.toSet(), seeders, isCached, blocked, addon,
)
