package com.tobevpn.tv.presentation.stats

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.input.key.onPreviewKeyEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Schedule
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobevpn.tv.R
import com.tobevpn.tv.data.local.dao.TrafficStat
import com.tobevpn.tv.presentation.rememberTvScreenScale
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.theme.VpnBlue
import com.tobevpn.tv.presentation.theme.VpnGreen
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun StatsScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
    viewModel: StatsViewModel = hiltViewModel(),
) {
    val period by viewModel.period.collectAsStateWithLifecycle()
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val totalBytes by viewModel.totalBytes.collectAsStateWithLifecycle()

    val totalSessions = remember(stats) { stats.sumOf { it.sessions } }
    val totalSeconds = remember(stats) { stats.sumOf { it.totalSeconds } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)

        val screenPad = (40 * scale).dp
        val gap = (16 * scale).dp
        val smallGap = (8 * scale).dp
        val headlineSize = (26 * scale).sp
        val titleSize = (16 * scale).sp
        val bodySize = (14 * scale).sp
        val labelSize = (12 * scale).sp
        val displaySize = (28 * scale).sp
        val heroTitleSize = (18 * scale).sp
        val heroValueSize = (14 * scale).sp
        val heroLabelSize = (11 * scale).sp
        val heroIconSize = (18 * scale).dp
        val heroCircleSize = (42 * scale).dp
        val heroCircleIconSize = (24 * scale).dp
        val cardCorner = (24 * scale).dp
        val cardPad = (20 * scale).dp
        val rowCardCorner = (14 * scale).dp
        val rowCardPadH = (16 * scale).dp
        val rowCardPadV = (12 * scale).dp
        val rowPadV = (4 * scale).dp
        val chartCardCorner = (20 * scale).dp
        val chipSpacing = (8 * scale).dp
        val periodChipHeight = (34 * scale).dp
        val periodChipPadH = (14 * scale).dp
        val periodChipCorner = (10 * scale).dp
        val heroDividerWidth = (1 * scale).dp
        val heroDividerHeight = (36 * scale).dp
        val borderWidth = (2 * scale).dp
        val backCorner = (8 * scale).dp
        val progressBarHeight = (5 * scale).dp
        val progressBarCorner = (3 * scale).dp
        val headerButtonSize = (44 * scale).dp
        val headerIconSize = (20 * scale).dp
        val headerColor = MaterialTheme.colorScheme.onBackground

        val tightStyle = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(screenPad),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                    TvHeaderIconButton(
                        onClick = onBack,
                        onLongClick = onLongBack,
                        modifier = Modifier.size(headerButtonSize),
                        shape = RoundedCornerShape(backCorner),
                        borderWidth = borderWidth,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            modifier = Modifier.size(headerIconSize),
                            tint = headerColor,
                        )
                    }
                Spacer(modifier = Modifier.width(gap))
                Text(
                    stringResource(R.string.stats_title),
                    fontSize = headlineSize,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.weight(1f))
                // Period selector, beside the title on the right
                Row(horizontalArrangement = Arrangement.spacedBy(chipSpacing)) {
                    StatsPeriod.entries.forEach { p ->
                        StatsPeriodChip(
                            selected = period == p,
                            onClick = { viewModel.setPeriod(p) },
                            text = when (p) {
                                StatsPeriod.DAY -> stringResource(R.string.stats_period_day)
                                StatsPeriod.WEEK -> stringResource(R.string.stats_period_week)
                                StatsPeriod.MONTH -> stringResource(R.string.stats_period_month)
                            },
                            height = periodChipHeight,
                            horizontalPadding = periodChipPadH,
                            corner = periodChipCorner,
                            borderWidth = borderWidth,
                            textSize = bodySize,
                            tightStyle = tightStyle,
                        )
                    }
                }
            }

            Spacer(Modifier.height(gap))

            // A bar picked on the chart (with the remote) or a row picked with OK: the
            // bar is outlined and the others dim, the row glides into view and lights up.
            var selectedPeriod by remember(period) { mutableStateOf<Long?>(null) }
            val outline = remember(period) { Animatable(0f) }
            val listState = remember(period) { LazyListState() }
            val pickScope = rememberCoroutineScope()
            var pickJob by remember { mutableStateOf<Job?>(null) }
            val pick: (Long, Boolean) -> Unit = { picked, fromBar ->
                val index = stats.indexOfFirst { it.period == picked }
                if (index >= 0) {
                    selectedPeriod = picked
                    pickJob?.cancel()
                    pickJob = pickScope.launch {
                        outline.snapTo(0f)
                        listState.glideToCenter(index)
                        outline.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
                        if (fromBar) {
                            repeat(2) {
                                outline.animateTo(0.35f, tween(320, easing = FastOutSlowInEasing))
                                outline.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                }
            }

            // Two columns: the totals and the chart on the left, the period's rows on the right.
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy((20 * scale).dp),
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    HeroStatsCard(
                        totalBytes = totalBytes,
                        totalSessions = totalSessions,
                        totalSeconds = totalSeconds,
                        scale = scale,
                        cardCorner = cardCorner,
                        cardPad = cardPad,
                        heroTitleSize = heroTitleSize,
                        displaySize = displaySize,
                        heroValueSize = heroValueSize,
                        heroLabelSize = heroLabelSize,
                        heroIconSize = heroIconSize,
                        heroCircleSize = heroCircleSize,
                        heroCircleIconSize = heroCircleIconSize,
                        heroDividerWidth = heroDividerWidth,
                        heroDividerHeight = heroDividerHeight,
                        tightStyle = tightStyle,
                    )
                    if (stats.isNotEmpty()) {
                        Spacer(Modifier.height(smallGap))
                        EnhancedTrafficChart(
                            stats = stats,
                            period = period,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(vertical = rowPadV),
                            chartCardCorner = chartCardCorner,
                            scale = scale,
                            selectedPeriod = selectedPeriod,
                            onPick = { pick(it, true) },
                            borderWidth = borderWidth,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    if (stats.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                stringResource(R.string.stats_no_data),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = bodySize,
                                style = tightStyle,
                            )
                        }
                    } else {
                        Text(
                            text = when (period) {
                                StatsPeriod.DAY -> stringResource(R.string.stats_today_by_hour)
                                StatsPeriod.WEEK -> stringResource(R.string.stats_week_by_day)
                                StatsPeriod.MONTH -> stringResource(R.string.stats_month_by_week)
                            },
                            fontSize = titleSize,
                            fontWeight = FontWeight.SemiBold,
                            color = headerColor,
                            modifier = Modifier.padding(vertical = rowPadV),
                            style = tightStyle,
                        )
                        val maxRowBytes = remember(stats) {
                            stats.maxOf { it.totalBytes }.coerceAtLeast(1L)
                        }
                        val cues = rememberVerticalScrollCueState(
                            state = listState,
                            fadeLength = (38 * scale).dp,
                        )
                        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalFadingEdges(
                                        topAlpha = cues.topAlpha,
                                        bottomAlpha = cues.bottomAlpha,
                                        fadeHeight = (38 * scale).dp,
                                    ),
                            ) {
                                items(stats) { stat ->
                                    EnhancedStatRow(
                                        stat = stat,
                                        period = period,
                                        maxBytes = maxRowBytes,
                                        rowCardCorner = rowCardCorner,
                                        rowCardPadH = rowCardPadH,
                                        rowCardPadV = rowCardPadV,
                                        rowPadV = rowPadV,
                                        titleSize = titleSize,
                                        bodySize = bodySize,
                                        progressBarHeight = progressBarHeight,
                                        progressBarCorner = progressBarCorner,
                                        borderWidth = borderWidth,
                                        tightStyle = tightStyle,
                                        highlighted = stat.period == selectedPeriod,
                                        outline = if (stat.period == selectedPeriod) outline.value else 0f,
                                        onClick = { pick(stat.period, false) },
                                    )
                                }
                            }
                            VerticalScrollCues(state = cues, scale = scale)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsPeriodChip(
    selected: Boolean,
    onClick: () -> Unit,
    text: String,
    height: androidx.compose.ui.unit.Dp,
    horizontalPadding: androidx.compose.ui.unit.Dp,
    corner: androidx.compose.ui.unit.Dp,
    borderWidth: androidx.compose.ui.unit.Dp,
    textSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(corner)
    val containerColor = if (selected) {
        VpnBlue.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    }
    val textColor = if (selected) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Box(
        modifier = Modifier
            .clip(shape)
            .background(containerColor)
            .then(
                if (isFocused) Modifier.border(borderWidth, MaterialTheme.colorScheme.onSurface, shape)
                else Modifier
            )
            .onFocusChanged { isFocused = it.isFocused }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter)
                ) {
                    onClick()
                    true
                } else false
            }
            .height(height),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = horizontalPadding),
            fontSize = textSize,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = textColor,
            style = tightStyle,
        )
    }
}

