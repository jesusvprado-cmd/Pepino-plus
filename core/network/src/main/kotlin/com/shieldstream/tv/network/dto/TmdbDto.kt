package com.shieldstream.tv.network.dto

import kotlinx.serialization.Serializable

/** Idiomas de la India y el nepalí: con el idioma basta, porque las listas de películas de TMDB no traen el país. */
private val INDIAN_LANGUAGES = setOf("hi", "ta", "te", "ml", "kn", "bn", "mr", "pa", "gu", "or", "as", "ne")

/**
 * Turca (idioma original o país) o india (idioma, o solo de la India: una película en inglés hecha a medias con otro país
 * se queda) o nepalí, con la misma regla.
 */
internal fun isUnwantedOrigin(language: String?, countries: List<String>): Boolean =
    language == "tr" || "TR" in countries || language in INDIAN_LANGUAGES || countries.singleOrNull() in setOf("IN", "NP")

@Serializable
data class TmdbPaginated<T>(
    val page: Int = 1,
    val results: List<T> = emptyList(),
)

@Serializable
data class TmdbMovieDto(
    val id: Int = 0,
    val title: String = "",
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val release_date: String? = null,
    val vote_average: Double = 0.0,
    val genre_ids: List<Int> = emptyList(),
    val original_language: String? = null,
    val origin_country: List<String> = emptyList(),
) {
    /** Turca o india: no se enseña en el catálogo, a petición del dueño. */
    val isUnwantedOrigin: Boolean get() = isUnwantedOrigin(original_language, origin_country)
}

@Serializable
data class TmdbTvDto(
    val id: Int = 0,
    val name: String = "",
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val first_air_date: String? = null,
    val vote_average: Double = 0.0,
    val genre_ids: List<Int> = emptyList(),
    val original_language: String? = null,
    val origin_country: List<String> = emptyList(),
) {
    /** Turca o india: no se enseña en el catálogo, a petición del dueño. */
    val isUnwantedOrigin: Boolean get() = isUnwantedOrigin(original_language, origin_country)
}

@Serializable
data class TmdbSearchResponse(
    val results: List<TmdbSearchResultDto> = emptyList(),
)

@Serializable
data class TmdbSearchResultDto(
    val id: Int = 0,
    val media_type: String = "",
    val title: String? = null,
    val name: String? = null,
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val release_date: String? = null,
    val first_air_date: String? = null,
    val vote_average: Double = 0.0,
    val vote_count: Int = 0,
    val genre_ids: List<Int> = emptyList(),
    val popularity: Double = 0.0,
    val original_language: String? = null,
    val origin_country: List<String> = emptyList(),
) {
    /** Turca o india: no se enseña en el catálogo, a petición del dueño. */
    val isUnwantedOrigin: Boolean get() = isUnwantedOrigin(original_language, origin_country)
}

@Serializable
data class TmdbKeywordDto(
    val id: Int = 0,
    val name: String = "",
)

@Serializable
data class TmdbReleaseDatesDto(val results: List<TmdbReleaseCountryDto> = emptyList())

@Serializable
data class TmdbReleaseCountryDto(
    val iso_3166_1: String = "",
    val release_dates: List<TmdbReleaseDateDto> = emptyList(),
)

@Serializable
data class TmdbReleaseDateDto(
    val certification: String = "",
    val type: Int = 0,
    val release_date: String = "",
    /** Aclaración de TMDB, p. ej. «Tampere Film Festival»: los festivales se apuntan a veces como estreno en cines. */
    val note: String = "",
)

@Serializable
data class TmdbContentRatingsDto(val results: List<TmdbContentRatingDto> = emptyList())

@Serializable
data class TmdbContentRatingDto(
    val iso_3166_1: String = "",
    val rating: String = "",
)

@Serializable
data class TmdbExternalIdsDto(
    val imdb_id: String? = null,
)

@Serializable
data class TmdbGenreDto(
    val id: Int = 0,
    val name: String = "",
)

@Serializable
data class TmdbImageDto(
    val file_path: String = "",
    val iso_639_1: String? = null,
    val vote_average: Double = 0.0,
    /** País del logo (TMDB separa ya el de España, «ES», del de México, «MX»). */
    val iso_3166_1: String? = null,
)

@Serializable
data class TmdbImagesDto(
    val logos: List<TmdbImageDto> = emptyList(),
)

