package com.voicecopilot.feature.cue

import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Mono uppercase eyebrow/label, the recurring small caps used throughout Cue. */
@Composable
fun Eyebrow(
    text: String,
    color: Color = CueColors.faint,
    letterSpacing: Float = 2f,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        fontFamily = CueFonts.mono,
        fontSize = 10.sp,
        letterSpacing = letterSpacing.sp,
        color = color,
        modifier = modifier,
    )
}

/** Full-width accent primary button (54dp, radius 16, ink text). */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(CueDims.primaryButtonHeight)
            .clip(RoundedCornerShape(CueDims.cardRadius))
            .background(CueColors.accent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = CueColors.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, fontFamily = CueFonts.ui)
    }
}

/** Selectable pill chip (onboarding button-map). */
@Composable
fun SelectChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) CueColors.accentSoft else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) CueColors.accent else CueColors.border,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
    ) {
        Text(
            text = text,
            color = if (selected) CueColors.accent else CueColors.muted,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = CueFonts.ui,
        )
    }
}

/** iOS-style toggle: track 46×28, knob 22 sliding 3↔21, .2s. */
@Composable
fun CueToggle(checked: Boolean, onToggle: () -> Unit) {
    val knobX by animateDpAsState(if (checked) 21.dp else 3.dp, tween(200), label = "knob")
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) CueColors.accent else Color.White.copy(alpha = 0.16f))
            .clickable(onClick = onToggle),
    ) {
        Box(
            modifier = Modifier
                .offset(x = knobX, y = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) CueColors.ink else Color.White),
        )
    }
}

/** Live "listening" indicator: 4 accent bars bobbing on a stagger (cue-dot, 1s). */
@Composable
fun ListeningBars(modifier: Modifier = Modifier) {
    val heights = listOf(10.dp, 18.dp, 14.dp, 20.dp)
    val transition = rememberInfiniteTransition(label = "bars")
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        heights.forEachIndexed { i, h ->
            val dy by transition.animateFloat(
                initialValue = 0f,
                targetValue = -4f,
                animationSpec = infiniteRepeatable(
                    tween(1000, easing = EaseInOut),
                    RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 150),
                ),
                label = "bar$i",
            )
            val a by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(1000, easing = EaseInOut),
                    RepeatMode.Reverse,
                    initialStartOffset = StartOffset(i * 150),
                ),
                label = "bara$i",
            )
            Box(
                modifier = Modifier
                    .padding(top = (4f + dy).dp)
                    .width(4.dp)
                    .height(h)
                    .clip(RoundedCornerShape(99.dp))
                    .alpha(a)
                    .background(CueColors.accent),
            )
        }
    }
}

/** A single expanding accent ring (cue-ringexp: scale .5→2.1, opacity .55→0). */
@Composable
fun ExpandingRing(diameter: androidx.compose.ui.unit.Dp, durationMs: Int = 2600, delayMs: Int = 0) {
    val transition = rememberInfiniteTransition(label = "ring")
    val scale by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = EaseOut), RepeatMode.Restart, StartOffset(delayMs)),
        label = "ringScale",
    )
    val a by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(durationMs, easing = EaseOut), RepeatMode.Restart, StartOffset(delayMs)),
        label = "ringAlpha",
    )
    Box(
        modifier = Modifier
            .size(diameter)
            .scale(scale)
            .alpha(a)
            .border(1.5.dp, CueColors.accent, CircleShape),
    )
}

/** Idle/onboarding center dot that breathes (cue-core: scale 1↔1.2, opacity .85↔1, 3s). */
@Composable
fun BreathingDot(diameter: androidx.compose.ui.unit.Dp = 18.dp) {
    val transition = rememberInfiniteTransition(label = "core")
    val scale by transition.animateFloat(1f, 1.2f, infiniteRepeatable(tween(3000, easing = EaseInOut), RepeatMode.Reverse), label = "coreScale")
    val a by transition.animateFloat(0.85f, 1f, infiniteRepeatable(tween(3000, easing = EaseInOut), RepeatMode.Reverse), label = "coreAlpha")
    Box(
        modifier = Modifier
            .size(diameter)
            .scale(scale)
            .alpha(a)
            .clip(CircleShape)
            .background(CueColors.accent),
    )
}

/** A small accent dot used as a pulsing live/recording indicator. */
@Composable
fun PulsingDot(color: Color, diameter: androidx.compose.ui.unit.Dp, periodMs: Int) {
    val transition = rememberInfiniteTransition(label = "pulse")
    val a by transition.animateFloat(0.5f, 1f, infiniteRepeatable(tween(periodMs, easing = EaseInOut), RepeatMode.Reverse), label = "pulseAlpha")
    Box(
        modifier = Modifier
            .size(diameter)
            .alpha(a)
            .clip(CircleShape)
            .background(color),
    )
}

/** Minimal dark-theme single-line text field used for API-key / model entry in Settings. */
@Composable
fun CueTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    mask: Boolean = false,
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = TextStyle(color = CueColors.text, fontSize = 14.sp, fontFamily = CueFonts.mono),
        cursorBrush = SolidColor(CueColors.accent),
        visualTransformation = if (mask) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier,
        decorationBox = { inner ->
            if (value.isEmpty()) {
                Text(placeholder, color = CueColors.faint, fontSize = 14.sp, fontFamily = CueFonts.mono)
            }
            inner()
        },
    )
}

/** Onboarding phone glyph (94×184, radius 22) with the accent side-button bar + ring. */
@Composable
fun PhoneGlyph(modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(width = 94.dp, height = 184.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(width = 94.dp, height = 184.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CueColors.surface)
                .border(1.5.dp, CueColors.border, RoundedCornerShape(22.dp)),
        )
        // Side-button accent bar on the right edge.
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(4.dp)
                .height(42.dp)
                .clip(RoundedCornerShape(topStart = 0.dp, topEnd = 4.dp, bottomEnd = 4.dp, bottomStart = 0.dp))
                .background(CueColors.accent),
        )
        // Expanding ring pulsing out from the button.
        Box(modifier = Modifier.align(Alignment.CenterEnd).padding(end = 0.dp)) {
            ExpandingRing(diameter = 48.dp, durationMs = 2400)
        }
    }
}
