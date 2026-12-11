package com.tobevpn.tv.presentation.devices

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tv
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.tobevpn.tv.data.remote.dto.LinkedDeviceDto
import com.tobevpn.tv.presentation.rememberTvScreenScale
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.theme.VpnGreen

@Composable
fun DevicesScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
    viewModel: DevicesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentDevice = state.devices.firstOrNull {
        it.matchesDeviceAliases(state.currentDeviceAliases)
    }
    val otherDevices = state.devices.filterNot {
        it.matchesDeviceAliases(state.currentDeviceAliases)
    }
    val otherDeviceIds = otherDevices.map { it.deviceId }
    val backFocusRequester = remember { FocusRequester() }
    val refreshFocusRequester = remember { FocusRequester() }
    val deviceFocusRequesters = remember(otherDeviceIds) {
        otherDeviceIds.associateWith { FocusRequester() }
    }
    var pendingDisconnect by remember { mutableStateOf<PendingDeviceFocus?>(null) }
    var disconnectRefreshObserved by remember { mutableStateOf(false) }

    LaunchedEffect(
        state.isLoading,
        state.busyDeviceId,
        otherDeviceIds,
        pendingDisconnect,
        disconnectRefreshObserved,
    ) {
        val pending = pendingDisconnect ?: return@LaunchedEffect
        if (state.isLoading) {
            disconnectRefreshObserved = true
            return@LaunchedEffect
        }
        if (!disconnectRefreshObserved || state.busyDeviceId != null) {
            return@LaunchedEffect
        }

        val targetRequester = when {
            pending.deviceId in otherDeviceIds -> deviceFocusRequesters[pending.deviceId]
            otherDeviceIds.isNotEmpty() -> {
                val targetIndex = pending.index.coerceAtMost(otherDeviceIds.lastIndex)
                deviceFocusRequesters[otherDeviceIds[targetIndex]]
            }
            else -> refreshFocusRequester
        }
        withFrameNanos { }
        withFrameNanos { }
        runCatching { targetRequester?.requestFocus() }
        pendingDisconnect = null
        disconnectRefreshObserved = false
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)

        val screenPad = (40 * scale).dp
        val cardCorner = (16 * scale).dp
        val cardPad = (20 * scale).dp
        val cardSpacing = (12 * scale).dp
        val gap = (16 * scale).dp
        val smallGap = (6 * scale).dp
        val headlineSize = (26 * scale).sp
        val titleSize = (18 * scale).sp
        val bodySize = (15 * scale).sp
        val metaSize = (13 * scale).sp
        val counterSize = (19 * scale).sp
        val backCorner = (8 * scale).dp
        val borderWidth = (2 * scale).dp
        val headerButtonSize = (44 * scale).dp
        val headerIconSize = (20 * scale).dp
        val deviceIconSize = (28 * scale).dp
        val headerColor = MaterialTheme.colorScheme.onBackground
        val refreshPlaceholderAlpha = if (state.isLoading) {
            deviceRefreshPlaceholderAlpha()
        } else {
            1f
        }
        val scrollState = rememberScrollState()
        val cues = rememberVerticalScrollCueState(
            state = scrollState,
            fadeLength = (38 * scale).dp,
        )

        val tightStyle = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(screenPad)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalFadingEdges(
                        topAlpha = cues.topAlpha,
                        bottomAlpha = cues.bottomAlpha,
                        fadeHeight = (38 * scale).dp,
                    )
                    .verticalScroll(scrollState),
            ) {
            // Header: back, title, refresh
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvHeaderIconButton(
                    onClick = onBack,
                    onLongClick = onLongBack,
                    modifier = Modifier
                        .size(headerButtonSize)
                        .focusRequester(backFocusRequester)
                        .focusProperties {
                            right = refreshFocusRequester
                            down = otherDevices.firstOrNull()
                                ?.let { deviceFocusRequesters[it.deviceId] }
                                ?: refreshFocusRequester
                        },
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
                    stringResource(R.string.devices_title),
                    fontSize = headlineSize,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.weight(1f))
                // Counter N/max, as a pill a little short of refresh
                val devicesCount = state.currentCount ?: state.devices.size
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = (18 * scale).dp, vertical = (9 * scale).dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val counterText = if (state.maxDevices == 0) {
                        devicesCount.toString()
                    } else {
                        "$devicesCount/${state.maxDevices}"
                    }
                    Box(contentAlignment = Alignment.Center) {
                        // Keeps the pill's width while the figure is replaced by a placeholder.
                        Text(
                            text = counterText,
                            fontSize = counterSize,
                            fontWeight = FontWeight.SemiBold,
                            color = VpnGreen,
                            style = tightStyle,
                            modifier = Modifier.alpha(if (state.isLoading) 0f else 1f),
                        )
                        if (state.isLoading) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .padding(vertical = (1 * scale).dp)
                                    .alpha(refreshPlaceholderAlpha)
                                    .clip(RoundedCornerShape((6 * scale).dp))
                                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(smallGap))
                    Text(
                        text = if (state.maxDevices == 0) {
                            stringResource(R.string.devices_count_unlimited)
                        } else {
                            stringResource(R.string.devices_count)
                        },
                        fontSize = counterSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = tightStyle,
                    )
                }
                Spacer(modifier = Modifier.width((32 * scale).dp))
                TvHeaderIconButton(
                    onClick = {
                        if (!state.isLoading) viewModel.refresh()
                    },
                    modifier = Modifier
                        .size(headerButtonSize)
                        .focusRequester(refreshFocusRequester)
                        .focusProperties {
                            left = backFocusRequester
                            down = otherDevices.firstOrNull()
                                ?.let { deviceFocusRequesters[it.deviceId] }
                                ?: backFocusRequester
                        },
                    shape = RoundedCornerShape(backCorner),
                    borderWidth = borderWidth,
                ) {
                    com.tobevpn.tv.presentation.components.SpinningRefreshIcon(
                        spinning = state.isLoading,
                        contentDescription = stringResource(R.string.refresh),
                        tint = headerColor,
                        size = headerIconSize,
                    )
                }
            }

            state.errorMessage?.let { msg ->
                Spacer(modifier = Modifier.height(smallGap))
                Text(
                    text = msg,
                    fontSize = metaSize,
                    color = MaterialTheme.colorScheme.error,
                    style = tightStyle,
                )
            }

            Spacer(modifier = Modifier.height(gap))

            // This device
            if (state.isLoading) {
                SectionTitle(stringResource(R.string.devices_this_device), titleSize, tightStyle)
                Spacer(modifier = Modifier.height(smallGap))
                DeviceLoadingCard(
                    alpha = refreshPlaceholderAlpha,
                    isCurrent = true,
                    scale = scale,
                    cardCorner = cardCorner,
                    cardPad = cardPad,
                    deviceIconSize = deviceIconSize,
                )
                Spacer(modifier = Modifier.height(gap))
            } else if (currentDevice != null) {
                SectionTitle(stringResource(R.string.devices_this_device), titleSize, tightStyle)
                Spacer(modifier = Modifier.height(smallGap))
                DeviceCard(
                    device = currentDevice,
                    isCurrent = true,
                    busy = false,
                    onDisconnect = null,
                    scale = scale,
                    cardCorner = cardCorner,
                    cardPad = cardPad,
                    bodySize = bodySize,
                    metaSize = metaSize,
                    deviceIconSize = deviceIconSize,
                    borderWidth = borderWidth,
                    tightStyle = tightStyle,
                )
                Spacer(modifier = Modifier.height(gap))
            }

            // Other devices
            SectionTitle(stringResource(R.string.devices_other_devices), titleSize, tightStyle)
            Spacer(modifier = Modifier.height(smallGap))
            when {
                state.isLoading -> {
                    val placeholders = otherDevices.size.coerceIn(2, 4).let { it + it % 2 }
                    (0 until placeholders).chunked(2).forEach { _ ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(cardSpacing),
                        ) {
                            repeat(2) {
                                Box(modifier = Modifier.weight(1f)) {
                                    DeviceLoadingCard(
                                        alpha = refreshPlaceholderAlpha,
                                        isCurrent = false,
                                        scale = scale,
                                        cardCorner = cardCorner,
                                        cardPad = cardPad,
                                        deviceIconSize = deviceIconSize,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(cardSpacing))
                    }
                }
                otherDevices.isEmpty() -> {
                    Text(
                        text = stringResource(R.string.devices_empty),
                        fontSize = bodySize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = tightStyle,
                    )
                }
                else -> {
                    val lastIndex = otherDevices.lastIndex
                    fun requesterAt(i: Int) = otherDevices.getOrNull(i)?.let { deviceFocusRequesters[it.deviceId] }
                    otherDevices.withIndex().chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(cardSpacing),
                        ) {
                            rowItems.forEach { (index, device) ->
                                val focusRequester = deviceFocusRequesters.getValue(device.deviceId)
                                val column = index % 2
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    DeviceCard(
                                        device = device,
                                        isCurrent = false,
                                        busy = state.busyDeviceId == device.deviceId ||
                                            (pendingDisconnect?.deviceId == device.deviceId && state.isLoading),
                                        onDisconnect = {
                                            if (!state.isLoading && state.busyDeviceId == null) {
                                                pendingDisconnect = PendingDeviceFocus(device.deviceId, index)
                                                disconnectRefreshObserved = false
                                                viewModel.disconnectDevice(device.deviceId)
                                            }
                                        },
                                        focusRequester = focusRequester,
                                        upFocusRequester = requesterAt(index - 2) ?: refreshFocusRequester,
                                        // The last row may hold one card: from its neighbour above, down goes to it.
                                        downFocusRequester = requesterAt(index + 2)
                                            ?: if (index / 2 < lastIndex / 2) requesterAt(lastIndex) else null,
                                        leftFocusRequester = if (column == 1) requesterAt(index - 1) else null,
                                        rightFocusRequester = if (column == 0) requesterAt(index + 1) else null,
                                        modifier = Modifier.fillMaxHeight(),
                                        scale = scale,
                                        cardCorner = cardCorner,
                                        cardPad = cardPad,
                                        bodySize = bodySize,
                                        metaSize = metaSize,
                                        deviceIconSize = deviceIconSize,
                                        borderWidth = borderWidth,
                                        tightStyle = tightStyle,
                                    )
                                }
                            }
                            if (rowItems.size == 1) Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(cardSpacing))
                    }
                }
            }
            }
            VerticalScrollCues(state = cues, scale = scale)
        }
    }
}

