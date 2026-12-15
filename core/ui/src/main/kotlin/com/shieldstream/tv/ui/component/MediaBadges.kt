package com.shieldstream.tv.ui.component

import com.shieldstream.tv.ui.theme.AppColors

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shieldstream.tv.model.AudioCodec
import com.shieldstream.tv.model.HdrType
import com.shieldstream.tv.model.PlaybackVideoInfo
import com.shieldstream.tv.model.Quality
import com.shieldstream.tv.model.StreamSource

/**
 * Etiquetas de la fuente (1080p, DV, DD+…): solo texto, en blanco, con un borde fino y sin dibujo ni colores (a
 * petición del dueño: juntas parecían un arcoíris). La única en color es «CPU» (descodifica por software: puede ir a
 * tirones), que es un aviso.
 */
@Composable
fun SourceMediaBadges(source: StreamSource, modifier: Modifier = Modifier, onLight: Boolean = false) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (source.quality != Quality.UNKNOWN) MediaBadge(source.quality.label, onLight)
        if (source.hdrType != HdrType.SDR) MediaBadge(hdrLabel(source.hdrType), onLight)
        source.videoCodec?.let { MediaBadge(it.label, onLight) }
        bestAudioLabel(source.audioCodecs)?.let { MediaBadge(it, onLight) }
        if (source.softwareDecode) MediaBadge("CPU", onLight, warning = true)
    }
}

/** El mejor audio de la fuente, en corto: Atmos, TrueHD, DTS:X, DTS-HD, DD+, DD, DTS. */
private fun bestAudioLabel(codecs: Set<AudioCodec>): String? = when {
    AudioCodec.DOLBY_ATMOS in codecs -> "Atmos"
    AudioCodec.DOLBY_TRUEHD in codecs -> "TrueHD"
    AudioCodec.DTS_X in codecs -> "DTS:X"
    AudioCodec.DTS_HD in codecs -> "DTS-HD"
    AudioCodec.DOLBY_DIGITAL_PLUS in codecs -> "DD+"
    AudioCodec.DOLBY_DIGITAL in codecs -> "DD"
    AudioCodec.DTS in codecs -> "DTS"
    else -> null
}

@Composable
fun PlaybackMediaBadges(info: PlaybackVideoInfo, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        info.resolutionLabel?.let { MediaBadge(it) }
        if (info.hdrType != HdrType.SDR) MediaBadge(hdrLabel(info.hdrType))
        info.codec?.let { MediaBadge(it.label) }
        info.hardwareDecode?.let { hardware ->
            if (hardware) MediaBadge("HW") else MediaBadge("CPU", warning = true)
        }
    }
}

@Composable
private fun MediaBadge(text: String, onLight: Boolean = false, warning: Boolean = false) {
    // Sobre fondo claro (fila enfocada) pasa a tinta oscura.
    val ink = when {
        warning -> AppColors.Warning
        onLight -> Color(0xFF111411)
        else -> Color.White
    }
    Text(
        text = text,
        color = ink,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 11.sp),
        // Nunca en dos líneas: una etiqueta partida («Atm / os») no se lee.
        maxLines = 1,
        softWrap = false,
        modifier = Modifier
            .border(1.dp, ink.copy(alpha = if (onLight) 0.6f else 0.4f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

private fun hdrLabel(type: HdrType): String = if (type == HdrType.DOLBY_VISION) "DV" else type.label
