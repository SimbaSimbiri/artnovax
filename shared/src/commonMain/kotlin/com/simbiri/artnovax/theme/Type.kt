package com.simbiri.artnovax.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.simbiri.artnovax.resources.Res
import com.simbiri.artnovax.resources.fraunces_regular
import com.simbiri.artnovax.resources.fraunces_semibold
import com.simbiri.artnovax.resources.inter_bold
import com.simbiri.artnovax.resources.inter_medium
import com.simbiri.artnovax.resources.inter_regular
import com.simbiri.artnovax.resources.inter_semibold
import org.jetbrains.compose.resources.Font

/**
 * Fraunces for headings and Inter for everything else, as on the website.
 * Both are part of the app, so they also work offline.
 */
@Composable
fun artNovaXTypography(): Typography {
    val headings = FontFamily(
        Font(Res.font.fraunces_regular, FontWeight.Normal),
        Font(Res.font.fraunces_semibold, FontWeight.SemiBold),
    )
    val body = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_medium, FontWeight.Medium),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )

    fun TextStyle.heading() = copy(fontFamily = headings, fontWeight = FontWeight.SemiBold)
    fun TextStyle.body() = copy(fontFamily = body)

    return with(Typography()) {
        Typography(
            displayLarge = displayLarge.heading(),
            displayMedium = displayMedium.heading(),
            displaySmall = displaySmall.heading(),
            headlineLarge = headlineLarge.heading(),
            headlineMedium = headlineMedium.heading(),
            headlineSmall = headlineSmall.heading(),
            titleLarge = titleLarge.heading(),
            titleMedium = titleMedium.body(),
            titleSmall = titleSmall.body(),
            bodyLarge = bodyLarge.body(),
            bodyMedium = bodyMedium.body(),
            bodySmall = bodySmall.body(),
            labelLarge = labelLarge.body(),
            labelMedium = labelMedium.body(),
            labelSmall = labelSmall.body(),
        )
    }
}
