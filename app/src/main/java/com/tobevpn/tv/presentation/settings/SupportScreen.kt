package com.tobevpn.tv.presentation.settings

import com.tobevpn.tv.billing.LocalExternalPurchasesAllowed
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.SupportAgent
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tobevpn.tv.R
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.TvQrDialog
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.rememberTvScreenScale
import kotlinx.coroutines.launch

private data class TvFaq(val question: Int, val answer: Int)

private val tvFaqs = listOf(
    TvFaq(R.string.faq_q_connect, R.string.faq_a_connect),
    TvFaq(R.string.faq_q_connecting_check, R.string.faq_a_connecting_check),
    TvFaq(R.string.faq_q_slow, R.string.faq_a_slow),
    TvFaq(R.string.faq_q_server, R.string.faq_a_server),
    TvFaq(R.string.faq_q_stats, R.string.faq_a_stats),
    TvFaq(R.string.faq_q_pay, R.string.faq_a_pay),
    TvFaq(R.string.faq_q_activate, R.string.faq_a_activate),
    TvFaq(R.string.faq_q_discount, R.string.faq_a_discount),
    TvFaq(R.string.faq_q_devices, R.string.faq_a_devices),
    TvFaq(R.string.faq_q_app_filter, R.string.faq_a_app_filter),
    TvFaq(R.string.faq_q_referrals, R.string.faq_a_referrals),
    TvFaq(R.string.faq_q_updates, R.string.faq_a_updates),
    TvFaq(R.string.faq_q_diagnostics, R.string.faq_a_diagnostics),
    TvFaq(R.string.faq_q_privacy, R.string.faq_a_privacy),
    TvFaq(R.string.faq_q_support_details, R.string.faq_a_support_details),
)

@Composable
fun SupportScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
) {
    val backFocus = remember { FocusRequester() }
    val firstFaqFocus = remember { FocusRequester() }
    var showSupportQr by remember { mutableStateOf(false) }
    var expandedIndex by remember { mutableStateOf<Int?>(null) }
    val scrollState = rememberScrollState()
    val scrollScope = rememberCoroutineScope()
    val cues = rememberVerticalScrollCueState(
        state = scrollState,
        fadeLength = 38.dp,
    )

    LaunchedEffect(Unit) {
        withFrameNanos { }
        runCatching { backFocus.requestFocus() }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = rememberTvScreenScale(maxWidth, maxHeight)
        val screenPad = (40 * scale).dp
        val gap = (18 * scale).dp
        val bodySize = (15 * scale).sp
        val headerColor = MaterialTheme.colorScheme.onBackground

        // Less space under the contact button, so it sits lower than the
        // screen margin would put it.
        Column(
            Modifier.fillMaxSize().padding(
                start = screenPad,
                top = screenPad,
                end = screenPad,
                bottom = (20 * scale).dp,
            ),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvHeaderIconButton(
                    onClick = onBack,
                    onLongClick = onLongBack,
                    modifier = Modifier.size((44 * scale).dp).focusRequester(backFocus),
                    shape = RoundedCornerShape((8 * scale).dp),
                    borderWidth = (2 * scale).dp,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        stringResource(R.string.back),
                        tint = headerColor,
                    )
                }
                Spacer(Modifier.width(gap))
                Text(
                    stringResource(R.string.settings_support),
                    fontSize = (26 * scale).sp,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                )
            }
            Spacer(Modifier.height((10 * scale).dp))
            Text(
                stringResource(R.string.support_faq_intro),
                fontSize = bodySize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height((12 * scale).dp))

            Box(Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalFadingEdges(
                            topAlpha = cues.topAlpha,
                            bottomAlpha = cues.bottomAlpha,
                            fadeHeight = (38 * scale).dp,
                        )
                        .verticalScroll(scrollState)
                        .padding(horizontal = (4 * scale).dp),
                ) {
                    // Two columns: the first half of the questions on the left, the rest on
                    // the right; a card opens within its own column.
                    val columns = tvFaqs.withIndex().toList().let { all ->
                        val half = (all.size + 1) / 2
                        listOf(all.take(half), all.drop(half))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy((12 * scale).dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        columns.forEach { items ->
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy((9 * scale).dp),
                            ) {
                                items.forEach { (index, faq) ->
                                    TvFaqCard(
                                        faq = faq,
                                        expanded = expandedIndex == index,
                                        onToggle = {
                                            expandedIndex = if (expandedIndex == index) null else index
                                        },
                                        modifier = if (index == 0) {
                                            Modifier.focusRequester(firstFaqFocus)
                                        } else Modifier,
                                        fontSize = bodySize,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                VerticalScrollCues(state = cues, scale = scale)
            }
            Spacer(Modifier.height((10 * scale).dp))
            TvSupportButton(
                label = stringResource(R.string.support_contact_button),
                onClick = { showSupportQr = true },
                fontSize = bodySize,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showSupportQr) {
        SupportQrDialog(onDismiss = { showSupportQr = false })
    }
}

@Composable
private fun TvFaqCard(
    faq: TvFaq,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier,
    fontSize: androidx.compose.ui.unit.TextUnit,
) {
    var focused by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        if (expanded) 180f else 0f,
        tween(220),
        label = "faq-chevron",
    )
    Card(
        onClick = onToggle,
        modifier = modifier
            .fillMaxWidth()
            .onFocusChanged { focused = it.isFocused }
            .animateContentSize(tween(280)),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
        border = if (focused) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(faq.question),
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.size(28.dp).background(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                        CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Default.ExpandMore,
                        null,
                        modifier = Modifier.size(20.dp).rotate(rotation),
                    )
                }
            }
            AnimatedVisibility(expanded) {
                Text(
                    stringResource(
                        // The Play build may not point to external payment outside
                        // the countries Google allows; see PlayBillingCountry.
                        if (faq.answer == R.string.faq_a_pay && !LocalExternalPurchasesAllowed.current) {
                            R.string.faq_a_pay_play
                        } else {
                            faq.answer
                        },
                    ),
                    fontSize = fontSize,
                    lineHeight = (fontSize.value * 1.38f).sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun TvSupportButton(
    label: String,
    onClick: () -> Unit,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = modifier.height(48.dp).onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(11.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        border = BorderStroke(
            if (focused) 2.dp else 1.dp,
            if (focused) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
        ),
    ) {
        Row(
            Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.SupportAgent, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = fontSize, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SupportQrDialog(onDismiss: () -> Unit) {
    val link = stringResource(R.string.block_appeal_link)
    TvQrDialog(
        data = link,
        title = stringResource(R.string.support_contact_button),
        description = stringResource(R.string.block_appeal_scan_hint),
        actionLabel = stringResource(R.string.close),
        onDismiss = onDismiss,
    )
}
