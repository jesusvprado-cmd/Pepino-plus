package com.shieldstream.tv.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import com.shieldstream.tv.model.HdrType
import com.shieldstream.tv.model.PlaybackVideoInfo
import com.shieldstream.tv.model.VideoCodec

@OptIn(UnstableApi::class)
object VideoFormatInspector {
    fun inspect(format: Format, decoderName: String? = null): PlaybackVideoInfo {
        val codecs = format.codecs.orEmpty().lowercase()
        val dolbyVision = format.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION
        val dolbyVisionProfile7 = dolbyVision && (codecs.startsWith("dvhe.07") || codecs.startsWith("dvh1.07"))
        val dolbyVisionAv1 = dolbyVision && codecs.startsWith("dav1")
        val pq = format.colorInfo?.colorTransfer == C.COLOR_TRANSFER_ST2084
        val softwareWithoutHdr = decoderName?.contains("dav1d", ignoreCase = true) == true

        return PlaybackVideoInfo(
            resolutionLabel = resolutionLabel(format.width, format.height),
            hdrType = when {
                softwareWithoutHdr -> HdrType.SDR
                dolbyVisionProfile7 -> HdrType.HDR10
                dolbyVisionAv1 -> if (pq) HdrType.HDR10 else HdrType.SDR
                dolbyVision -> HdrType.DOLBY_VISION
                pq -> HdrType.HDR10
                format.colorInfo?.colorTransfer == C.COLOR_TRANSFER_HLG -> HdrType.HLG
                else -> HdrType.SDR
            },
            codec = when {
                dolbyVisionAv1 -> VideoCodec.AV1
                dolbyVision -> VideoCodec.HEVC
                else -> format.sampleMimeType?.let(VideoCodec::fromMimeType)
            },
            hardwareDecode = decoderName?.let { !isSoftwareDecoder(it) },
            decoderName = decoderName,
        )
    }

    /**
     * Se mira también el ancho: las películas panorámicas no guardan las franjas negras, así que un 1080p de cine mide
     * 1920 × 800 y, solo por la altura, salía como «720p». Se usa la altura que tendría a 16:9 si es mayor.
     */
    internal fun resolutionLabel(width: Int, height: Int): String? {
        val lines = maxOf(height, if (width > 0) width * 9 / 16 else 0)
        return when {
            lines >= 2000 || width >= 3800 -> "4K"
            lines >= 1440 -> "1440p"
            lines >= 1060 -> "1080p"
            lines >= 710 -> "720p"
            height > 0 -> "${height}p"
            else -> null
        }
    }

    private fun isSoftwareDecoder(name: String): Boolean {
        val decoder = name.lowercase()
        return decoder.contains("dav1d") || decoder.contains("gav1") ||
            SOFTWARE_DECODER_PREFIXES.any(decoder::startsWith)
    }

    private val SOFTWARE_DECODER_PREFIXES = listOf("omx.google.", "c2.android.", "c2.lib")
}
