package com.frame.eclipse.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp

/** Static artwork, recomputed only when the component size or theme changes. */
@Composable
internal fun Modifier.platinumWave(hero: Boolean): Modifier {
    val light = Frame.colors == FrameLight
    return drawWithCache {
        val w = size.width
        val h = if (hero) size.height else minOf(size.height, 148.dp.toPx())
        val edge = Path().apply {
            if (hero) {
                moveTo(-.04f * w, .87f * h)
                cubicTo(.07f*w, .41f*h, .19f*w, .68f*h, .40f*w, .59f*h)
                cubicTo(.65f*w, .54f*h, .66f*w, .12f*h, .88f*w, -.05f*h)
            } else {
                moveTo(.30f*w, -.06f*h)
                cubicTo(.58f*w, .02f*h, .68f*w, .64f*h, 1.03f*w, .81f*h)
            }
        }
        val face = Path().apply {
            addPath(edge)
            lineTo(1.04f*w, -.1f*h)
            lineTo(-.04f*w, -.1f*h)
            close()
        }
        val material = Brush.linearGradient(
            0f to Color(0xFFF5F5F7), .28f to Color(0xFFD0D1D5),
            .54f to Color(0xFF929399), .76f to Color(0xFF55565B),
            1f to if (light) Color(0xFFDADBE0) else Color(0xFF242529),
            start = Offset(.05f*w, .36f*h), end = Offset(.98f*w, -.16f*h),
        )
        val lip = Brush.linearGradient(
            listOf(Color.Transparent, Color(0x99FFFFFF), Color.Transparent), Offset.Zero, Offset(w, h))
        val shadow = Brush.verticalGradient(listOf(Color.Transparent,
            if (light) FrameLight.bg else FrameDark.bg), startY = .82f*h, endY = h)
        val rim = Stroke(width = .8.dp.toPx())
        onDrawBehind {
            clipRect(bottom = h) {
                drawPath(face, material, alpha = if (hero) 1f else if (light) .24f else .15f)
                drawPath(edge, lip, alpha = if (hero) .95f else .4f, style = rim)
                if (hero) drawRect(shadow)
            }
        }
    }
}