@Composable
private fun HeroStatsCard(
    totalBytes: Long,
    totalSessions: Int,
    totalSeconds: Long,
    scale: Float,
    cardCorner: androidx.compose.ui.unit.Dp,
    cardPad: androidx.compose.ui.unit.Dp,
    heroTitleSize: androidx.compose.ui.unit.TextUnit,
    displaySize: androidx.compose.ui.unit.TextUnit,
    heroValueSize: androidx.compose.ui.unit.TextUnit,
    heroLabelSize: androidx.compose.ui.unit.TextUnit,
    heroIconSize: androidx.compose.ui.unit.Dp,
    heroCircleSize: androidx.compose.ui.unit.Dp,
    heroCircleIconSize: androidx.compose.ui.unit.Dp,
    heroDividerWidth: androidx.compose.ui.unit.Dp,
    heroDividerHeight: androidx.compose.ui.unit.Dp,
    tightStyle: TextStyle,
) {
    val heroContentColor = MaterialTheme.colorScheme.onPrimaryContainer
    val heroLabelColor = heroContentColor.copy(alpha = 0.72f)
    val heroSecondaryLabelColor = heroContentColor.copy(alpha = 0.56f)
    val heroDividerColor = heroContentColor.copy(alpha = 0.16f)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            VpnBlue.copy(alpha = 0.35f),
                            VpnGreen.copy(alpha = 0.18f),
                        ),
                    )
                )
                .padding(cardPad),
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(heroCircleSize)
                            .clip(CircleShape)
                            .background(VpnBlue.copy(alpha = 0.3f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = heroContentColor,
                            modifier = Modifier.size(heroCircleIconSize),
                        )
                    }
                    Spacer(Modifier.width((12 * scale).dp))
                    Column {
                        Text(
                            stringResource(R.string.stats_total_used),
                            fontSize = heroLabelSize,
                            color = heroLabelColor,
                            style = tightStyle,
                        )
                        Text(
                            text = stringResource(R.string.stats_context_authenticated),
                            fontSize = heroLabelSize,
                            color = heroSecondaryLabelColor,
                            style = tightStyle,
                        )
                    }
                }
                Spacer(Modifier.height((12 * scale).dp))
                Text(
                    text = formatBytes(totalBytes),
                    fontSize = displaySize,
                    fontWeight = FontWeight.Bold,
                    color = heroContentColor,
                    style = tightStyle,
                )
                Spacer(Modifier.height((16 * scale).dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HeroMetric(
                        icon = Icons.Default.BarChart,
                        label = stringResource(R.string.stats_metric_sessions),
                        value = totalSessions.toString(),
                        heroIconSize = heroIconSize,
                        heroValueSize = heroValueSize,
                        heroLabelSize = heroLabelSize,
                        tightStyle = tightStyle,
                        contentColor = heroContentColor,
                        labelColor = heroSecondaryLabelColor,
                    )
                    HeroDivider(heroDividerWidth, heroDividerHeight, heroDividerColor)
                    HeroMetric(
                        icon = Icons.Default.Schedule,
                        label = stringResource(R.string.stats_metric_time),
                        value = formatTime(totalSeconds),
                        heroIconSize = heroIconSize,
                        heroValueSize = heroValueSize,
                        heroLabelSize = heroLabelSize,
                        tightStyle = tightStyle,
                        contentColor = heroContentColor,
                        labelColor = heroSecondaryLabelColor,
                    )
                    HeroDivider(heroDividerWidth, heroDividerHeight, heroDividerColor)
                    HeroMetric(
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        label = stringResource(R.string.stats_metric_avg),
                        value = formatBytes(
                            if (totalSessions > 0) totalBytes / totalSessions else 0
                        ),
                        heroIconSize = heroIconSize,
                        heroValueSize = heroValueSize,
                        heroLabelSize = heroLabelSize,
                        tightStyle = tightStyle,
                        contentColor = heroContentColor,
                        labelColor = heroSecondaryLabelColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMetric(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    heroIconSize: androidx.compose.ui.unit.Dp,
    heroValueSize: androidx.compose.ui.unit.TextUnit,
    heroLabelSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
    contentColor: Color,
    labelColor: Color,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = labelColor,
            modifier = Modifier.size(heroIconSize),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = heroValueSize,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            style = tightStyle,
        )
        Text(
            text = label,
            fontSize = heroLabelSize,
            color = labelColor,
            style = tightStyle,
        )
    }
}

@Composable
private fun HeroDivider(
    dividerWidth: androidx.compose.ui.unit.Dp,
    dividerHeight: androidx.compose.ui.unit.Dp,
    color: Color,
) {
    Box(
        modifier = Modifier
            .width(dividerWidth)
            .height(dividerHeight)
            .background(color),
    )
}

@Composable
private fun EnhancedTrafficChart(
    stats: List<TrafficStat>,
    period: StatsPeriod,
    modifier: Modifier = Modifier,
    chartCardCorner: androidx.compose.ui.unit.Dp,
    scale: Float,
    /** The bar picked: the others dim, it is outlined. */
    selectedPeriod: Long? = null,
    /** A bar picked with left/right while the chart has the focus. */
    onPick: (Long) -> Unit = {},
    borderWidth: androidx.compose.ui.unit.Dp = 2.dp,
) {
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    // Color.hashCode() is not an Android ARGB integer.
    val labelColorArgb = labelColor.toArgb()
    val scaleColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    val scaleColorArgb = scaleColor.toArgb()
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    val weekPrefixFormat = stringResource(R.string.stats_week_short)

    val slots = buildSlots(stats, period)
    val maxBytes = slots.maxOfOrNull { it.totalBytes }?.coerceAtLeast(1L) ?: 1L
    val maxIndex = slots.indexOfFirst { it.totalBytes == maxBytes && maxBytes > 0 }

    val animProgress = remember(stats, period) { Animatable(0f) }
    LaunchedEffect(stats, period) {
        animProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        )
    }
    val progress = animProgress.value
    val dim by animateFloatAsState(
        if (selectedPeriod != null) 1f else 0f,
        animationSpec = tween(300, easing = FastOutSlowInEasing),
        label = "stats-bars-dim",
    )
    // Only the bars that have a row can be picked.
    val statPeriods = remember(stats) { stats.map { it.period }.toSet() }
    val pickable = remember(slots, statPeriods) { slots.indices.filter { slots[it].period in statPeriods } }
    var focused by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val yLabelWidthPx = with(density) { (36 * scale).dp.toPx() }
    val chartLabelTextSize = (9 * scale).dp

    Card(
        modifier = modifier
            .onFocusChanged {
                focused = it.isFocused
                // Coming to the chart picks the latest bar if none is picked yet.
                if (it.isFocused && selectedPeriod == null) {
                    pickable.lastOrNull()?.let { i -> onPick(slots[i].period) }
                }
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                val at = pickable.indexOfFirst { slots[it].period == selectedPeriod }
                when (event.key) {
                    Key.DirectionRight -> if (at < pickable.lastIndex) {
                        onPick(slots[pickable[at + 1]].period)
                        true
                    } else {
                        false // past the last bar the focus goes on to the rows
                    }
                    Key.DirectionLeft -> {
                        if (at > 0) onPick(slots[pickable[at - 1]].period)
                        true
                    }
                    else -> false
                }
            }
            .focusable(),
        shape = RoundedCornerShape(chartCardCorner),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        border = if (focused) BorderStroke(borderWidth, MaterialTheme.colorScheme.onSurface) else null,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = (16 * scale).dp,
                        start = (12 * scale).dp,
                        end = (16 * scale).dp,
                        bottom = (28 * scale).dp,
                    ),
            ) {
                if (slots.isEmpty()) return@Canvas

                val chartLeft = yLabelWidthPx
                val chartWidth = size.width - chartLeft
                val chartHeight = size.height
                val usableHeight = chartHeight * 0.88f

                val gridValues = listOf(0f, 0.5f, 1f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                gridValues.forEach { frac ->
                    val y = chartHeight - usableHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(chartLeft, y),
                        end = Offset(size.width, y),
                        strokeWidth = (1 * scale).dp.toPx(),
                        pathEffect = if (frac == 0f) null else dashEffect,
                    )
                    val bytes = (maxBytes * frac).toLong()
                    val labelText = shortBytes(bytes)
                    drawScaleLabel(labelText, chartLeft - (6 * scale).dp.toPx(), y + (4 * scale).dp.toPx(), scaleColorArgb, chartLabelTextSize.toPx())
                }

                val barCount = slots.size
                val totalSpacing = chartWidth * 0.22f
                val spacing = totalSpacing / (barCount + 1)
                val barWidth = (chartWidth - totalSpacing) / barCount
                val corner = CornerRadius((4 * scale).dp.toPx())

                slots.forEachIndexed { index, slot ->
                    val barAlpha = if (selectedPeriod != null && slot.period != selectedPeriod) 1f - 0.6f * dim else 1f
                    val frac = slot.totalBytes.toFloat() / maxBytes
                    val barHeight = frac * usableHeight * progress
                    val x = chartLeft + spacing + index * (barWidth + spacing)

                    if (barHeight > 0.5f) {
                        val isMax = index == maxIndex
                        val topColor = (if (isMax) VpnGreen else VpnBlue).copy(alpha = barAlpha)
                        val bottomColor = if (isMax) {
                            VpnGreen.copy(alpha = 0.2f * barAlpha)
                        } else {
                            VpnBlue.copy(alpha = 0.18f * barAlpha)
                        }
                        val barTop = chartHeight - barHeight

                        drawRoundRect(
                            color = topColor.copy(alpha = 0.12f * barAlpha),
                            topLeft = Offset(x - (2 * scale).dp.toPx(), barTop - (2 * scale).dp.toPx()),
                            size = Size(barWidth + (4 * scale).dp.toPx(), barHeight + (2 * scale).dp.toPx()),
                            cornerRadius = CornerRadius((6 * scale).dp.toPx()),
                        )

                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(topColor, bottomColor),
                                startY = barTop,
                                endY = chartHeight,
                            ),
                            topLeft = Offset(x, barTop),
                            size = Size(barWidth, barHeight),
                            cornerRadius = corner,
                        )

                        if (isMax && progress > 0.95f) {
                            drawRoundRect(
                                color = VpnGreen.copy(alpha = barAlpha),
                                topLeft = Offset(x, barTop),
                                size = Size(barWidth, barHeight),
                                cornerRadius = corner,
                                style = Stroke(width = (1.5 * scale).dp.toPx()),
                            )
                        }
                    }

                    // The picked bar: outlined.
                    if (slot.period == selectedPeriod && progress > 0.95f && barHeight > 0.5f) {
                        drawRoundRect(
                            color = VpnBlue.copy(alpha = dim),
                            topLeft = Offset(x - (1.5 * scale).dp.toPx(), chartHeight - barHeight - (1.5 * scale).dp.toPx()),
                            size = Size(barWidth + (3 * scale).dp.toPx(), barHeight + (1.5 * scale).dp.toPx()),
                            cornerRadius = CornerRadius((5 * scale).dp.toPx()),
                            style = Stroke(width = (2 * scale).dp.toPx()),
                        )
                    }

                    val label = slotLabel(slot, period, index, barCount, weekPrefixFormat)
                    if (label.isNotEmpty()) {
                        drawLabel(
                            label,
                            x + barWidth / 2,
                            chartHeight + (16 * scale).dp.toPx(),
                            labelColorArgb,
                            chartLabelTextSize.toPx(),
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawScaleLabel(text: String, x: Float, y: Float, colorArgb: Int, textSize: Float) {
    val paint = android.graphics.Paint().apply {
        color = colorArgb
        this.textSize = textSize
        textAlign = android.graphics.Paint.Align.RIGHT
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

private fun shortBytes(bytes: Long): String {
    return when {
        bytes <= 0 -> "0"
        bytes < 1024 -> "${bytes}B"
        bytes < 1024 * 1024 -> "${bytes / 1024}K"
        bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)}M"
        else -> "%.1fG".format(bytes / (1024.0 * 1024.0 * 1024.0))
    }
}

private fun DrawScope.drawLabel(text: String, x: Float, y: Float, colorArgb: Int, textSize: Float) {
    val paint = android.graphics.Paint().apply {
        color = colorArgb
        this.textSize = textSize
        textAlign = android.graphics.Paint.Align.CENTER
        isAntiAlias = true
    }
    drawContext.canvas.nativeCanvas.drawText(text, x, y, paint)
}

private fun buildSlots(stats: List<TrafficStat>, period: StatsPeriod): List<TrafficStat> {
    val cal = Calendar.getInstance(TimeZone.getDefault())

    return when (period) {
        StatsPeriod.DAY -> {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val dayStart = cal.timeInMillis / 1000
            val statsMap = stats.associateBy { it.period }
            (0 until 24).map { hour ->
                val slotTime = dayStart + hour * 3600L
                statsMap[slotTime] ?: TrafficStat(slotTime, 0, 0, 0)
            }
        }
        StatsPeriod.WEEK -> {
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            cal.firstDayOfWeek = Calendar.MONDAY
            cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            val weekStart = cal.timeInMillis / 1000
            val statsMap = stats.associateBy { it.period }
            (0 until 7).map { day ->
                val slotTime = weekStart + day * 86400L
                statsMap[slotTime] ?: TrafficStat(slotTime, 0, 0, 0)
            }
        }
        StatsPeriod.MONTH -> {
            if (stats.isEmpty()) {
                emptyList()
            } else {
                stats
            }
        }
    }
}

private fun slotLabel(
    slot: TrafficStat,
    period: StatsPeriod,
    index: Int,
    total: Int,
    weekPrefixFormat: String,
): String {
    return when (period) {
        StatsPeriod.DAY -> {
            // Show every 3rd hour
            // The slot index is the local hour. Deriving it from epoch
            // seconds prints UTC hours in non-UTC time zones.
            if (index % 3 == 0) "${index}:00" else ""
        }
        StatsPeriod.WEEK -> {
            val sdf = SimpleDateFormat("EE", Locale.getDefault())
            sdf.timeZone = TimeZone.getDefault()
            sdf.format(Date(slot.period * 1000)).replaceFirstChar { it.uppercase() }
        }
        StatsPeriod.MONTH -> {
            weekPrefixFormat.format(index + 1)
        }
    }
}

@Composable
private fun EnhancedStatRow(
    stat: TrafficStat,
    period: StatsPeriod,
    maxBytes: Long,
    rowCardCorner: androidx.compose.ui.unit.Dp,
    rowCardPadH: androidx.compose.ui.unit.Dp,
    rowCardPadV: androidx.compose.ui.unit.Dp,
    rowPadV: androidx.compose.ui.unit.Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    bodySize: androidx.compose.ui.unit.TextUnit,
    progressBarHeight: androidx.compose.ui.unit.Dp,
    progressBarCorner: androidx.compose.ui.unit.Dp,
    borderWidth: androidx.compose.ui.unit.Dp,
    tightStyle: TextStyle,
    /** The row of the bar picked on the chart: lit up. */
    highlighted: Boolean = false,
    /** The picked row's outline opacity. */
    outline: Float = 0f,
    /** OK on the row: picked as its bar would be. */
    onClick: () -> Unit = {},
) {
    val fraction = (stat.totalBytes.toFloat() / maxBytes).coerceIn(0f, 1f)
    var focused by remember { mutableStateOf(false) }
    val container by animateColorAsState(
        if (highlighted) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(300),
        label = "stats-row-highlight",
    )
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = rowPadV)
            .onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(rowCardCorner),
        colors = CardDefaults.cardColors(containerColor = container),
        border = when {
            focused -> BorderStroke(borderWidth, MaterialTheme.colorScheme.onSurface)
            outline > 0.01f -> BorderStroke(borderWidth, VpnBlue.copy(alpha = outline))
            else -> null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = rowCardPadH, vertical = rowCardPadV),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatPeriodLabel(stat.period, period),
                        fontSize = titleSize,
                        fontWeight = FontWeight.Medium,
                        style = tightStyle,
                    )
                    Text(
                        text = pluralStringResource(R.plurals.stats_sessions_short, stat.sessions, stat.sessions) +
                            "  •  " + formatTime(stat.totalSeconds),
                        fontSize = bodySize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = tightStyle,
                    )
                }
                Text(
                    text = formatBytes(stat.totalBytes),
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    color = VpnGreen,
                    textAlign = TextAlign.End,
                    style = tightStyle,
                )
            }
            Spacer(Modifier.height(rowCardPadV))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(progressBarHeight)
                    .clip(RoundedCornerShape(progressBarCorner))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            ) {
                if (fraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fraction)
                            .clip(RoundedCornerShape(progressBarCorner))
                            .background(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(VpnBlue, VpnGreen),
                                )
                            ),
                    )
                }
            }
        }
    }
}

