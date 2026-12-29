package com.simbiri.artnovax.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

/*
 * The palette of artnovax.org. The website has no dark version, so the dark
 * colours are derived from the same burgundy and ivory.
 */
private val Ivory = Color(0xFFFBF3E8)
private val Ivory100 = Color(0xFFFDF7EE)
private val Ivory200 = Color(0xFFF6EADA)
private val Ivory300 = Color(0xFFF1DFC7)
private val Ivory400 = Color(0xFFE9D2B3)
private val Burgundy = Color(0xFF5C1519)
private val BurgundyLight = Color(0xFF7A1C22)
private val BurgundyDark = Color(0xFF47100F)
private val Rose50 = Color(0xFFF7E9EA)
private val Rose100 = Color(0xFFEFD1D3)
private val Rose200 = Color(0xFFF2B3B5)
private val Ink = Color(0xFF2A1B1C)
private val Muted = Color(0xFF6B5A55)
private val Line = Color(0xFFE5D3BC)

val LightColors = lightColorScheme(
    primary = Burgundy,
    onPrimary = Ivory,
    primaryContainer = Rose100,
    onPrimaryContainer = BurgundyDark,
    inversePrimary = Rose200,
    secondary = Muted,
    onSecondary = Ivory,
    secondaryContainer = Ivory300,
    onSecondaryContainer = Burgundy,
    tertiary = Color(0xFF76592F),
    onTertiary = Color.White,
    tertiaryContainer = Ivory400,
    onTertiaryContainer = Color(0xFF432C06),
    background = Ivory,
    onBackground = Ink,
    surface = Ivory,
    onSurface = Ink,
    surfaceVariant = Ivory200,
    onSurfaceVariant = Muted,
    surfaceTint = Burgundy,
    inverseSurface = Ink,
    inverseOnSurface = Ivory,
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF93000A),

    // The website's line colour is too faint to mark where an input is.
    outline = Color(0xFF8A7468),
    outlineVariant = Line,
    surfaceBright = Ivory100,
    surfaceDim = Ivory300,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Ivory100,
    surfaceContainer = Ivory200,
    surfaceContainerHigh = Rose50,
    surfaceContainerHighest = Ivory300,
)

val DarkColors = darkColorScheme(
    primary = Rose200,
    onPrimary = BurgundyDark,
    primaryContainer = BurgundyLight,
    onPrimaryContainer = Rose100,
    inversePrimary = Burgundy,
    secondary = Color(0xFFCDB9AE),
    onSecondary = Color(0xFF36271F),
    secondaryContainer = Color(0xFF4A3432),
    onSecondaryContainer = Rose100,
    tertiary = Color(0xFFE7C08E),
    onTertiary = Color(0xFF432C06),
    tertiaryContainer = Color(0xFF5C421A),
    onTertiaryContainer = Ivory300,
    background = Color(0xFF1C1213),
    onBackground = Color(0xFFF3E6DA),
    surface = Color(0xFF1C1213),
    onSurface = Color(0xFFF3E6DA),
    surfaceVariant = Color(0xFF3F2F30),
    onSurfaceVariant = Color(0xFFCDB9AE),
    surfaceTint = Rose200,
    inverseSurface = Ivory,
    inverseOnSurface = Ink,
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF9C857A),
    outlineVariant = Color(0xFF524143),
    surfaceBright = Color(0xFF443536),
    surfaceDim = Color(0xFF1C1213),
    surfaceContainerLowest = Color(0xFF150D0E),
    surfaceContainerLow = Color(0xFF241819),
    surfaceContainer = Color(0xFF2A1D1E),
    surfaceContainerHigh = Color(0xFF342526),
    surfaceContainerHighest = Color(0xFF3F2F30),
)
