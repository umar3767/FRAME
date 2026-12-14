package com.frame.eclipse.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.frame.eclipse.R
import com.frame.eclipse.data.Media

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiniAudio(item: Media, playing: Boolean, position: Long, hasNext: Boolean,
    expand: () -> Unit, hide: () -> Unit, toggle: () -> Unit, next: () -> Unit, stop: () -> Unit) {
    var options by remember(item.id) { mutableStateOf(false) }
    val openLabel = stringResource(R.string.open_audio_player)
    val hideLabel = stringResource(R.string.hide_mini)
    val stopLabel = stringResource(R.string.close_audio)
    val onExpand by rememberUpdatedState(expand)
    val onHide by rememberUpdatedState(hide)
    val c = Frame.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).frameSurface(FrameShapes.card)
        .padding(horizontal = 10.dp, vertical = 3.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).heightIn(min = 52.dp)
                .combinedClickable(onClick = expand, onLongClick = { options = true })
                .pointerInput(item.id) {
                    var distance = 0f
                    val threshold = 40.dp.toPx()
                    detectVerticalDragGestures(onDragStart = { distance = 0f },
                        onDragCancel = { distance = 0f },
                        onDragEnd = { if (distance >= threshold) onHide() else if (distance <= -threshold) onExpand() },
                        onVerticalDrag = { change, dy -> change.consume(); distance += dy })
                }
                .semantics {
                    contentDescription = openLabel
                    customActions = listOf(CustomAccessibilityAction(hideLabel) { hide(); true })
                }, verticalAlignment = Alignment.CenterVertically) {
                Art(item, Modifier.size(48.dp).playerPart(item.id, PlayerPart.Cover))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, modifier = Modifier.playerPart(item.id, PlayerPart.Title), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(if (playing) R.string.playing_now else R.string.paused),
                        maxLines = 1, color = c.muted, style = MaterialTheme.typography.bodySmall)
                }
            }
            Action(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                stringResource(if (playing) R.string.pause_playback else R.string.play),
                modifier = Modifier.playerPart(item.id, PlayerPart.Transport).clip(FrameShapes.pill).background(platinumSatin()), tint = Color(0xFF17181B), onClick = toggle)
            Action(Icons.Outlined.SkipNext, stringResource(R.string.next), enabled = hasNext, onClick = next)
        }
        Box(Modifier.fillMaxWidth().height(2.dp).clip(FrameShapes.pill).background(c.track)) {
            Spacer(Modifier.fillMaxWidth((position.toFloat() / item.duration.coerceAtLeast(1)).coerceIn(0f, 1f))
                .fillMaxHeight().background(c.ink))
        }
    }
    if (options) EclipseSheet(onDismiss = { options = false }) {
        MiniOption(hideLabel) { options = false; hide() }
        MiniOption(stopLabel) { options = false; stop() }
    }
}

@Composable
private fun MiniOption(label: String, activate: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .clearAndSetSemantics {
            contentDescription = label
            role = Role.Button
            onClick { activate(); true }
        }
        .clickable(role = Role.Button, onClick = activate)
        .padding(horizontal = contentGutter), verticalAlignment = Alignment.CenterVertically) {
        Text(label)
    }
}
