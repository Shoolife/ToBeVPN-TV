package com.tobevpn.tv.newyear

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tobevpn.tv.R
import com.tobevpn.tv.presentation.rememberTvScreenScale
import java.util.Calendar
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.delay

private val WARM = Color(0xFFFFB000)
private val RED = Color(0xFFD7263D)

/**
 * Santa's workshop on the TV, over Home (not a dialog's window: making one
 * jerked the screen): the phone's scene large in the middle (the belt, the
 * press, the sack and the sleigh; no thief, nothing to scare him off with),
 * and under it one line: what it is and how far along the presents are, the
 * live countdown and «Буду ждать». OK or Back closes it.
 */
@Composable
fun SantaWorkshopOverlay(visible: Boolean, onDismiss: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(280)) + scaleIn(tween(360, easing = FastOutSlowInEasing), initialScale = 0.96f),
        exit = fadeOut(tween(220)),
    ) {
        BackHandler(onBack = onDismiss)
        WorkshopContent(onDismiss)
    }
}

@Composable
private fun WorkshopContent(onDismiss: () -> Unit) {
    var now by remember { mutableLongStateOf(NewYear.nowMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = NewYear.nowMillis()
        }
    }
    val target = remember { NewYear.nextNewYear() }
    val left = maxOf(0L, (target - now) / 1000)
    val days = (left / 86400).toInt()
    val clock = "%02d:%02d:%02d".format((left % 86400) / 3600, (left % 3600) / 60, left % 60)
    val start = remember(target) {
        Calendar.getInstance().apply {
            timeInMillis = target
            add(Calendar.MONTH, -1)
        }.timeInMillis
    }
    val ready = (((now - start).toDouble() / (target - start)) * 100).toInt().coerceIn(3, 99)
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { closeFocus.requestFocus() }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Home dimmed behind the window.
            .background(Color.Black.copy(alpha = 0.66f)),
        contentAlignment = Alignment.Center,
    ) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)
        val cardShape = RoundedCornerShape((26 * scale).dp)
        val cardPad = (26 * scale).dp
        // A window over Home, not the whole screen: the scene as wide as it.
        val cardW = minOf(maxWidth * 0.62f, (maxHeight * 0.4f) * (WORKSHOP_W / WORKSHOP_H).toFloat() + cardPad * 2)
        val sceneW = cardW - cardPad * 2
        val sceneShape = RoundedCornerShape((16 * scale).dp)
        Column(
            modifier = Modifier
                .width(cardW)
                .clip(cardShape)
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF241812), Color(0xFF141317))),
                )
                .border((1 * scale).dp, Color.White.copy(alpha = 0.10f), cardShape)
                .padding(cardPad),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            WorkshopSceneView(
                modifier = Modifier
                    .width(sceneW)
                    .height(sceneW * (WORKSHOP_H / WORKSHOP_W).toFloat())
                    .clip(sceneShape)
                    .border((1 * scale).dp, Color.White.copy(alpha = 0.10f), sceneShape),
            )
            Spacer(Modifier.height((20 * scale).dp))
            Text(
                stringResource(R.string.santa_workshop_title),
                fontSize = (24 * scale).sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.width(sceneW),
            )
            Spacer(Modifier.height((14 * scale).dp))
            Row(
                modifier = Modifier.width(sceneW),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = (420 * scale).dp)
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .height((8 * scale).dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.12f)),
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(ready / 100f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(Brush.horizontalGradient(listOf(RED, WARM))),
                            )
                        }
                        Spacer(Modifier.width((14 * scale).dp))
                        Text(
                            "$ready%",
                            fontSize = (18 * scale).sp,
                            fontWeight = FontWeight.Bold,
                            color = WARM,
                            style = TextStyle(fontFeatureSettings = "tnum"),
                        )
                    }
                    Spacer(Modifier.height((12 * scale).dp))
                    Text(
                        stringResource(R.string.santa_workshop_text),
                        fontSize = (14 * scale).sp,
                        lineHeight = (20 * scale).sp,
                        color = Color.White.copy(alpha = 0.68f),
                        modifier = Modifier.widthIn(max = (520 * scale).dp),
                    )
                }
                Spacer(Modifier.width((32 * scale).dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        val tabular = TextStyle(fontFeatureSettings = "tnum")
                        Text(
                            pluralStringResource(R.plurals.newyear_days, days, days),
                            style = tabular,
                            fontSize = (26 * scale).sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                        )
                        Spacer(Modifier.width((12 * scale).dp))
                        Text(
                            clock,
                            style = tabular,
                            fontSize = (17 * scale).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.6f),
                            modifier = Modifier.padding(bottom = (3 * scale).dp),
                        )
                    }
                    Spacer(Modifier.height((14 * scale).dp))
                    WorkshopButton(
                        text = stringResource(R.string.santa_workshop_close),
                        onClick = onDismiss,
                        focusRequester = closeFocus,
                        scale = scale,
                    )
                }
            }
        }
    }
}

