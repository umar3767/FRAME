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
internal fun Modifier.platinumWave(): Modifier {
    val light = LocalFrameLight.current
    return drawWithCache {
        val w = size.width
        val h = minOf(size.height, 148.dp.toPx())
        val edge = Path().apply {
            moveTo(.30f*w, -.06f*h)
            cubicTo(.58f*w, .02f*h, .68f*w, .64f*h, 1.03f*w, .81f*h)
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
        val rim = Stroke(width = .8.dp.toPx())
        onDrawBehind {
            clipRect(bottom = h) {
                drawPath(face, material, alpha = if (light) .24f else .15f)
                drawPath(edge, lip, alpha = .4f, style = rim)
            }
        }
    }
}

// The hero has its own geometry. Its lower fold meets the two controls at
// their real top edge, including when a longer label expands the panel.
@Composable
internal fun Modifier.homeWave(): Modifier {
    val light = LocalFrameLight.current
    val canvas = Frame.colors.bg
    return drawWithCache {
        val w = size.width
        val h = size.height
        val shoulder = 110.dp.toPx().coerceAtMost(h * .48f)
        val ridge = Path().apply {
            moveTo(-.04f * w, shoulder * 1.55f)
            cubicTo(.08f*w, .65f*shoulder, .32f*w, 1.18f*shoulder, .54f*w, .79f*shoulder)
            cubicTo(.76f*w, .44f*shoulder, .69f*w, -.02f*shoulder, .93f*w, -.18f*shoulder)
        }
        val silver = Path().apply {
            addPath(ridge)
            lineTo(-.04f*w, -.18f*shoulder)
            close()
        }
        val reflection = Path().apply {
            moveTo(.14f*w, 1.03f*shoulder)
            cubicTo(.42f*w, .66f*shoulder, .52f*w, 1.52f*shoulder, .77f*w, .22f*shoulder)
            cubicTo(.83f*w, -.06f*shoulder, .92f*w, -.10f*shoulder, 1.01f*w, -.10f*shoulder)
        }
        val material = Brush.linearGradient(
            0f to Color(0xFFF5F5F7), .28f to Color(0xFFD0D1D5),
            .54f to Color(0xFF929399), .76f to Color(0xFF55565B),
            1f to if (light) Color(0xFFDADBE0) else Color(0xFF242529),
            start = Offset(-.12f*w, shoulder), end = Offset(1.13f*w, -.25f*shoulder),
        )
        val body = Brush.verticalGradient(
            0f to if (light) Color(0xFFC6C7CB) else Color(0xFF54555B),
            .42f to if (light) Color(0xFFDADBE0) else Color(0xFF38393E),
            1f to canvas,
        )
        val lightPool = Brush.radialGradient(
            listOf(Color(0xE6FFFFFF), Color(0x70F5F5F7), Color.Transparent),
            center = Offset(.39f*w, shoulder * 1.04f), radius = .63f*w,
        )
        val sheen = Brush.linearGradient(
            0f to Color.Transparent, .29f to Color(0x82FFFFFF),
            .59f to Color(0xADFFFFFF), .86f to Color.Transparent,
            start = Offset(.46f*w, .22f*shoulder), end = Offset(.94f*w, shoulder),
        )
        val edge = Brush.horizontalGradient(
            listOf(Color.Transparent, Color.White, Color(0xFFDDDDE2), Color.White, Color.Transparent))
        val hairline = Stroke(.75.dp.toPx())
        val shine = Stroke(10.dp.toPx())
        onDrawBehind {
            drawRect(body)
            drawPath(reflection, sheen, alpha = .25f, style = shine)
            drawPath(reflection, edge, alpha = .48f, style = hairline)
            drawPath(silver, material)
            drawPath(silver, lightPool)
            drawPath(ridge, edge, alpha = .65f, style = hairline)
        }
    }
}

@Composable
internal fun Modifier.downloadSurface(): Modifier {
    val light = LocalFrameLight.current
    return drawWithCache {
        val w = size.width
        val h = size.height
        val radius = 32.dp.toPx()
        val shell = Path().apply {
            moveTo(0f, radius)
            cubicTo(.02f*w, -.05f*h, .16f*w, -.09f*h, .36f*w, -.015f*h)
            cubicTo(.77f*w, .15f*h, .93f*w, -.23f*h, w, radius)
            lineTo(w, h - radius)
            cubicTo(w, h + .09f*h, .79f*w, h + .03f*h, .55f*w, h)
            cubicTo(.21f*w, h - .04f*h, .03f*w, h + .06f*h, 0f, h - radius)
            close()
        }
        val plate = Brush.linearGradient(
            0f to Color(0xFFFAFAFC), .28f to Color(0xFFC9CACF),
            .6f to if (light) Color(0xFFE1E2E6) else Color(0xFFA7A8AE),
            1f to Color(0xFFF2F2F4),
            start = Offset.Zero, end = Offset(w * .55f, h * 1.24f))
        val bevel = Brush.verticalGradient(
            0f to Color(0x88FFFFFF), .33f to Color.Transparent, .6f to Color(0x25242529),
            .92f to Color(0x66FFFFFF), 1f to Color(0xAAFFFFFF))
        val outline = Stroke(.8.dp.toPx())
        onDrawBehind {
            drawPath(shell, plate)
            drawPath(shell, bevel)
            drawPath(shell, Color.White, alpha = .65f, style = outline)
        }
    }
}
