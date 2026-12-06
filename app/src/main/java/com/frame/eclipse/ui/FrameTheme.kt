package com.frame.eclipse.ui

import android.provider.Settings
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ───────────── 1. COLORS ─────────────
 * Rules: max ONE accent per screen, max TWO surface levels.
 * `ink`  = main CTA (one per screen). `clay` = rare live accent
 * (progress, heart, seek). Clay on cream is ~3.6:1: use for graphics and
 * large text only, never for small body text. */
@Immutable
data class FrameColors(
    val bg: Color,        // screen background
    val surface: Color,   // cards, inputs, sheets (flat)
    val raised: Color,    // pressed / selected neutral fill
    val line: Color,      // 1dp hairlines instead of shadows
    val text: Color,
    val muted: Color,
    val ink: Color,       // primary button fill
    val onInk: Color,
    val clay: Color,      // live accent
    val success: Color,
    val error: Color,
    val scrim: Color,
)

val FrameLight = FrameColors(
    bg = Color(0xFFF5F0E8),
    surface = Color(0xFFFBF8F3),
    raised = Color(0xFFEFE7DB),
    line = Color(0xFFE6DCCF),
    text = Color(0xFF1F1A16),
    muted = Color(0xFF6F655A),
    ink = Color(0xFF39291F),
    onInk = Color(0xFFFBF8F3),
    clay = Color(0xFFC9673F),
    success = Color(0xFF506452),
    error = Color(0xFFA14435),
    scrim = Color(0x52211B16),
)

// Warm charcoal, never pure black.
val FrameDark = FrameColors(
    bg = Color(0xFF1F1B18),
    surface = Color(0xFF272320),
    raised = Color(0xFF302B27),
    line = Color(0xFF3A342F),
    text = Color(0xFFF3EDE4),
    muted = Color(0xFFB3A79A),
    ink = Color(0xFFE9DFD1),
    onInk = Color(0xFF1F1B18),
    clay = Color(0xFFD97757),
    success = Color(0xFF8FAE92),
    error = Color(0xFFD9776A),
    scrim = Color(0x99000000),
)

val LocalFrameColors = staticCompositionLocalOf { FrameLight }

object Frame {
    val colors: FrameColors @Composable get() = LocalFrameColors.current
}

/* ───────────── 2. TYPOGRAPHY ─────────────
 * Serif = screen titles, player title, empty-state titles (light weight).
 * Sans  = all UI. Bundle fonts in res/font and swap the two lines below:
 *   FontFamily(Font(R.font.newsreader_light, FontWeight.Light), ...)
 *   FontFamily(Font(R.font.inter_regular, FontWeight.Normal), ...) */
val FrameSerif: FontFamily = FontFamily.Serif      // TODO: Newsreader / Lora
// Use the Inter resource already shipped by FRAME. Keep the source's generic Serif until a font is approved.
val FrameSans: FontFamily = FontFamily(Font(com.frame.eclipse.R.font.inter))

val FrameTypography = Typography(
    headlineMedium = TextStyle( // screen title: "Медиатека"
        fontFamily = FrameSerif, fontWeight = FontWeight.Light,
        fontSize = 27.sp, lineHeight = 32.sp,
    ),
    titleLarge = TextStyle(     // section: "Продолжить просмотр"
        fontFamily = FrameSerif, fontWeight = FontWeight.Normal,
        fontSize = 19.sp, lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(    // media title
        fontFamily = FrameSans, fontWeight = FontWeight.Medium,
        fontSize = 15.sp, lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FrameSans, fontWeight = FontWeight.Normal,
        fontSize = 15.sp, lineHeight = 22.sp,
    ),
    bodySmall = TextStyle(      // meta: "MP4 · 22:14"
        fontFamily = FrameSans, fontWeight = FontWeight.Normal,
        fontSize = 13.sp, lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(     // buttons
        fontFamily = FrameSans, fontWeight = FontWeight.Medium,
        fontSize = 15.sp, lineHeight = 20.sp,
    ),
    labelSmall = TextStyle(     // section caps: "СЕТЬ"
        fontFamily = FrameSans, fontWeight = FontWeight.Medium,
        fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.8.sp,
    ),
)

/* ───────────── 3. SHAPES (three radii only) ───────────── */
object FrameShapes {
    val control = RoundedCornerShape(12.dp) // inputs, chips, small buttons
    val card = RoundedCornerShape(20.dp)    // cards, tiles, list groups
    val sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val pill = RoundedCornerShape(percent = 50)
}

val FrameMaterialShapes = Shapes(
    small = FrameShapes.control,
    medium = FrameShapes.card,
    large = RoundedCornerShape(28.dp),
)

object FrameSpace { // 4/8 grid
    val xs = 4.dp; val sm = 8.dp; val md = 12.dp
    val lg = 16.dp; val xl = 20.dp; val screen = 20.dp; val xxl = 24.dp
}

/* ───────────── 4. MOTION (from the Figma handoff contract) ───────────── */
object FrameMotion {
    const val PressDown = 80
    const val PressUp = 120
    const val Selection = 160
    const val Controls = 180
    const val Tab = 220
    const val Menu = 240
    const val Sheet = 260
    const val Player = 320
    val Ease = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val PressScale = 0.985f
    const val PressAlpha = 0.86f
}

@Composable
fun rememberReducedMotion(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
}

/** Press feedback: scale .985 + alpha .86, no bounce. */
fun Modifier.framePressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = rememberReducedMotion()
    val ms = if (pressed) FrameMotion.PressDown else FrameMotion.PressUp
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && !reduce) FrameMotion.PressScale else 1f,
        animationSpec = tween(ms, easing = FrameMotion.Ease), label = "pressScale",
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) FrameMotion.PressAlpha else 1f,
        animationSpec = tween(ms, easing = FrameMotion.Ease), label = "pressAlpha",
    )
    this
        .graphicsLayer { scaleX = pressScale; scaleY = pressScale; alpha = pressAlpha }
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

