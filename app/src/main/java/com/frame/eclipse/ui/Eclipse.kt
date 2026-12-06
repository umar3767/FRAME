package com.frame.eclipse.ui

import android.text.format.Formatter
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.frame.eclipse.FrameApp
import com.frame.eclipse.data.Media
import kotlinx.coroutines.*

// Compatibility API for existing screens. FrameTheme is the single palette authority.
val colors
    @Composable get() = MaterialTheme.colorScheme
val radius = FrameShapes.control
val sandLight: Boolean
    @Composable get() = Frame.colors.bg == FrameLight.bg

@Composable
fun sandBackground(): Brush = Brush.verticalGradient(listOf(Frame.colors.bg, Frame.colors.bg))

// Legacy audio illustration retained until the player is migrated in stage 2.
fun sandAudioBackground(): Brush =
    Brush.verticalGradient(listOf(Color(0xff615952), Color(0xff292421)))

@Composable
fun sandAccent(): Brush = Brush.verticalGradient(listOf(Frame.colors.ink, Frame.colors.ink))

@Composable
fun sandPanel(): Brush = Brush.verticalGradient(listOf(Frame.colors.surface, Frame.colors.surface))
val contentGutter: Dp
    @Composable
    get() {
        val width = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
        val density = androidx.compose.ui.platform.LocalDensity.current
        return if (width > 0 && with(density) { width.toDp() } < 360.dp) 16.dp else 20.dp
    }

object Motion {
    const val pressDown = FrameMotion.PressDown
    const val pressUp = FrameMotion.PressUp
    const val selection = FrameMotion.Selection
    const val controls = FrameMotion.Controls
    const val tab = FrameMotion.Tab
    const val menu = FrameMotion.Menu
    const val sheet = FrameMotion.Sheet
    const val player = FrameMotion.Player
}

val easing = FrameMotion.Ease

@Composable
fun Eclipse(dark: Boolean, content: @Composable () -> Unit) =
    FrameTheme(darkTheme = dark, content = content)

@Composable
fun EclipseTabTransition(page: Int, content: @Composable (Int) -> Unit) {
    var lastPage by remember { mutableIntStateOf(page) }
    val reducedMotion = rememberReducedMotion()
    val progress = remember(page, reducedMotion) { Animatable(if (page == lastPage || reducedMotion) 1f else 0f) }
    LaunchedEffect(page, reducedMotion) {
        lastPage = page
        if (reducedMotion) progress.snapTo(1f)
        else if (progress.value < 1f) progress.animateTo(1f, tween(Motion.tab, easing = easing))
    }
    Box(
        Modifier.fillMaxSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.ModulateAlpha
            alpha = .55f + .45f * progress.value
            translationY = 6.dp.toPx() * (1f - progress.value)
        }
    ) {
        content(page)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Timeline(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChangeFinished: () -> Unit,
    ink: Color = Color.Unspecified,
    enabled: Boolean = true,
) {
    val name = LocalContext.current.getString(com.frame.eclipse.R.string.playback_position)
    val active = if (ink == Color.Unspecified) Frame.colors.clay else ink
    val inactive = if (ink == Color.Unspecified) Frame.colors.line else ink.copy(alpha = .30f)
    Slider(
        value = value,
        enabled = enabled,
        onValueChange = onValueChange,
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        modifier =
            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = name },
        thumb = {
            Spacer(
                Modifier.size(14.dp)
                    .background(active, androidx.compose.foundation.shape.CircleShape)
            )
        },
        track = {
            val fraction =
                if (valueRange.endInclusive > valueRange.start)
                    ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
                else 0f
            Box(
                Modifier.fillMaxWidth()
                    .height(4.dp)
                    .clip(radius)
                    .background(inactive)
            ) {
                Spacer(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(active))
            }
        },
    )
}

@Composable
fun Action(
    icon: ImageVector,
    name: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedMotion = rememberReducedMotion()
    val scale by
        animateFloatAsState(
            if (pressed && !reducedMotion) FrameMotion.PressScale else 1f,
            tween(if (pressed) Motion.pressDown else Motion.pressUp, easing = easing),
            label = "press",
        )
    IconButton(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
    ) {
        Icon(
            icon,
            contentDescription = name,
            modifier =
                Modifier.size(23.dp).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    alpha = if (pressed) FrameMotion.PressAlpha else 1f
                },
        )
    }
}

