package com.frame.eclipse.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@Composable
fun EclipseSheet(
    onDismiss: () -> Unit,
    navigateUp: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val close by rememberUpdatedState(onDismiss)
    val up by rememberUpdatedState(navigateUp)
    val reducedMotion = rememberReducedMotion()
    val scrim = Frame.colors.scrim
    val fraction = remember { Animatable(if (reducedMotion) 0f else 1f) }
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(1) }
    var dragged by remember { mutableFloatStateOf(0f) }
    var motion by remember { mutableStateOf<Job?>(null) }
    var closing by remember { mutableStateOf(false) }
    fun settle(dismiss: Boolean) {
        if (closing) return
        // A child menu can navigate to its parent without disposing the dialog
        // window. Only dismissal of the root closes that window.
        val parent = if (dismiss) up else null
        val exit = dismiss && parent == null
        closing = exit
        motion?.cancel()
        val start = (fraction.value + dragged / height).coerceIn(0f, 1f)
        parent?.invoke()
        motion =
            scope.launch {
                fraction.snapTo(start)
                dragged = 0f
                if (reducedMotion) fraction.snapTo(if (exit) 1f else 0f)
                else fraction.animateTo(if (exit) 1f else 0f, tween(Motion.sheet, easing = easing))
                if (exit) close()
            }
    }
    LaunchedEffect(reducedMotion) {
        if (!closing) {
            if (reducedMotion) fraction.snapTo(0f)
            else fraction.animateTo(0f, tween(Motion.sheet, easing = easing))
        }
    }
    Dialog(
        onDismissRequest = { settle(true) },
        properties =
            DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect { window?.setDimAmount(0f) }
        BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
            val dismissLabel = stringResource(com.frame.eclipse.R.string.close_panel)
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { alpha = 1f - fraction.value }
                    .background(scrim)
                    .semantics { contentDescription = dismissLabel }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        settle(true)
                    }
            )
            Surface(
                modifier =
                    Modifier.align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .heightIn(max = maxHeight * .94f)
                        .onSizeChanged { height = it.height.coerceAtLeast(1) }
                        .graphicsLayer {
                            translationY =
                                (fraction.value * height + dragged).coerceIn(0f, height.toFloat())
                        }
                        .semantics {
                            dismiss {
                                settle(true)
                                true
                            }
                        },
                shape = FrameShapes.sheet,
                color = colors.surface,
                contentColor = colors.onSurface,
            ) {
                Column(Modifier.navigationBarsPadding()) {
                    Box(
                        Modifier.fillMaxWidth().height(40.dp).pointerInput(height) {
                            detectVerticalDragGestures(
                                onDragStart = { if (!closing) motion?.cancel() },
                                onDragCancel = { settle(false) },
                                onDragEnd = { settle(dragged > height * .22f) },
                                onVerticalDrag = { change, dy ->
                                    change.consume()
                                    if (!closing) dragged = (dragged + dy).coerceIn(0f, height.toFloat())
                                },
                            )
                        },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(39.dp, 4.dp)
                                .background(
                                    Frame.colors.line,
                                    RoundedCornerShape(2.dp),
                                )
                        )
                    }
                    content()
                }
            }
        }
    }
}