/** Soft pulse for an ACTIVE download (1.6s). Static when reduced motion is on. */
@Composable
fun rememberPulseAlpha(): Float {
    if (rememberReducedMotion()) return 1f
    val t = rememberInfiniteTransition(label = "pulse")
    val a by t.animateFloat(
        initialValue = 1f, targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            tween(800, easing = FrameMotion.Ease), RepeatMode.Reverse
        ), label = "pulseAlpha",
    )
    return a
}

/* ───────────── 5. FLAT SURFACE (replaces gradient "pillow" cards) ───────────── */
@Composable
fun Modifier.frameSurface(
    shape: Shape = FrameShapes.card,
    raised: Boolean = false,
    hairline: Boolean = true,
): Modifier {
    val c = Frame.colors
    return this
        .clip(shape)
        .background(if (raised) c.raised else c.surface, shape)
        .then(if (hairline) Modifier.border(BorderStroke(1.dp, c.line), shape) else Modifier)
}

/* ───────────── 6. THEME ───────────── */
@Composable
fun FrameTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val c = if (darkTheme) FrameDark else FrameLight
    val scheme = if (darkTheme) {
        darkColorScheme(
            background = c.bg, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.raised, surfaceContainer = c.surface,
            surfaceContainerLow = c.surface, surfaceContainerHigh = c.raised,
            surfaceContainerHighest = c.raised, surfaceContainerLowest = c.bg,
            outlineVariant = c.line, scrim = c.scrim,
            onBackground = c.text, onSurfaceVariant = c.muted,
            primary = c.ink, onPrimary = c.onInk, secondary = c.clay,
            primaryContainer = c.raised, onPrimaryContainer = c.text,
            secondaryContainer = c.raised, onSecondaryContainer = c.text,
            tertiary = c.ink, onTertiary = c.onInk,
            tertiaryContainer = c.raised, onTertiaryContainer = c.text,
            inverseSurface = c.ink, inverseOnSurface = c.onInk, inversePrimary = c.onInk,
            surfaceTint = c.surface, surfaceBright = c.surface, surfaceDim = c.bg,
            onSecondary = c.onInk, outline = c.line, error = c.error,
            onError = c.onInk, errorContainer = c.raised, onErrorContainer = c.error,
        )
    } else {
        lightColorScheme(
            background = c.bg, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.raised, surfaceContainer = c.surface,
            surfaceContainerLow = c.surface, surfaceContainerHigh = c.raised,
            surfaceContainerHighest = c.raised, surfaceContainerLowest = c.bg,
            outlineVariant = c.line, scrim = c.scrim,
            onBackground = c.text, onSurfaceVariant = c.muted,
            primary = c.ink, onPrimary = c.onInk, secondary = c.clay,
            primaryContainer = c.raised, onPrimaryContainer = c.text,
            secondaryContainer = c.raised, onSecondaryContainer = c.text,
            tertiary = c.ink, onTertiary = c.onInk,
            tertiaryContainer = c.raised, onTertiaryContainer = c.text,
            inverseSurface = c.ink, inverseOnSurface = c.onInk, inversePrimary = c.onInk,
            surfaceTint = c.surface, surfaceBright = c.surface, surfaceDim = c.bg,
            onSecondary = c.onInk, outline = c.line, error = c.error,
            onError = c.onInk, errorContainer = c.raised, onErrorContainer = c.error,
        )
    }
    CompositionLocalProvider(LocalFrameColors provides c) {
        MaterialTheme(
            colorScheme = scheme,
            typography = FrameTypography,
            shapes = FrameMaterialShapes,
            content = content,
        )
    }
}

/* Usage:
 *   FrameTheme { Surface(color = Frame.colors.bg) { ... } }
 *   Card:   Modifier.frameSurface()                 // flat, 1dp line
 *   Row:    Modifier.frameSurface(hairline = false) // inside a grouped list
 *   Button: Modifier.background(Frame.colors.ink, FrameShapes.control).framePressable { }
 *   Title:  Text("Медиатека", style = MaterialTheme.typography.headlineMedium)
 */