@Composable
private fun deviceRefreshPlaceholderAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "devices-refresh")
    val alpha by transition.animateFloat(
        initialValue = 0.42f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "devices-placeholder-alpha",
    )
    return alpha
}

@Composable
private fun DeviceLoadingCard(
    alpha: Float,
    isCurrent: Boolean,
    scale: Float,
    cardCorner: androidx.compose.ui.unit.Dp,
    cardPad: androidx.compose.ui.unit.Dp,
    deviceIconSize: androidx.compose.ui.unit.Dp,
) {
    val placeholderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPad)
                .alpha(alpha),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(deviceIconSize)
                    .clip(RoundedCornerShape((7 * scale).dp))
                    .background(placeholderColor),
            )
            Spacer(modifier = Modifier.width((14 * scale).dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy((7 * scale).dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.48f)
                        .height((15 * scale).dp)
                        .clip(RoundedCornerShape((6 * scale).dp))
                        .background(placeholderColor),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.34f)
                        .height((13 * scale).dp)
                        .clip(RoundedCornerShape((6 * scale).dp))
                        .background(placeholderColor),
                )
            }
            Spacer(modifier = Modifier.width((12 * scale).dp))
            Box(
                modifier = Modifier
                    .width((if (isCurrent) 74 else 104).times(scale).dp)
                    .height((if (isCurrent) 15 else 45).times(scale).dp)
                    .clip(RoundedCornerShape((10 * scale).dp))
                    .background(placeholderColor),
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String, fontSize: androidx.compose.ui.unit.TextUnit, tightStyle: TextStyle) {
    Text(
        text = text,
        fontSize = fontSize,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = tightStyle,
    )
}

