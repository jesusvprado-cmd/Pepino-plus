package com.shieldstream.tv.model

import java.time.LocalDate

/** En qué punto está una película: ya se puede ver en casa, solo en cines o aún sin estrenar. */
enum class ReleaseWindow { AVAILABLE, IN_CINEMAS, UPCOMING }

/**
 * Una fecha de estreno de TMDB: tipo 1 premier, 2 cines limitado, 3 cines, 4 digital, 5 físico, 6 TV. [festival]: su
 * nota dice que fue un festival (TMDB los apunta a menudo como «cines»).
 */
data class ReleaseDateEntry(val type: Int, val date: LocalDate?, val festival: Boolean = false)

object ReleaseWindows {
    /**
     * Si ya salió en digital, físico o TV en algún país, está disponible. Si solo en cines, «solo en cines» durante
     * [CINEMA_DAYS] días como mucho: TMDB no siempre apunta las salidas digitales de las películas viejas, y una
     * película de hace un año sí suele tener fuentes. Sin fechas pasadas pero con futuras, «aún sin estrenar».
     * Solo festivales o premieres (sin cines de verdad): no ha salido, y no caduca a los [CINEMA_DAYS] días (los cortos
     * de festival como «My Name Is Hope» nunca llegan a casa y se veían en color sin fuentes).
     */
    fun classify(dates: List<ReleaseDateEntry>, today: LocalDate): ReleaseWindow {
        val past = dates.filter { it.date != null && !it.date.isAfter(today) }
        if (past.any { it.type in HOME_TYPES }) return ReleaseWindow.AVAILABLE
        val cinema = past.filter { it.type in CINEMA_TYPES && !it.festival }.mapNotNull { it.date }.minOrNull()
        if (cinema != null) {
            return if (cinema.plusDays(CINEMA_DAYS).isBefore(today)) ReleaseWindow.AVAILABLE else ReleaseWindow.IN_CINEMAS
        }
        if (past.isNotEmpty()) return ReleaseWindow.IN_CINEMAS
        return if (dates.any { it.date != null }) ReleaseWindow.UPCOMING else ReleaseWindow.AVAILABLE
    }

    private val HOME_TYPES = setOf(4, 5, 6)
    private val CINEMA_TYPES = setOf(2, 3)
    const val CINEMA_DAYS = 180L
}
