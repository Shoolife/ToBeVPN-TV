package com.tobevpn.tv.newyear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tobevpn.tv.R

/*
 * Frost on the cards in the New Year decor, as on the phone: blooms creeping in
 * from the edges like on a frozen window, under the card's content. The patterns
 * come with the app; a card shows the one its place in the interface picks, so
 * neighbours differ. No work at all while the decor is off.
 */

fun Modifier.newYearFrost(shape: Shape, seed: Int, dark: Boolean): Modifier = drawWithCache {
    if (!NewYear.decorOn.value) return@drawWithCache onDrawWithContent { drawContent() }
    val textures = FrostAtlas.textures.value
    if (size.width <= 0f || size.height <= 0f) return@drawWithCache onDrawWithContent { drawContent() }
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply { addOutline(outline) }
    val texture = textures?.get(Math.floorMod(seed, textures.size))
    val tint = ColorFilter.tint(if (dark) Color(220, 240, 255) else Color.White.copy(alpha = 0.95f))
    val rim = if (dark) Color(200, 230, 255).copy(alpha = 0.32f) else Color(150, 190, 232).copy(alpha = 0.55f)
    val rimStroke = Stroke(width = 1f * density)
    val frostBrush = texture?.let {
        val bitmap = it.asAndroidBitmap()
        val shader = android.graphics.BitmapShader(bitmap, android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(size.width / bitmap.width, size.height / bitmap.height) })
        androidx.compose.ui.graphics.ShaderBrush(shader)
    }
    onDrawWithContent {
        if (frostBrush != null) drawPath(path, brush = frostBrush, colorFilter = tint)
        drawPath(path, color = rim, style = rimStroke)
        drawContent()
    }
}

fun Modifier.newYearFrost(cornerRadius: Dp, seed: Int, dark: Boolean): Modifier =
    newYearFrost(RoundedCornerShape(cornerRadius), seed, dark)

/** The app's theme is dark (for the frost's tint). */
@Composable
fun frostDark(): Boolean = MaterialTheme.colorScheme.background.let { (it.red + it.green + it.blue) / 3f < 0.5f }

/** The frost patterns, loaded once in the background when the decor is on (coverage only, tinted when drawn). */
internal object FrostAtlas {
    private val patterns = intArrayOf(
        R.drawable.ny_frost_00, R.drawable.ny_frost_01, R.drawable.ny_frost_02, R.drawable.ny_frost_03,
        R.drawable.ny_frost_04, R.drawable.ny_frost_05, R.drawable.ny_frost_06, R.drawable.ny_frost_07,
        R.drawable.ny_frost_08, R.drawable.ny_frost_09, R.drawable.ny_frost_10, R.drawable.ny_frost_11,
        R.drawable.ny_frost_12, R.drawable.ny_frost_13, R.drawable.ny_frost_14, R.drawable.ny_frost_15,
        R.drawable.ny_frost_16, R.drawable.ny_frost_17, R.drawable.ny_frost_18, R.drawable.ny_frost_19,
    )

    val textures = androidx.compose.runtime.mutableStateOf<List<ImageBitmap>?>(null)
    @Volatile private var loading = false

    fun ensure(context: android.content.Context) {
        if (textures.value != null || loading) return
        loading = true
        val res = context.applicationContext.resources
        Thread({
            val loaded = patterns.map { id ->
                val picture = android.graphics.BitmapFactory.decodeResource(res, id)
                val coverage = picture.extractAlpha()
                picture.recycle()
                coverage.asImageBitmap()
            }
            android.os.Handler(android.os.Looper.getMainLooper()).post { textures.value = loaded }
        }, "frost-load").apply { isDaemon = true }.start()
    }
}

/*
 * Material's Card, frosted in the New Year decor: the app's screens import this
 * one instead. Without the decor it is exactly Material's.
 */

/** What a card in a list stands for (a server's key): its frost follows it wherever the list puts it. */
val LocalFrostKey = androidx.compose.runtime.staticCompositionLocalOf<Any?> { null }

@Composable
private fun frostSeed(): Int = LocalFrostKey.current?.hashCode() ?: currentCompositeKeyHash

@Composable
fun Card(
    modifier: Modifier = Modifier,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    // One and the same call whether the decor is on or off (only its values
    // change): switching the decor must not rebuild the card's content, or the
    // focus in it (the decor's own switch) is lost.
    val frost = NewYear.decorOn.value
    val seed = frostSeed()
    val none = NoElevation
    androidx.compose.material3.Card(
        modifier = modifier.frostedFace(shape, colors.containerColor, seed, frost),
        shape = shape,
        colors = if (frost) colors.copy(containerColor = Color.Transparent) else colors,
        elevation = if (frost) none else elevation,
        border = border,
        content = content,
    )
}

@Composable
fun Card(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = CardDefaults.shape,
    colors: CardColors = CardDefaults.cardColors(),
    elevation: CardElevation = CardDefaults.cardElevation(),
    border: BorderStroke? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val frost = NewYear.decorOn.value
    val seed = frostSeed()
    val none = NoElevation
    androidx.compose.material3.Card(
        onClick = onClick,
        modifier = modifier.frostedFace(shape, if (enabled) colors.containerColor else colors.disabledContainerColor, seed, frost),
        enabled = enabled,
        shape = shape,
        colors = if (frost) {
            colors.copy(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent)
        } else {
            colors
        },
        elevation = if (frost) none else elevation,
        border = border,
        interactionSource = interactionSource,
        content = content,
    )
}

/**
 * The frosted card is see-through over its face: its own shadow would show
 * through it as a dark panel inside (dialogs have a 12 dp one), so none.
 */
private val NoElevation: CardElevation
    @Composable get() = CardDefaults.cardElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        draggedElevation = 0.dp,
        disabledElevation = 0.dp,
    )

/** The card's face drawn here (its colour, then the frost), the card itself see-through over it. */
@Composable
private fun Modifier.frostedFace(shape: Shape, color: Color, seed: Int, on: Boolean): Modifier =
    // The same chain either way; off, the card paints its own face.
    this.background(if (on) color else Color.Transparent, shape).newYearFrost(shape, seed, frostDark())
