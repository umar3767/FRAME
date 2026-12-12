package com.frame.eclipse.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.frame.eclipse.R

@Composable
internal fun PlatinumNavigation(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf(stringResource(R.string.home), stringResource(R.string.library),
        stringResource(R.string.downloads))
    val icons = listOf(Icons.Outlined.Home, Icons.Outlined.Collections, Icons.Outlined.FileDownload)
    val c = Frame.colors
    val leftToRight = LocalLayoutDirection.current == LayoutDirection.Ltr
    val offset = animateFloatAsState((if (leftToRight) selected else 2 - selected).toFloat(),
        tween(if (rememberReducedMotion()) 0 else FrameMotion.Navigation, easing = FrameMotion.Ease),
        label = "navigation position")
    val dark = !sandLight
    val material = remember(dark) { Brush.verticalGradient(if (dark)
        listOf(Color(0xFFD0D1D6), Color(0xFF92939A)) else listOf(Color(0xFF414246), Color(0xFF18191B))) }
    val mask = remember { Path() }
    Box(Modifier.fillMaxWidth().padding(horizontal = contentGutter, vertical = 6.dp)
        .clip(FrameShapes.pill).background(c.mutedSurface)
        .border(1.dp, c.line, FrameShapes.pill).padding(5.dp)) {
        @Composable fun Contents(activeLayer: Boolean) {
            Row(Modifier.fillMaxWidth().then(if (activeLayer) Modifier.clearAndSetSemantics { }
                .drawWithContent {
                    val width = size.width / labels.size
                    val x = offset.value * width
                    val radius = CornerRadius(size.height / 2)
                    mask.reset()
                    mask.addRoundRect(RoundRect(Rect(Offset(x, 0f), Size(width, size.height)), radius))
                    clipPath(mask) { drawRect(material); this@drawWithContent.drawContent() }
                } else Modifier.selectableGroup())) {
                labels.forEachIndexed { index, label ->
                    val content = if (activeLayer) c.onInk else c.text
                    Column(Modifier.weight(1f).heightIn(min = 48.dp)
                        .then(if (activeLayer) Modifier else Modifier.clip(FrameShapes.pill)
                            .selectable(selected == index, role = Role.Tab) { onSelect(index) }
                            .semantics { contentDescription = label }),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(icons[index], null, Modifier.size(21.dp), tint = content)
                        Text(label, color = content, style = MaterialTheme.typography.labelSmall,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        Contents(false)
        Contents(true)
    }
}
