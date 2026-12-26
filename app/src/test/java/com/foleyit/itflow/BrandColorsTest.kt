package com.foleyit.itflow

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.foleyit.itflow.ui.theme.ColorSeed
import com.foleyit.itflow.ui.theme.brandColorsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandColorsTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @Test
    fun rivetBlueLightHeaderIsMockupNavy() {
        assertEquals(Color(0xFF0B1D36), brandColorsFor(ColorSeed.FOLEYIT, false).header)
        assertEquals(Color(0xFF1C3356), brandColorsFor(ColorSeed.FOLEYIT, false).headerTile)
    }

    @Test
    fun headerTextReadableForEverySeed() {
        for (seed in ColorSeed.entries) for (dark in listOf(false, true)) {
            val c = brandColorsFor(seed, dark)
            for (text in listOf(c.onHeader, c.headerMuted)) for (bg in listOf(c.header, c.headerTile)) {
                assertTrue("$seed dark=$dark ${contrast(text, bg)}", contrast(text, bg) >= 4.5f)
            }
        }
    }
}