@Composable
fun Label(text: String, size: Int = 15, muted: Boolean = false, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier,
        fontSize = size.sp,
        lineHeight = (size + 6).sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        color = if (muted) colors.onSurfaceVariant else colors.onSurface,
    )
}

@Composable
fun Heading(title: String, action: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium)
        action()
    }
}

@Composable
fun Segments(labels: List<String>, selected: Int, select: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectableGroup()
            .padding(vertical = 3.dp)
    ) {
        labels.forEachIndexed { i, s ->
            val fill by
                androidx.compose.animation.animateColorAsState(
                    if (i == selected) Frame.colors.raised else Frame.colors.surface,
                    tween(Motion.selection, easing = easing),
                    label = "segment",
                )
            Box(
                Modifier.weight(1f)
                    .padding(horizontal = 3.dp)
                    .heightIn(min = 48.dp)
                    .clip(FrameShapes.control)
                    .background(fill)
                    .border(1.dp, Frame.colors.line, FrameShapes.control)
                    .selectable(i == selected, role = Role.Tab) { select(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s,
                    fontSize = 13.sp,
                    color = if (i == selected) Frame.colors.text else Frame.colors.muted,
                )
            }
        }
    }
}

@Composable
fun Arc(modifier: Modifier = Modifier) {
    val bg = colors.background
    val tint = if (bg == FrameDark.bg) Color(0xfff5e4ca) else Color(0xff806b53)
    Canvas(modifier.clipToBounds()) {
        val r = size.width * .77f
        val center = Offset(size.width * .56f, r + size.height * .18f)
        // Feather the lit rim into the background, concentrating light on the upper left.
        val outer = r + 19.dp.toPx()
        val rim = r / outer
        drawCircle(
            Brush.radialGradient(
                0f to bg,
                (rim - .02f) to bg,
                (rim - .006f) to tint.copy(alpha = .08f),
                (rim - .0025f) to tint.copy(alpha = .42f),
                rim to tint,
                (rim + (1f - rim) * .12f) to tint.copy(alpha = .46f),
                (rim + (1f - rim) * .45f) to tint.copy(alpha = .13f),
                1f to Color.Transparent,
                center = center,
                radius = outer,
            ),
            outer,
            center,
        )
        drawRect(
            Brush.horizontalGradient(
                0f to bg.copy(alpha = .60f),
                .25f to Color.Transparent,
                .46f to bg.copy(alpha = .07f),
                .76f to bg.copy(alpha = .76f),
                1f to bg,
            )
        )
    }
}

fun time(ms: Long): String {
    val sec = ms.coerceAtLeast(0) / 1000
    return if (sec >= 3600) "%d:%02d:%02d".format(sec / 3600, sec / 60 % 60, sec % 60)
    else "%d:%02d".format(sec / 60, sec % 60)
}

@Composable fun bytes(n: Long) = Formatter.formatFileSize(LocalContext.current, n)

@Composable
fun Art(item: Media, modifier: Modifier = Modifier, cover: Boolean = true, corner: Dp = 12.dp) {
    val app = LocalContext.current.applicationContext as FrameApp
    val bitmap by
        produceState<android.graphics.Bitmap?>(app.covers.cached(item.id), item.id) {
            if (value == null) value = app.covers.get(item, app.media.file(item))
        }
    Box(
        modifier.clip(RoundedCornerShape(corner)).background(colors.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        if (image != null)
            Image(
                image.asImageBitmap(),
                null,
                Modifier.fillMaxSize(),
                contentScale = if (cover && !(item.video && image.height > image.width)) ContentScale.Crop else ContentScale.Fit,
            )
        else
            Icon(
                if (item.video) Icons.Outlined.Movie else Icons.Outlined.MusicNote,
                null,
                tint = colors.primary,
            )
    }
}

@Composable
fun MediaRow(item: Media, play: () -> Unit, menu: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 66.dp).clickable(onClick = play),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Art(item, Modifier.size(68.dp))
        Column(Modifier.weight(1f)) {
            Label(item.title)
            Label(item.fileName.substringAfterLast('.').uppercase() + " · " + time(item.duration) + " · " + bytes(item.bytes), 12, true)
        }
        menu()
    }
}

@Composable
fun Notice(text: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = FrameSpace.sm).frameSurface().padding(FrameSpace.lg)) { Label(text, 14, true) }
}
