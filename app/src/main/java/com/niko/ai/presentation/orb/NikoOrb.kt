package com.niko.ai.presentation.orb

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import com.niko.ai.domain.model.OrbState
import com.niko.ai.presentation.theme.NikoAccentPink
import com.niko.ai.presentation.theme.NikoError
import com.niko.ai.presentation.theme.NikoOffline
import com.niko.ai.presentation.theme.NikoViolet
import com.niko.ai.presentation.theme.NikoVioletBright
import com.niko.ai.presentation.theme.NikoVioletDeep
import com.niko.ai.presentation.theme.OrbCore
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private data class OrbPalette(
    val core: Color,
    val inner: Color,
    val outer: Color,
    val glow: Color,
)

private fun paletteFor(state: OrbState): OrbPalette = when (state) {
    OrbState.OFFLINE -> OrbPalette(
        core = Color(0xFFCBD5E1),
        inner = NikoOffline,
        outer = Color(0xFF334155),
        glow = Color(0xFF475569),
    )
    OrbState.ERROR -> OrbPalette(
        core = Color(0xFFFFD1D8),
        inner = NikoError,
        outer = Color(0xFF7F1D2B),
        glow = NikoError,
    )
    OrbState.LISTENING -> OrbPalette(
        core = Color(0xFFEBD6FF),
        inner = NikoVioletBright,
        outer = NikoVioletDeep,
        glow = NikoAccentPink,
    )
    OrbState.SPEAKING -> OrbPalette(
        core = Color(0xFFF2E3FF),
        inner = NikoAccentPink,
        outer = NikoVioletDeep,
        glow = NikoVioletBright,
    )
    else -> OrbPalette(
        core = OrbCore,
        inner = NikoViolet,
        outer = NikoVioletDeep,
        glow = NikoViolet,
    )
}

/**
 * The central Niko orb, drawn entirely with native Canvas + gradients (no static image).
 *
 * @param state  current assistant state → drives the animation character.
 * @param amplitude normalized 0f..1f microphone/speech level; reacts in LISTENING/SPEAKING.
 */
@Composable
fun NikoOrb(
    state: OrbState,
    modifier: Modifier = Modifier,
    amplitude: Float = 0f,
) {
    val transition = rememberInfiniteTransition(label = "orb")

    // Slow breathing used by IDLE/OFFLINE.
    val breathing by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "breathing",
    )

    // Continuous rotation for particles/energy.
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation",
    )

    // Faster pulse for THINKING/PROCESSING.
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    // Expanding ripple used by LISTENING/SPEAKING rings.
    val ripple by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "ripple",
    )

    val smoothedAmplitude by animateFloatAsState(
        targetValue = amplitude.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120),
        label = "amplitude",
    )

    val palette = paletteFor(state)
    val core by animateColorAsState(palette.core, tween(600), label = "core")
    val inner by animateColorAsState(palette.inner, tween(600), label = "inner")
    val outer by animateColorAsState(palette.outer, tween(600), label = "outer")
    val glow by animateColorAsState(palette.glow, tween(600), label = "glow")

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxR = max(1f, minOf(size.width, size.height) / 2f)
        val baseRadius = maxR * 0.58f

        // State-driven scale of the sphere.
        val scale = when (state) {
            OrbState.IDLE, OrbState.OFFLINE -> 0.92f + breathing * 0.06f
            OrbState.THINKING -> 0.9f + pulse * 0.12f
            OrbState.PROCESSING -> 0.93f + pulse * 0.05f
            OrbState.LISTENING, OrbState.SPEAKING -> 0.9f + smoothedAmplitude * 0.16f + breathing * 0.02f
            OrbState.ERROR -> 0.95f
        }
        val radius = baseRadius * scale

        // 1) Ambient outer glow.
        val glowRadius = radius * (1.7f + smoothedAmplitude * 0.5f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(glow.copy(alpha = 0.32f), glow.copy(alpha = 0.10f), Color.Transparent),
                center = center,
                radius = glowRadius,
            ),
            radius = glowRadius,
            center = center,
        )

        // 2) Reactive rings for listening/speaking.
        if (state == OrbState.LISTENING || state == OrbState.SPEAKING) {
            val rings = 3
            for (i in 0 until rings) {
                val phase = (ripple + i.toFloat() / rings) % 1f
                val ringRadius = radius * (1.05f + phase * (0.8f + smoothedAmplitude * 0.9f))
                val alpha = (1f - phase) * (0.25f + smoothedAmplitude * 0.5f)
                drawCircle(
                    color = glow.copy(alpha = alpha.coerceIn(0f, 0.8f)),
                    radius = ringRadius,
                    center = center,
                    style = Stroke(width = 2.5f + smoothedAmplitude * 4f),
                )
            }
        }

        // 3) Layered pulse halos for thinking.
        if (state == OrbState.THINKING) {
            for (i in 1..2) {
                val haloRadius = radius * (1.0f + i * 0.14f) + pulse * 10f * i
                drawCircle(
                    color = inner.copy(alpha = 0.18f / i),
                    radius = haloRadius,
                    center = center,
                    style = Stroke(width = 3f),
                )
            }
        }

        // 4) Main sphere body (radial gradient = 3D lit look).
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to core,
                    0.45f to inner,
                    1.0f to outer,
                ),
                // Light source slightly up-left for depth.
                center = Offset(center.x - radius * 0.28f, center.y - radius * 0.3f),
                radius = radius * 1.25f,
            ),
            radius = radius,
            center = center,
        )

        // 5) Soft specular highlight.
        val hlCenter = Offset(center.x - radius * 0.32f, center.y - radius * 0.34f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                center = hlCenter,
                radius = radius * 0.5f,
            ),
            radius = radius * 0.5f,
            center = hlCenter,
        )

        // 6) Orbiting particles for processing (and a gentle set for thinking).
        if (state == OrbState.PROCESSING || state == OrbState.THINKING) {
            val particleCount = if (state == OrbState.PROCESSING) 12 else 6
            val orbit = radius * 1.18f
            for (i in 0 until particleCount) {
                val angle = Math.toRadians((rotation + i * (360f / particleCount)).toDouble())
                val wobble = sin((rotation / 30f + i).toDouble()).toFloat() * radius * 0.05f
                val px = center.x + (orbit + wobble) * cos(angle).toFloat()
                val py = center.y + (orbit + wobble) * sin(angle).toFloat()
                val pr = (radius * 0.05f) * (0.6f + pulse * 0.6f)
                drawCircle(
                    color = NikoVioletBright.copy(alpha = 0.85f),
                    radius = pr,
                    center = Offset(px, py),
                )
            }
        }

        // 7) Error cross-glow accent (calm, no crash) — a subtle dimming ring.
        if (state == OrbState.ERROR) {
            drawCircle(
                color = NikoError.copy(alpha = 0.5f),
                radius = radius * 1.08f,
                center = center,
                style = Stroke(width = 4f),
            )
        }
    }
}

/** Convenience: map a raw RMS/dB-ish value (0..~10) to a normalized orb amplitude. */
fun normalizeRms(rms: Float): Float = (rms / 10f).coerceIn(0f, 1f)
