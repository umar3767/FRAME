package com.frame.eclipse.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/** Backgrounds meet at a common luminance so text can switch polarity without disappearing. */
internal fun transitionPalette(darkFraction: Float): FrameColors {
    if (darkFraction <= 0f) return FrameLight
    if (darkFraction >= 1f) return FrameDark
    val light = darkFraction < .5f
    val endpoint = if (light) FrameLight else FrameDark
    val towardsMiddle = if (light) 2 * darkFraction else 2 * (1 - darkFraction)
    val ink = if (light) Color.Black else Color.White
    val onInk = if (light) Color.White else Color.Black
    fun accent(color: Color) = lerp(color, ink, towardsMiddle)
    fun surface(color: Color) = lerp(color, Color(0xFF757575), towardsMiddle)
    return endpoint.copy(
        bg = surface(endpoint.bg), surface = surface(endpoint.surface), raised = surface(endpoint.raised),
        line = surface(endpoint.line), mutedSurface = surface(endpoint.mutedSurface), track = surface(endpoint.track),
        text = accent(endpoint.text), muted = accent(endpoint.muted), tertiaryText = accent(endpoint.tertiaryText),
        ink = accent(endpoint.ink), onInk = lerp(endpoint.onInk, onInk, towardsMiddle),
        clay = accent(endpoint.clay), success = accent(endpoint.success), error = accent(endpoint.error),
        outline = accent(endpoint.outline), scrim = lerp(FrameLight.scrim, FrameDark.scrim, darkFraction),
    )
}
