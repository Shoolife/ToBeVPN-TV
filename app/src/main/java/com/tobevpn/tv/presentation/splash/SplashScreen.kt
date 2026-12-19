package com.tobevpn.tv.presentation.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.tobevpn.tv.R
import com.tobevpn.tv.presentation.components.drawBrandGlow
import com.tobevpn.tv.presentation.components.drawBrandIcon
import kotlin.math.sqrt
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// Startup animation, matching the desktop client (SplashScreen.tsx/.css):
// the app icon's own shield appears and settles, its chevrons slide in, then
// the name rises below. The system splash before it shows only this
// background (splash_empty), so the screen grows out of the same colour.

// Dark: the Home screen background (theme TvDarkBg), so the splash hands
// over to the app without a colour change.
private val DarkBg = Color(0xFF101012)
private val LightBg = Color(0xFFF4F7FB)
private val DarkTitle = Color.White
private val DarkTagline = Color.White.copy(alpha = 0.55f)
private val LightTitle = Color(0xFF102A43)
private val LightTagline = Color(0xFF102A43).copy(alpha = 0.55f)
private val DarkGlow = Color(0xFF00E5A0).copy(alpha = 0.35f)
private val LightGlow = Color(0xFF00BCD4).copy(alpha = 0.18f)


// About a quarter faster than the desktop timings, same choreography.
private const val SHIELD_SCALE_MS = 850
private const val SHIELD_FADE_MS = 600
private const val CHEVRON_DELAY_MS = 450L
private const val CHEVRON_SLIDE_MS = 750
private const val CHEVRON_FADE_MS = 600
private const val TEXT_DELAY_MS = 900L
private const val TEXT_MS = 700
private const val HOLD_MS = 2400L
private const val PHONE_ICON_BOX_DP = 240f
private const val ICON_SCALE = 1.21f
private const val EXIT_MS = 450
/** The longest the splash waits for Home and its data before it fades anyway (offline, no servers). */
private const val LEAVE_WAIT_MAX_MS = 8_000L
private const val GLOBE_IN_MS = 900
private const val SHIELD_SWAY_MS = 1500