private fun deviceIcon(device: LinkedDeviceDto): ImageVector = when (device.inferredKind()) {
    DeviceKind.Tv -> Icons.Default.Tv
    DeviceKind.Desktop -> Icons.Default.Computer
    else -> Icons.Default.Smartphone
}

private fun LinkedDeviceDto.matchesDeviceAliases(aliases: Set<String>): Boolean {
    if (aliases.isEmpty()) return false
    val normalizedAliases = aliases.mapTo(mutableSetOf()) {
        it.trim().lowercase(java.util.Locale.ROOT)
    }
    return listOf(deviceId, hwid).any { value ->
        value?.trim()?.lowercase(java.util.Locale.ROOT) in normalizedAliases
    }
}

private enum class DeviceKind {
    Phone,
    Desktop,
    Tv,
}

private data class PendingDeviceFocus(
    val deviceId: String,
    val index: Int,
)

private val technicalDesktopNameRegex = Regex("^[a-z0-9][a-z0-9._-]{1,31}$")

private fun LinkedDeviceDto.inferredKind(): DeviceKind {
    val type = deviceType?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    val platform = platform?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    val userAgent = userAgent?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    if (type == "tv" || platform == "android tv" || userAgent.contains("/androidtv/")) {
        return DeviceKind.Tv
    }
    if (
        type == "desktop" ||
        platform == "linux" ||
        platform == "windows" ||
        platform == "macos" ||
        userAgent.contains("/linux/") ||
        userAgent.contains("/windows/") ||
        userAgent.contains("/macos/")
    ) {
        return DeviceKind.Desktop
    }
    return DeviceKind.Phone
}

