package com.shieldstream.tv.model

/**
 * Pista de audio o subtítulo elegida a mano para un título, para volver a ponerla al reanudar.
 *
 * Antes solo se guardaba el idioma: con castellano y latino (los dos «es») o con subtítulos forzados y completos se
 * volvía a la pista equivocada, y un subtítulo descargado no se recordaba. Ahora se guarda la pista entera y se busca
 * la que más se le parece en el archivo que se abra (puede ser otra fuente).
 */
sealed interface TrackChoice {
    /** Una pista del propio archivo. */
    data class Embedded(
        val language: String?,
        val label: String? = null,
        val forced: Boolean = false,
        val mimeType: String? = null,
        val channels: Int = 0,
        /** Qué número era entre las pistas de su idioma (0 = la primera): hay archivos con dos iguales. */
        val ordinal: Int = -1,
    ) : TrackChoice

    /** Un subtítulo descargado de internet. */
    data class External(val subtitle: ExternalSubtitle) : TrackChoice

    /** Subtítulos apagados a propósito. */
    data object Off : TrackChoice

    fun encode(): String = when (this) {
        Off -> OFF
        is Embedded -> listOf(V2, "emb", language.orEmpty(), label.orEmpty(), if (forced) "1" else "0", mimeType.orEmpty(), channels.toString(), ordinal.toString())
            .joinToString(SEP)
        is External -> with(subtitle) {
            listOf(V2, "ext", provider, id, release, language, if (hearingImpaired) "1" else "0", downloadUrl).joinToString(SEP)
        }
    }

    companion object {
        /** El mismo valor que ya se guardaba al apagar los subtítulos. */
        const val OFF = "off"
        private const val V2 = "v2"
        private const val SEP = "\u001F"

        /** Lee lo guardado; lo de antes (solo el idioma, «es») sigue valiendo. */
        fun decode(raw: String?): TrackChoice? {
            if (raw.isNullOrBlank()) return null
            if (raw == OFF) return Off
            if (!raw.startsWith(V2 + SEP)) return Embedded(language = raw)
            val f = raw.split(SEP)
            fun at(i: Int) = f.getOrNull(i).orEmpty()
            return when (at(1)) {
                "emb" -> Embedded(
                    language = at(2).ifBlank { null },
                    label = at(3).ifBlank { null },
                    forced = at(4) == "1",
                    mimeType = at(5).ifBlank { null },
                    channels = at(6).toIntOrNull() ?: 0,
                    ordinal = at(7).toIntOrNull() ?: -1,
                )
                "ext" -> if (f.size < 8) null else External(
                    ExternalSubtitle(
                        provider = at(2),
                        id = at(3),
                        release = at(4),
                        language = at(5),
                        hearingImpaired = at(6) == "1",
                        downloadUrl = at(7),
                    ),
                )
                else -> null
            }
        }

        /** Idioma base comparable: «spa», «es-ES» y «es» → «es». */
        fun baseLanguage(code: String?): String? {
            val base = code?.trim()?.lowercase()?.substringBefore('-')?.substringBefore('_')?.ifBlank { null } ?: return null
            return ISO3[base] ?: base
        }

        private val ISO3 = mapOf(
            "spa" to "es", "eng" to "en", "fre" to "fr", "fra" to "fr", "ger" to "de", "deu" to "de",
            "ita" to "it", "por" to "pt", "jpn" to "ja", "kor" to "ko", "cat" to "ca", "chi" to "zh", "zho" to "zh",
        )
    }
}

/** Lo que se sabe de una pista del archivo para compararla con la elegida. */
data class TrackCandidate(
    val language: String?,
    val label: String? = null,
    val forced: Boolean = false,
    val mimeType: String? = null,
    val channels: Int = 0,
    val ordinal: Int = -1,
)

/**
 * Cuánto se parece [candidate] a la pista elegida; null si es de otro idioma. Pesa más el nombre («Castellano», «Latino»,
 * «Forzados»), luego forzados o no, el idioma exacto («es-ES» frente a «es-419»), su número, el formato y los canales.
 */
fun TrackChoice.Embedded.similarity(candidate: TrackCandidate): Int? {
    val wanted = TrackChoice.baseLanguage(language)
    if (wanted != null && TrackChoice.baseLanguage(candidate.language) != wanted) return null
    var score = 0
    // El nombre («Castellano», «Latino») manda sobre el código, que según el archivo es «es», «spa» o «es-ES».
    if (!label.isNullOrBlank() && candidate.label.equals(label, ignoreCase = true)) score += 8
    if (language != null && candidate.language.equals(language, ignoreCase = true)) score += 4
    if (candidate.forced == forced) score += 5
    if (mimeType != null && candidate.mimeType == mimeType) score += 2
    if (channels > 0 && candidate.channels == channels) score += 1
    // Dos subtítulos en español sin nombre: el segundo no debe volver a ser el primero.
    if (ordinal >= 0 && candidate.ordinal == ordinal) score += 3
    return score
}

/** Pone a cada pista su número entre las de su mismo idioma (0, 1…), en el orden del archivo. */
fun List<TrackCandidate>.withOrdinals(): List<TrackCandidate> {
    val seen = HashMap<String?, Int>()
    return map { c ->
        val base = TrackChoice.baseLanguage(c.language)
        val n = seen[base] ?: 0
        seen[base] = n + 1
        c.copy(ordinal = n)
    }
}

/** El índice de la pista que más se parece a la elegida, o null si ninguna es de su idioma. */
fun TrackChoice.Embedded.bestMatch(candidates: List<TrackCandidate>): Int? =
    candidates.withIndex()
        .mapNotNull { (i, c) -> similarity(c)?.let { i to it } }
        .maxByOrNull { it.second }
        ?.first
