package com.tobevpn.tv.newyear

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tobevpn.tv.R
import com.tobevpn.tv.data.remote.BotApi
import com.tobevpn.tv.data.remote.dto.YearlyRewardDto
import com.tobevpn.tv.data.remote.dto.YearlyStatsDto
import com.tobevpn.tv.presentation.components.QrCode
import com.tobevpn.tv.presentation.rememberTvScreenScale
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// «Ваш 2026 с ToBeVPN» on the TV: the phone's year's summary (GET
// api/user/stats/yearly) as slides over the whole screen, turned with the
// remote (◀ ▶, OK on), the guess made with the arrows and OK, and on the last
// slide the user's invite link as a QR code to scan with a phone. Back closes.

sealed interface YearSummaryState {
    data object Loading : YearSummaryState
    data class Ready(val stats: YearlyStatsDto, val local: LocalYear = LocalYear()) : YearSummaryState
    /** The device is not linked to Telegram (403) or the account is not found (404). */
    data object NoAccount : YearSummaryState
    data object Failed : YearSummaryState
}

sealed interface GiftState {
    data object Idle : GiftState
    data object Activating : GiftState
    data object Done : GiftState
    /** [invalid]: the server refused the code (taken, expired); else a network failure. */
    data class Failed(val invalid: Boolean) : GiftState
}

/** What the TV itself knows of the year: its speed tests; and the invite link. */
data class LocalYear(
    val speedTests: Int = 0,
    val bestMbps: Double = 0.0,
    val bestPingMs: Long = -1,
    val referralUrl: String? = null,
)

