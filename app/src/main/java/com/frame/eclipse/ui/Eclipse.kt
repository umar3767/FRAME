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

private val Dark =
    darkColorScheme(
        background = Color(0xff0b0b0b),
        surface = Color(0xff161616),
        surfaceVariant = Color(0xff252422),
        primary = Color(0xffb9a58c),
        onPrimary = Color(0xff171715),
        onSurface = Color(0xfff2f0ec),
        onBackground = Color(0xfff2f0ec),
        onSurfaceVariant = Color(0xffa2a09d),
        error = Color(0xffe49b94),
    )
private val Light =
    lightColorScheme(
        background = Color(0xffede2d8),
        surface = Color(0xfff3eae1),
        surfaceVariant = Color(0xffe6d8cb),
        primary = Color(0xff39291f),
        onPrimary = Color(0xfffff9f2),
        onSurface = Color(0xff211b16),
        onBackground = Color(0xff211b16),
        onSurfaceVariant = Color(0xff74665b),
        outline = Color(0xff74665b),
        outlineVariant = Color(0xffd9c9bb),
        error = Color(0xffa14435),
    )
val colors
    @Composable get() = MaterialTheme.colorScheme
val radius = RoundedCornerShape(12.dp)
val sandLight: Boolean
    @Composable get() = colors.background == Light.background

@Composable
fun sandBackground(): Brush =
    if (sandLight) Brush.verticalGradient(listOf(Color(0xfff2e8df), Color(0xffe9ddd2)))
    else Brush.verticalGradient(listOf(colors.background, colors.background))

fun sandAudioBackground(): Brush =
    Brush.verticalGradient(listOf(Color(0xff615952), Color(0xff292421)))

@Composable
fun sandAccent(): Brush =
    if (sandLight) Brush.verticalGradient(listOf(Color(0xff66503d), Color(0xff39291f)))
    else Brush.verticalGradient(listOf(colors.primary, colors.primary))

@Composable
fun sandPanel(): Brush =
    if (sandLight) Brush.verticalGradient(listOf(Color(0xfff3eae2), Color(0xffe8dace)))
    else Brush.verticalGradient(listOf(colors.surface, colors.surfaceVariant))
val contentGutter: Dp
    @Composable
    get() {
        val width = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.width
        val density = androidx.compose.ui.platform.LocalDensity.current
        return if (width > 0 && with(density) { width.toDp() } < 360.dp) 16.dp else 20.dp
    }

object Motion {
    const val pressDown = 80
    const val pressUp = 120
    const val selection = 160
    const val controls = 180
    const val tab = 220
    const val menu = 240
    const val sheet = 260
    const val player = 320
}

val easing = CubicBezierEasing(.2f, 0f, 0f, 1f)

@Composable
fun Eclipse(dark: Boolean, content: @Composable () -> Unit) {
    val inter =
        androidx.compose.ui.text.font.FontFamily(
            androidx.compose.ui.text.font.Font(com.frame.eclipse.R.font.inter)
        )
    val base = Typography()
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography =
            Typography(
                bodyLarge = base.bodyLarge.copy(fontFamily = inter),
                bodyMedium = base.bodyMedium.copy(fontFamily = inter),
                labelLarge = base.labelLarge.copy(fontFamily = inter),
                titleLarge = base.titleLarge.copy(fontFamily = inter),
            ),
        content = content,
    )
}

@Composable
fun EclipseTabTransition(page: Int, content: @Composable (Int) -> Unit) {
    var lastPage by remember { mutableIntStateOf(page) }
    val progress = remember(page) { Animatable(if (page == lastPage) 1f else 0f) }
    LaunchedEffect(page) {
        lastPage = page
        if (progress.value < 1f) progress.animateTo(1f, tween(Motion.tab, easing = easing))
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
    val active = if (ink == Color.Unspecified) colors.primary else ink
    val inactive = if (ink == Color.Unspecified) colors.onSurface.copy(alpha = .24f) else ink.copy(alpha = .30f)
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
                ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
                    .coerceIn(0f, 1f)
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
    val scale by
        animateFloatAsState(
            if (pressed) .985f else 1f,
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
                    alpha = if (pressed) .86f else 1f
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
        Text(title, Modifier.weight(1f), fontSize = 27.sp, fontWeight = FontWeight.SemiBold)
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
                    if (i == selected) colors.primary else colors.surface,
                    tween(Motion.selection, easing = easing),
                    label = "segment",
                )
            Box(
                Modifier.weight(1f)
                    .padding(horizontal = 3.dp)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (i == selected && sandLight) sandAccent() else Brush.verticalGradient(listOf(fill, fill)))
                    .selectable(i == selected, role = Role.Tab) { select(i) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    s,
                    fontSize = 13.sp,
                    color = if (i == selected) colors.onPrimary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun Arc(modifier: Modifier = Modifier) {
    val bg = colors.background
    val tint = if (bg == Dark.background) Color(0xfff5e4ca) else Color(0xff806b53)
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
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(18.dp)).background(colors.surface).padding(16.dp)) { Label(text, 14, true) }
}
