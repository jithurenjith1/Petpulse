package com.petpulse.app.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/**
 * One accent per card, so a grid reads as a set of distinct things instead of a wall
 * of identical purple tiles.
 *
 * Earlier this used a low-alpha wash over the surface. That was safe in both themes but
 * it came out dull, so each tone now carries its own bright pastel pair for light mode
 * and a deep pair for dark mode. The mode is read from the current surface luminance,
 * which means it follows whatever theme the app is set to, including the in-app switch.
 */
object CardPalette {

    private data class Tone(
        val lightStart: Color, val lightEnd: Color, val lightLine: Color, val lightInk: Color,
        val darkStart: Color, val darkEnd: Color, val darkLine: Color, val darkInk: Color
    )

    private val TONES = listOf(
        // coral
        Tone(Color(0xFFFFEDE4), Color(0xFFFFD8C7), Color(0xFFF3B79E), Color(0xFFD2694A),
             Color(0xFF3A2118), Color(0xFF2A1812), Color(0xFF7A4A38), Color(0xFFFFB59A)),
        // teal
        Tone(Color(0xFFE3F5F0), Color(0xFFC6E9DF), Color(0xFF9FD3C6), Color(0xFF2F8C77),
             Color(0xFF12302B), Color(0xFF0E2320), Color(0xFF2F6157), Color(0xFF7FD6C1)),
        // violet
        Tone(Color(0xFFF0E8FC), Color(0xFFDCCBF7), Color(0xFFC3A9EC), Color(0xFF7A4FB5),
             Color(0xFF2A1E3D), Color(0xFF1F162E), Color(0xFF54407A), Color(0xFFC4A8F0)),
        // amber
        Tone(Color(0xFFFFF6E2), Color(0xFFFFE7BE), Color(0xFFF2CE8A), Color(0xFFC08A2E),
             Color(0xFF382A14), Color(0xFF281F0F), Color(0xFF6E5526), Color(0xFFF0C877)),
        // sky
        Tone(Color(0xFFE5F0FC), Color(0xFFCBE2F9), Color(0xFFA8CBEF), Color(0xFF3A79BE),
             Color(0xFF16283D), Color(0xFF101E2E), Color(0xFF365D86), Color(0xFF8FC3F0)),
        // rose
        Tone(Color(0xFFFDE6EB), Color(0xFFFBCDD8), Color(0xFFF2A8BB), Color(0xFFC85A79),
             Color(0xFF3A1C24), Color(0xFF2A141B), Color(0xFF7A3B4C), Color(0xFFF2A2B7)),
        // sage
        Tone(Color(0xFFEAF7E6), Color(0xFFD4EDCC), Color(0xFFAFD9A3), Color(0xFF4C9B57),
             Color(0xFF1B2E19), Color(0xFF142313), Color(0xFF3E6640), Color(0xFFA6D79A)),
        // brick
        Tone(Color(0xFFFCE7E3), Color(0xFFF8CFC7), Color(0xFFEFA99C), Color(0xFFC25A48),
             Color(0xFF3A1F19), Color(0xFF2A1712), Color(0xFF7A3D33), Color(0xFFEFA294)),
        // indigo
        Tone(Color(0xFFEFEBF9), Color(0xFFDED5F2), Color(0xFFBFB0E6), Color(0xFF6B5CB8),
             Color(0xFF241F3A), Color(0xFF1A162B), Color(0xFF4E4580), Color(0xFFB0A3E8))
    )

    private fun tone(index: Int): Tone = TONES[((index % TONES.size) + TONES.size) % TONES.size]

    @Composable
    private fun isDark(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    /** The text/icon colour for this card, guaranteed to contrast with its own tint. */
    @Composable
    fun accent(index: Int): Color {
        val t = tone(index)
        return if (isDark()) t.darkInk else t.lightInk
    }

    @Composable
    fun accentFor(key: String): Color = accent(key.hashCode())

    /** The card's fill. Bright pastel in light mode, deep tint in dark mode. */
    @Composable
    fun brush(index: Int): Brush {
        val t = tone(index)
        return if (isDark()) {
            Brush.linearGradient(listOf(t.darkStart, t.darkEnd))
        } else {
            Brush.linearGradient(listOf(t.lightStart, t.lightEnd))
        }
    }

    @Composable
    fun brushFor(key: String): Brush = brush(key.hashCode())

    /** Hairline border, so a light card still has an edge on a light background. */
    @Composable
    fun border(index: Int): Color {
        val t = tone(index)
        return if (isDark()) t.darkLine else t.lightLine
    }

    @Composable
    fun borderFor(key: String): Color = border(key.hashCode())
}
