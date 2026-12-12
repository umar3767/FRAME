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

/** PLATINUM role colors shared by Compose screens, controls and system surfaces. */
@Immutable
data class FrameColors(
    val bg: Color,        // screen background
    val surface: Color,   // cards, inputs, sheets (flat)
    val raised: Color,    // pressed / selected neutral fill
    val line: Color,      // 1dp hairlines instead of shadows
    val text: Color,
    val muted: Color,
    val ink: Color,       // selected control fill
    val onInk: Color,
    val clay: Color,      // active progress and icons
    val success: Color,
    val error: Color,
    val scrim: Color,
    val mutedSurface: Color, val track: Color, val tertiaryText: Color, val outline: Color,
    val download: Color = Color(0xFF0D0D10), val onDownload: Color = Color.White,
)

val FrameLight = FrameColors(
    bg = Color(0xFFEDEDF0), surface = Color(0xFFF8F8FA), raised = Color.White,
    line = Color(0xFFD1D2D6), text = Color(0xFF202124), muted = Color(0xFF55565A),
    ink = Color(0xFF242529), onInk = Color.White, clay = Color(0xFF242529),
    success = Color(0xFF356247), error = Color(0xFF963C43), scrim = Color(0x61000000),
    mutedSurface = Color(0xFFE1E2E5), track = Color(0xFFD7D8DC),
    tertiaryText = Color(0xFF5F6065), outline = Color(0xFF77787D),
)

val FrameDark = FrameColors(
    bg = Color(0xFF111214), surface = Color(0xFF242529), raised = Color(0xFF303135),
    line = Color(0xFF45464A), text = Color(0xFFF2F2F4), muted = Color(0xFFB0B1B6),
    ink = Color(0xFFC6C7CB), onInk = Color(0xFF151517), clay = Color(0xFFC6C7CB),
    success = Color(0xFFA5BBAA), error = Color(0xFFE2A0A0), scrim = Color(0x7A000000),
    mutedSurface = Color(0xFF19191B), track = Color(0xFF444549),
    tertiaryText = Color(0xFFA0A1A6), outline = Color(0xFF85878C),
)

internal val LocalFrameLight = staticCompositionLocalOf { true }
val LocalFrameColors = staticCompositionLocalOf { FrameLight }

object Frame {
    val colors: FrameColors @Composable get() = LocalFrameColors.current
}

val FrameSans: FontFamily = FontFamily(Font(com.frame.eclipse.R.font.inter))

val FrameTypography = Typography(
    headlineMedium = TextStyle( // screen title: "Медиатека"
        fontFamily = FrameSans, fontWeight = FontWeight.Normal,
        fontSize = 29.sp, lineHeight = 35.sp,
    ),
    titleLarge = TextStyle(     // section: "Продолжить просмотр"
        fontFamily = FrameSans, fontWeight = FontWeight.Medium,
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
    const val PressDown = 90
    const val PressUp = 180
    const val Selection = 180
    const val Controls = 160
    const val Theme = 280
    const val Navigation = 280
    const val Tab = 220
    const val Menu = 240
    const val Sheet = 300
    const val Player = 360
    val Ease = CubicBezierEasing(0.2f, .75f, .2f, 1f)
    const val PressScale = .97f
    const val PressAlpha = .93f
}

private val LocalReducedMotion = staticCompositionLocalOf<Boolean?> { null }

@Composable
private fun observeReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    fun disabled() = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    val state = remember(resolver) { androidx.compose.runtime.mutableStateOf(disabled()) }
    androidx.compose.runtime.DisposableEffect(resolver) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { state.value = disabled() }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        state.value = disabled()
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return state.value
}

@Composable
fun rememberReducedMotion(): Boolean = LocalReducedMotion.current ?: observeReducedMotion()

fun Modifier.framePressable(enabled: Boolean = true, onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduce = rememberReducedMotion()
    val ms = if (reduce) 0 else if (pressed) FrameMotion.PressDown else FrameMotion.PressUp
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
    val reduced = observeReducedMotion()
    val target = if (darkTheme) 1f else 0f
    val fraction by animateFloatAsState(target, tween(if (reduced) 0 else FrameMotion.Theme, easing = FrameMotion.Ease),
        label = "PLATINUM theme")
    val progress = if (reduced) target else fraction
    val c = remember(progress) { transitionPalette(progress) }
    val light = progress < .5f
    val scheme = if (!light) {
        darkColorScheme(
            background = c.bg, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.mutedSurface, surfaceContainer = c.surface,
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
            onSecondary = c.onInk, outline = c.outline, error = c.error,
            onError = c.onInk, errorContainer = c.raised, onErrorContainer = c.error,
        )
    } else {
        lightColorScheme(
            background = c.bg, surface = c.surface, onSurface = c.text,
            surfaceVariant = c.mutedSurface, surfaceContainer = c.surface,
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
            onSecondary = c.onInk, outline = c.outline, error = c.error,
            onError = c.onInk, errorContainer = c.raised, onErrorContainer = c.error,
        )
    }
    CompositionLocalProvider(LocalFrameColors provides c, LocalFrameLight provides light, LocalReducedMotion provides reduced) {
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
