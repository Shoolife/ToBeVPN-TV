package com.tobevpn.tv.presentation.servers

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.tobevpn.tv.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobevpn.tv.domain.model.Server
import com.tobevpn.tv.domain.model.ServerProtocol
import com.tobevpn.tv.presentation.countryFlagForUi
import com.tobevpn.tv.presentation.rememberTvScreenScale
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.serverDisplayName
import com.tobevpn.tv.presentation.theme.VpnGreen
import com.tobevpn.tv.presentation.theme.VpnOrange
import com.tobevpn.tv.presentation.theme.VpnRed
import kotlinx.coroutines.launch
import java.util.Locale

private data class ServerListMetrics(
    val cardVerticalPadding: Dp,
    val cardCornerRadius: Dp,
    val rowHorizontalPadding: Dp,
    val compactRowVerticalPadding: Dp,
    val endpointRowTopPadding: Dp,
    val endpointRowBottomPadding: Dp,
    val flagColumnWidth: Dp,
    val flagTextGap: Dp,
    val flagFontSize: TextUnit,
    val statusGap: Dp,
    val pingWidth: Dp,
    val adminPingWidth: Dp,
    val pingChipHeight: Dp,
    val portChipHeight: Dp,
    val columnGap: Dp,
    val subtitleGap: Dp,
)

/** Servers per grid row: a TV screen is wide enough for two cards. */
private const val SERVER_GRID_COLUMNS = 2

private fun serverListMetrics(scale: Float): ServerListMetrics = ServerListMetrics(
    cardVerticalPadding = (7 * scale).dp,
    cardCornerRadius = (18 * scale).dp,
    rowHorizontalPadding = (20 * scale).dp,
    compactRowVerticalPadding = (18 * scale).dp,
    endpointRowTopPadding = (16 * scale).dp,
    endpointRowBottomPadding = (12 * scale).dp,
    flagColumnWidth = (48 * scale).dp,
    flagTextGap = (18 * scale).dp,
    flagFontSize = (38 * scale).sp,
    statusGap = (18 * scale).dp,
    pingWidth = (54 * scale).dp,
    adminPingWidth = (58 * scale).dp,
    pingChipHeight = (38 * scale).dp,
    portChipHeight = (24 * scale).dp,
    columnGap = (14 * scale).dp,
    subtitleGap = (5 * scale).dp,
)

