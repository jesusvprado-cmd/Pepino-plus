package com.shieldstream.tv.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.Tracks
import com.shieldstream.tv.model.TrackCandidate
import com.shieldstream.tv.model.TrackChoice
import com.shieldstream.tv.model.withOrdinals

/** Subtítulo forzado: por la marca del archivo o porque su nombre lo dice («Forced», «Forzados»…). */
internal fun isForcedSubtitle(f: Format): Boolean {
    val label = f.label.orEmpty().lowercase()
    return f.selectionFlags and C.SELECTION_FLAG_FORCED != 0 ||
        "forced" in label || "forzad" in label || "forcé" in label
}

/** Las pistas que se pueden reproducir de un tipo (audio o texto), en el orden del archivo. */
internal fun Tracks.supported(type: Int): List<Pair<Tracks.Group, Int>> = groups
    .filter { it.type == type }
    .flatMap { group -> (0 until group.length).filter { group.isTrackSupported(it) }.map { group to it } }

/** Las mismas pistas descritas para compararlas con la elegida, con su número dentro de su idioma. */
internal fun List<Pair<Tracks.Group, Int>>.candidates(type: Int): List<TrackCandidate> = map { (group, index) ->
    val f = group.getTrackFormat(index)
    TrackCandidate(
        language = f.language,
        label = f.label,
        forced = type == C.TRACK_TYPE_TEXT && isForcedSubtitle(f),
        mimeType = f.sampleMimeType,
        channels = f.channelCount.coerceAtLeast(0),
    )
}.withOrdinals()

/** La pista elegida tal y como se guarda; [tracks] da su número dentro de su idioma. */
internal fun Format.toTrackChoice(type: Int, tracks: Tracks?): TrackChoice.Embedded {
    val options = tracks?.supported(type).orEmpty()
    val position = options.indexOfFirst { (group, index) -> group.getTrackFormat(index) == this }
    val ordinal = if (position >= 0) options.candidates(type)[position].ordinal else -1
    return TrackChoice.Embedded(
        language = language,
        label = label,
        forced = type == C.TRACK_TYPE_TEXT && isForcedSubtitle(this),
        mimeType = sampleMimeType,
        channels = channelCount.coerceAtLeast(0),
        ordinal = ordinal,
    )
}
