package com.petpulse.app.ui.components

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * One accent per card, so a grid reads as a set of distinct things instead of a wall
 * of identical purple tiles.
 *
 * The tints are drawn as a low-alpha wash over the surface rather than as fixed pastel
 * hex values, which means the same code works in light AND dark mode: the card picks up
 * a hint of its accent and the text keeps using onSurface, so contrast is never lost.
 */
object CardPalette {

    /** Nine hues, warm to cool. Enough to make a 3x3 grid read as nine different things. */
    private val ACCENTS = listOf(
        Color(0xFFE2784F), // coral
        Color(0xFF2F8C77), // teal
        Color(0xFF7A4FB5), // violet
        Color(0xFFC08A2E), // amber
        Color(0xFF3A79BE), // sky
        Color(0xFFC85A79), // rose
        Color(0xFF4C9B57), // sage
        Color(0xFFC25A48), // brick
        Color(0xFF6B5CB8)  // indigo
    )

    fun accent(index: Int): Color = ACCENTS[((index % ACCENTS.size) + ACCENTS.size) % ACCENTS.size]

    /** Stable accent for a string id, so colours do not shuffle when a list reorders. */
    fun accentFor(key: String): Color = accent(key.hashCode())

    fun brush(index: Int): Brush {
        val a = accent(index)
        return Brush.linearGradient(
            listOf(a.copy(alpha = 0.20f), a.copy(alpha = 0.05f))
        )
    }

    fun brushFor(key: String): Brush = brush(key.hashCode())
}