@Composable
fun ServerListScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
    viewModel: ServerListViewModel = hiltViewModel(),
) {
    val servers by viewModel.servers.collectAsStateWithLifecycle()
    val profilePingsMeasured by viewModel.profilePingsMeasured.collectAsStateWithLifecycle()
    val displayedServers = remember(servers, profilePingsMeasured) {
        sortVerifiedServersForDisplay(servers, profilePingsMeasured)
    }
    val serverSelection by viewModel.serverSelection.collectAsStateWithLifecycle()
    val selectedManualServer = if (serverSelection.automatic) {
        null
    } else {
        resolveSelectedServer(
            servers = servers,
            selectedId = serverSelection.selectedId,
            selectedKey = serverSelection.selectedKey,
            allowFallback = false,
        )
    }
    val isAdminProfile by viewModel.isAdminProfile.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val profileProbeProgress by viewModel.profileProbeProgress.collectAsStateWithLifecycle()
    var lastProfileProbeProgress by remember { mutableStateOf<ServerProbeProgress?>(null) }
    LaunchedEffect(profileProbeProgress) {
        profileProbeProgress?.let { lastProfileProbeProgress = it }
    }
    val error by viewModel.error.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    LifecycleResumeEffect(Unit) {
        viewModel.setScreenActive(true)
        onPauseOrDispose { viewModel.setScreenActive(false) }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)
        val metrics = remember(scale) { serverListMetrics(scale) }

        val screenPad = (40 * scale).dp
        val gap = (16 * scale).dp
        val headlineSize = (26 * scale).sp
        val titleSize = (16 * scale).sp
        val bodySize = (14 * scale).sp
        val labelSize = (12 * scale).sp
        val borderWidth = (2 * scale).dp
        val backCorner = (8 * scale).dp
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
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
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
                    stringResource(R.string.server_select),
                    fontSize = headlineSize,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                    modifier = Modifier.weight(1f),
                    style = tightStyle,
                )
                androidx.compose.runtime.CompositionLocalProvider(
                    com.tobevpn.tv.newyear.LocalFrostKey provides "automatic",
                ) {
                    AutomaticServerChip(
                        selected = serverSelection.automatic,
                        enabled = displayedServers.any { it.isSelectable },
                        onClick = {
                            scope.launch {
                                if (viewModel.selectAutomaticServer()) {
                                    onBack()
                                }
                            }
                        },
                        height = headerButtonSize,
                        iconSize = headerIconSize,
                        titleSize = titleSize,
                        borderWidth = borderWidth,
                        scale = scale,
                        tightStyle = tightStyle,
                    )
                }
                Spacer(modifier = Modifier.width((44 * scale).dp))
                TvHeaderIconButton(
                    onClick = { viewModel.refreshServers() },
                    modifier = Modifier.size(headerButtonSize),
                    shape = RoundedCornerShape(backCorner),
                    borderWidth = borderWidth,
                ) {
                    com.tobevpn.tv.presentation.components.SpinningRefreshIcon(
                        spinning = isLoading,
                        contentDescription = stringResource(R.string.refresh),
                        tint = headerColor,
                        size = headerIconSize,
                    )
                }
            }

            Spacer(modifier = Modifier.padding(top = gap))

            AnimatedVisibility(
                visible = profileProbeProgress != null,
                enter = fadeIn(
                    animationSpec = tween(
                        durationMillis = 280,
                        delayMillis = 40,
                        easing = FastOutSlowInEasing,
                    ),
                ) + expandVertically(
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = FastOutSlowInEasing,
                    ),
                    expandFrom = Alignment.Top,
                ) + scaleIn(
                    animationSpec = tween(
                        durationMillis = 360,
                        easing = FastOutSlowInEasing,
                    ),
                    initialScale = 0.96f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                ),
                exit = fadeOut(
                    animationSpec = tween(
                        durationMillis = 240,
                        easing = FastOutSlowInEasing,
                    ),
                ) + shrinkVertically(
                    animationSpec = tween(
                        durationMillis = 340,
                        easing = FastOutSlowInEasing,
                    ),
                    shrinkTowards = Alignment.Top,
                ) + scaleOut(
                    animationSpec = tween(
                        durationMillis = 300,
                        easing = FastOutSlowInEasing,
                    ),
                    targetScale = 0.97f,
                    transformOrigin = TransformOrigin(0.5f, 0f),
                ),
            ) {
                (profileProbeProgress ?: lastProfileProbeProgress)?.let { progress ->
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.tobevpn.tv.newyear.LocalFrostKey provides "probe",
                    ) {
                        ServerProbeProgressBar(
                            progress = progress,
                            metrics = metrics,
                            scale = scale,
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    isLoading && displayedServers.isEmpty() -> {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = com.tobevpn.tv.presentation.theme.VpnGreen,
                        )
                    }
                    error != null && displayedServers.isEmpty() -> {
                        Text(
                            text = error ?: stringResource(R.string.servers_load_error),
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.error,
                            fontSize = bodySize,
                            style = tightStyle,
                        )
                    }
                    displayedServers.isEmpty() -> {
                        Text(
                            text = stringResource(R.string.servers_empty),
                            modifier = Modifier.align(Alignment.Center),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = bodySize,
                            style = tightStyle,
                        )
                    }
                    else -> {
                        val offlineText = stringResource(R.string.server_offline)
                        val unavailableText = stringResource(R.string.server_unavailable)
                        val density = LocalDensity.current
                        val textMeasurer = rememberTextMeasurer()
                        val titleMeasureStyle = tightStyle.copy(
                            fontSize = titleSize,
                            fontWeight = FontWeight.Medium,
                        )
                        val labelMeasureStyle = tightStyle.copy(fontSize = labelSize)

                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val pingBlockWidthPx = with(density) {
                                (if (isAdminProfile) metrics.adminPingWidth else metrics.pingWidth)
                                    .roundToPx()
                            }
                            val trailingWidthPx = displayedServers.maxOf { server ->
                                when {
                                    !server.isSelectable -> textMeasurer.measure(
                                        text = AnnotatedString(offlineText),
                                        style = labelMeasureStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                    ).size.width
                                    server.ping < 0 -> textMeasurer.measure(
                                        text = AnnotatedString(unavailableText),
                                        style = labelMeasureStyle,
                                        maxLines = 1,
                                        softWrap = false,
                                    ).size.width
                                    else -> pingBlockWidthPx
                                }
                            }
                            val trailingWidth = with(density) { trailingWidthPx.toDp() }
                            // Each card gets one column of the grid.
                            val cardWidth = (maxWidth - metrics.columnGap * (SERVER_GRID_COLUMNS - 1)) /
                                SERVER_GRID_COLUMNS
                            val nameWidthPx = with(density) {
                                (
                                    cardWidth -
                                        metrics.rowHorizontalPadding * 2 -
                                        metrics.flagColumnWidth -
                                        metrics.flagTextGap -
                                        metrics.statusGap -
                                        trailingWidth
                                    ).coerceAtLeast(1.dp).roundToPx()
                            }
                            val names = displayedServers.map { serverDisplayName(it.name, it.country) }
                            val serverNameFontSize = remember(
                                names,
                                nameWidthPx,
                                titleSize,
                                titleMeasureStyle,
                                density.fontScale,
                            ) {
                                var candidate = titleSize.value
                                val minCandidate = (13f * scale).coerceAtLeast(11f)
                                while (candidate > minCandidate) {
                                    val widestNamePx = names.maxOf { name ->
                                        textMeasurer.measure(
                                            text = AnnotatedString(name),
                                            style = titleMeasureStyle.copy(fontSize = candidate.sp),
                                            maxLines = 1,
                                            softWrap = false,
                                        ).size.width
                                    }
                                    if (widestNamePx <= nameWidthPx) break
                                    candidate -= 0.5f
                                }
                                candidate.coerceAtLeast(minCandidate).sp
                            }

                            val listState = rememberLazyListState()
                            val cues = rememberVerticalScrollCueState(
                                state = listState,
                                fadeLength = (38 * scale).dp,
                            )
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
                                // Row by row in ping order: the best server is top left,
                                // the next one to its right.
                                items(
                                    items = displayedServers.chunked(SERVER_GRID_COLUMNS),
                                    key = { row -> row.joinToString("|") { serverListItemKey(it) } },
                                ) { row ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min),
                                        horizontalArrangement = Arrangement.spacedBy(metrics.columnGap),
                                    ) {
                                        row.forEach { server ->
                                            val selectable = server.isSelectable
                                            androidx.compose.runtime.CompositionLocalProvider(
                                                com.tobevpn.tv.newyear.LocalFrostKey provides "server:" + server.name,
                                            ) {
                                                ServerItem(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .fillMaxHeight(),
                                                    server = server,
                                                    selected = selectable && server.id == selectedManualServer?.id,
                                                    enabled = selectable,
                                                    onClick = {
                                                        scope.launch {
                                                            if (viewModel.selectServer(server)) {
                                                                onBack()
                                                            }
                                                        }
                                                    },
                                                    showEndpoint = isAdminProfile,
                                                    serverNameFontSize = serverNameFontSize,
                                                    metrics = metrics,
                                                    titleSize = titleSize,
                                                    bodySize = bodySize,
                                                    labelSize = labelSize,
                                                    borderWidth = borderWidth,
                                                    tightStyle = tightStyle,
                                                )
                                            }
                                        }
                                        // An odd last server keeps its column width.
                                        repeat(SERVER_GRID_COLUMNS - row.size) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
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
private fun ServerProbeProgressBar(
    progress: ServerProbeProgress,
    metrics: ServerListMetrics,
    scale: Float,
) {
    val fraction = if (progress.total > 0) {
        progress.completed.toFloat() / progress.total.toFloat()
    } else {
        0f
    }.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "serverProbeProgress",
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = metrics.cardVerticalPadding),
        shape = RoundedCornerShape(metrics.cardCornerRadius),
        // Same surface as the server cards below it.
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = (16 * scale).dp, vertical = (12 * scale).dp),
        ) {
            Text(
                text = stringResource(
                    R.string.server_probe_progress,
                    progress.completed,
                    progress.total,
                ),
                modifier = Modifier.fillMaxWidth(),
                fontSize = (14 * scale).sp,
                fontWeight = FontWeight.Medium,
                color = if (isSystemInDarkTheme()) MaterialTheme.colorScheme.onSurface else Color.Black,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height((8 * scale).dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((7 * scale).dp)
                    .clip(RoundedCornerShape((99 * scale).dp)),
            ) {
                LinearProgressIndicator(
                    progress = { animatedFraction },
                    modifier = Modifier.fillMaxSize(),
                    color = VpnGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size((4 * scale).dp)
                        .background(VpnGreen, CircleShape),
                )
            }
        }
    }
}