@Composable
fun SplashScreen(
    darkTheme: Boolean,
    onFinished: () -> Unit,
    /** The entrance is done (the logo and text in place): Home may start building underneath. */
    onSettled: () -> Unit = {},
    /** Whether Home has drawn underneath: only then does the splash fade over it. */
    readyToLeave: () -> Boolean = { true },
) {
    val isDarkTheme = darkTheme
    // New Year: the shield in a snow globe, light snow falling round it.
    val newYear = remember { com.tobevpn.tv.newyear.NewYear.state.value.active }
    val backgroundColor = if (isDarkTheme) DarkBg else LightBg
    val titleColor = if (isDarkTheme) DarkTitle else LightTitle
    val taglineColor = if (isDarkTheme) DarkTagline else LightTagline
    val glowColor = if (isDarkTheme) DarkGlow else LightGlow

    val shieldScale = remember { Animatable(0.85f) }
    val shieldAlpha = remember { Animatable(0f) }
    val chevronShift = remember { Animatable(1f) } // 1 = fully left, 0 = in place
    val chevronAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffset = remember { Animatable(20f) }
    val screenAlpha = remember { Animatable(1f) }
    // The globe and the name leave first; then the background goes and Home
    // shows (the two never show together). The snow stays to the end: Home's
    // is the same snow in the same places, so it only goes on falling.
    val contentAlpha = remember { Animatable(1f) }
    // The globe is shaken as it appears (it rocks on its base), and the
    // shield in it lags behind and sways on after it.
    val globeTilt = remember { Animatable(0f) }
    val globeScale = remember { Animatable(if (newYear) 0.9f else 1f) }
    val globeAlpha = remember { Animatable(if (newYear) 0f else 1f) }
    val shieldSway = remember { Animatable(0f) }

    val glowPulse by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowPulse",
    )

    LaunchedEffect(Unit) {
        try {
            coroutineScope {
                if (newYear) {
                    launch {
                        globeTilt.animateTo(0f, keyframes {
                            durationMillis = GLOBE_IN_MS
                            0f at 0
                            -4f at (GLOBE_IN_MS * 0.35f).toInt()
                            3f at (GLOBE_IN_MS * 0.55f).toInt()
                            -1.5f at (GLOBE_IN_MS * 0.75f).toInt()
                        })
                    }
                    launch {
                        globeScale.animateTo(1f, keyframes {
                            durationMillis = GLOBE_IN_MS
                            0.9f at 0
                            1.02f at (GLOBE_IN_MS * 0.35f).toInt()
                            1f at (GLOBE_IN_MS * 0.55f).toInt()
                        })
                    }
                    launch { globeAlpha.animateTo(1f, tween((GLOBE_IN_MS * 0.35f).toInt())) }
                    launch {
                        delay(150)
                        shieldSway.animateTo(0f, keyframes {
                            durationMillis = SHIELD_SWAY_MS
                            0f at 0
                            5f at (SHIELD_SWAY_MS * 0.25f).toInt()
                            -4f at (SHIELD_SWAY_MS * 0.45f).toInt()
                            2.5f at (SHIELD_SWAY_MS * 0.65f).toInt()
                            -1f at (SHIELD_SWAY_MS * 0.82f).toInt()
                        })
                    }
                }
                launch { shieldScale.animateTo(1f, tween(SHIELD_SCALE_MS, easing = FastOutSlowInEasing)) }
                launch { shieldAlpha.animateTo(1f, tween(SHIELD_FADE_MS, easing = FastOutSlowInEasing)) }
                launch {
                    delay(CHEVRON_DELAY_MS)
                    listOf(
                        async { chevronShift.animateTo(0f, tween(CHEVRON_SLIDE_MS, easing = FastOutSlowInEasing)) },
                        async { chevronAlpha.animateTo(1f, tween(CHEVRON_FADE_MS, easing = FastOutSlowInEasing)) },
                    ).awaitAll()
                }
                launch {
                    delay(TEXT_DELAY_MS)
                    listOf(
                        async { textOffset.animateTo(0f, tween(TEXT_MS, easing = FastOutSlowInEasing)) },
                        async { textAlpha.animateTo(1f, tween(TEXT_MS, easing = FastOutSlowInEasing)) },
                    ).awaitAll()
                    // The entrance played smoothly on its own; Home now builds
                    // underneath while the splash holds still.
                    onSettled()
                }
                launch {
                    delay(HOLD_MS)
                    // Fade only over a Home already drawn (a weak TV takes a
                    // second or more to build it): no black screen between them.
                    val waitedFrom = System.currentTimeMillis()
                    while (!readyToLeave() && System.currentTimeMillis() - waitedFrom < LEAVE_WAIT_MAX_MS) {
                        delay(50)
                    }
                    contentAlpha.animateTo(0f, tween(EXIT_MS, easing = FastOutSlowInEasing))
                    screenAlpha.animateTo(0f, tween(EXIT_MS, easing = FastOutSlowInEasing))
                }
            }
        } finally {
            onFinished()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Read in the layer, not in composition: no recomposition per frame.
            .graphicsLayer { alpha = screenAlpha.value }
            .background(backgroundColor),
        contentAlignment = Alignment.Center,
    ) {
        // Sized from the TV screen, not fixed dp: a 4K panel gets a smaller
        // share so the icon does not dominate.
        val is4K = maxHeight.value * LocalDensity.current.density > 1500f
        val base = min(maxHeight * 0.44f, maxWidth * 0.36f) * (if (is4K) 0.65f else 1f)
        // Text follows this base, from the phone's 240 dp box; the icon is a
        // little larger than it.
        val k = base.value / PHONE_ICON_BOX_DP
        val iconBox = base * ICON_SCALE
        if (newYear) com.tobevpn.tv.newyear.NewYearSnow(light = !isDarkTheme)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.graphicsLayer { alpha = contentAlpha.value },
        ) {
            Box(
                modifier = Modifier
                    .size(iconBox)
                    .graphicsLayer {
                        if (newYear) {
                            rotationZ = globeTilt.value
                            scaleX = globeScale.value
                            scaleY = globeScale.value
                            alpha = globeAlpha.value
                            transformOrigin = TransformOrigin(0.5f, 1.18f)
                            // No offscreen buffer for the fade: it would cut off the globe's base.
                            compositingStrategy = CompositingStrategy.ModulateAlpha
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { if (newYear) alpha = 0.6f }) {
                    drawBrandGlow(glowColor, glowPulse)
                }
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val inGlobe = if (newYear) 0.8f else 1f
                            scaleX = shieldScale.value * inGlobe
                            scaleY = shieldScale.value * inGlobe
                            alpha = shieldAlpha.value
                            if (newYear) {
                                translationY = -(iconBox * (40f / 300f)).toPx()
                                rotationZ = shieldSway.value
                                transformOrigin = TransformOrigin(0.5f, 0.85f)
                            }
                        },
                ) {
                    drawBrandIcon(chevronShift.value, chevronAlpha.value)
                }
                if (newYear) {
                    com.tobevpn.tv.newyear.SnowGlobeOverlay(
                        light = !isDarkTheme,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = iconBox * (20f / 300f))
                            .requiredSize(iconBox, iconBox * (com.tobevpn.tv.newyear.GLOBE_H / com.tobevpn.tv.newyear.GLOBE_W)),
                    )
                }
            }

            Spacer(modifier = Modifier.height((20 * k).dp + if (newYear) iconBox * (60f / 300f) else 0.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffset.value.dp.toPx()
                },
            ) {
                // The app font, bold and without tracking, like the desktop
                // splash and the sign-in titles.
                Text(
                    text = "ToBeVPN",
                    fontSize = (44 * k).sp,
                    lineHeight = (50 * k).sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                )
                Spacer(modifier = Modifier.height((6 * k).dp))
                Text(
                    text = stringResource(R.string.splash_tagline),
                    fontSize = (17 * k).sp,
                    lineHeight = (23 * k).sp,
                    fontWeight = FontWeight.Normal,
                    color = taglineColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                )
            }
        }
    }
}


