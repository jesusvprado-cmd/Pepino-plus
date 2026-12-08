package com.shieldstream.tv.strings

import androidx.annotation.StringRes

/** Nombre traducido de un género de TMDB a partir de su número, o null si no se conoce. */
@StringRes
fun tmdbGenreResource(id: Int): Int? = when (id) {
    28 -> R.string.tmdb_genre_28
    12 -> R.string.tmdb_genre_12
    16 -> R.string.tmdb_genre_16
    35 -> R.string.tmdb_genre_35
    80 -> R.string.tmdb_genre_80
    99 -> R.string.tmdb_genre_99
    18 -> R.string.tmdb_genre_18
    10751 -> R.string.tmdb_genre_10751
    14 -> R.string.tmdb_genre_14
    36 -> R.string.tmdb_genre_36
    27 -> R.string.tmdb_genre_27
    10402 -> R.string.tmdb_genre_10402
    9648 -> R.string.tmdb_genre_9648
    10749 -> R.string.tmdb_genre_10749
    878 -> R.string.tmdb_genre_878
    10770 -> R.string.tmdb_genre_10770
    53 -> R.string.tmdb_genre_53
    10752 -> R.string.tmdb_genre_10752
    37 -> R.string.tmdb_genre_37
    10759 -> R.string.tmdb_genre_10759
    10762 -> R.string.tmdb_genre_10762
    10763 -> R.string.tmdb_genre_10763
    10764 -> R.string.tmdb_genre_10764
    10765 -> R.string.tmdb_genre_10765
    10766 -> R.string.tmdb_genre_10766
    10767 -> R.string.tmdb_genre_10767
    10768 -> R.string.tmdb_genre_10768
    else -> null
}