/**
 * Automatic selection, kept in the header next to refresh so the grid holds
 * only servers. Green when it is the current choice, like a selected card.
 */
@Composable
private fun AutomaticServerChip(
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    height: Dp,
    iconSize: Dp,
    titleSize: TextUnit,
    borderWidth: Dp,
    scale: Float,
    tightStyle: TextStyle,
) {
    val isDark = isDarkAppTheme()
    var focused by remember { mutableStateOf(false) }
    val selectedContainerColor = if (isDark) {
        VpnGreen.copy(alpha = 0.14f)
    } else {
        Color(0xFFE7F5EA)
    }
    val selectedBorderColor = if (isDark) {
        VpnGreen.copy(alpha = 0.72f)
    } else {
        VpnGreen.copy(alpha = 0.58f)
    }

    Card(
        modifier = Modifier
            .height(height)
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled = enabled)
            .onKeyEvent { event ->
                if (enabled &&
                    event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter)
                ) {
                    onClick()
                    true
                } else false
            },
        shape = RoundedCornerShape(percent = 50),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                selectedContainerColor
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = serverCardBorder(
            selected = selected,
            focused = focused,
            selectedBorderColor = selectedBorderColor,
            focusBorderWidth = borderWidth,
            showIdleBorder = !isDark,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = (14 * scale).dp, end = (20 * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Bolt,
                contentDescription = null,
                tint = VpnGreen,
                modifier = Modifier.size(iconSize),
            )
            Spacer(modifier = Modifier.width((8 * scale).dp))
            Text(
                text = stringResource(R.string.server_auto_select),
                fontSize = titleSize,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                style = tightStyle,
            )
        }
    }
}

