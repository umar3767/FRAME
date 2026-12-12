package com.frame.eclipse.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier

@OptIn(ExperimentalSharedTransitionApi::class)
private data class PlayerScopes(val shared: SharedTransitionScope, val visibility: AnimatedVisibilityScope)

@OptIn(ExperimentalSharedTransitionApi::class)
private val LocalPlayerScopes = staticCompositionLocalOf<PlayerScopes?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PlayerTransition(full: Boolean, content: @Composable (Boolean) -> Unit) {
    val reduced = rememberReducedMotion()
    SharedTransitionLayout(Modifier.fillMaxSize()) {
        val shared = this
        AnimatedContent(full, modifier = Modifier.fillMaxSize(), transitionSpec = {
            val fade = tween<Float>(if (reduced) 0 else Motion.tab, easing = easing)
            (fadeIn(fade) togetherWith fadeOut(fade)).using(null)
        }, label = "Audio player") { expanded ->
            val scopes = if (reduced) null else remember(shared, this) { PlayerScopes(shared, this) }
            CompositionLocalProvider(LocalPlayerScopes provides scopes) { content(expanded) }
        }
    }
}

internal enum class PlayerPart { Cover, Title, Transport }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.playerPart(id: String, part: PlayerPart): Modifier {
    val scopes = LocalPlayerScopes.current ?: return this
    return with(scopes.shared) {
        val state = rememberSharedContentState(id to part)
        val bounds = remember { BoundsTransform { _, _ -> tween(Motion.player, easing = easing) } }
        if (part == PlayerPart.Cover) sharedElement(state, scopes.visibility, boundsTransform = bounds)
        else sharedBounds(state, scopes.visibility, boundsTransform = bounds,
            enter = fadeIn(tween(Motion.player, easing = easing)), exit = fadeOut(tween(Motion.player, easing = easing)))
    }
}