@Serializable
data class TmdbMovieDetailDto(
    val id: Int = 0,
    val original_title: String? = null,
    val title: String = "",
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val release_date: String? = null,
    val vote_average: Double = 0.0,
    val runtime: Int? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val tagline: String? = null,
    val imdb_id: String? = null,
    val images: TmdbImagesDto? = null,
    val translations: TmdbTranslationsDto? = null,
    val release_dates: TmdbReleaseDatesDto? = null,
    val credits: TmdbCreditsDto? = null,
    val videos: TmdbVideosDto? = null,
    val belongs_to_collection: TmdbCollectionRefDto? = null,
    val original_language: String? = null,
)

@Serializable
data class TmdbSeasonSummaryDto(
    val season_number: Int = 0,
    val name: String = "",
    val episode_count: Int = 0,
)

@Serializable
data class TmdbTvDetailDto(
    val id: Int = 0,
    val original_name: String? = null,
    val name: String = "",
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val first_air_date: String? = null,
    val vote_average: Double = 0.0,
    val episode_run_time: List<Int> = emptyList(),
    val genres: List<TmdbGenreDto> = emptyList(),
    val tagline: String? = null,
    val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    val external_ids: TmdbExternalIdsDto? = null,
    val images: TmdbImagesDto? = null,
    val translations: TmdbTranslationsDto? = null,
    val content_ratings: TmdbContentRatingsDto? = null,
    val number_of_seasons: Int = 0,
    val original_language: String? = null,
    val last_episode_to_air: TmdbEpisodeDto? = null,
    val next_episode_to_air: TmdbEpisodeDto? = null,
    val credits: TmdbCreditsDto? = null,
    val aggregate_credits: TmdbCreditsDto? = null,
    val videos: TmdbVideosDto? = null,
    val created_by: List<TmdbCrewDto> = emptyList(),
)

@Serializable
data class TmdbEpisodeDto(
    val episode_number: Int = 0,
    val season_number: Int = 0,
    val name: String = "",
    val overview: String = "",
    val still_path: String? = null,
    val runtime: Int? = null,
    val air_date: String? = null,
)

@Serializable
data class TmdbSeasonDto(
    val season_number: Int = 0,
    val episodes: List<TmdbEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbTranslationsDto(
    val translations: List<TmdbTranslationDto> = emptyList(),
)

@Serializable
data class TmdbTranslationDto(
    val iso_639_1: String = "",
    val data: TmdbTranslationDataDto? = null,
)

@Serializable
data class TmdbTranslationDataDto(
    val title: String? = null,
    val name: String? = null,
)

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto> = emptyList(),
    val crew: List<TmdbCrewDto> = emptyList(),
)

@Serializable
data class TmdbCastDto(
    val id: Int = 0,
    val name: String = "",
    val character: String? = null,
    val profile_path: String? = null,
    val order: Int = 999,
    val roles: List<TmdbRoleDto> = emptyList(),
)

@Serializable
data class TmdbRoleDto(val character: String? = null)

@Serializable
data class TmdbCrewDto(
    val id: Int = 0,
    val name: String = "",
    val job: String? = null,
    val profile_path: String? = null,
)

@Serializable
data class TmdbVideosDto(val results: List<TmdbVideoDto> = emptyList())

@Serializable
data class TmdbVideoDto(
    val key: String = "",
    val site: String = "",
    val type: String = "",
    val official: Boolean = false,
    val iso_639_1: String? = null,
    val name: String = "",
)

@Serializable
data class TmdbCollectionRefDto(
    val id: Int = 0,
    val name: String = "",
    val backdrop_path: String? = null,
)

@Serializable
data class TmdbCollectionDto(
    val id: Int = 0,
    val name: String = "",
    val overview: String = "",
    val backdrop_path: String? = null,
    val parts: List<TmdbSearchResultDto> = emptyList(),
)

@Serializable
data class TmdbPersonDto(
    val id: Int = 0,
    val name: String = "",
    val biography: String = "",
    val profile_path: String? = null,
    val known_for_department: String? = null,
    val birthday: String? = null,
    val place_of_birth: String? = null,
    val combined_credits: TmdbCombinedCreditsDto? = null,
)

@Serializable
data class TmdbCombinedCreditsDto(
    val cast: List<TmdbSearchResultDto> = emptyList(),
    val crew: List<TmdbPersonCrewCreditDto> = emptyList(),
)

@Serializable
data class TmdbPersonCrewCreditDto(
    val id: Int = 0,
    val media_type: String = "",
    val title: String? = null,
    val name: String? = null,
    val overview: String = "",
    val poster_path: String? = null,
    val backdrop_path: String? = null,
    val release_date: String? = null,
    val first_air_date: String? = null,
    val vote_average: Double = 0.0,
    val vote_count: Int = 0,
    val popularity: Double = 0.0,
    val job: String? = null,
    val genre_ids: List<Int> = emptyList(),
    val original_language: String? = null,
    val origin_country: List<String> = emptyList(),
)
