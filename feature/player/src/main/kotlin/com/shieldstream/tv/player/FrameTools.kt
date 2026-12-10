package com.shieldstream.tv.player

import androidx.annotation.OptIn
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SingleColorLut
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt

// Herramientas para leer fotogramas sueltos (detector de bandas negras). Antes vivían junto a las miniaturas del
// avance, que se quitaron.

@UnstableApi
internal val HardwareWithoutDolbyVision = MediaCodecSelector { mimeType, secure, tunneling ->
    if (mimeType == MimeTypes.VIDEO_DOLBY_VISION) MediaCodecSelector.DEFAULT.getDecoderInfos(MimeTypes.VIDEO_H265, secure, tunneling)
    else MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType, secure, tunneling)
}

@OptIn(UnstableApi::class)
internal object PqToSdr {
    private const val SIZE = 33
    private const val M1 = 0.1593017578125
    private const val M2 = 78.84375
    private const val C1 = 0.8359375
    private const val C2 = 18.8515625
    private const val C3 = 18.6875
    private const val REF_NITS = 100.0
    private const val WHITE = 1000.0 / REF_NITS

    val lut: SingleColorLut by lazy {
        val step = 1.0 / (SIZE - 1)
        SingleColorLut.createFromCube(
            Array(SIZE) { r -> Array(SIZE) { g -> IntArray(SIZE) { b -> map(r * step, g * step, b * step) } } },
        )
    }

    private fun pqToNits(signal: Double): Double {
        val p = signal.coerceIn(0.0, 1.0).pow(1.0 / M2)
        return (max(p - C1, 0.0) / (C2 - C3 * p)).pow(1.0 / M1) * 10_000.0
    }

    private fun map(r: Double, g: Double, b: Double): Int {
        val rl = pqToNits(r)
        val gl = pqToNits(g)
        val bl = pqToNits(b)
        val y = 0.2627 * rl + 0.6780 * gl + 0.0593 * bl
        if (y <= 0.0) return android.graphics.Color.BLACK
        val x = y / REF_NITS
        val scale = (x * (1 + x / (WHITE * WHITE)) / (1 + x)) / x / REF_NITS
        val r2 = rl * scale
        val g2 = gl * scale
        val b2 = bl * scale
        fun out(v: Double) = (v.coerceIn(0.0, 1.0).pow(1 / 2.2) * 255).roundToInt()
        return android.graphics.Color.rgb(
            out(1.6605 * r2 - 0.5876 * g2 - 0.0728 * b2),
            out(-0.1246 * r2 + 1.1329 * g2 - 0.0083 * b2),
            out(-0.0182 * r2 - 0.1006 * g2 + 1.1187 * b2),
        )
    }
}