@HiltViewModel
class YearSummaryViewModel @Inject constructor(
    private val botApi: BotApi,
    private val prefsDataStore: com.tobevpn.tv.data.local.PrefsDataStore,
    private val authRepository: com.tobevpn.tv.data.repository.AuthRepository,
    private val promocodeRepository: com.tobevpn.tv.data.repository.PromocodeRepository,
    private val vpnRepository: com.tobevpn.tv.data.repository.VpnRepository,
) : ViewModel() {
    private val _gift = MutableStateFlow<GiftState>(GiftState.Idle)
    val gift: StateFlow<GiftState> = _gift.asStateFlow()

    private val _state = MutableStateFlow<YearSummaryState>(YearSummaryState.Loading)
    val state: StateFlow<YearSummaryState> = _state.asStateFlow()

    init { load() }

    fun retryIfFailed() {
        if (_state.value == YearSummaryState.Failed) load()
    }

    fun load() {
        _state.value = YearSummaryState.Loading
        viewModelScope.launch {
            _state.value = try {
                val response = botApi.getYearlyStats(NewYear.summaryYear())
                val data = response.body()?.data
                when {
                    response.isSuccessful && data != null -> YearSummaryState.Ready(data, localYear())
                    response.code() == 403 || response.code() == 404 -> YearSummaryState.NoAccount
                    else -> YearSummaryState.Failed
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                YearSummaryState.Failed
            } catch (_: RuntimeException) {
                YearSummaryState.Failed
            }
        }
    }

    /**
     * «Активировать новогодний подарок»: the reward's code through the app's
     * own promo-code activation (one request_id per code, safe to replay).
     * After a failure the summary is read again: it may have gone through.
     */
    fun activateGift() {
        val code = (_state.value as? YearSummaryState.Ready)?.stats?.reward?.code
            ?: DebugGift.sample?.code
            ?: return
        if (_gift.value == GiftState.Activating || _gift.value == GiftState.Done) return
        _gift.value = GiftState.Activating
        viewModelScope.launch {
            if (code == DebugGift.sample?.code) {
                delay(1200) // as if the server took a moment; nothing is sent
                _gift.value = GiftState.Done
                return@launch
            }
            try {
                promocodeRepository.activate(code)
                markClaimed()
                _gift.value = GiftState.Done
                runCatching { authRepository.syncSubscription() }
                vpnRepository.refreshServers(forceRefresh = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val invalid = (e as? retrofit2.HttpException)?.code() == 400
                _gift.value = if (claimedOnServer()) GiftState.Done else GiftState.Failed(invalid)
            }
        }
    }

    private fun markClaimed() {
        val ready = _state.value as? YearSummaryState.Ready ?: return
        val reward = ready.stats.reward ?: return
        _state.value = ready.copy(stats = ready.stats.copy(reward = reward.copy(claimed = true)))
    }

    private suspend fun claimedOnServer(): Boolean = try {
        val reward = botApi.getYearlyStats(NewYear.summaryYear()).body()?.data?.reward
        if (reward?.claimed == true) markClaimed()
        reward?.claimed == true
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    private suspend fun localYear(): LocalYear {
        val year = NewYear.summaryYear()
        val raw = prefsDataStore.speedTestHistoryJson.first()
        var tests = 0
        var best = 0.0
        var ping = -1L
        if (!raw.isNullOrBlank()) runCatching {
            val array = org.json.JSONArray(raw)
            val c = java.util.Calendar.getInstance()
            for (i in 0 until array.length()) {
                val item = array.optJSONObject(i) ?: continue
                val at = item.optLong("timestamp", 0L)
                if (at <= 0L) continue
                c.timeInMillis = at
                if (c.get(java.util.Calendar.YEAR) != year) continue
                val mbps = item.optDouble("download", 0.0)
                if (!mbps.isFinite() || mbps <= 0.0) continue
                tests++
                if (mbps > best) best = mbps
                val p = item.optLong("ping", -1L)
                if (p >= 0 && (ping < 0 || p < ping)) ping = p
            }
        }
        val link = try {
            botApi.getReferrals(limit = 1).data?.referralUrl?.takeIf { it.isNotBlank() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        return LocalYear(tests, best, ping, link)
    }
}

private val ACCENT = Color(0xFF2FE0C0)
private val GOLD = Color(0xFFF5C46B)
private val GIFT_TEXT = Color(0xFF3A1A04)

private val INTRO = Color(0xFF0A1A3A) to Color(0xFF1B4C8C)
private val DAYS = Color(0xFF04303A) to Color(0xFF0D6670)
private val TRAFFIC = Color(0xFF1E0D46) to Color(0xFF173E9A)
private val PAID = Color(0xFF2E0A2A) to Color(0xFF7A1F4A)
private val FRIENDS = Color(0xFF062E24) to Color(0xFF1C7350)
private val TASKS = Color(0xFF2E1C06) to Color(0xFF8A5212)
private val SPEED = Color(0xFF0A1E3C) to Color(0xFF0F6E8C)
private val TITLE = Color(0xFF241046) to Color(0xFF7A4A10)
private val LETTER = Color(0xFF14233F) to Color(0xFF3B2F63)
private val FINAL = Color(0xFF26060E) to Color(0xFF9A1C2E)

private data class Slide(
    val colors: Pair<Color, Color>,
    val emoji: String,
    val value: Double?,
    val format: (Double) -> String,
    val title: String,
    val note: String? = null,
    val intro: Boolean = false,
    val word: String? = null,
    val quiz: String? = null,
    val choices: List<Double> = emptyList(),
    val letter: Boolean = false,
)

/** The screen's scale: the phone's sizes in dp/sp times it. */
private val LocalScale = staticCompositionLocalOf { 1f }

@Composable
private fun Float.u(): Dp = (this * LocalScale.current).dp

@Composable
private fun Int.u(): Dp = (this * LocalScale.current).dp

@Composable
private fun Int.s(): TextUnit = (this * LocalScale.current).sp

/** The summary over Home, full screen; Back closes it. */
@Composable
fun YearSummaryOverlay(onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val viewModel: YearSummaryViewModel = hiltViewModel()
        LaunchedEffect(Unit) { viewModel.retryIfFailed() }
        val state by viewModel.state.collectAsStateWithLifecycle()
        val music = rememberSummaryMusic()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)
            CompositionLocalProvider(LocalScale provides scale) {
                when (val s = state) {
                    is YearSummaryState.Ready -> Stories(s.stats, s.local, viewModel, music, onDismiss)
                    else -> Box(Modifier.fillMaxSize()) {
                        Backdrop(INTRO)
                        when (s) {
                            YearSummaryState.Loading -> Waiting()
                            YearSummaryState.NoAccount -> Message(stringResource(R.string.year_summary_no_account), null)
                            else -> Message(stringResource(R.string.year_summary_failed)) { viewModel.load() }
                        }
                    }
                }
            }
        }
    }
}

/**
 * «Jingle Bells» (public domain), our own arrangement, softly in and round
 * until closed; the button at the top mutes it.
 */
private class SummaryMusic(val player: android.media.MediaPlayer) {
    var muted by mutableStateOf(false)
        private set
    var level = 0f
    fun toggle() {
        muted = !muted
        apply()
    }
    fun apply() {
        val v = if (muted) 0f else level
        runCatching { player.setVolume(v, v) }
    }
}

@Composable
private fun rememberSummaryMusic(): SummaryMusic {
    val context = LocalContext.current
    val music = remember {
        val player = android.media.MediaPlayer()
        runCatching {
            player.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            context.resources.openRawResourceFd(R.raw.year_summary_music).use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            player.setVolume(0f, 0f)
            player.isLooping = true
        }
        SummaryMusic(player)
    }
    DisposableEffect(music) {
        onDispose {
            val player = music.player
            Thread { runCatching { player.stop() }; player.release() }.start()
        }
    }
    LaunchedEffect(music) {
        val player = music.player
        val ready = kotlinx.coroutines.CompletableDeferred<Unit>()
        player.setOnPreparedListener { ready.complete(Unit) }
        delay(320)
        runCatching { player.prepareAsync() }.onFailure { return@LaunchedEffect }
        ready.await()
        runCatching { player.start() }
        for (i in 1..50) {
            music.level = 0.8f * i / 50
            music.apply()
            delay(50)
        }
    }
    return music
}

@Composable
private fun Waiting() {
    val breath by rememberInfiniteTransition(label = "wait").animateFloat(
        0.94f, 1.04f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath",
    )
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.graphicsLayer { scaleX = breath; scaleY = breath },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("🎄", fontSize = 72.s())
            Spacer(Modifier.height(10.u()))
            BigFigure(NewYear.summaryYear().toString())
        }
    }
}

@Composable
private fun Message(text: String, retry: (() -> Unit)?) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(retry != null) {
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(32.u()).widthIn(max = 560.u()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(text, color = Color.White, textAlign = TextAlign.Center, fontSize = 20.s(), lineHeight = 28.s())
            Spacer(Modifier.height(20.u()))
            if (retry != null) {
                SummaryButton(stringResource(R.string.year_summary_retry), retry, Modifier.focusRequester(focus), outlined = true)
            } else {
                // Nothing to do but read it: a focus point so Back still reaches the dialog.
                Box(Modifier.size(1.dp).focusRequester(focus).focusable())
            }
        }
    }
}