private fun isTechnicalDesktopName(value: String): Boolean =
    technicalDesktopNameRegex.matches(value) && value == value.lowercase(java.util.Locale.ROOT)

private fun cleanDesktopModel(model: String?, platform: String?): String {
    val trimmed = model?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    val normalized = trimmed.lowercase(java.util.Locale.ROOT)
    val normalizedPlatform = platform?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()
    if (normalized == "desktop" || normalized == "pc" || normalized == normalizedPlatform) return ""
    return trimmed
}

@Composable
private fun deviceTypeLabel(device: LinkedDeviceDto): String = when (device.inferredKind()) {
    DeviceKind.Tv -> stringResource(R.string.devices_type_tv)
    DeviceKind.Desktop -> stringResource(R.string.devices_type_desktop)
    DeviceKind.Phone -> stringResource(R.string.devices_type_phone)
}

@Composable
private fun deviceTitle(device: LinkedDeviceDto): String {
    val kind = device.inferredKind()
    if (kind == DeviceKind.Desktop) {
        val name = device.deviceName?.trim().orEmpty()
        if (name.isNotBlank() && !isTechnicalDesktopName(name)) return name
        val model = cleanDesktopModel(device.deviceModel, device.platform)
        if (model.isNotBlank()) return model
        val platform = device.platform?.trim()?.takeIf { it.isNotBlank() }
        val fallback = stringResource(R.string.devices_type_desktop)
        return if (platform != null) "$fallback $platform" else fallback
    }
    return device.deviceName?.takeIf { it.isNotBlank() }
        ?: device.deviceModel?.takeIf { it.isNotBlank() }
        ?: deviceTypeLabel(device)
}

@Composable
private fun DeviceCard(
    device: LinkedDeviceDto,
    isCurrent: Boolean,
    busy: Boolean,
    onDisconnect: (() -> Unit)?,
    focusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    downFocusRequester: FocusRequester? = null,
    leftFocusRequester: FocusRequester? = null,
    rightFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier,
    scale: Float,
    cardCorner: androidx.compose.ui.unit.Dp,
    cardPad: androidx.compose.ui.unit.Dp,
    bodySize: androidx.compose.ui.unit.TextUnit,
    metaSize: androidx.compose.ui.unit.TextUnit,
    deviceIconSize: androidx.compose.ui.unit.Dp,
    borderWidth: androidx.compose.ui.unit.Dp,
    tightStyle: TextStyle,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(cardPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = deviceIcon(device),
                contentDescription = null,
                modifier = Modifier.size(deviceIconSize),
                tint = if (isCurrent) VpnGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width((14 * scale).dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deviceTitle(device),
                    fontSize = bodySize,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.height((2 * scale).dp))
                val meta = buildString {
                    append(deviceTypeLabel(device))
                    device.platform?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
                }
                Text(
                    text = meta,
                    fontSize = metaSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = tightStyle,
                )
            }
            Spacer(modifier = Modifier.width((12 * scale).dp))
            if (isCurrent) {
                Text(
                    text = stringResource(R.string.devices_current_badge),
                    fontSize = metaSize,
                    fontWeight = FontWeight.SemiBold,
                    color = VpnGreen,
                    style = tightStyle,
                )
            } else if (onDisconnect != null) {
                var focused by remember { mutableStateOf(false) }
                val shape = RoundedCornerShape((10 * scale).dp)
                OutlinedButton(
                    onClick = {
                        if (!busy) onDisconnect()
                    },
                    modifier = Modifier
                        .defaultMinSize(minWidth = 1.dp, minHeight = 1.dp)
                        .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                        .focusProperties {
                            if (upFocusRequester != null) up = upFocusRequester
                            if (downFocusRequester != null) down = downFocusRequester
                            if (leftFocusRequester != null) left = leftFocusRequester
                            if (rightFocusRequester != null) right = rightFocusRequester
                        }
                        .onFocusChanged { focused = it.isFocused },
                    shape = shape,
                    border = if (focused) {
                        BorderStroke(borderWidth, MaterialTheme.colorScheme.onSurface)
                    } else {
                        ButtonDefaults.outlinedButtonBorder(enabled = true)
                    },
                    contentPadding = PaddingValues(horizontal = (16 * scale).dp, vertical = (6 * scale).dp),
                    colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    if (busy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size((16 * scale).dp),
                            strokeWidth = (2 * scale).dp,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(stringResource(R.string.devices_disconnect), fontSize = metaSize)
                    }
                }
            }
        }
    }
}
