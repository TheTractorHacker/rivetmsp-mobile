package com.foleyit.itflow.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Colours of the header block that tops every screen. They follow the chosen accent. */
data class BrandColors(val header: Color, val onHeader: Color, val headerMuted: Color, val headerTile: Color)

fun brandColorsFor(seed: ColorSeed, dark: Boolean): BrandColors {
    val header = Color(
        when (seed) {
            ColorSeed.FOLEYIT -> if (dark) 0xFF101F3A else 0xFF0B1D36
            ColorSeed.TEAL -> if (dark) 0xFF06282D else 0xFF00363D
            ColorSeed.SUNSET -> if (dark) 0xFF2A1405 else 0xFF3A1800
            ColorSeed.FOREST -> if (dark) 0xFF0A2210 else 0xFF0B2E11
            ColorSeed.VIOLET -> if (dark) 0xFF221031 else 0xFF2A1239
        }
    )
    val tile = if (seed == ColorSeed.FOLEYIT) Color(0xFF1C3356) else lerp(header, Color.White, 0.10f)
    return BrandColors(header, Color.White, Color(0xFFB8C7DD), tile)
}

internal val LocalBrandColors = staticCompositionLocalOf { brandColorsFor(ColorSeed.DEFAULT, false) }

val MaterialTheme.brand: BrandColors
    @Composable @ReadOnlyComposable get() = LocalBrandColors.current