@Composable
private fun slidesOf(stats: YearlyStatsDto, local: LocalYear): List<Slide> {
    val year = NewYear.summaryYear()
    val whole: (Double) -> String = { String.format(Locale.getDefault(), "%,d", it.toLong()) }
    val out = mutableListOf(
        Slide(
            INTRO, "🎄", year.toDouble(), { it.toLong().toString() },
            stringResource(R.string.year_summary_intro_title),
            stringResource(R.string.year_summary_intro_note),
            intro = true,
        ),
    )
    stats.daysSinceRegistration?.takeIf { it > 0 }?.let { days ->
        out += Slide(
            DAYS, "🤝", days.toDouble(), whole,
            pluralStringResource(R.plurals.year_summary_days, days),
            sinceDate(stats.registeredAt)?.let { stringResource(R.string.year_summary_since, it) },
        )
    }
    stats.trafficLifetimeBytes?.takeIf { it > 0 }?.let { bytes ->
        val (value, decimals, unit) = trafficParts(bytes)
        val gb = bytes / 1_073_741_824.0
        val films = (gb / 6).toInt()
        val songs = (bytes / 8_388_608L).toInt()
        val picture = when {
            films >= 1 -> pluralStringResource(R.plurals.year_summary_films, films, films)
            songs >= 1 -> pluralStringResource(R.plurals.year_summary_songs, songs, songs)
            else -> null
        }
        val top = stats.trafficPercentile?.takeIf { it in 1..50 }
            ?.let { stringResource(R.string.year_summary_traffic_top, it) }
        out += Slide(
            TRAFFIC, "🚀", value, { String.format(Locale.getDefault(), "%,.${decimals}f", it) },
            stringResource(unit),
            listOfNotNull(top, picture, stringResource(R.string.year_summary_traffic_note)).joinToString("\n"),
            quiz = stringResource(
                if (unit == R.string.year_summary_traffic_mb) R.string.year_summary_quiz_traffic_mb
                else R.string.year_summary_quiz_traffic_gb,
            ),
            choices = quizChoices(value, decimals),
        )
    }
    val paid = stats.purchaseCount + stats.renewalCount
    if (paid > 0) {
        out += Slide(
            PAID, "💳", paid.toDouble(), whole,
            pluralStringResource(R.plurals.year_summary_paid, paid),
            stringResource(R.string.year_summary_paid_note),
        )
    }
    if (stats.invitedCount > 0) {
        val notes = buildList {
            stats.referralRank?.let { add(stringResource(R.string.year_summary_rank, it)) }
            if (stats.referralBonusDays > 0) {
                add(pluralStringResource(R.plurals.year_summary_bonus_days, stats.referralBonusDays, stats.referralBonusDays))
            }
        }
        out += Slide(
            FRIENDS, "👥", stats.invitedCount.toDouble(), whole,
            pluralStringResource(R.plurals.year_summary_invited, stats.invitedCount),
            notes.joinToString("\n\n").ifEmpty { null },
        )
    }
    if (stats.appliedPromocodeCount > 0 || stats.completedTaskCount > 0) {
        val lines = buildList {
            if (stats.appliedPromocodeCount > 0) {
                add(pluralStringResource(R.plurals.year_summary_promocodes, stats.appliedPromocodeCount, stats.appliedPromocodeCount))
            }
            if (stats.completedTaskCount > 0) {
                add(pluralStringResource(R.plurals.year_summary_tasks, stats.completedTaskCount, stats.completedTaskCount))
            }
        }
        out += Slide(TASKS, "🎯", null, whole, lines.joinToString("\n"))
    }
    if (local.speedTests > 0 && local.bestMbps > 0) {
        val notes = buildList {
            add(pluralStringResource(R.plurals.year_summary_speed_tests, local.speedTests, local.speedTests))
            if (local.bestPingMs >= 0) add(stringResource(R.string.year_summary_best_ping, local.bestPingMs))
        }
        out += Slide(
            SPEED, "⚡", local.bestMbps, { String.format(Locale.getDefault(), "%,.0f", it) },
            stringResource(R.string.year_summary_speed_title), notes.joinToString("\n"),
        )
    }
    out += titleSlide(stats, local)
    out += Slide(
        LETTER, "✉️", null, { "" },
        stringResource(R.string.year_summary_letter_title),
        stringResource(R.string.year_summary_letter_text) + "\n\n" + stringResource(R.string.year_summary_letter_sign),
        letter = true,
    )
    return out
}

@Composable
private fun Stories(
    stats: YearlyStatsDto,
    local: LocalYear,
    viewModel: YearSummaryViewModel,
    music: SummaryMusic,
    onDismiss: () -> Unit,
) {
    val slides = slidesOf(stats, local)
    val count = slides.size + 1 // and the last: thanks, the QR and the gift
    var page by remember { mutableIntStateOf(0) }
    var forward by remember { mutableStateOf(true) }
    val answers = remember { mutableStateMapOf<Int, Double>() }
    val root = remember { FocusRequester() }
    val muteFocus = remember { FocusRequester() }
    fun go(to: Int) {
        if (to !in 0 until count || to == page) return
        forward = to > page
        page = to
    }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { root.requestFocus() }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // While guessing, ◀ ▶ move between the choices (the guess turns
                // the slide from its first and last one).
                val guessing = page < slides.size && slides[page].choices.isNotEmpty() && answers[page] == null
                if (guessing) return@onPreviewKeyEvent false
                when (e.key) {
                    Key.DirectionRight -> { go(page + 1); true }
                    Key.DirectionLeft -> { go(page - 1); true }
                    else -> false
                }
            },
    ) {
        val colors = if (page < slides.size) slides[page].colors else FINAL
        val top by animateColorAsState(colors.first, tween(600), label = "top")
        val bottom by animateColorAsState(colors.second, tween(600), label = "bottom")
        Backdrop(top to bottom)

        // The slides themselves take no keys but the guess's and the last
        // slide's buttons; anything else lands here: OK goes on, ▲ to the sound.
        Box(
            Modifier
                .fillMaxSize()
                .focusRequester(root)
                .focusProperties { up = muteFocus }
                .onPreviewKeyEvent { e ->
                    val ok = e.key == Key.DirectionCenter || e.key == Key.Enter
                    if (ok && e.type == KeyEventType.KeyUp) { go(page + 1); true } else ok
                }
                .focusable(),
        )

        AnimatedContent(
            targetState = page,
            transitionSpec = {
                val dir = if (forward) 1 else -1
                (fadeIn(tween(420)) + slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 5 * dir }) togetherWith
                    (fadeOut(tween(260)) + slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 6 * dir })
            },
            label = "slide",
            modifier = Modifier.fillMaxSize(),
        ) { p ->
            if (p < slides.size) {
                SlideView(slides[p], answers[p], onAnswer = {
                    answers[p] = it
                    runCatching { root.requestFocus() }
                }, onEdge = { go(page + it) }, root = root)
            } else {
                LastSlide(stats.reward ?: DebugGift.sample, local.referralUrl, viewModel, onDismiss, root)
            }
        }

        // The bars along the top, and the sound beside them.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.u(), end = 32.u(), top = 28.u()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.u())) {
                repeat(count) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(4.u())
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.25f))
                            .drawBehind {
                                if (i <= page) drawRect(Color.White, size = Size(size.width, size.height))
                            },
                    )
                }
            }
            Spacer(Modifier.width(20.u()))
            var focused by remember { mutableStateOf(false) }
            Box(
                Modifier
                    .size(44.u())
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (focused) 0.28f else 0.12f))
                    .border(if (focused) 2.u() else 0.dp, Color.White.copy(alpha = if (focused) 1f else 0f), CircleShape)
                    .focusRequester(muteFocus)
                    .focusProperties { down = root; left = FocusRequester.Cancel; right = FocusRequester.Cancel }
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        val ok = e.key == Key.DirectionCenter || e.key == Key.Enter
                        if (ok && e.type == KeyEventType.KeyUp) music.toggle()
                        ok
                    }
                    .focusable(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (music.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(24.u()),
                )
            }
        }

        Text(
            stringResource(R.string.year_summary_tv_hint),
            color = Color.White.copy(alpha = 0.55f),
            fontSize = 13.s(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.u()),
        )
    }
}

