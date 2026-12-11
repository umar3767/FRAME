package com.frame.eclipse.ui

import androidx.compose.ui.graphics.toArgb
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.Assert.assertTrue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

class FrameThemeTest {
    private fun palette(c: FrameColors) = listOf(
        c.bg, c.surface, c.raised, c.line, c.text, c.muted,
        c.ink, c.onInk, c.clay, c.success, c.error, c.scrim,
        c.mutedSurface, c.track, c.tertiaryText, c.outline, c.download, c.onDownload,
    ).map { it.toArgb().toLong() and 0xffffffffL }

    @Test fun lightPaletteMatchesApprovedSource() {
        assertEquals(
            listOf(0xFFEDEDF0L, 0xFFF8F8FAL, 0xFFFFFFFFL, 0xFFD1D2D6L,
                0xFF202124L, 0xFF55565AL, 0xFF242529L, 0xFFFFFFFFL,
                0xFF242529L, 0xFF356247L, 0xFF963C43L, 0x61000000L,
                0xFFE1E2E5L, 0xFFD7D8DCL, 0xFF5F6065L, 0xFF77787DL, 0xFF0D0D10L, 0xFFFFFFFFL),
            palette(FrameLight),
        )
    }

    @Test fun darkPaletteMatchesApprovedSource() {
        assertEquals(
            listOf(0xFF111214L, 0xFF242529L, 0xFF303135L, 0xFF45464AL,
                0xFFF2F2F4L, 0xFFB0B1B6L, 0xFFC6C7CBL, 0xFF151517L,
                0xFFC6C7CBL, 0xFFA5BBAAL, 0xFFE2A0A0L, 0x7A000000L,
                0xFF19191BL, 0xFF444549L, 0xFFA0A1A6L, 0xFF85878CL, 0xFF0D0D10L, 0xFFFFFFFFL),
            palette(FrameDark),
        )
    }

    @Test fun bothThemesMeetTextContrastOnAllFlatSurfaces() {
        fun ratio(a: Color, b: Color): Float {
            val x = a.luminance()
            val y = b.luminance()
            return (maxOf(x, y) + .05f) / (minOf(x, y) + .05f)
        }
        for (p in listOf(FrameLight, FrameDark)) {
            for (surface in listOf(p.bg, p.surface, p.raised, p.mutedSurface)) {
                for (text in listOf(p.text, p.muted, p.tertiaryText)) assertTrue(ratio(text, surface) >= 4.5)
            }
            assertTrue(ratio(p.onInk, p.ink) >= 4.5)
            assertTrue(ratio(p.onDownload, p.download) >= 4.5)
        }
    }

    @Test fun compatibilityMotionUsesApprovedContract() {
        assertEquals(listOf(80, 120, 160, 180, 220, 240, 260, 320),
            listOf(Motion.pressDown, Motion.pressUp, Motion.selection, Motion.controls,
                Motion.tab, Motion.menu, Motion.sheet, Motion.player))
        assertEquals(0.985f, FrameMotion.PressScale, 0f)
        assertEquals(0.86f, FrameMotion.PressAlpha, 0f)
    }
}
