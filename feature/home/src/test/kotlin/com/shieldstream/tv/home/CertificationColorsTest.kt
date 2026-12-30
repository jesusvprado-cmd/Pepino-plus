package com.shieldstream.tv.home

import androidx.compose.ui.graphics.Color
import com.shieldstream.tv.ui.component.certificationColors
import com.shieldstream.tv.ui.theme.AppColors
import org.junit.Assert.assertEquals
import org.junit.Test

class CertificationColorsTest {

    @Test
    fun `TP, 7 and 12 are green`() {
        listOf("TP", "ALL", "7+", "12+").forEach { cert ->
            assertEquals(cert, AppColors.RatingGreen to Color.White, certificationColors(cert))
        }
    }

    @Test
    fun `18 is red`() {
        assertEquals(AppColors.RatingRed to Color.White, certificationColors("18+"))
    }

    @Test
    fun `the rest are yellow with dark text`() {
        listOf("13+", "16+").forEach { cert ->
            assertEquals(cert, AppColors.RatingYellow to AppColors.OnRatingYellow, certificationColors(cert))
        }
    }
}
