package com.shieldstream.tv.ui.component

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect

/**
 * Recorta lo que se dibuja dentro a los límites del elemento con un recorte del propio lienzo, no de capa.
 *
 * Las portadas son imágenes 16:9 recortadas (ContentScale.Crop) en huecos más bajos que la pantalla: si en algún
 * fotograma se pierde el recorte de capa (en la Shield ya pasaba con capas escaladas), la imagen se dibuja entera y
 * tapa el menú de arriba y las categorías de abajo. Este recorte va en el mismo lienzo y no depende de las capas.
 */
fun Modifier.clipToBoundsOnCanvas(): Modifier = drawWithContent {
    clipRect { this@drawWithContent.drawContent() }
}
