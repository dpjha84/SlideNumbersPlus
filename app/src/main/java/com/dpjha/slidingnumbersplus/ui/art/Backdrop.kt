package com.dpjha.slidingnumbersplus.ui.art

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.dpjha.slidingnumbersplus.game.Weather
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Seconds since this composable appeared, updated about every [stepMillis]. Frozen when not [running].
 * It sleeps between updates instead of waking on every display frame, so the phone can idle.
 */
@Composable
fun rememberSceneClock(stepMillis: Int, running: Boolean): () -> Float {
    val time = remember { mutableFloatStateOf(3f) }
    LaunchedEffect(stepMillis, running) {
        if (!running) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            // wake a little early, then line up with the next display frame
            delay((stepMillis - 8L).coerceAtLeast(0L))
            val now = withFrameNanos { it }
            time.floatValue += min((now - last) / 1e9f, 0.25f)
            last = now
        }
    }
    return { time.floatValue }
}

/**
 * Milliseconds between scene updates. The home screen used to redraw at 30 fps all the time;
 * slow scenes (drifting clouds, snow, leaves) look the same at 15 fps, and rain needs about 25.
 */
private fun sceneStep(palette: Palette, playing: Boolean, celebrate: Boolean): Int = when {
    celebrate -> 33
    playing -> 110
    palette.weather == Weather.RAIN -> 40
    else -> 66
}

/** The living city behind every screen. */
@Composable
fun Backdrop(palette: Palette, playing: Boolean, calm: Boolean, celebrate: Boolean, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val unit = min(w.toFloat(), h * 0.62f) / SCENE_W
        val offsetX = (w - SCENE_W * unit) / 2f / unit
        val total = h / unit
        val horizon = max(total * 0.545f, min(total * 0.72f, 390f)).roundToInt().toFloat()
        val still = remember(palette.id, w, h) { renderBitmap(w, h, unit, offsetX) { drawStill(palette, horizon, total) } }
        val clock = rememberSceneClock(sceneStep(palette, playing, celebrate), !calm)
        Canvas(Modifier.fillMaxSize()) {
            val t = clock()
            drawImage(still)
            val hz = (horizon * unit).roundToInt()
            drawReflection(still, hz, (230 * unit).roundToInt(), t)
            scale(unit, unit, Offset.Zero) {
                translate(offsetX, 0f) { drawLive(palette, horizon, total, t, celebrate) }
            }
            // quieten the scene behind the board
            if (playing && !celebrate) drawRect(Color(0xFF0C0E22), alpha = if (palette.night) 0.34f else 0.16f)
        }
    }
}
