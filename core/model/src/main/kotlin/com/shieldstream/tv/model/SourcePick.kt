package com.shieldstream.tv.model

/**
 * La fuente con la que se estaba viendo algo, para volver a ella al reanudar.
 *
 * Antes solo se guardaba su id, pero en algunos addons (MediaFusion, los que dan enlaces) el id sale del enlace, que
 * cambia en cada búsqueda: al volver no se reconocía y se ponía otra. Ahora se guarda también el archivo, el título y
 * el tamaño, y se busca por cualquiera de ellos. Lo guardado antes (solo el id) sigue valiendo.
 */
object SourcePick {
    private const val V2 = "v2"
    private const val SEP = "\u001F"

    fun encode(source: StreamSource): String =
        listOf(V2, source.id, source.fileName.orEmpty(), source.title, source.sizeBytes.toString()).joinToString(SEP)

    /** Posición en [sources] de la fuente guardada en [saved], o -1 si no está (todavía). */
    fun indexIn(saved: String?, sources: List<StreamSource>): Int {
        if (saved.isNullOrBlank()) return -1
        if (!saved.startsWith(V2 + SEP)) return sources.indexOfFirst { it.id == saved }
        val f = saved.split(SEP)
        val id = f.getOrNull(1).orEmpty()
        val fileName = f.getOrNull(2).orEmpty()
        val title = f.getOrNull(3).orEmpty()
        val size = f.getOrNull(4)?.toLongOrNull() ?: 0L
        sources.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { return it }
        if (fileName.isNotBlank()) {
            sources.indexOfFirst { it.fileName.equals(fileName, ignoreCase = true) && sameSize(it.sizeBytes, size) }
                .takeIf { it >= 0 }?.let { return it }
        }
        if (title.isNotBlank()) {
            sources.indexOfFirst { it.title == title && sameSize(it.sizeBytes, size) }.takeIf { it >= 0 }?.let { return it }
        }
        return -1
    }

    fun find(saved: String?, sources: List<StreamSource>): StreamSource? = sources.getOrNull(indexIn(saved, sources))

    /** True si [saved] es esta misma fuente (por id, archivo o título, como [indexIn]). */
    fun matches(saved: String?, source: StreamSource): Boolean = indexIn(saved, listOf(source)) == 0

    /**
     * Fuentes que dejaste por otra en este título (audio desincronizado, cortes...): van al final, en el mismo orden,
     * para no volver a proponerlas primero. No se ocultan.
     */
    fun demote(rejected: List<String>, sources: List<StreamSource>): List<StreamSource> {
        if (rejected.isEmpty()) return sources
        val (bad, good) = sources.partition { s -> rejected.any { matches(it, s) } }
        return good + bad
    }

    /**
     * Lista de descartadas tras cambiar a mano de [previous] a [chosen]: se añade la anterior y se perdona la elegida
     * (si vuelves a una que habías dejado, deja de estar castigada). Solo las [MAX_REJECTED] últimas.
     */
    fun afterSwitch(current: List<String>, previous: String, chosen: StreamSource): List<String> =
        (current.filterNot { matches(it, chosen) || it == previous } + previous).takeLast(MAX_REJECTED)

    const val MAX_REJECTED = 20

    /** Sin tamaño conocido en alguno de los dos, vale el nombre. */
    private fun sameSize(a: Long, b: Long) = a <= 0L || b <= 0L || a == b
}