/** The background: the slide's gradient, two slow glows drifting, light snow. */
@Composable
private fun Backdrop(colors: Pair<Color, Color>) {
    val flakes = remember {
        List(40) { SummaryFlake(Random.nextFloat(), Random.nextFloat(), 0.8f + Random.nextFloat() * 2f, 0.25f + Random.nextFloat() * 0.7f, Random.nextFloat() * 6.28f) }
    }
    // Seconds since it opened; at most 30 frames a second, a TV box is no phone.
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        var last = 0L
        while (true) withFrameNanos {
            if (it - last >= 33_000_000L) {
                clock = (it - start) / 1e9f
                last = it
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val s = clock
        val t = (s / 16f * 2f * PI.toFloat())
        drawRect(Brush.verticalGradient(listOf(colors.first, colors.second)))
        val glow = { c: Color, x: Float, y: Float, r: Float ->
            drawCircle(Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(x, y), radius = r), radius = r, center = Offset(x, y))
        }
        glow(ACCENT.copy(alpha = 0.2f), size.width * (0.25f + 0.15f * cos(t)), size.height * (0.28f + 0.08f * sin(t * 2)), size.width * 0.6f)
        glow(GOLD.copy(alpha = 0.12f), size.width * (0.8f + 0.12f * sin(t)), size.height * (0.78f + 0.06f * cos(t)), size.width * 0.55f)
        for (f in flakes) {
            val y = ((f.y + s * f.speed * 0.06f) % 1f) * size.height
            val x = (f.x * size.width + sin(s * 0.8f + f.phase) * 14.dp.toPx() + size.width) % size.width
            drawCircle(Color.White.copy(alpha = 0.35f + f.speed * 0.4f), radius = f.r.dp.toPx(), center = Offset(x, y))
        }
    }
}

private class SummaryFlake(val x: Float, val y: Float, val r: Float, val speed: Float, val phase: Float)

