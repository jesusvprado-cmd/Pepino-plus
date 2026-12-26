package com.shieldstream.tv.model

data class PlaybackMedia(
    val type: MediaType,
    val imdbId: String?,
    val title: String,
    val originalTitle: String?,
    val year: Int?,
    val season: Int? = null,
    val episode: Int? = null,
)

data class SubtitleQuery(
    val media: PlaybackMedia,
    val language: String,
    val fileName: String?,
)

data class ExternalSubtitle(
    val provider: String,
    val id: String,
    val release: String,
    /** ISO 639-1 ("es", "en"…). */
    val language: String,
    val hearingImpaired: Boolean,
    val downloadUrl: String,
    val matchScore: Float = 0f,
)

data class SubtitleFile(
    val path: String,
    val mimeType: String,
    val language: String,
    val label: String,
    /** Marcado «es» pero el texto es latino (`SpanishVariant`). */
    val latino: Boolean = false,
)

object SubtitleLanguages {
    /** Solo español e inglés, a petición del dueño: el resto de idiomas no le interesan. */
    val all: List<String> = listOf("es", "en")

    private val wanted = setOf("es", "spa", "en", "eng")
    private val unknown = setOf("", "und", "mul", "zxx")

    /**
     * Si un subtítulo de la película se ofrece en la lista: en español, en inglés o sin idioma marcado (a veces es
     * español y el archivo no lo dice). «es-419», «en-US» o «spa» cuentan como su idioma.
     */
    fun isWanted(language: String?): Boolean {
        val code = language?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_') ?: return true
        return code in wanted || code in unknown
    }
}