@Composable
private fun ServerItem(
    server: Server,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    showEndpoint: Boolean,
    serverNameFontSize: TextUnit,
    metrics: ServerListMetrics,
    titleSize: TextUnit,
    bodySize: TextUnit,
    labelSize: TextUnit,
    borderWidth: Dp,
    tightStyle: TextStyle,
    modifier: Modifier = Modifier,
) {
    val isDark = isDarkAppTheme()
    var focused by remember { mutableStateOf(false) }
    val selectedContainerColor = if (isDark) {
        VpnGreen.copy(alpha = 0.14f)
    } else {
        Color(0xFFE7F5EA)
    }
    val selectedBorderColor = if (isDark) {
        VpnGreen.copy(alpha = 0.72f)
    } else {
        VpnGreen.copy(alpha = 0.58f)
    }
    val dividerColor = if (isDark) {
        Color.White.copy(alpha = 0.16f)
    } else {
        Color(0xFF1A1C1E).copy(alpha = 0.18f)
    }
    // Line under the name, as on the phone: the protocol for users, the
    // full formula for admins (the "Technical" view); "unavailable" always
    // wins.
    val subtitleText = when {
        !server.isSelectable -> stringResource(R.string.server_unavailable)
        showEndpoint -> listOf(server.protocol.displayName, protocolFormula(server))
            .filter(String::isNotEmpty)
            .joinToString(" · ")
        else -> server.protocol.displayName
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = metrics.cardVerticalPadding)
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled = enabled)
            .onKeyEvent { event ->
                if (enabled &&
                    event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter)
                ) {
                    onClick()
                    true
                } else false
            },
        shape = RoundedCornerShape(metrics.cardCornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                selectedContainerColor
            } else {
                MaterialTheme.colorScheme.primaryContainer
            },
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = serverCardBorder(
            selected = selected,
            focused = focused,
            selectedBorderColor = selectedBorderColor,
            focusBorderWidth = borderWidth,
            showIdleBorder = !isDark,
        ),
    ) {
        // A taller neighbour in the row stretches the card; keep the content
        // centred in it.
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = metrics.rowHorizontalPadding,
                        top = if (showEndpoint) {
                            metrics.endpointRowTopPadding
                        } else {
                            metrics.compactRowVerticalPadding
                        },
                        end = metrics.rowHorizontalPadding,
                        bottom = if (showEndpoint) {
                            metrics.endpointRowBottomPadding
                        } else {
                            metrics.compactRowVerticalPadding
                        },
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = countryFlagForUi(server.country, server.name),
                    modifier = Modifier.width(metrics.flagColumnWidth),
                    fontSize = metrics.flagFontSize,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.width(metrics.flagTextGap))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = serverDisplayName(server.name, server.country),
                        fontSize = serverNameFontSize,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = tightStyle,
                    )
                    Spacer(modifier = Modifier.height(metrics.subtitleGap))
                    Text(
                        text = subtitleText,
                        fontSize = bodySize,
                        color = if (!server.isSelectable) {
                            VpnRed
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        style = tightStyle,
                    )
                }

                Spacer(modifier = Modifier.width(metrics.statusGap))
                ServerStatusBlock(
                    server = server,
                    width = if (showEndpoint) metrics.adminPingWidth else metrics.pingWidth,
                    titleSize = titleSize,
                    labelSize = labelSize,
                    tightStyle = tightStyle,
                )
            }

            if (showEndpoint) {
                HorizontalDivider(
                    modifier = Modifier.fillMaxWidth(),
                    thickness = 1.dp,
                    color = dividerColor,
                )
                ServerEndpointRow(
                    server = server,
                    metrics = metrics,
                    labelSize = labelSize,
                    tightStyle = tightStyle,
                )
            }
        }
    }
}