@Composable
private fun SlideView(slide: Slide, answer: Double?, onAnswer: (Double) -> Unit, onEdge: (Int) -> Unit, root: FocusRequester) {
    val pop = remember { Animatable(0f) }
    val count = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val note = remember { Animatable(0f) }
    val guessing = slide.choices.isNotEmpty() && answer == null
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessLow))
    }
    LaunchedEffect(guessing) {
        count.snapTo(0f); title.snapTo(0f); note.snapTo(0f)
        if (guessing) return@LaunchedEffect
        val after = if (slide.choices.isNotEmpty()) 350L else 0L
        launch { delay(150 + after); count.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
        launch { delay(380 + after); title.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        launch { delay(700 + after); note.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
    }
    val bob by rememberInfiniteTransition(label = "bob").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob",
    )
    val px = LocalScale.current
    Column(
        modifier = Modifier.fillMaxSize().padding(start = 80.u(), end = 80.u(), top = 70.u(), bottom = 56.u()), // under the bars, clear of the hint
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            slide.emoji,
            fontSize = (if (slide.choices.isNotEmpty()) 38 else 64).s(),
            modifier = Modifier.graphicsLayer {
                scaleX = pop.value; scaleY = pop.value
                rotationZ = (1f - pop.value) * -40f + bob * 4f
                translationY = bob * 6.dp.toPx() * px
            },
        )
        if (slide.choices.isNotEmpty() && slide.value != null) {
            Guess(slide, answer, onAnswer, onEdge)
        }
        AnimatedVisibility(
            visible = !guessing,
            enter = expandVertically(tween(500, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                fadeIn(tween(400, delayMillis = 120)),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (slide.value != null) {
                    Spacer(Modifier.height(8.u()))
                    if (slide.intro) {
                        IntroYear(slide.value.toLong().toString())
                    } else {
                        val done = count.value >= 1f && !count.isRunning
                        BigFigure(slide.format(slide.value * count.value), if (done) 1f else 0f, size = if (slide.choices.isNotEmpty()) 56 else 88)
                    }
                }
                if (slide.word != null) {
                    Spacer(Modifier.height(10.u()))
                    Text(
                        slide.title, color = Color.White, fontSize = 22.s(), fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer { alpha = title.value; translationY = (1f - title.value) * 24.dp.toPx() },
                    )
                    Spacer(Modifier.height(14.u()))
                    Text(
                        slide.word,
                        textAlign = TextAlign.Center,
                        style = TextStyle(
                            brush = Brush.linearGradient(listOf(ACCENT, Color(0xFF8CF5E2), GOLD)),
                            fontSize = 44.s(),
                            fontWeight = FontWeight.Black,
                        ),
                        modifier = Modifier.graphicsLayer {
                            val v = count.value
                            alpha = v.coerceIn(0f, 1f)
                            scaleX = 0.7f + 0.3f * v; scaleY = scaleX
                        },
                    )
                } else {
                    Spacer(Modifier.height(10.u()))
                    Text(
                        slide.title,
                        color = Color.White,
                        fontSize = (if (slide.value == null) 30 else 26).s(),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 36.s(),
                        modifier = Modifier.graphicsLayer { alpha = title.value; translationY = (1f - title.value) * 24.dp.toPx() },
                    )
                }
                slide.note?.let {
                    Spacer(Modifier.height(14.u()))
                    Text(
                        it,
                        color = Color.White.copy(alpha = if (slide.letter) 0.92f else 0.78f),
                        fontSize = (if (slide.letter) 19 else 18).s(),
                        textAlign = TextAlign.Center,
                        lineHeight = (if (slide.letter) 27 else 25).s(),
                        modifier = Modifier
                            .widthIn(max = 720.u())
                            .graphicsLayer { alpha = note.value; translationY = (1f - note.value) * 20.dp.toPx() },
                    )
                }
            }
        }
    }
}

/**
 * The guess: the question and three choices side by side (◀ ▶ between them,
 * OK picks; past the first or the last one the slide turns). Picked, the
 * right one lights green, a wrong pick red, and the real figure counts up below.
 */
@Composable
private fun Guess(slide: Slide, answer: Double?, onAnswer: (Double) -> Unit, onEdge: (Int) -> Unit) {
    val value = slide.value ?: return
    val best = slide.choices.minByOrNull { kotlin.math.abs(it - value) }
    val focus = remember { slide.choices.map { FocusRequester() } }
    LaunchedEffect(answer == null) {
        if (answer != null) return@LaunchedEffect
        withFrameNanos { }
        runCatching { focus.first().requestFocus() }
    }
    Spacer(Modifier.height(14.u()))
    Text(
        slide.quiz.orEmpty(),
        color = Color.White,
        fontSize = 24.s(),
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        lineHeight = 31.s(),
    )
    Spacer(Modifier.height(18.u()))
    Row(horizontalArrangement = Arrangement.spacedBy(16.u()), verticalAlignment = Alignment.CenterVertically) {
        slide.choices.forEachIndexed { i, c ->
            var focused by remember { mutableStateOf(false) }
            val target = when {
                answer == null && focused -> Color.White.copy(alpha = 0.3f)
                answer == null -> Color.White.copy(alpha = 0.12f)
                c == best -> Color(0xFF2EBD6B).copy(alpha = 0.85f)
                c == answer -> Color(0xFFE0485E).copy(alpha = 0.8f)
                else -> Color.White.copy(alpha = 0.06f)
            }
            val bg by animateColorAsState(target, tween(250), label = "choice")
            Box(
                Modifier
                    .widthIn(min = 200.u())
                    .clip(RoundedCornerShape(50))
                    .background(bg)
                    .border(
                        if (focused && answer == null) 2.u() else 0.dp,
                        if (focused && answer == null) Color.White else Color.Transparent,
                        RoundedCornerShape(50),
                    )
                    .focusRequester(focus[i])
                    .focusProperties {
                        left = if (i > 0) focus[i - 1] else FocusRequester.Cancel
                        right = if (i < focus.lastIndex) focus[i + 1] else FocusRequester.Cancel
                        up = FocusRequester.Cancel
                        down = FocusRequester.Cancel
                    }
                    .onFocusChanged { focused = it.isFocused }
                    .onPreviewKeyEvent { e ->
                        val down = e.type == KeyEventType.KeyDown
                        when {
                            down && e.key == Key.DirectionLeft && i == 0 -> { onEdge(-1); true }
                            down && e.key == Key.DirectionRight && i == focus.lastIndex -> { onEdge(1); true }
                            e.key == Key.DirectionCenter || e.key == Key.Enter -> {
                                if (e.type == KeyEventType.KeyUp && answer == null) onAnswer(c)
                                true
                            }
                            else -> false
                        }
                    }
                    .focusable(enabled = answer == null)
                    .padding(horizontal = 32.u(), vertical = 12.u()),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    slide.format(c) + " " + slide.title.substringBefore(' '),
                    color = Color.White.copy(alpha = if (answer != null && c != best && c != answer) 0.5f else 1f),
                    fontSize = 20.s(),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
    AnimatedVisibility(
        visible = answer != null,
        enter = expandVertically(tween(400, easing = FastOutSlowInEasing)) + fadeIn(tween(350, delayMillis = 100)),
    ) {
        Text(
            stringResource(if (answer == best) R.string.year_summary_quiz_right else R.string.year_summary_quiz_wrong),
            color = if (answer == best) Color(0xFF7CF0A8) else GOLD,
            fontSize = 19.s(),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 14.u()),
        )
    }
}

/** A big figure, from the brand's turquoise to gold, glowing once it stands still. */
@Composable
private fun BigFigure(text: String, glow: Float = 1f, size: Int = 88) {
    Text(
        text,
        maxLines = 1,
        style = TextStyle(
            brush = Brush.linearGradient(listOf(ACCENT, Color(0xFF8CF5E2), GOLD)),
            fontSize = size.s(),
            fontWeight = FontWeight.Black,
            shadow = if (glow <= 0.01f) null else Shadow(ACCENT.copy(alpha = 0.55f * glow), Offset.Zero, 36f),
        ),
    )
}

/** «2026», its figures dropping in one by one. */
@Composable
private fun IntroYear(year: String) {
    val drops = remember(year) { year.map { Animatable(0f) } }
    LaunchedEffect(Unit) {
        drops.forEachIndexed { i, a ->
            launch { delay(200L + i * 140L); a.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)) }
        }
    }
    val px = LocalScale.current
    Row {
        year.forEachIndexed { i, ch ->
            Box(
                Modifier.graphicsLayer {
                    val v = drops[i].value
                    alpha = v.coerceIn(0f, 1f)
                    translationY = (1f - v) * -120.dp.toPx() * px
                    rotationZ = (1f - v) * (if (i % 2 == 0) -25f else 25f)
                },
            ) {
                BigFigure(ch.toString(), if (drops[i].value >= 0.999f && !drops[i].isRunning) 1f else 0f)
            }
        }
    }
}

/**
 * The thanks, and beside them the invite link as a QR code to scan with a
 * phone; «Готово» opens the gift in their place.
 */
@Composable
private fun LastSlide(
    reward: YearlyRewardDto?,
    referralUrl: String?,
    viewModel: YearSummaryViewModel,
    onDismiss: () -> Unit,
    root: FocusRequester,
) {
    var gift by remember { mutableStateOf(false) }
    val rise = remember { Animatable(0f) }
    val doneFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { doneFocus.requestFocus() }
        rise.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
    }
    val shimmer by rememberInfiniteTransition(label = "gold").animateFloat(
        -1f, 2f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "shimmer",
    )
    val px = LocalScale.current
    Box(Modifier.fillMaxSize()) {
        Fireworks()
        AnimatedVisibility(visible = !gift, exit = fadeOut(tween(250))) {
            Row(
                modifier = Modifier.fillMaxSize().padding(horizontal = 90.u(), vertical = 70.u()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(56.u(), Alignment.CenterHorizontally),
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("🥂", fontSize = 64.s(), modifier = Modifier.graphicsLayer { scaleX = rise.value; scaleY = rise.value })
                    Spacer(Modifier.height(14.u()))
                    Text(
                        stringResource(R.string.year_summary_thanks, NewYear.summaryYear()),
                        color = Color.White,
                        fontSize = 26.s(),
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        lineHeight = 34.s(),
                        modifier = Modifier.graphicsLayer {
                            alpha = rise.value.coerceIn(0f, 1f); translationY = (1f - rise.value) * 30.dp.toPx() * px
                        },
                    )
                    Spacer(Modifier.height(12.u()))
                    Text(
                        stringResource(R.string.year_summary_happy_new_year),
                        style = TextStyle(
                            brush = Brush.linearGradient(
                                listOf(GOLD, Color(0xFFFFF3C9), GOLD),
                                start = Offset(shimmer * 600f - 300f, 0f),
                                end = Offset(shimmer * 600f, 0f),
                            ),
                            fontSize = 34.s(),
                            fontWeight = FontWeight.Black,
                            shadow = Shadow(GOLD.copy(alpha = 0.5f), Offset.Zero, 30f),
                        ),
                        modifier = Modifier.graphicsLayer { alpha = rise.value.coerceIn(0f, 1f) },
                    )
                    Spacer(Modifier.height(28.u()))
                    SummaryButton(
                        stringResource(R.string.year_summary_done),
                        onClick = { gift = true },
                        modifier = Modifier
                            .widthIn(min = 300.u())
                            .focusRequester(doneFocus)
                            .focusProperties { up = FocusRequester.Cancel; down = FocusRequester.Cancel },
                    )
                }
                if (!referralUrl.isNullOrBlank()) {
                    // While the mood is good: the user's own invite link, to a friend.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(220.u())
                                .clip(RoundedCornerShape(16.u()))
                                .background(Color.White)
                                .padding(14.u()),
                        ) {
                            QrCode(data = referralUrl, modifier = Modifier.fillMaxSize())
                        }
                        Spacer(Modifier.height(12.u()))
                        Text(
                            stringResource(R.string.year_summary_invite),
                            color = GOLD,
                            fontSize = 19.s(),
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(4.u()))
                        Text(
                            stringResource(R.string.year_summary_invite_qr),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 14.s(),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 260.u()),
                        )
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = gift,
            enter = fadeIn(tween(300, delayMillis = 150)) +
                scaleIn(spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessLow), initialScale = 0.6f),
        ) {
            GiftStage(reward, viewModel, onDismiss)
        }
    }
}

