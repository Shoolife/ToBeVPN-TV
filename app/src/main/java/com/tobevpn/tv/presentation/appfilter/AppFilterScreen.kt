package com.tobevpn.tv.presentation.appfilter

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobevpn.tv.R
import com.tobevpn.tv.data.InstalledAppItem
import com.tobevpn.tv.domain.model.AppFilterMode
import com.tobevpn.tv.presentation.rememberTvScreenScale
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.theme.VpnGreen
import com.tobevpn.tv.presentation.theme.VpnOrange
import com.tobevpn.tv.presentation.theme.VpnRed
import kotlinx.coroutines.launch

@Composable
fun AppFilterScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
    viewModel: AppFilterViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reconnectBanner by viewModel.reconnectBanner.collectAsStateWithLifecycle()
    val focusScope = rememberCoroutineScope()
    val offModeFocusRequester = remember { FocusRequester() }
    val whitelistModeFocusRequester = remember { FocusRequester() }
    val blacklistModeFocusRequester = remember { FocusRequester() }
    val showSystemFocusRequester = remember { FocusRequester() }
    val selectAllFocusRequester = remember { FocusRequester() }
    val clearAllFocusRequester = remember { FocusRequester() }

    fun runKeepingFocus(focusRequester: FocusRequester, action: () -> Unit) {
        action()
        focusScope.launch {
            withFrameNanos { }
            withFrameNanos { }
            runCatching { focusRequester.requestFocus() }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)
        val screenPad = (40 * scale).dp
        val cardPad = (22 * scale).dp
        val gap = (16 * scale).dp
        val smallGap = (8 * scale).dp
        val corner = (16 * scale).dp
        val headlineSize = (26 * scale).sp
        val titleSize = (18 * scale).sp
        val bodySize = (15 * scale).sp
        val secondarySize = (13 * scale).sp
        val borderWidth = (2 * scale).dp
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
                    shape = RoundedCornerShape((8 * scale).dp),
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
                    text = stringResource(R.string.app_filter_title),
                    fontSize = headlineSize,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.weight(1f))
                // The modes beside the title, on the right
                ModeButton(
                    label = stringResource(R.string.app_filter_mode_off),
                    selected = state.mode == AppFilterMode.OFF,
                    onClick = {
                        runKeepingFocus(offModeFocusRequester) {
                            viewModel.setMode(AppFilterMode.OFF)
                        }
                    },
                    focusRequester = offModeFocusRequester,
                    bodySize = bodySize,
                    scale = scale,
                )
                Spacer(modifier = Modifier.width((12 * scale).dp))
                ModeButton(
                    label = stringResource(R.string.app_filter_mode_whitelist),
                    selected = state.mode == AppFilterMode.WHITELIST,
                    onClick = {
                        runKeepingFocus(whitelistModeFocusRequester) {
                            viewModel.setMode(AppFilterMode.WHITELIST)
                        }
                    },
                    focusRequester = whitelistModeFocusRequester,
                    bodySize = bodySize,
                    scale = scale,
                )
                Spacer(modifier = Modifier.width((12 * scale).dp))
                ModeButton(
                    label = stringResource(R.string.app_filter_mode_blacklist),
                    selected = state.mode == AppFilterMode.BLACKLIST,
                    onClick = {
                        runKeepingFocus(blacklistModeFocusRequester) {
                            viewModel.setMode(AppFilterMode.BLACKLIST)
                        }
                    },
                    focusRequester = blacklistModeFocusRequester,
                    bodySize = bodySize,
                    scale = scale,
                )
            }

            Spacer(modifier = Modifier.height((20 * scale).dp))

            if (reconnectBanner) {
                Text(
                    text = stringResource(R.string.app_filter_reconnect_hint),
                    fontSize = bodySize,
                    color = VpnOrange,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.height(smallGap))
            }

            Card(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(corner),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Column(modifier = Modifier.padding(cardPad)) {
                    Text(
                        text = modeSummary(state),
                        fontSize = titleSize,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = tightStyle,
                    )
                    Spacer(modifier = Modifier.height(smallGap))
                    if (state.mode == AppFilterMode.OFF) {
                        Text(
                            text = stringResource(R.string.app_filter_off_explainer),
                            fontSize = bodySize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = tightStyle,
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(
                                    R.string.app_filter_selected_count,
                                    state.selected.size,
                                    state.visibleApps.size,
                                ),
                                fontSize = bodySize,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                                style = tightStyle,
                            )
                            SmallActionButton(
                                label = stringResource(R.string.app_filter_show_system),
                                selected = state.showSystem,
                                onClick = {
                                    runKeepingFocus(showSystemFocusRequester) {
                                        viewModel.toggleShowSystem()
                                    }
                                },
                                focusRequester = showSystemFocusRequester,
                                bodySize = secondarySize,
                                scale = scale,
                            )
                            Spacer(modifier = Modifier.width((10 * scale).dp))
                            SmallActionButton(
                                label = stringResource(R.string.app_filter_select_all),
                                selected = false,
                                onClick = {
                                    runKeepingFocus(selectAllFocusRequester) {
                                        viewModel.selectAllVisible()
                                    }
                                },
                                focusRequester = selectAllFocusRequester,
                                bodySize = secondarySize,
                                scale = scale,
                            )
                            Spacer(modifier = Modifier.width((10 * scale).dp))
                            SmallActionButton(
                                label = stringResource(R.string.app_filter_clear_all),
                                selected = false,
                                onClick = {
                                    runKeepingFocus(clearAllFocusRequester) {
                                        viewModel.clearAll()
                                    }
                                },
                                focusRequester = clearAllFocusRequester,
                                bodySize = secondarySize,
                                scale = scale,
                            )
                        }
                        if (state.mode == AppFilterMode.WHITELIST && state.selected.isEmpty()) {
                            Spacer(modifier = Modifier.height(smallGap))
                            Text(
                                text = stringResource(R.string.app_filter_empty_warning),
                                fontSize = bodySize,
                                color = VpnRed,
                                style = tightStyle,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(gap))

                    when {
                        state.loading -> {
                            Text(
                                text = stringResource(R.string.app_filter_loading),
                                fontSize = bodySize,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = tightStyle,
                            )
                        }
                        state.mode == AppFilterMode.OFF -> Unit
                        else -> {
                            val listState = rememberLazyListState()
                            val cues = rememberVerticalScrollCueState(
                                state = listState,
                                fadeLength = (38 * scale).dp,
                            )
                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalFadingEdges(
                                            topAlpha = cues.topAlpha,
                                            bottomAlpha = cues.bottomAlpha,
                                            fadeHeight = (38 * scale).dp,
                                        ),
                                    contentPadding = PaddingValues(bottom = (8 * scale).dp),
                                ) {
                                    items(state.visibleApps, key = { it.packageName }) { app ->
                                        val focusRequester = remember(app.packageName) {
                                            FocusRequester()
                                        }
                                        AppRow(
                                            app = app,
                                            selected = app.packageName in state.selected,
                                            mode = state.mode,
                                            provider = viewModel.installedAppsProvider,
                                            onToggle = {
                                                runKeepingFocus(focusRequester) {
                                                    viewModel.toggle(app.packageName)
                                                }
                                            },
                                            focusRequester = focusRequester,
                                            scale = scale,
                                            titleSize = bodySize,
                                            secondarySize = secondarySize,
                                            tightStyle = tightStyle,
                                        )
                                        Spacer(modifier = Modifier.height((8 * scale).dp))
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
}

@Composable
private fun modeSummary(state: AppFilterUiState): String =
    when (state.mode) {
        AppFilterMode.OFF -> stringResource(R.string.app_filter_subtitle_off)
        AppFilterMode.WHITELIST -> stringResource(R.string.app_filter_subtitle_whitelist, state.selected.size)
        AppFilterMode.BLACKLIST -> stringResource(R.string.app_filter_subtitle_blacklist, state.selected.size)
    }

@Composable
private fun ModeButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    bodySize: androidx.compose.ui.unit.TextUnit,
    scale: Float,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape((10 * scale).dp)
    val modifier = Modifier
        .defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
        .focusRequester(focusRequester)
        .onFocusChanged { focused = it.isFocused }
    val padding = PaddingValues(horizontal = (18 * scale).dp, vertical = (7 * scale).dp)
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified,
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            contentPadding = padding,
            border = when {
                focused -> BorderStroke(
                    (2 * scale).dp,
                    MaterialTheme.colorScheme.onSurface,
                )
                selected -> null
                else -> ButtonDefaults.outlinedButtonBorder(enabled = true)
            },
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (selected) VpnGreen else Color.Transparent,
                contentColor = if (selected) Color.Black else MaterialTheme.colorScheme.onBackground,
            ),
        ) {
            Text(label, fontSize = bodySize)
        }
    }
}

@Composable
private fun SmallActionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    focusRequester: FocusRequester,
    bodySize: androidx.compose.ui.unit.TextUnit,
    scale: Float,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape((9 * scale).dp)
    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides androidx.compose.ui.unit.Dp.Unspecified,
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = Modifier
                .defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
                .focusRequester(focusRequester)
                .onFocusChanged { focused = it.isFocused },
            shape = shape,
            border = if (focused) {
                BorderStroke((2 * scale).dp, MaterialTheme.colorScheme.onSurface)
            } else {
                ButtonDefaults.outlinedButtonBorder(enabled = true)
            },
            contentPadding = PaddingValues(horizontal = (14 * scale).dp, vertical = (6 * scale).dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = if (selected) VpnGreen else MaterialTheme.colorScheme.onBackground,
            ),
        ) {
            Text(label, fontSize = bodySize, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AppRow(
    app: InstalledAppItem,
    selected: Boolean,
    mode: AppFilterMode,
    provider: com.tobevpn.tv.data.InstalledAppsProvider,
    onToggle: () -> Unit,
    focusRequester: FocusRequester,
    scale: Float,
    titleSize: androidx.compose.ui.unit.TextUnit,
    secondarySize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape((12 * scale).dp)
    val badgeText = if (mode == AppFilterMode.WHITELIST) {
        stringResource(R.string.app_filter_badge_vpn)
    } else {
        stringResource(R.string.app_filter_badge_bypass)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (focused) (2 * scale).dp else 0.dp,
                color = if (focused) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                shape = shape,
            )
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onToggle)
            .padding(horizontal = (14 * scale).dp, vertical = (10 * scale).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(
            packageName = app.packageName,
            label = app.label,
            provider = provider,
            size = (42 * scale).dp,
        )
        Spacer(modifier = Modifier.width((14 * scale).dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.label,
                fontSize = titleSize,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = tightStyle,
            )
            Spacer(modifier = Modifier.height((4 * scale).dp))
            Text(
                text = app.packageName,
                fontSize = secondarySize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = tightStyle,
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width((12 * scale).dp))
            Text(
                text = badgeText,
                fontSize = secondarySize,
                fontWeight = FontWeight.SemiBold,
                color = VpnGreen,
                maxLines = 1,
                style = tightStyle,
            )
        }
    }
}
