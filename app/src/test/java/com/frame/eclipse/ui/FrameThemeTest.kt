package com.frame.eclipse.ui

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test

class FrameThemeTest {
    private fun palette(c: FrameColors) = listOf(
        c.bg, c.surface, c.raised, c.line, c.text, c.muted,
        c.ink, c.onInk, c.clay, c.success, c.error, c.scrim,
    ).map { it.toArgb().toLong() and 0xffffffffL }

    @Test fun lightPaletteMatchesApprovedSource() {
        assertEquals(
            listOf(0xFFF5F0E8L, 0xFFFBF8F3L, 0xFFEFE7DBL, 0xFFE6DCCFL,
                0xFF1F1A16L, 0xFF6F655AL, 0xFF39291FL, 0xFFFBF8F3L,
                0xFFC9673FL, 0xFF506452L, 0xFFA14435L, 0x52211B16L),
            palette(FrameLight),
        )
    }

    @Test fun darkPaletteMatchesApprovedSource() {
        assertEquals(
            listOf(0xFF1F1B18L, 0xFF272320L, 0xFF302B27L, 0xFF3A342FL,
                0xFFF3EDE4L, 0xFFB3A79AL, 0xFFE9DFD1L, 0xFF1F1B18L,
                0xFFD97757L, 0xFF8FAE92L, 0xFFD9776AL, 0x99000000L),
            palette(FrameDark),
        )
    }

    @Test fun compatibilityMotionUsesApprovedContract() {
        assertEquals(listOf(80, 120, 160, 180, 220, 240, 260, 320),
            listOf(Motion.pressDown, Motion.pressUp, Motion.selection, Motion.controls,
                Motion.tab, Motion.menu, Motion.sheet, Motion.player))
        assertEquals(0.985f, FrameMotion.PressScale, 0f)
        assertEquals(0.86f, FrameMotion.PressAlpha, 0f)
    }
}
