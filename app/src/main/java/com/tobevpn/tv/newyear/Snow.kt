package com.tobevpn.tv.newyear

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/*
 * Snow over Home on the TV: the phone's snow made light for TV boxes. Flakes
 * fall in three depths (the near ones bigger, faster and brighter) and sway in
 * the wind; nothing settles and nothing reacts, there is no finger or mouse.
 *
 * Cheap on purpose: about a hundred flakes on a 1080p screen, one soft sprite
 * baked once and stamped for every flake, moved on every frame of the screen by
 * the time that really passed (a 30 fps cap on a 60 Hz screen moved them every
 * 2nd or 3rd frame by turns: the fall jerked), and only the drawing is redone
 * each frame (no recomposition). No snow at all when the
 * TV's animations are turned off.
 *
 * One snowfall for the whole app: the flakes are made once per screen size and
 * every flake's place is a function of one clock, so the splash and Home draw
 * the same snow at the same moment, and as the splash fades over Home nothing
 * changes (two random snowfalls crossed there before).
 */

private const val FLAKES_PER_MEGAPIXEL = 48f
private const val MAX_FLAKES = 140

private class Flake(
    var x: Float,
    var y: Float,
    /** 0 far … 2 near. */
    val depth: Int,
    val radius: Float,
    val speed: Float,
    val swayAmp: Float,
    val swayFreq: Float,
    val phase: Float,
    val alpha: Int,
)

private class SnowField(val width: Float, val height: Float, density: Float) {
    private val random = Random(System.nanoTime())
    val flakes: List<Flake>
    init {
        val count = (width * height / 1_000_000f * FLAKES_PER_MEGAPIXEL).toInt().coerceIn(30, MAX_FLAKES)
        flakes = List(count) { make(density, y = random.nextFloat() * height) }
    }

    /** Where [f] is at [t] seconds of the app's clock: it falls and comes back over the top. */
    fun y(f: Flake, t: Float): Float {
        val span = height + f.radius * 3
        val p = (f.y + f.speed * t) % span
        return p - f.radius * 2
    }

    private fun make(density: Float, y: Float): Flake {
        val depth = when (random.nextFloat()) {
            in 0f..0.5f -> 0
            in 0.5f..0.85f -> 1
            else -> 2
        }
        val radius = density * when (depth) {
            0 -> 1.2f + random.nextFloat() * 0.8f
            1 -> 2.0f + random.nextFloat() * 1.0f
            else -> 3.0f + random.nextFloat() * 1.6f
        }
        val speed = density * when (depth) {
            0 -> 14f + random.nextFloat() * 8f
            1 -> 24f + random.nextFloat() * 10f
            else -> 36f + random.nextFloat() * 14f
        }
        return Flake(
            x = random.nextFloat() * width,
            y = y,
            depth = depth,
            radius = radius,
            speed = speed,
            swayAmp = density * (6f + random.nextFloat() * 14f),
            swayFreq = 0.15f + random.nextFloat() * 0.25f,
            phase = random.nextFloat() * 2f * PI.toFloat(),
            alpha = when (depth) {
                0 -> 90 + random.nextInt(50)
                1 -> 140 + random.nextInt(50)
                else -> 190 + random.nextInt(50)
            },
        )
    }

}

/** The flake: a soft white dot, baked once and stamped for every flake. */
private fun makeSprite(light: Boolean): Bitmap {
    val size = 32
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val core = if (light) 0xFFB8D4F0.toInt() else 0xFFFFFFFF.toInt()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = RadialGradient(
            size / 2f, size / 2f, size / 2f,
            intArrayOf(core, core, core and 0x00FFFFFF),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP,
        )
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f, paint)
    return bitmap
}

/** Whether the TV's animations are on (Settings → Accessibility → remove animations, or a scale of 0). */
private fun animationsOn(context: android.content.Context): Boolean =
    android.provider.Settings.Global.getFloat(
        context.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) > 0f

/** The app's one snowfall (see the top of this file) and the moment it began. */
private val sharedField = arrayOfNulls<SnowField>(1)
private val SNOW_EPOCH = System.nanoTime()

@Composable
fun NewYearSnow(light: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    if (!remember { animationsOn(context) }) return
    val sprite = remember(light) { makeSprite(light) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG) }
    val src = remember(sprite) { android.graphics.Rect(0, 0, sprite.width, sprite.height) }
    val dst = remember { RectF() }
    val field = sharedField
    // The time the flakes are drawn at; only the drawing reads it.
    val tick = remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { now -> tick.longValue = now }
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val now = tick.longValue
        val current = field[0]
        val snow = if (current == null || current.width != size.width || current.height != size.height) {
            SnowField(size.width, size.height, density).also { field[0] = it }
        } else {
            current
        }
        // Seconds of the app's snow clock (frame times share System.nanoTime's
        // base; kept under an hour for float precision).
        val t = ((now - SNOW_EPOCH).coerceAtLeast(0L) % 3_600_000_000_000L) / 1e9f
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            for (f in snow.flakes) {
                val x = f.x + f.swayAmp * sin(t * f.swayFreq * 2f * PI.toFloat() + f.phase)
                val y = snow.y(f, t)
                paint.alpha = f.alpha
                val r = f.radius * 1.6f // the sprite's soft edge
                dst.set(x - r, y - r, x + r, y + r)
                native.drawBitmap(sprite, src, dst, paint)
            }
        }
    }
}
