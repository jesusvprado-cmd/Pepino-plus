package com.shieldstream.tv.model

enum class FeaturedBadge {
    NEW,
    POPULAR,
    SERIES_NOW,
    MOVIE_NOW,
    RISING,
    ACCLAIMED,
}

data class FeaturedItem(
    val item: CatalogItem,
    val badge: FeaturedBadge,
    val logoUrl: String?,
    val genre: String?,
    val durationText: String?,
    val certification: String?,
    /** Solo en la portada de lo último a medias: por dónde vas y cuánto queda («T3:E1 · Quedan 57 min»). */
    val resume: ContinueInfo? = null,
)

enum class Category(val forMovies: Boolean = true, val forTv: Boolean = true) {
    /** Una fila por plataforma (Netflix, Prime Video, Max, Disney+, Apple TV+) con lo incluido en su suscripción. */
    PLATFORMS,
    /** Películas en cartelera y las que llegan pronto: aquí sí salen, en gris (no se pueden ver aún). */
    IN_THEATERS(forTv = false),
    ACCLAIMED,
    CLASSICS(forTv = false),
    DRAMAS,
    THRILLERS,
    HORROR,
    MOODS,
    CRIME,
    SPANISH,
    /** Películas estrenadas este año (el título lleva el año: «Estrenos 2026»). */
    NEW_RELEASES(forTv = false),
    ACTION,
    ADVENTURE,
    BOOKS,
    COMEDY,
    HALLOWEEN,
    REALITY(forMovies = false),
    FANTASY,
    SCIFI,
    MYSTERY,
    ANIMATION,
    KIDS,
    ROMANCE,
    FAMILY,
    ANIME,
    KOREAN,
    DOCUMENTARY,
    TRUE_CRIME,
    WAR_HISTORY,
    WESTERN,
    MUSIC(forTv = false),
    ASTROLOGY,
    STANDUP,
    ;

    companion object {
        val DEFAULT_VISIBLE = setOf(PLATFORMS, IN_THEATERS, ACCLAIMED, CLASSICS, DRAMAS, SPANISH, NEW_RELEASES, ACTION, COMEDY, SCIFI, KIDS, FAMILY, DOCUMENTARY)
        val DEFAULT_HIDDEN: Set<String> = entries.filterNot { it in DEFAULT_VISIBLE }.map { it.name }.toSet()

        val KIDS_SAFE = setOf(KIDS, FAMILY)

        fun forFilter(filter: HomeFilter): List<Category> = entries.filter {
            when (filter) {
                HomeFilter.ALL -> true
                HomeFilter.MOVIES -> it.forMovies
                HomeFilter.TV -> it.forTv
            }
        }
    }
}