@Composable
private fun ServerEndpointRow(
    server: Server,
    metrics: ServerListMetrics,
    labelSize: TextUnit,
    tightStyle: TextStyle,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = metrics.rowHorizontalPadding,
                top = 8.dp,
                end = metrics.rowHorizontalPadding,
                bottom = 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ServerEndpointMarker(
            modifier = Modifier.width(metrics.flagColumnWidth),
            metrics = metrics,
        )
        Spacer(modifier = Modifier.width(metrics.flagTextGap))
        Text(
            text = server.address,
            modifier = Modifier.weight(1f),
            fontSize = labelSize,
            fontFamily = FontFamily.Monospace,
            letterSpacing = 0.1.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            style = tightStyle,
        )
        Spacer(modifier = Modifier.width(10.dp))
        EndpointValueChip(
            text = server.port.toString(),
            width = metrics.adminPingWidth,
            height = metrics.portChipHeight,
            labelSize = labelSize,
            tightStyle = tightStyle,
        )
    }
}

@Composable
private fun ServerEndpointMarker(
    modifier: Modifier = Modifier,
    metrics: ServerListMetrics,
) {
    val isDark = isDarkAppTheme()
    val markerColor = if (isDark) {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    } else {
        Color(0xFF1A1C1E).copy(alpha = 0.38f)
    }

    Box(
        modifier = modifier.height(metrics.portChipHeight),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val strokeWidth = 1.6.dp.toPx()
            val corner = 2.dp.toPx()
            val left = 1.2.dp.toPx()
            val rectWidth = size.width - left * 2
            val rectHeight = 5.dp.toPx()
            val top = 2.4.dp.toPx()
            val bottom = size.height - top - rectHeight
            val dotX = left + 3.6.dp.toPx()
            val dotRadius = 1.1.dp.toPx()

            drawRoundRect(
                color = markerColor,
                topLeft = Offset(left, top),
                size = Size(rectWidth, rectHeight),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokeWidth),
            )
            drawRoundRect(
                color = markerColor,
                topLeft = Offset(left, bottom),
                size = Size(rectWidth, rectHeight),
                cornerRadius = CornerRadius(corner, corner),
                style = Stroke(width = strokeWidth),
            )
            drawCircle(
                color = markerColor,
                radius = dotRadius,
                center = Offset(dotX, top + rectHeight / 2f),
            )
            drawCircle(
                color = markerColor,
                radius = dotRadius,
                center = Offset(dotX, bottom + rectHeight / 2f),
            )
        }
    }
}

