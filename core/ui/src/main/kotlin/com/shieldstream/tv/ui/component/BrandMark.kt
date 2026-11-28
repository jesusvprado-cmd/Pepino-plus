package com.shieldstream.tv.ui.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import kotlin.math.cos
import kotlin.math.sin

/** Verde de la marca (el mismo de Pepino IPTV): fijo, se ve verde sobre cualquier fondo. */
val BrandGreen = Color(0xFF8FE27C)

// Geometría de la marca sobre un cuadrado de lado 1 (la misma de docs/design/pepino_logo.py, que hace los PNG).
private const val RING_R = 0.42f
private const val RING_W = 0.075f
/** El aro se abre 72° arriba a la derecha (centrado a -45°): empieza a -9° y recorre 288° en el sentido del reloj. */
private const val RING_START = -9f
private const val RING_SWEEP = 288f
private const val PLUS_ANGLE = -45.0
private const val PLUS_R = 0.45f
private const val PLUS_ARM = 0.105f
private const val PLUS_W = 0.07f
private const val SEED_D = 0.145f
private const val SEED_W = 0.052f
private const val SEED_H = 0.105f

/**
 * Marca de Pepino+: la rodaja de Pepino IPTV (aro y 8 semillas) con el aro abierto arriba a la derecha y un + en el
 * hueco, como si brotara de la rodaja. [ring] de 0 a 1 dibuja el aro poco a poco (pantalla de arranque): las semillas
 * aparecen con él y el + al final.
 */
@Composable
fun BrandMark(size: Dp, modifier: Modifier = Modifier, color: Color = BrandGreen, ring: Float = 1f) {
    Canvas(modifier.size(size)) {
        val s = this.size.width
        val c = Offset(s / 2, s / 2)
        val r = s * RING_R
        val progress = ring.coerceIn(0f, 1f)
        drawArc(
            color, startAngle = RING_START, sweepAngle = RING_SWEEP * progress, useCenter = false,
            topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
            style = Stroke(s * RING_W, cap = StrokeCap.Round),
        )
        val sw = s * SEED_W
        val sh = s * SEED_H
        for (i in 0 until 8) {
            rotate(i * 45f, c) {
                drawOval(
                    color.copy(alpha = color.alpha * progress),
                    topLeft = Offset(c.x - sw / 2, c.y - s * SEED_D - sh / 2),
                    size = Size(sw, sh),
                )
            }
        }
        // El +: aparece en el último tramo del aro.
        val plusAlpha = ((progress - 0.7f) / 0.3f).coerceIn(0f, 1f)
        if (plusAlpha > 0f) {
            val angle = Math.toRadians(PLUS_ANGLE)
            val p = Offset(c.x + s * PLUS_R * cos(angle).toFloat(), c.y + s * PLUS_R * sin(angle).toFloat())
            val arm = s * PLUS_ARM
            val w = s * PLUS_W
            val tint = color.copy(alpha = color.alpha * plusAlpha)
            drawRoundRect(tint, topLeft = Offset(p.x - arm, p.y - w / 2), size = Size(arm * 2, w), cornerRadius = CornerRadius(w / 2))
            drawRoundRect(tint, topLeft = Offset(p.x - w / 2, p.y - arm), size = Size(w, arm * 2), cornerRadius = CornerRadius(w / 2))
        }
    }
}
