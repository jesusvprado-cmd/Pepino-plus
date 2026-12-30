package com.shieldstream.tv.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shieldstream.tv.ui.theme.AppColors

/** Edad recomendada («TP», «16+») sobre su color, igual en las portadas y en la ficha. */
@Composable
fun AgeBadge(certification: String, modifier: Modifier = Modifier) {
    val (background, content) = certificationColors(certification)
    Text(
        text = certification,
        color = content,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        maxLines = 1,
        softWrap = false,
        modifier = modifier
            .background(background, RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/**
 * Fondo y texto de la calificación por edades: verde TP, 7 y 12; rojo 18; amarillo el resto (13, 16...).
 * Sobre el amarillo, el número va en negro para que se lea.
 */
fun certificationColors(cert: String): Pair<Color, Color> {
    val age = cert.removeSuffix("+").toIntOrNull()
    return when {
        age == null || age <= 12 -> AppColors.RatingGreen to Color.White
        age >= 18 -> AppColors.RatingRed to Color.White
        else -> AppColors.RatingYellow to AppColors.OnRatingYellow
    }
}
