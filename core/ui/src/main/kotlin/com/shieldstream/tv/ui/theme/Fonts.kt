package com.shieldstream.tv.ui.theme

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.shieldstream.tv.ui.R

/** Tipografía de Pepino+ (la misma del rótulo). Tiene tildes, ñ y ¿¡; los símbolos ✓ ★ ▶ salen de la fuente del sistema. */
val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
    Font(R.font.manrope_extrabold, FontWeight.ExtraBold),
)

/**
 * Antes era Bebas Neue (solo mayúsculas). Ahora es Manrope ExtraBold: los textos que la usan ponen el peso por
 * defecto de esta familia, que solo tiene ExtraBold.
 */
val DisplayFont = FontFamily(Font(R.font.manrope_extrabold, FontWeight.ExtraBold))

/**
 * Escala de Pepino+, pensada para leerse desde el sofá a 1080p. Seis tamaños; nada que haya que leer baja de 15 sp,
 * y 13 sp queda solo para etiquetas cortas.
 */
// Un escalón por debajo de la escala original (18 → 16 el texto normal), a petición del dueño: con la anterior se
// cortaban las opciones del panel de audio y subtítulos y la sinopsis de la ficha ocupaba demasiado. Sigue algo por
// encima de Pepino IPTV para leer desde el sofá.
object TypeScale {
    /** Portada: título grande de la ficha sin logo, «¿Quién está viendo?». */
    val Cover = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.ExtraBold, fontSize = 38.sp, lineHeight = 44.sp)

    /** Título de pantalla: Ajustes, Buscar, Editar perfil. */
    val ScreenTitle = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp)

    /** Título de fila o sección: «Seguir viendo», «Episodios». */
    val Section = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp)

    /** Texto principal: opciones de menú, nombres, sinopsis. */
    val Body = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp)

    /** Texto secundario: duración, año, descripciones. */
    val Secondary = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp)

    /** Etiqueta corta: 4K, HDR, NUEVO, +16. */
    val Label = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp)
}
