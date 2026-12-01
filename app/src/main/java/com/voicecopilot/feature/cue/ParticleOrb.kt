package com.voicecopilot.feature.cue

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * The shared ambient background: a soft radial glow that breathes, plus a drifting
 * particle field. Both are the Aurora config from the handoff, and the particle math
 * is preserved exactly (sin-perturbed drift, per-screen energy lerped at 0.05/frame,
 * size/brightness/speed scaling with energy, edge wrapping, alpha twinkle).
 *
 * @param energyTarget per-screen target the live energy eases toward (idle .34, live .7…).
 */
@Composable
fun ParticleOrb(
    energyTarget: Float,
    modifier: Modifier = Modifier,
    density: Float = 1f,
) {
    val orb = remember { Orb(density) }
    val target by rememberUpdatedState(energyTarget)
    var sizePx by remember { mutableLongStateOf(0L) } // packed w<<32 | h, just to trigger init
    var frame by remember { mutableLongStateOf(0L) }

    val glowTransition = rememberInfiniteTransition(label = "glow")
    val glowScale by glowTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(tween(5500, easing = EaseInOut), RepeatMode.Reverse),
        label = "glowScale",
    )

    LaunchedEffect(sizePx) {
        if (sizePx == 0L) return@LaunchedEffect
        val w = (sizePx shr 32).toInt().toFloat()
        val h = (sizePx and 0xFFFFFFFFL).toInt().toFloat()
        orb.ensure(w, h)
        while (true) {
            withFrameNanos {
                orb.step(target)
                frame = it
            }
        }
    }

    Canvas(
        modifier = modifier.onSizeChanged {
            sizePx = (it.width.toLong() shl 32) or (it.height.toLong() and 0xFFFFFFFFL)
        },
    ) {
        frame // subscribe so we redraw each animation frame
        // Soft radial glow centered at 38% height, breathing via glowScale.
        val gR = 170.dp.toPx() * glowScale
        val center = Offset(size.width / 2f, size.height * 0.38f)
        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(0f to CueColors.glow, 0.68f to Color.Transparent, 1f to Color.Transparent),
                center = center,
                radius = gR,
            ),
            radius = gR,
            center = center,
        )
        orb.draw(this)
    }
}

/** Aurora particle field. Holds raw arrays (not snapshot state) — redraw is driven by the frame tick. */
private class Orb(private val density: Float) {
    private val baseCount = 62
    private val size = 1.7f
    private val baseAlpha = 0.6f

    private var w = 0f
    private var h = 0f
    private var n = 0
    private var x = FloatArray(0)
    private var y = FloatArray(0)
    private var a = FloatArray(0)
    private var sp = FloatArray(0)
    private var r = FloatArray(0)
    private var tw = FloatArray(0)
    private var energy = 0.3f

    fun ensure(width: Float, height: Float) {
        if (width == w && height == h && n > 0) return
        w = width; h = height
        n = (baseCount * density).roundToInt().coerceAtLeast(1)
        x = FloatArray(n); y = FloatArray(n); a = FloatArray(n)
        sp = FloatArray(n); r = FloatArray(n); tw = FloatArray(n)
        for (i in 0 until n) {
            x[i] = Random.nextFloat() * w
            y[i] = Random.nextFloat() * h
            a[i] = Random.nextFloat() * 6.283f
            sp[i] = 0.15f + Random.nextFloat() * 0.5f
            r[i] = size * (0.5f + Random.nextFloat() * 0.9f)
            tw[i] = Random.nextFloat() * 6.283f
        }
    }

    fun step(target: Float) {
        if (n == 0) return
        energy += (target - energy) * 0.05f
        val e = energy
        for (i in 0 until n) {
            tw[i] += 0.02f
            val ang = a[i] + sin(tw[i]) * 0.6f
            val speed = sp[i] * (0.25f + e * 1.7f)
            x[i] += cos(ang) * speed
            y[i] += sin(ang) * speed
            if (x[i] < -12f) x[i] = w + 12f else if (x[i] > w + 12f) x[i] = -12f
            if (y[i] < -12f) y[i] = h + 12f else if (y[i] > h + 12f) y[i] = -12f
        }
    }

    fun draw(scope: DrawScope) {
        if (n == 0) return
        val e = energy
        for (i in 0 until n) {
            val twinkle = 0.55f + 0.45f * sin(tw[i] * 2f)
            val alpha = (baseAlpha * twinkle * (0.45f + e * 0.75f)).coerceIn(0f, 1f)
            scope.drawCircle(
                color = CueColors.particle.copy(alpha = alpha),
                radius = r[i] * (0.8f + e * 0.7f),
                center = Offset(x[i], y[i]),
            )
        }
    }
}