private fun formatPeriodLabel(epochSeconds: Long, period: StatsPeriod): String {
    val locale = Locale.getDefault()
    val sdf = when (period) {
        StatsPeriod.DAY -> SimpleDateFormat("HH:00", locale)
        StatsPeriod.WEEK -> SimpleDateFormat("EEEE, dd MMM", locale)
        StatsPeriod.MONTH -> SimpleDateFormat("dd MMM", locale)
    }
    sdf.timeZone = TimeZone.getDefault()
    val label = sdf.format(Date(epochSeconds * 1000))

    return when (period) {
        StatsPeriod.WEEK -> label.replaceFirstChar { it.uppercase() }
        StatsPeriod.MONTH -> {
            val endDate = SimpleDateFormat("dd MMM", locale).apply {
                timeZone = TimeZone.getDefault()
            }.format(Date((epochSeconds + 6 * 86400) * 1000))
            "$label — $endDate"
        }
        else -> label
    }
}

private fun formatBytes(bytes: Long): String {
    val isRu = Locale.getDefault().language == "ru"
    val kb = if (isRu) "КБ" else "KB"
    val mb = if (isRu) "МБ" else "MB"
    val gb = if (isRu) "ГБ" else "GB"
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f %s".format(bytes / 1024.0, kb)
        bytes < 1024 * 1024 * 1024 -> "%.1f %s".format(bytes / (1024.0 * 1024.0), mb)
        else -> "%.2f %s".format(bytes / (1024.0 * 1024.0 * 1024.0), gb)
    }
}

