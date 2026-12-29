package com.simbiri.artnovax

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.simbiri.artnovax.theme.DarkColors
import com.simbiri.artnovax.theme.LightColors
import kotlin.test.Test
import kotlin.test.assertTrue

/** Checks the colours against WCAG 2.1 AA (SR-ACC-01). */
class ThemeContrastTest {

    @Test
    fun `text is readable on its background`() = forEachScheme { name, colors ->
        val surfaces = with(colors) {
            listOf(
                background, surface, surfaceVariant, surfaceBright, surfaceDim, surfaceContainerLowest,
                surfaceContainerLow, surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
            )
        }
        val pairs = with(colors) {
            surfaces.flatMap { listOf(onSurface to it, onSurfaceVariant to it, primary to it) } + listOf(
                onPrimary to primary, onPrimaryContainer to primaryContainer,
                onSecondary to secondary, onSecondaryContainer to secondaryContainer,
                onTertiary to tertiary, onTertiaryContainer to tertiaryContainer,
                onError to error, onErrorContainer to errorContainer, error to background,
                inverseOnSurface to inverseSurface, inversePrimary to inverseSurface,
            )
        }

        pairs.forEach { (text, background) -> assertContrast(4.5, text, background, name) }
    }

    @Test
    fun `input borders are visible`() = forEachScheme { name, colors ->
        listOf(colors.background, colors.surfaceContainerLow).forEach { assertContrast(3.0, colors.outline, it, name) }
    }

    private fun forEachScheme(check: (String, ColorScheme) -> Unit) {
        check("light", LightColors)
        check("dark", DarkColors)
    }

    private fun assertContrast(minimum: Double, first: Color, second: Color, scheme: String) {
        val (darker, lighter) = listOf(first.luminance(), second.luminance()).sorted()
        val contrast = (lighter + 0.05) / (darker + 0.05)

        assertTrue(contrast >= minimum, "$scheme: $first on $second is $contrast:1, needs $minimum:1")
    }
}
