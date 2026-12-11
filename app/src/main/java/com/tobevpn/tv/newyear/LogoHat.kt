package com.tobevpn.tv.newyear

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobevpn.tv.R

// The phone's hat on the logo (HatGrab.kt), in the logo's widths, tilted 8°.
private const val HAT_W = 0.94f
private const val HAT_LEFT = 0.255f
private const val HAT_TOP = -0.22f

/**
 * New Year: the fur hat on the About logo, as on the phone (no pulling it off
 * on the TV: nothing to pull it with). Drawn outside the logo's round clip, so
 * it sticks out over the top; its shadow falls only on the shield. [inset]:
 * how far the logo's picture sits inside this element.
 */
@Composable
fun Modifier.newYearLogoHat(inset: Dp = 0.dp): Modifier {
    val state by NewYear.state.collectAsStateWithLifecycle()
    if (!state.active) return this
    val hat = ImageBitmap.imageResource(R.drawable.ny_furhat)
    return this.drawWithContent {
        drawContent()
        val pad = inset.toPx()
        val logo = size.width - pad * 2
        val w = logo * HAT_W
        val left = pad + logo * HAT_LEFT
        val top = pad + logo * HAT_TOP
        val pivot = Offset(left + w / 2, top + w / 2)
        val bitmap = hat.asAndroidBitmap()
        val dst = android.graphics.RectF(left, top, left + w, top + w)
        // The shadow, kept only where the logo itself is drawn.
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            native.saveLayer(0f, 0f, size.width, size.height, null)
            rotate(8f, pivot = pivot) {
                drawIntoCanvas { rotated ->
                    SpriteShadow.draw(rotated.nativeCanvas, bitmap, dst, -1.dp.toPx() * logo / 88.dp.toPx(), 4.dp.toPx() * logo / 88.dp.toPx(), 4.dp.toPx() * logo / 88.dp.toPx(), 0.5f)
                }
            }
            val mask = android.graphics.Paint().apply {
                xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN)
            }
            native.saveLayer(0f, 0f, size.width, size.height, mask)
            drawContent()
            native.restore()
            native.restore()
        }
        rotate(8f, pivot = pivot) {
            drawIntoCanvas { canvas ->
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
                canvas.nativeCanvas.drawBitmap(bitmap, null, dst, paint)
            }
        }
    }
}
