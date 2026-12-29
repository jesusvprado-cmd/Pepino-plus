package com.shieldstream.tv.data.repository

import com.shieldstream.tv.model.CatalogItem
import com.shieldstream.tv.model.MediaType
import com.shieldstream.tv.model.TitleLogos
import com.shieldstream.tv.network.dto.TmdbImageDto
import com.shieldstream.tv.network.dto.TmdbImagesDto
import com.shieldstream.tv.network.dto.TmdbMovieDto
import com.shieldstream.tv.network.dto.TmdbSearchResultDto
import com.shieldstream.tv.network.dto.TmdbTvDto
import com.shieldstream.tv.strings.Texts
import com.shieldstream.tv.strings.tmdbGenreResource

internal object TmdbImages {
    private const val ROOT = "https://image.tmdb.org/t/p"

    /** Idiomas que no se escriben con el alfabeto latino. */
    private val NON_LATIN_LANGUAGES =
        setOf("ja", "ko", "zh", "cn", "hi", "ru", "uk", "ar", "fa", "he", "th", "el", "bn", "ta", "te", "ml", "bg", "sr", "ka")

    fun poster(path: String) = "$ROOT/w342$path"
    fun backdrop(path: String) = "$ROOT/w1280$path"
    fun still(path: String) = "$ROOT/w300$path"
    fun profile(path: String) = "$ROOT/w185$path"

    /**
     * Logo del título: el de España (español y país ES, no el de México: «Mi pobre angelito» frente a «Solo en casa»);
     * si no hay, el original, en el idioma del país de producción; luego uno sin texto, y por último cualquiera.
     * En inglés, el de EE. UU. primero.
     * Si el original no usa nuestro alfabeto (coreano, japonés…), el inglés va antes que el original; sin inglés, el
     * original (a petición del dueño: mejor eso que un título escrito). Un logo que no está ni en el idioma de la app ni
     * en inglés sale marcado ([TitleLogos]) para escribir el título en la línea de datos; no, si el título es el mismo
     * en los dos idiomas ([sameTitle]) y se puede leer.
     */
    fun logo(images: TmdbImagesDto?, languageCode: String, originalLanguage: String? = null, sameTitle: Boolean = false): String? {
        val region = if (languageCode == "en") "US" else "ES"
        val foreignScript = originalLanguage in NON_LATIN_LANGUAGES
        val best = images?.logos.orEmpty()
            .filter { it.file_path.isNotBlank() && !it.file_path.endsWith(".svg") }
            .sortedWith(
                compareBy<TmdbImageDto> {
                    val lang = it.iso_639_1
                    val country = it.iso_3166_1?.uppercase()
                    when {
                        lang == languageCode && country == region -> 0
                        // Logos antiguos de TMDB, sin país: suelen ser los del idioma sin más.
                        lang == languageCode && country.isNullOrBlank() &&
                            (originalLanguage == null || originalLanguage == languageCode) -> 0
                        foreignScript && lang == "en" -> 1
                        originalLanguage != null && lang == originalLanguage -> 2
                        lang == null -> 3
                        lang == languageCode && country.isNullOrBlank() -> 4
                        lang == "en" -> 5
                        else -> 6
                    }
                }.thenByDescending { it.vote_average },
            )
            .firstOrNull()
        // Para ver qué logos llegan y cuál se elige (TMDB marca el país: ES, MX…).
        runCatching {
            android.util.Log.i(
                "Logo",
                "LOGO_PICK original=$originalLanguage ui=$languageCode chosen=${best?.iso_639_1}-${best?.iso_3166_1} " +
                    "options=${images?.logos.orEmpty().take(8).joinToString { "${it.iso_639_1}-${it.iso_3166_1}" }}",
            )
        }
        if (best == null) return null
        val url = "$ROOT/w500${best.file_path}"
        val lang = best.iso_639_1
        val readable = lang == languageCode || lang == "en" || (!foreignScript && (lang == null || sameTitle))
        return if (readable) url else TitleLogos.markOriginal(url)
    }
}

/**
 * Nombre del género en el idioma de la app. TMDB deja en inglés algunos géneros de series aunque se pida en
 * castellano («Sci-Fi & Fantasy», «Action & Adventure»): se usa la tabla propia por número y, si no lo conoce, el
 * nombre que mande TMDB.
 */
internal fun Texts.tmdbGenre(id: Int, name: String): String = tmdbGenreResource(id)?.let { get(it) } ?: name

internal fun TmdbMovieDto.toCatalogItem() = CatalogItem(
    id = id.toString(),
    imdbId = null,
    type = MediaType.MOVIE,
    title = title,
    overview = overview,
    posterUrl = poster_path?.let(TmdbImages::poster),
    backdropUrl = backdrop_path?.let(TmdbImages::backdrop),
    year = release_date?.take(4)?.toIntOrNull(),
    rating = vote_average.toFloat(),
    genreIds = genre_ids,
)

internal fun TmdbTvDto.toCatalogItem() = CatalogItem(
    id = id.toString(),
    imdbId = null,
    type = MediaType.TV,
    title = name,
    overview = overview,
    posterUrl = poster_path?.let(TmdbImages::poster),
    backdropUrl = backdrop_path?.let(TmdbImages::backdrop),
    year = first_air_date?.take(4)?.toIntOrNull(),
    rating = vote_average.toFloat(),
    genreIds = genre_ids,
)

internal fun TmdbSearchResultDto.toCatalogItemOrNull(): CatalogItem? {
    val type = when (media_type) {
        "movie" -> MediaType.MOVIE
        "tv" -> MediaType.TV
        else -> return null
    }
    return CatalogItem(
        id = id.toString(),
        imdbId = null,
        type = type,
        title = title ?: name ?: "",
        overview = overview,
        posterUrl = poster_path?.let(TmdbImages::poster),
        backdropUrl = backdrop_path?.let(TmdbImages::backdrop),
        year = (release_date ?: first_air_date)?.take(4)?.toIntOrNull(),
        rating = vote_average.toFloat(),
        genreIds = genre_ids,
    )
}
