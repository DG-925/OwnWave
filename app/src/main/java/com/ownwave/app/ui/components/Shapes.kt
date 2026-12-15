package com.ownwave.app.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Soft "flower" outline: a circle with gentle scallops around the edge. */
fun scallopShape(lobes: Int = 9, depth: Float = 0.055f) = GenericShape { size, _ ->
    val cx = size.width / 2f
    val cy = size.height / 2f
    val r = min(cx, cy)
    val steps = 360
    for (i in 0..steps) {
        val t = 2 * PI * i / steps
        // lobes bulge outward; valleys dip in by `depth`
        val k = 1f - depth * (1f - cos(lobes * t).toFloat()) / 2f
        val x = cx + (r * k * cos(t)).toFloat()
        val y = cy + (r * k * sin(t)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/**
 * Seek bar where the played part is a moving wave (calm when paused).
 * Tap or drag anywhere to seek.
 */
@Composable
fun WavySeekBar(
    progress: Float,
    playing: Boolean,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onDrag: (Float?) -> Unit = {},
    color: Color = Color.White,
    track: Color = Color.White.copy(alpha = 0.22f),
    wavy: Boolean = true,
) {
    val phase by rememberInfiniteTransition(label = "wave").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "phase"
    )
    var drag by remember { mutableStateOf<Float?>(null) }
    val seek by rememberUpdatedState(onSeek)
    val dragCb by rememberUpdatedState(onDrag)
    val shown = (drag ?: progress).coerceIn(0f, 1f)
    val amp by androidx.compose.animation.core.animateFloatAsState(if (wavy && playing && drag == null) 1f else 0f, label = "amp")

    Canvas(
        modifier.fillMaxWidth().height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { o -> seek((o.x / size.width).coerceIn(0f, 1f)) }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f); dragCb(drag) },
                    onDragEnd = { drag?.let(seek); drag = null; dragCb(null) },
                    onDragCancel = { drag = null; dragCb(null) },
                ) { change, _ ->
                    change.consume()
                    drag = (change.position.x / size.width).coerceIn(0f, 1f); dragCb(drag)
                }
            }
    ) {
        val cy = size.height / 2
        val x = size.width * shown
        val stroke = (if (wavy) 3.5.dp else 3.dp).toPx()
        // remaining track: flat
        drawLine(track, Offset(x, cy), Offset(size.width, cy), stroke, StrokeCap.Round)
        // played part: wave
        val a = 4.dp.toPx() * amp
        val wl = 26.dp.toPx()
        val path = Path()
        var px = 0f
        path.moveTo(0f, cy)
        while (px <= x) {
            path.lineTo(px, cy + a * sin(px / wl * 2 * PI.toFloat() - phase))
            px += 2f
        }
        drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round))
        // thumb
        val ty = cy + a * sin(x / wl * 2 * PI.toFloat() - phase)
        drawCircle(color, radius = if (drag != null) 9.dp.toPx() else 6.5.dp.toPx(), center = Offset(x, ty))
    }
}

/**
 * Rotation angle that turns while [playing] and holds still where it is when paused
 * (resuming continues from the same angle, no jump).
 */
@Composable
fun rememberSpin(playing: Boolean, periodMs: Int): Float {
    val t by rememberInfiniteTransition(label = "spin").animateFloat(
        0f, 360f, infiniteRepeatable(tween(periodMs, easing = LinearEasing)), label = "angle"
    )
    var offset by remember { mutableStateOf(0f) }
    var frozen by remember { mutableStateOf(0f) }
    val tNow by rememberUpdatedState(t)
    androidx.compose.runtime.LaunchedEffect(playing) {
        if (playing) offset = frozen - tNow else frozen = (tNow + offset) % 360f
    }
    return if (playing) (t + offset) % 360f else frozen
}