/**
 * The scene, drawn off the main thread: a renderer thread steps it and paints
 * it into bitmaps (three, in turn) about 30 times a second, at no more than
 * 1360 × 720; the screen only puts the latest one up, scaled.
 */
@Composable
private fun WorkshopSceneView(modifier: Modifier) {
    var widthPx by remember { mutableIntStateOf(0) }
    val renderer = remember(widthPx) { if (widthPx > 0) WorkshopRenderer(minOf(widthPx, 1360)) else null }
    DisposableEffect(renderer) {
        renderer?.start()
        onDispose { renderer?.stop() }
    }
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(renderer) {
        renderer ?: return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            val v = renderer.version.get()
            if (v != frame) frame = v
        }
    }
    val paint = remember { android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG) }
    val dst = remember { android.graphics.RectF() }
    Canvas(
        modifier
            .onSizeChanged { widthPx = it.width }
            .graphicsLayer(),
    ) {
        frame
        val bitmap = renderer?.front() ?: return@Canvas
        dst.set(0f, 0f, size.width, size.height)
        drawIntoCanvas { it.nativeCanvas.drawBitmap(bitmap, null, dst, paint) }
    }
}

private class WorkshopRenderer(private val width: Int) {
    private val height = (width * WORKSHOP_H / WORKSHOP_W).toInt().coerceAtLeast(1)
    private val buffers = Array(3) { Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888) }
    private val scene = WorkshopScene(onScared = {})
    @Volatile private var frontIndex = -1
    val version = AtomicLong(0)
    @Volatile private var running = false

    fun front(): Bitmap? = frontIndex.let { if (it < 0) null else buffers[it] }

    fun start() {
        running = true
        Thread({
            val sx = (width / WORKSHOP_W).toFloat()
            val sy = (height / WORKSHOP_H).toFloat()
            var back = 0
            while (running) {
                val began = System.nanoTime()
                scene.step(began / 1e6)
                val canvas = android.graphics.Canvas(buffers[back])
                canvas.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR)
                canvas.save()
                canvas.scale(sx, sy)
                runCatching { scene.draw(Ctx(canvas)) }
                canvas.restore()
                // Never the one on screen nor the one just before it is drawn over.
                frontIndex = back
                back = (back + 1) % buffers.size
                version.incrementAndGet()
                val spent = (System.nanoTime() - began) / 1_000_000
                val wait = 33 - spent
                if (wait > 0) Thread.sleep(wait) else Thread.yield()
            }
        }, "workshop-render").apply {
            priority = Thread.NORM_PRIORITY - 1
            isDaemon = true
            start()
        }
    }

    fun stop() {
        running = false
    }
}

@Composable
private fun WorkshopButton(
    text: String,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    scale: Float,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .graphicsLayer { val k = if (focused) 1.05f else 1f; scaleX = k; scaleY = k }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(RED, Color(0xFFE8452C))))
            .border(if (focused) (3 * scale).dp else 0.dp, if (focused) Color.White else Color.Transparent, shape)
            .focusRequester(focusRequester)
            .focusProperties {
                up = FocusRequester.Cancel
                down = FocusRequester.Cancel
                left = FocusRequester.Cancel
                right = FocusRequester.Cancel
            }
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { e ->
                val ok = e.key == Key.DirectionCenter || e.key == Key.Enter
                if (ok && e.type == KeyEventType.KeyUp) onClick()
                ok
            }
            .focusable()
            .padding(horizontal = (30 * scale).dp, vertical = (11 * scale).dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = (16 * scale).sp, fontWeight = FontWeight.Bold)
    }
}
