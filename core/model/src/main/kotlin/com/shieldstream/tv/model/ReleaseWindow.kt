package com.shieldstream.tv.model

import java.time.LocalDate

/**
 * En qué punto está una película: ya se puede ver en casa, solo en cines, aún sin estrenar, o ya no está en cines pero
 * los buscadores no tienen nada de ella.
 */
enum class ReleaseWindow { AVAILABLE, IN_CINEMAS, UPCOMING, NO_SOURCES }

/**
 * Una fecha de estreno de TMDB: tipo 1 premier, 2 cines limitado, 3 cines, 4 digital, 5 físico, 6 TV. [festival]: su
 * nota dice que fue un festival (TMDB los apunta a menudo como «cines»). [country]: país de esa fecha (ISO, «ES»).
 */
data class ReleaseDateEntry(val type: Int, val date: LocalDate?, val festival: Boolean = false, val country: String = "")

object ReleaseWindows {
    /**
     * Si ya salió en digital, físico o TV en algún país, está disponible. Si solo en cines, «solo en cines» durante
     * [CINEMA_DAYS] días como mucho: TMDB no siempre apunta las salidas digitales de las películas viejas, y una
     * película de hace un año sí suele tener fuentes. Sin fechas pasadas pero con futuras, «aún sin estrenar».
     * Solo festivales o premieres (sin cines de verdad): no ha salido, y no caduca a los [CINEMA_DAYS] días (los cortos
     * de festival como «My Name Is Hope» nunca llegan a casa y se veían en color sin fuentes).
     * Lo «digital» de un festival tampoco cuenta: era un pase por internet («El chico al borde del mundo»).
     */
    fun classify(dates: List<ReleaseDateEntry>, today: LocalDate, hasImdb: Boolean = true): ReleaseWindow {
        val window = byDates(dates, today)
        // Sin ficha en IMDb ningún buscador la encuentra, digan lo que digan las fechas.
        return if (hasImdb || window != ReleaseWindow.AVAILABLE) window else withoutSources(dates, today)
    }

    /**
     * Las fechas dicen «disponible», pero es una suposición y hay que mirar si de verdad hay fuentes: han pasado los
     * [CINEMA_DAYS] días sin que conste una salida en casa, o solo consta en otro país («Pixie», en el Netflix de
     * Polonia; un documental eslovaco, estrenado allí hace año y medio). Con salida en España o en un país de habla
     * inglesa no se duda, ni con las de hace más de [DOUBT_DAYS] días, que serían demasiadas preguntas. Lo que ha pasado
     * hace poco por un cine o un festival de España (lo que sale en «En cines») se mira siempre, tenga los años que
     * tenga («Emiliana Gat-alana», de 2023).
     */
    fun isGuess(dates: List<ReleaseDateEntry>, today: LocalDate): Boolean {
        if (byDates(dates, today) != ReleaseWindow.AVAILABLE) return false
        val past = dates.filter { it.date != null && !it.date.isAfter(today) }
        if (past.any { it.country == "ES" && it.type in CINEMA_TYPES && !it.date!!.plusDays(CINEMA_DAYS).isBefore(today) }) return true
        if (past.any { it.type in HOME_TYPES && !it.festival && it.country in SURE_COUNTRIES }) return false
        val first = past.mapNotNull { it.date }.minOrNull() ?: return true
        return !first.plusDays(DOUBT_DAYS).isBefore(today)
    }

    /** No hay fuentes: ¿porque sigue en cines? (aunque en otro país se estrenara hace más de medio año). */
    fun withoutSources(dates: List<ReleaseDateEntry>, today: LocalDate): ReleaseWindow {
        val recent = dates.any { it.isCinema && it.date != null && !it.date.isAfter(today) && !it.date.plusDays(CINEMA_DAYS).isBefore(today) }
        return if (recent) ReleaseWindow.IN_CINEMAS else ReleaseWindow.NO_SOURCES
    }

    private val ReleaseDateEntry.isCinema get() = type in CINEMA_TYPES && !festival

    private fun byDates(dates: List<ReleaseDateEntry>, today: LocalDate): ReleaseWindow {
        val past = dates.filter { it.date != null && !it.date.isAfter(today) }
        if (past.any { it.type in HOME_TYPES && !it.festival }) return ReleaseWindow.AVAILABLE
        val cinema = past.filter { it.isCinema }.mapNotNull { it.date }.minOrNull()
        if (cinema != null) {
            return if (cinema.plusDays(CINEMA_DAYS).isBefore(today)) ReleaseWindow.AVAILABLE else ReleaseWindow.IN_CINEMAS
        }
        if (past.isNotEmpty()) return ReleaseWindow.IN_CINEMAS
        return if (dates.any { it.date != null }) ReleaseWindow.UPCOMING else ReleaseWindow.AVAILABLE
    }

    private val HOME_TYPES = setOf(4, 5, 6)
    private val CINEMA_TYPES = setOf(2, 3)
    private val SURE_COUNTRIES = setOf("ES", "US", "GB", "CA", "AU", "IE", "NZ")
    const val CINEMA_DAYS = 180L
    private const val DOUBT_DAYS = 3 * 365L
}