/** The New Year gift: the server's promo code, activated in one press. */
@Composable
private fun GiftStage(reward: YearlyRewardDto?, viewModel: YearSummaryViewModel, onDismiss: () -> Unit) {
    val gift by viewModel.gift.collectAsStateWithLifecycle()
    var tapped by remember { mutableStateOf(false) }
    val code = reward?.code?.takeIf { reward.type == "promocode" && it.isNotBlank() }
    val claimed = reward?.claimed == true || gift == GiftState.Done
    val received = code != null && claimed
    val (emoji, name) = splitEmoji(reward?.title) ?: ("🎁" to null)
    val hop = rememberInfiniteTransition(label = "gift")
    val y by hop.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "hop")
    val sway by hop.animateFloat(-1f, 1f, infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sway")
    val activateFocus = remember { FocusRequester() }
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(200)
        runCatching { (if (received) closeFocus else activateFocus).requestFocus() }
    }
    LaunchedEffect(received) {
        if (received) runCatching { closeFocus.requestFocus() }
    }
    val px = LocalScale.current
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 80.u(), vertical = 60.u()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            emoji,
            fontSize = 80.s(),
            modifier = Modifier.graphicsLayer {
                translationY = -y * 14.dp.toPx() * px
                rotationZ = sway * 6f
            },
        )
        Spacer(Modifier.height(12.u()))
        if (code != null && name?.contains("подарок", ignoreCase = true) != true) {
            Text(
                stringResource(R.string.year_summary_gift_title),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 19.s(),
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(Modifier.height(6.u()))
        }
        Text(
            name ?: stringResource(R.string.year_summary_gift_title),
            style = TextStyle(
                brush = Brush.linearGradient(listOf(GOLD, Color(0xFFFFF3C9), GOLD)),
                fontSize = 32.s(),
                fontWeight = FontWeight.Black,
            ),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.u()))
        Text(
            reward?.description ?: stringResource(R.string.year_summary_gift_text),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 18.s(),
            textAlign = TextAlign.Center,
            lineHeight = 25.s(),
            modifier = Modifier.widthIn(max = 640.u()),
        )
        if (code != null) {
            Spacer(Modifier.height(16.u()))
            Text(
                code,
                color = Color.White,
                fontSize = 22.s(),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.s(),
                modifier = Modifier
                    .clip(RoundedCornerShape(14.u()))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 20.u(), vertical = 10.u()),
            )
            giftUntil(reward.expiresAt)?.let {
                Spacer(Modifier.height(8.u()))
                Text(stringResource(R.string.year_summary_gift_until, it), color = Color.White.copy(alpha = 0.6f), fontSize = 15.s())
            }
        }
        val line = when {
            code == null && tapped -> stringResource(R.string.year_summary_gift_soon) to GOLD
            gift == GiftState.Done -> stringResource(R.string.year_summary_gift_done) to Color(0xFF7CF0A8)
            gift is GiftState.Failed && (gift as GiftState.Failed).invalid ->
                stringResource(R.string.year_summary_gift_invalid) to Color(0xFFFF8A9A)
            gift is GiftState.Failed -> stringResource(R.string.year_summary_gift_failed) to Color(0xFFFF8A9A)
            else -> null
        }
        AnimatedVisibility(
            visible = line != null,
            enter = expandVertically(tween(350, easing = FastOutSlowInEasing)) + fadeIn(tween(300, delayMillis = 80)),
        ) {
            Text(
                line?.first.orEmpty(),
                color = line?.second ?: GOLD,
                fontSize = 18.s(),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 14.u()),
            )
        }
        Spacer(Modifier.height(24.u()))
        Row(horizontalArrangement = Arrangement.spacedBy(16.u())) {
            SummaryButton(
                text = when {
                    gift == GiftState.Activating -> "…"
                    received -> stringResource(R.string.year_summary_gift_received)
                    else -> stringResource(R.string.year_summary_gift_activate)
                },
                onClick = {
                    if (received || gift == GiftState.Activating) return@SummaryButton
                    if (code == null) tapped = true else viewModel.activateGift()
                },
                container = if (received) Color(0xFF2EBD6B) else GOLD,
                content = if (received) Color.White else GIFT_TEXT,
                modifier = Modifier
                    .focusRequester(activateFocus)
                    .focusProperties { right = closeFocus; left = FocusRequester.Cancel; up = FocusRequester.Cancel; down = FocusRequester.Cancel },
            )
            SummaryButton(
                text = stringResource(R.string.year_summary_gift_close),
                onClick = onDismiss,
                outlined = true,
                modifier = Modifier
                    .focusRequester(closeFocus)
                    .focusProperties { left = activateFocus; right = FocusRequester.Cancel; up = FocusRequester.Cancel; down = FocusRequester.Cancel },
            )
        }
    }
}

