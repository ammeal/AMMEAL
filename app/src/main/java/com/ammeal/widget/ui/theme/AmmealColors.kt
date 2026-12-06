package com.ammeal.widget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import com.ammeal.widget.data.model.ThemeMode

data class AmmealPalette(
    val background: Color,
    val cardSurface: Color,
    val primaryText: Color,
    val mutedText: Color,
    val divider: Color,
    val activeHighlightBg: Color,
    val softGreenBg: Color,
    val softYellowBg: Color,
    val softRedBg: Color
)

object AmmealColors {
    val Black = Color(0xFF111111)
    val Ivory = Color(0xFFFFFDF4)
    val Green = Color(0xFF00B84A)
    val Lime = Color(0xFFB5FF36)
    val Red = Color(0xFFF52222)
    val Yellow = Color(0xFFFFD600)
    val Orange = Color(0xFFF59E0B)

    val Light = AmmealPalette(
        background = Color(0xFFFFFDF4),
        cardSurface = Color(0xFFF5F1DF),
        primaryText = Color(0xFF111111),
        mutedText = Color(0xFF555555),
        divider = Color(0xFFDFDAC4),
        activeHighlightBg = Color(0xFFFFF6CC),
        softGreenBg = Color(0xFFE8F8EE),
        softYellowBg = Color(0xFFFFF8D6),
        softRedBg = Color(0xFFFEECEC)
    )

    val Dark = AmmealPalette(
        background = Color(0xFF161616),
        cardSurface = Color(0xFF242424),
        primaryText = Color(0xFFFFFDF4),
        mutedText = Color(0xFFB5B2A6),
        divider = Color(0xFF3A3A3A),
        activeHighlightBg = Color(0xFF332D14),
        softGreenBg = Color(0xFF143322),
        softYellowBg = Color(0xFF332C12),
        softRedBg = Color(0xFF3A1818)
    )

    @Composable
    fun paletteFor(mode: ThemeMode): AmmealPalette {
        return when (mode) {
            ThemeMode.LIGHT -> Light
            ThemeMode.DARK -> Dark
            ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) Dark else Light
        }
    }

    fun glanceProvider(
        mode: ThemeMode,
        light: Color,
        dark: Color
    ): ColorProvider = when (mode) {
        ThemeMode.LIGHT -> ColorProvider(light)
        ThemeMode.DARK -> ColorProvider(dark)
        ThemeMode.SYSTEM -> DayNightColorProvider(day = light, night = dark)
    }

    fun glanceProvider(fixed: Color): ColorProvider = ColorProvider(fixed)
}
