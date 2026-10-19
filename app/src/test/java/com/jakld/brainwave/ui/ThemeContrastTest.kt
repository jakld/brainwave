package com.jakld.brainwave.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.jakld.brainwave.ui.theme.DarkPalette
import com.jakld.brainwave.ui.theme.LightPalette
import com.jakld.brainwave.ui.theme.Palette
import kotlin.test.Test
import kotlin.test.assertTrue

/** The grey steps must keep text readable: WCAG contrast ≥ 4.5 for text, ≥ 3 for large/non-text. */
class ThemeContrastTest {
    private fun ratio(fg: Color, bg: Color): Double {
        val a = fg.compositeOver(bg).luminance().toDouble()
        val b = bg.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun check(p: Palette) {
        val name = if (p.dark) "dark" else "light"
        val text = mapOf(
            "text/bg" to (p.text to p.bg), "text/surface" to (p.text to p.surface), "text/bar" to (p.text to p.bar),
            "text/surfaceAlt" to (p.text to p.surfaceAlt), "text/tonal" to (p.text to p.tonal),
            "textMuted/bg" to (p.textMuted to p.bg), "textMuted/surface" to (p.textMuted to p.surface),
            "textMuted/surfaceAlt" to (p.textMuted to p.surfaceAlt),
            "onPrimary/primary" to (p.onPrimary to p.primary), "onStrong/strong" to (p.onStrong to p.strong),
            "onChipSelected/chipSelected" to (p.onChipSelected to p.chipSelected),
            "destructive/destructiveMuted" to (p.destructive to p.destructiveMuted), "destructive/surface" to (p.destructive to p.surface),
            "destructive/bg" to (p.destructive to p.bg),
        )
        val large = mapOf(
            "textFaint/bg" to (p.textFaint to p.bg), "textFaint/surface" to (p.textFaint to p.surface),
            "strong/surface (check circle, strip)" to (p.strong to p.surface),
            "destructive strip/surface" to (p.destructive to p.surface),
        )
        for ((label, pair) in text) assertTrue(ratio(pair.first, pair.second) >= 4.5, "$name $label = ${ratio(pair.first, pair.second)}")
        for ((label, pair) in large) assertTrue(ratio(pair.first, pair.second) >= 3.0, "$name $label = ${ratio(pair.first, pair.second)}")
    }

    @Test
    fun light() = check(LightPalette)

    @Test
    fun dark() = check(DarkPalette)
}