@Composable
private fun ServerStatusBlock(
    server: Server,
    width: Dp,
    titleSize: TextUnit,
    labelSize: TextUnit,
    tightStyle: TextStyle,
) {
    when {
        !server.isSelectable -> {
            Text(
                text = stringResource(R.string.server_offline),
                fontSize = labelSize,
                color = VpnRed,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = tightStyle,
            )
        }
        server.ping < 0 -> {
            Text(
                text = stringResource(R.string.server_unavailable),
                fontSize = labelSize,
                fontWeight = FontWeight.SemiBold,
                color = VpnRed,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                style = tightStyle,
            )
        }
        server.ping > 0 -> {
            PingChip(
                ping = server.ping,
                width = width,
                titleSize = titleSize,
                labelSize = labelSize,
                tightStyle = tightStyle,
            )
        }
        else -> {
            LoadingPingChip(width = width)
        }
    }
}

@Composable
private fun LoadingPingChip(width: Dp) {
    EndpointChipContainer(
        modifier = Modifier
            .width(width)
            .height(38.dp),
        shape = RoundedCornerShape(10.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PingChip(
    ping: Long,
    width: Dp,
    titleSize: TextUnit,
    labelSize: TextUnit,
    tightStyle: TextStyle,
) {
    EndpointChipContainer(
        modifier = Modifier.width(width),
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(
            text = "$ping",
            fontSize = titleSize,
            fontWeight = FontWeight.Bold,
            color = pingColor(ping),
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
        Text(
            text = stringResource(R.string.speed_unit_ms),
            fontSize = labelSize,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
    }
}

@Composable
private fun EndpointValueChip(
    text: String,
    width: Dp,
    height: Dp,
    labelSize: TextUnit,
    tightStyle: TextStyle,
) {
    EndpointChipContainer(
        modifier = Modifier
            .width(width)
            .height(height),
        shape = RoundedCornerShape(99.dp),
    ) {
        Text(
            text = text,
            fontSize = labelSize,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
    }
}

@Composable
private fun EndpointChipContainer(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape,
    content: @Composable () -> Unit,
) {
    val isDark = isDarkAppTheme()
    val borderColor = if (isDark) {
        Color.White.copy(alpha = 0.11f)
    } else {
        Color(0xFF1A1C1E).copy(alpha = 0.11f)
    }
    val backgroundColor = if (isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.White.copy(alpha = 0.82f)
    }

    Column(
        modifier = modifier
            .border(1.dp, borderColor, shape)
            .background(backgroundColor, shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = { content() },
    )
}

@Composable
private fun serverCardBorder(
    selected: Boolean,
    focused: Boolean,
    selectedBorderColor: Color,
    focusBorderWidth: Dp,
    showIdleBorder: Boolean,
): BorderStroke? = when {
    focused -> BorderStroke(focusBorderWidth, MaterialTheme.colorScheme.primary)
    selected -> BorderStroke(1.dp, selectedBorderColor)
    showIdleBorder -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    else -> null
}

@Composable
private fun isDarkAppTheme(): Boolean =
    MaterialTheme.colorScheme.background.luminance() < 0.5f

// "REALITY · XHTTP · Vision" for VLESS, "QUIC · Salamander · ECH" for
// Hysteria2: the parts an admin checks first when a server misbehaves; same
// formula as the phone.
private fun protocolFormula(server: Server): String = when (server.protocol) {
    ServerProtocol.HYSTERIA2 -> listOfNotNull(
        "QUIC",
        "Salamander".takeIf { server.obfsPassword.isNotBlank() },
        "ECH".takeIf { server.echConfigList.isNotBlank() },
        "Port hopping".takeIf { server.portHopping.isNotBlank() },
    )
    ServerProtocol.VLESS -> listOfNotNull(
        server.security.takeIf { it.isNotBlank() && it != "none" }?.uppercase(Locale.ROOT),
        server.network.takeIf { it.isNotBlank() }?.let(::transportLabel),
        "Vision".takeIf { server.flow.contains("vision", ignoreCase = true) },
    )
}.joinToString(" · ")

private fun transportLabel(network: String): String = when (network.lowercase(Locale.ROOT)) {
    "tcp" -> "RAW"
    "ws" -> "WS"
    "grpc" -> "gRPC"
    "xhttp" -> "XHTTP"
    "httpupgrade" -> "HTTPUpgrade"
    else -> network.uppercase(Locale.ROOT)
}

private fun pingColor(ping: Long) = when {
    ping < 100 -> VpnGreen
    ping < 200 -> VpnOrange
    else -> VpnRed
}