private fun formatTime(seconds: Long): String {
    val isRu = Locale.getDefault().language == "ru"
    val hUnit = if (isRu) "ч" else "h"
    val mUnit = if (isRu) "м" else "m"
    val sUnit = if (isRu) "с" else "s"
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    return when {
        h > 0 -> "${h}${hUnit} ${m}${mUnit}"
        m > 0 -> "${m}${mUnit}"
        else -> "${seconds}${sUnit}"
    }
}

private val GlideEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * Brings row [index] to the middle of the list with an ease in-out glide (as on the
 * phone), never past the list's ends. Rows are the same height, so one out of sight
 * is placed from the visible rows' size.
 */
private suspend fun LazyListState.glideToCenter(index: Int) {
    val info = layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return
    val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2f
    val target = visible.firstOrNull { it.index == index }
    val step = visible.map { it.size }.average().toFloat() + info.mainAxisItemSpacing
    val wanted = if (target != null) {
        target.offset + target.size / 2f - viewportCenter
    } else {
        val first = visible.first()
        first.offset + (index - first.index) * step + first.size / 2f - viewportCenter
    }
    val scrolled = firstVisibleItemIndex * step + firstVisibleItemScrollOffset
    val content = info.totalItemsCount * step - info.mainAxisItemSpacing +
        info.beforeContentPadding + info.afterContentPadding
    val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val delta = wanted.coerceIn(-scrolled, (content - viewport - scrolled).coerceAtLeast(0f))
    if (kotlin.math.abs(delta) < 1f) return
    val duration = (450 + kotlin.math.abs(delta) / 3f).toInt().coerceIn(500, 1000)
    animateScrollBy(delta, tween(durationMillis = duration, easing = GlideEasing))
}
