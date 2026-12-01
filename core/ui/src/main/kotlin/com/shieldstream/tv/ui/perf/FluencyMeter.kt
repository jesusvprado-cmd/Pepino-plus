package com.shieldstream.tv.ui.perf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shieldstream.tv.model.Lang
import com.shieldstream.tv.strings.localizedStringResource
import com.shieldstream.tv.ui.theme.AppColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import com.shieldstream.tv.strings.R as StringsR

/**
 * Medidor de fluidez (Ajustes › Sistema). Cuenta las imágenes que dibuja la app y cuántas llegan tarde: las que
 * tardan más que el tiempo de una imagen de la pantalla (16,7 ms a 60 Hz). Con muchas tardías se notan tirones.
 * Sirve para comparar en la tele, con un número, antes y después de un cambio. Solo mide mientras está activado
 * (no se guarda: al cerrar la app se apaga) y al activarlo empieza de cero.
 *
 * Las medidas llegan de la ventana de la app ([record], desde MainActivity) en un hilo aparte; la insignia las lee
 * una vez por segundo ([snapshot]), así medir no hace trabajo extra en cada imagen.
 */
object FluencyMeter {

    data class Stats(val frames: Int = 0, val slow: Int = 0, val worstMs: Int = 0) {
        val slowPercent: Float get() = if (frames == 0) 0f else slow * 100f / frames
    }

    private val _enabled = MutableStateFlow(false)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val lock = Any()
    private var frames = 0
    private var slow = 0
    private var worstNs = 0L

    fun setEnabled(on: Boolean) {
        if (on) reset()
        _enabled.value = on
    }

    fun reset() = synchronized(lock) {
        frames = 0
        slow = 0
        worstNs = 0L
    }

    /** Una imagen dibujada: [durationNs] lo que tardó; [budgetNs] el tiempo de una imagen de la pantalla. */
    fun record(durationNs: Long, budgetNs: Long) {
        if (!_enabled.value) return
        synchronized(lock) {
            frames++
            if (durationNs > budgetNs) slow++
            if (durationNs > worstNs) worstNs = durationNs
        }
    }

    fun snapshot(): Stats = synchronized(lock) { Stats(frames, slow, (worstNs / 1_000_000L).toInt()) }

    /** «2,4 % lentas · 1234 imágenes · peor 48 ms». */
    @Composable
    fun label(stats: Stats): String = localizedStringResource(
        StringsR.string.fluency_badge,
        String.format(Lang.locale, "%.1f", stats.slowPercent),
        stats.frames,
        stats.worstMs,
    )
}

/** Insignia del medidor (abajo a la derecha, encima de todo). No pinta nada si el medidor está apagado. */
@Composable
fun FluencyBadge(modifier: Modifier = Modifier) {
    val enabled by FluencyMeter.enabled.collectAsState()
    if (!enabled) return
    var shown by remember { mutableStateOf(FluencyMeter.snapshot()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            val now = FluencyMeter.snapshot()
            // Repintar la insignia también es una imagen: solo se actualiza si la app ha dibujado algo más (si no, con
            // la pantalla quieta, la propia insignia sumaría una imagen cada segundo).
            if (now.frames - shown.frames > 2 || now.frames < shown.frames) shown = now
        }
    }
    Text(
        text = FluencyMeter.label(shown),
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .background(AppColors.PillScrim, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
    )
}