/** A pill button for the remote: a white ring when focused. Keys ◀ ▶ still go to the slides around it. */
@Composable
private fun SummaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    container: Color = GOLD,
    content: Color = GIFT_TEXT,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .graphicsLayer { val k = if (focused) 1.05f else 1f; scaleX = k; scaleY = k }
            .clip(shape)
            .background(if (outlined) Color.White.copy(alpha = if (focused) 0.22f else 0.08f) else container)
            .border(
                if (focused) 3.u() else if (outlined) 1.5f.u() else 0.dp,
                if (focused) Color.White else if (outlined) Color.White.copy(alpha = 0.5f) else Color.Transparent,
                shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { e ->
                val ok = e.key == Key.DirectionCenter || e.key == Key.Enter
                if (ok && e.type == KeyEventType.KeyUp) onClick()
                ok
            }
            .focusable()
            .padding(horizontal = 30.u(), vertical = 13.u()),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            color = if (outlined) Color.White else content,
            fontSize = 18.s(),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
    }
}

private fun splitEmoji(title: String?): Pair<String, String>? {
    val s = title?.trim().orEmpty()
    val space = s.indexOf(' ')
    if (space <= 0) return null
    val head = s.substring(0, space)
    if (head.any(Char::isLetterOrDigit)) return null
    return head to s.substring(space + 1).trim()
}

private fun giftUntil(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val parse = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val end = parse.parse(iso.take(19)) ?: return null
        SimpleDateFormat("d MMMM", Locale.getDefault()).format(java.util.Date(end.time - 1))
    } catch (_: java.text.ParseException) {
        null
    }
}

