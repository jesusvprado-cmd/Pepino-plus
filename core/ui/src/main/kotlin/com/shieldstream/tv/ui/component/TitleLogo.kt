package com.shieldstream.tv.ui.component

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.shieldstream.tv.model.CatalogItem
import java.util.concurrent.ConcurrentHashMap

/** Busca el logo de un título (CatalogRepository.titleLogo); lo da MainActivity. */
val LocalTitleLogos = staticCompositionLocalOf<(suspend (CatalogItem) -> String?)?> { null }

/** Logos ya medidos: true = demasiado oscuro para leerse sobre el fondo (se pinta en blanco). */
private val darkLogos = ConcurrentHashMap<String, Boolean>()

/**
 * Logo del título (en blanco si es negro); si no tiene o no carga, [fallback] (el título escrito). Mientras se busca no se pinta
 * nada, para que no salte del texto al logo. Devuelve si se ve el logo. [onLogo] recibe la dirección del que se enseña.
 */
@Composable
fun TitleLogoOr(
    item: CatalogItem,
    modifier: Modifier = Modifier,
    onLogo: (String?) -> Unit = {},
    fallback: @Composable () -> Unit,
): Boolean {
    val lookup = LocalTitleLogos.current
    if (lookup == null) {
        fallback()
        return false
    }
    // null = aún buscando; "" = no tiene.
    val url by produceState<String?>(initialValue = null, item.key) { value = lookup(item).orEmpty() }
    val current = url ?: return false
    var failed by remember(current) { mutableStateOf(current.isEmpty()) }
    // Un logo negro (como el de «Yo soy Rocky») no se leería sobre el fondo oscuro: se pinta en blanco, como hacen
    // las plataformas, en vez de cambiarlo por el título escrito.
    var dark by remember(current) { mutableStateOf(darkLogos[current] == true) }
    var shown by remember(current) { mutableStateOf(darkLogos[current] != null) }
    if (failed) {
        fallback()
        return false
    }
    val context = LocalContext.current
    // Sin bitmaps de hardware: hace falta leer sus píxeles para saber si es oscuro.
    val request = remember(current) { ImageRequest.Builder(context).data(current).allowHardware(false).build() }
    AsyncImage(
        model = request,
        contentDescription = item.title,
        contentScale = ContentScale.Fit,
        alignment = Alignment.BottomStart,
        colorFilter = if (dark) ColorFilter.tint(Color.White) else null,
        // Hasta saber si es oscuro no se enseña: un logo negro no asoma un instante antes de volverse blanco.
        alpha = if (shown) 1f else 0f,
        modifier = modifier,
        onError = { failed = true },
        onSuccess = { state ->
            val known = darkLogos[current] ?: (state.result.drawable as? BitmapDrawable)?.bitmap
                ?.let(::isDark)?.also { darkLogos[current] = it } ?: false
            dark = known
            shown = true
            onLogo(current)
        },
    )
    return shown
}

/**
 * Brillo medio de los píxeles visibles del logo, contando el canal más fuerte de cada uno (no la luminancia: un rojo
 * vivo como el de Spider-Man se lee bien pero su luminancia es baja). Por debajo de 0,3 es negro o casi.
 */
internal fun isDark(bitmap: Bitmap): Boolean {
    val stepX = maxOf(1, bitmap.width / 60)
    val stepY = maxOf(1, bitmap.height / 30)
    var sum = 0.0
    var count = 0
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val p = bitmap.getPixel(x, y)
            if ((p ushr 24) > 128) {
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                sum += maxOf(r, g, b) / 255.0
                count++
            }
            x += stepX
        }
        y += stepY
    }
    return count > 0 && sum / count < 0.3
}