/** Salutes over the last slide, fewer sparks than on the phone, at most 30 frames a second. */
@Composable
private fun Fireworks() {
    val sparks = remember { mutableListOf<SummarySpark>() }
    var clock by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        var nextBurst = 0f
        var t = 0f
        val colors = listOf(GOLD, ACCENT, Color(0xFFFF5C7A), Color.White, Color(0xFF8FB8FF))
        while (true) {
            withFrameNanos { now ->
                if (last != 0L && now - last < 33_000_000L) return@withFrameNanos
                val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceAtMost(0.08f)
                last = now
                t += dt
                if (t >= nextBurst) {
                    val cx = 0.15f + Random.nextFloat() * 0.7f
                    val cy = 0.12f + Random.nextFloat() * 0.3f
                    val c = colors.random()
                    repeat(30) { i ->
                        val a = i / 30f * 2f * PI.toFloat() + Random.nextFloat() * 0.1f
                        val v = 0.2f + Random.nextFloat() * 0.14f
                        sparks += SummarySpark(cx, cy, cos(a) * v, sin(a) * v * 1.7f, c, 1f, false, 0f)
                    }
                    repeat(8) {
                        sparks += SummarySpark(
                            Random.nextFloat(), -0.02f, (Random.nextFloat() - 0.5f) * 0.05f,
                            0.12f + Random.nextFloat() * 0.1f, colors.random(), 1f, true, Random.nextFloat() * 360f,
                        )
                    }
                    nextBurst = t + 1.1f + Random.nextFloat() * 0.9f
                }
                val it = sparks.iterator()
                while (it.hasNext()) {
                    val s = it.next()
                    s.x += s.vx * dt; s.y += s.vy * dt
                    if (s.confetti) {
                        s.angle += 240f * dt
                        s.life -= dt * 0.22f
                    } else {
                        s.vx *= 1f - 1.6f * dt; s.vy = s.vy * (1f - 1.6f * dt) + 0.15f * dt
                        s.life -= dt * 0.7f
                    }
                    if (s.life <= 0f || s.y > 1.05f) it.remove()
                }
                clock = t
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        clock
        val w = size.width; val h = size.height
        for (s in sparks) {
            val a = s.life.coerceIn(0f, 1f)
            val at = Offset(s.x * w, s.y * h)
            if (s.confetti) {
                rotate(s.angle, at) {
                    drawRect(s.color.copy(alpha = a), topLeft = at - Offset(5.dp.toPx(), 2.5.dp.toPx()), size = Size(10.dp.toPx(), 5.dp.toPx()))
                }
            } else {
                drawCircle(s.color.copy(alpha = a * 0.35f), radius = 6.dp.toPx(), center = at)
                drawCircle(s.color.copy(alpha = a), radius = 2.5.dp.toPx(), center = at)
            }
        }
    }
}

private class SummarySpark(
    var x: Float, var y: Float, var vx: Float, var vy: Float,
    val color: Color, var life: Float, val confetti: Boolean, var angle: Float,
)

/** «Ваше звание 2026 года» by the strongest figure (no secrets on the TV). */
@Composable
private fun titleSlide(stats: YearlyStatsDto, local: LocalYear): Slide {
    val gb = (stats.trafficLifetimeBytes ?: 0L) / 1_073_741_824.0
    val (emoji, name, why) = when {
        stats.invitedCount >= 3 -> Triple("🤗", R.string.year_summary_title_friends, R.string.year_summary_title_friends_why)
        gb >= 500 || (stats.trafficPercentile ?: 101) <= 10 -> Triple("🏃", R.string.year_summary_title_marathon, R.string.year_summary_title_marathon_why)
        (stats.daysSinceRegistration ?: 0) >= 365 -> Triple("🏆", R.string.year_summary_title_veteran, R.string.year_summary_title_veteran_why)
        stats.purchaseCount + stats.renewalCount >= 3 -> Triple("💎", R.string.year_summary_title_supporter, R.string.year_summary_title_supporter_why)
        local.speedTests >= 10 -> Triple("⚡", R.string.year_summary_title_speed, R.string.year_summary_title_speed_why)
        else -> Triple("🛡️", R.string.year_summary_title_keeper, R.string.year_summary_title_keeper_why)
    }
    return Slide(
        TITLE, emoji, null, { "" },
        stringResource(R.string.year_summary_title_heading, NewYear.summaryYear()),
        stringResource(why),
        word = stringResource(name),
    )
}

/** The guess's three choices: the real figure and two uneven others, in a fixed order. */
private fun quizChoices(value: Double, decimals: Int): List<Double> {
    val rnd = Random(value.toBits())
    val step = if (decimals == 0) 1.0 else 0.1
    fun shaped(x: Double): Double {
        var v = Math.round(x / step) * step
        if (Math.round(v / step) % 10 == 0L) v += step * (1 + rnd.nextInt(8))
        return Math.round(v / step) * step
    }
    val exact = Math.round(value / step) * step
    fun f(from: Double, to: Double) = from + rnd.nextDouble() * (to - from)
    val factors = when (rnd.nextInt(3)) {
        0 -> listOf(f(0.30, 0.42), f(0.55, 0.78))
        1 -> listOf(f(0.50, 0.75), f(1.35, 1.8))
        else -> listOf(f(1.3, 1.6), f(1.9, 2.6))
    }
    val others = factors.map { shaped(value * it).coerceAtLeast(step) }
    val picks = (others + exact).distinct()
    if (picks.size < 3) return emptyList()
    return picks.shuffled(rnd)
}

private fun sinceDate(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val parse = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        val date = parse.parse(iso.take(19)) ?: return null
        SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(date)
    } catch (_: java.text.ParseException) {
        null
    }
}

private fun trafficParts(bytes: Long): Triple<Double, Int, Int> {
    val gb = bytes / 1_073_741_824.0
    return when {
        gb >= 100 -> Triple(gb, 0, R.string.year_summary_traffic_gb)
        gb >= 1 -> Triple(gb, 1, R.string.year_summary_traffic_gb)
        else -> Triple(bytes / 1_048_576.0, 0, R.string.year_summary_traffic_mb)
    }
}

/**
 * Debug builds: a sample New Year gift while the server gives none (it does
 * from 1 January), to see the gift screen; a made-up code, and activating it
 * sends nothing. Release builds: none.
 */
private object DebugGift {
    val sample: YearlyRewardDto? = if (!com.tobevpn.tv.BuildConfig.DEBUG) null else YearlyRewardDto(
        type = "promocode",
        code = "TEST-GIFT-6",
        title = "🎁 Новогодний подарок",
        description = "+3 дня к подписке и сброс использованного трафика",
        expiresAt = "2027-01-31T17:00:00Z",
        claimed = false,
    )
}
