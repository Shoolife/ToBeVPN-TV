package com.tobevpn.tv.presentation.subscription

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.tobevpn.tv.newyear.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tobevpn.tv.R
import com.tobevpn.tv.billing.LocalExternalPurchasesAllowed
import com.tobevpn.tv.billing.paymentUnavailableMessage
import com.tobevpn.tv.data.remote.dto.PurchasePlanDto
import com.tobevpn.tv.domain.model.AuthState
import com.tobevpn.tv.domain.model.UserPlan
import com.tobevpn.tv.presentation.components.TvHeaderIconButton
import com.tobevpn.tv.presentation.components.TvQrDialog
import com.tobevpn.tv.presentation.components.VerticalScrollCues
import com.tobevpn.tv.presentation.components.rememberVerticalScrollCueState
import com.tobevpn.tv.presentation.components.subscriptionExpiryDateColor
import com.tobevpn.tv.presentation.components.textWithAccentedDate
import com.tobevpn.tv.presentation.components.verticalFadingEdges
import com.tobevpn.tv.presentation.components.withSmallerEmoji
import com.tobevpn.tv.presentation.rememberTvScreenScale
import com.tobevpn.tv.presentation.theme.VpnGreen
import com.tobevpn.tv.presentation.theme.VpnOrange
import com.tobevpn.tv.presentation.theme.VpnRed
import com.tobevpn.tv.util.TrafficResetText
import com.tobevpn.tv.util.trafficResetText
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private data class PurchasePlan(
    val key: String,
    val title: String,
    val priceDisplay: String,
    val originalPriceDisplay: String? = null,
    val discountPercent: Int = 0,
    val description: String,
    val botPaymentUrl: String? = null,
)

private data class PurchaseTariff(
    val key: String,
    val title: String,
    val periods: List<PurchasePlan>,
)

private data class CurrentPlanUi(
    val title: String,
    val subtitle: AnnotatedString,
    val accentColor: Color,
)

@Composable
fun SubscriptionScreen(
    onBack: () -> Unit,
    onLongBack: () -> Unit = onBack,
    selectCurrentPlan: Boolean = false,
    viewModel: SubscriptionViewModel = hiltViewModel(),
) {
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val rubToUsdRate by viewModel.rubToUsdRate.collectAsStateWithLifecycle()
    val purchasePlans by viewModel.purchasePlans.collectAsStateWithLifecycle()
    val currentLimits by viewModel.currentLimits.collectAsStateWithLifecycle()
    val trafficResetAt by viewModel.trafficResetAt.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isRussian = configuration.locales[0]?.language == "ru"

    var selectedTariffKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedPlanKey by rememberSaveable { mutableStateOf("month") }
    var showQr by rememberSaveable { mutableStateOf(false) }
    var lastFocusedTariffIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var leftPaneReturnFocusRequester by remember { mutableStateOf<FocusRequester?>(null) }
    var initialTariffSelectionApplied by rememberSaveable(selectCurrentPlan) {
        mutableStateOf(false)
    }

    BackHandler(enabled = showQr) {
        showQr = false
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val scale = rememberTvScreenScale(maxWidth = maxWidth, maxHeight = maxHeight)

        val screenPad = (40 * scale).dp
        val columnGap = (24 * scale).dp
        val cardGap = (20 * scale).dp
        val smallGap = (10 * scale).dp
        val cardPad = (22 * scale).dp
        val cardCorner = (18 * scale).dp
        val planCardCorner = (14 * scale).dp
        val planCardPad = (16 * scale).dp
        val planListGap = (12 * scale).dp
        val headlineSize = (26 * scale).sp
        val titleSize = (20 * scale).sp
        val bodySize = (15 * scale).sp
        val labelSize = (12 * scale).sp
        val priceSize = (28 * scale).sp
        val buttonTextSize = (18 * scale).sp
        val borderWidth = (2 * scale).dp
        val backCorner = (8 * scale).dp
        val headerButtonSize = (44 * scale).dp
        val headerIconSize = (20 * scale).dp
        val buttonHeight = (48 * scale).dp
        val buttonPadH = (24 * scale).dp
        val buttonPadV = (10 * scale).dp
        val headerColor = MaterialTheme.colorScheme.onBackground

        val tightStyle = TextStyle(
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.Both,
            ),
        )

        val sourcePlans = purchasePlans?.plans
            ?.filter { it.durations.orEmpty().any { d -> d.days > 0 } }
            ?.sortedWith(compareBy<PurchasePlanDto> { it.orderIndex }.thenBy { it.name })
            ?: emptyList()

        val currentPlanDisplayName = (authState as? AuthState.Authenticated)?.planDisplayName
        LaunchedEffect(sourcePlans, currentPlanDisplayName, selectCurrentPlan) {
            if (!initialTariffSelectionApplied && sourcePlans.isNotEmpty()) {
                selectedTariffKey = initialPurchasePlanTabKey(
                    plans = sourcePlans,
                    currentPlanDisplayName = currentPlanDisplayName,
                    selectCurrentPlan = selectCurrentPlan,
                )
                initialTariffSelectionApplied = true
            }
        }

        val shouldLoadLimits = (authState as? AuthState.Authenticated)?.let {
            it.plan == UserPlan.PAID || it.plan == UserPlan.ADMIN
        } == true

        val displayLimits = currentLimits

        val tariffs: List<PurchaseTariff> = sourcePlans.map { sourcePlan ->
            PurchaseTariff(
                key = sourcePlan.id.toString(),
                title = sourcePlan.name,
                periods = buildList {
                val planDescription = buildPlanDescription(
                    trafficLimitGb = sourcePlan.trafficLimit.toInt(),
                    deviceLimit = sourcePlan.deviceLimit.takeIf { it > 0 },
                )
                sourcePlan.durations.orEmpty()
                    .filter { it.days > 0 }
                    .sortedBy { it.orderIndex }
                    .forEach { d ->
                        val durationTitle = planTitle(d.days)
                        val price = formatDurationPrice(
                            d,
                            sourcePlan.durations.orEmpty(),
                            isRussian,
                            rubToUsdRate,
                        )
                        add(PurchasePlan(
                            key = "${sourcePlan.id}:${planKey(d.days)}",
                            title = durationTitle,
                            priceDisplay = price.finalPrice,
                            originalPriceDisplay = price.originalPrice,
                            discountPercent = price.discountPercent,
                            description = planDescription,
                            botPaymentUrl = d.botPaymentUrl,
                        ))
                    }
                },
            )
        }
        val selectedTariff = tariffs.firstOrNull { it.key == selectedTariffKey }
            ?: tariffs.firstOrNull()
        val tariffTabFocusRequesters = remember(tariffs.map { it.key }) {
            List(tariffs.size) { FocusRequester() }
        }
        val selectedTariffIndex = tariffs
            .indexOfFirst { it.key == selectedTariff?.key }
            .takeIf { it >= 0 }
            ?: 0
        val rememberedTariffFocusIndex = lastFocusedTariffIndex
            ?.takeIf { it in tariffs.indices }
            ?: selectedTariffIndex
        val rememberedTariffFocusRequester = tariffTabFocusRequesters
            .getOrNull(rememberedTariffFocusIndex)
        val selectedPlan = selectedTariff?.periods?.firstOrNull { it.key == selectedPlanKey }
            ?: selectedTariff?.periods?.firstOrNull { it.key.endsWith(":month") || it.key == "month" }
            ?: selectedTariff?.periods?.firstOrNull()
        val purchaseActionFocusRequester = remember { FocusRequester() }
        // Google Play rules depend on the Play account country; without
        // permission there is no purchase button to move focus to.
        val externalPurchasesAllowed = LocalExternalPurchasesAllowed.current
        val currentPlan = currentPlanUi(authState)
        val currentAuth = authState as? AuthState.Authenticated
        val isPaidAccount = currentAuth?.plan?.let { it != UserPlan.FREE_TRIAL } == true
        val selectedTariffIsCurrent = sameTariffName(
            current = currentAuth?.planDisplayName,
            selected = selectedTariff?.title,
        )
        val isRenewal = isPaidAccount && selectedTariffIsCurrent
        val qrUrl = selectedPlan?.botPaymentUrl
            ?: displayLimits?.renewalUrl?.takeIf { isRenewal }
        val selectedActionTitle = selectedTariff
            ?.takeIf { it.title.isNotBlank() }
            ?.let { "${it.title} · ${selectedPlan?.title.orEmpty()}" }
            ?: selectedPlan?.title.orEmpty()
        val primaryButtonLabel = when {
            isRenewal && selectedPlan != null -> stringResource(R.string.renew_plan, selectedActionTitle, selectedPlan.priceDisplay)
            isPaidAccount && selectedTariff != null && selectedPlan != null -> stringResource(R.string.change_plan, selectedActionTitle, selectedPlan.priceDisplay)
            selectedPlan != null -> stringResource(R.string.buy_plan, selectedActionTitle, selectedPlan.priceDisplay)
            else -> stringResource(R.string.subscription_buy_in_telegram)
        }

        val primaryButtonShortLabel = when {
            selectedPlan == null -> null
            isRenewal -> stringResource(R.string.renew_plan_short, selectedPlan.priceDisplay)
            isPaidAccount && selectedTariff != null -> stringResource(R.string.change_plan_short, selectedPlan.priceDisplay)
            else -> stringResource(R.string.buy_plan_short, selectedPlan.priceDisplay)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(screenPad),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TvHeaderIconButton(
                    onClick = {
                        if (showQr) showQr = false else onBack()
                    },
                    onLongClick = onLongBack,
                    modifier = Modifier
                        .size(headerButtonSize)
                        .then(
                            if (rememberedTariffFocusRequester != null) {
                                Modifier.focusProperties { down = rememberedTariffFocusRequester }
                            } else {
                                Modifier
                            }
                        ),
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
                Spacer(modifier = Modifier.width(cardGap))
                Text(
                    text = stringResource(R.string.subscription),
                    fontSize = headlineSize,
                    fontWeight = FontWeight.Bold,
                    color = headerColor,
                    style = tightStyle,
                )
            }

            Spacer(modifier = Modifier.height(cardGap))

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(columnGap),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    Card(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(cardCorner),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    ) {
                        when {
                            purchasePlans == null -> {
                                LoadingCardBody(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(cardPad),
                                    text = stringResource(R.string.subscription_loading_plans),
                                    bodySize = bodySize,
                                    gap = smallGap,
                                    tightStyle = tightStyle,
                                )
                            }
                            tariffs.isEmpty() -> {
                                EmptyCardBody(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(cardPad),
                                    text = stringResource(R.string.subscription_no_plans),
                                    bodySize = bodySize,
                                    tightStyle = tightStyle,
                                )
                            }
                            else -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(cardPad),
                                ) {
                                    TariffTabs(
                                        tariffs = tariffs,
                                        selectedTariffKey = selectedTariff?.key,
                                        tabFocusRequesters = tariffTabFocusRequesters,
                                        focusedTabIndex = lastFocusedTariffIndex,
                                        onFocusedTabIndexChange = { index ->
                                            lastFocusedTariffIndex = index
                                            leftPaneReturnFocusRequester =
                                                tariffTabFocusRequesters.getOrNull(index)
                                        },
                                        onSelect = { tariff ->
                                            selectedTariffKey = tariff.key
                                            selectedPlanKey = tariff.periods
                                                .firstOrNull { it.key.endsWith(":month") || it.key == "month" }
                                                ?.key
                                                ?: tariff.periods.firstOrNull()?.key
                                                ?: selectedPlanKey
                                            showQr = false
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        tabCorner = planCardCorner,
                                        tabTextPaddingH = planCardPad * 0.8f,
                                        tabTextPaddingV = planCardPad * 0.65f,
                                        minTabWidth = planCardPad * 5.5f,
                                        textSize = bodySize,
                                        tightStyle = tightStyle,
                                    )
                                    Spacer(modifier = Modifier.height(planListGap))
                                    AnimatedContent(
                                        targetState = selectedTariff?.key.orEmpty(),
                                        transitionSpec = {
                                            fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = 260,
                                                    delayMillis = 70,
                                                    easing = FastOutSlowInEasing,
                                                ),
                                            ) togetherWith fadeOut(
                                                animationSpec = tween(
                                                    durationMillis = 160,
                                                    easing = FastOutSlowInEasing,
                                                ),
                                            )
                                        },
                                        label = "TvSubscriptionTariffPeriods",
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .animateContentSize(
                                                animationSpec = tween(
                                                    durationMillis = 450,
                                                    easing = FastOutSlowInEasing,
                                                ),
                                            ),
                                    ) { tariffKey ->
                                        val periods = tariffs.firstOrNull { it.key == tariffKey }?.periods.orEmpty()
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
                                                verticalArrangement = Arrangement.spacedBy(planListGap),
                                                contentPadding = PaddingValues(bottom = planListGap),
                                            ) {
                                                items(periods, key = { it.key }) { plan ->
                                                    // AnimatedContent keeps the outgoing tariff composed
                                                    // while the incoming tariff is already active. Keeping
                                                    // one map for only the selected tariff made an outgoing
                                                    // plan lookup crash when its key disappeared from that map.
                                                    val planFocusRequester = remember(plan.key) {
                                                        FocusRequester()
                                                    }
                                                    PlanOptionCard(
                                                        plan = plan,
                                                        selected = selectedPlan?.key == plan.key,
                                                        focusRequester = planFocusRequester,
                                                        upFocusRequester = if (
                                                            plan.key == periods.firstOrNull()?.key
                                                        ) {
                                                            rememberedTariffFocusRequester
                                                        } else {
                                                            null
                                                        },
                                                        rightFocusRequester = if (externalPurchasesAllowed) {
                                                            purchaseActionFocusRequester
                                                        } else {
                                                            FocusRequester.Cancel
                                                        },
                                                        onFocused = {
                                                            leftPaneReturnFocusRequester = planFocusRequester
                                                        },
                                                        onClick = {
                                                            selectedPlanKey = plan.key
                                                            showQr = false
                                                        },
                                                        corner = planCardCorner,
                                                        cardPad = planCardPad,
                                                        borderWidth = borderWidth,
                                                        titleSize = bodySize,
                                                        labelSize = labelSize,
                                                        tightStyle = tightStyle,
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

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(cardGap),
                ) {
                    val trafficReset = if (
                        authState is AuthState.Authenticated &&
                        (authState as AuthState.Authenticated).plan != UserPlan.EXPIRED
                    ) {
                        trafficResetText(
                            LocalContext.current,
                            trafficResetAt,
                            displayLimits?.trafficLimitBytes ?: 0L,
                        )
                    } else {
                        null
                    }
                    CurrentPlanCard(
                        modifier = Modifier.fillMaxWidth(),
                        currentPlan = currentPlan,
                        limits = displayLimits,
                        trafficReset = trafficReset,
                        showLimits = shouldLoadLimits,
                                showLimitsLoading = shouldLoadLimits && displayLimits == null,
                        cardCorner = cardCorner,
                        cardPad = cardPad,
                        iconSize = (20 * scale).dp,
                        titleSize = titleSize,
                        bodySize = bodySize,
                        labelSize = labelSize,
                        statValueSize = (22 * scale).sp,
                        smallGap = smallGap,
                        tightStyle = tightStyle,
                    )

                    Card(
                        // Never past the space left under the current plan.
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        shape = RoundedCornerShape(cardCorner),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(cardPad),
                        ) {
                            when {
                                purchasePlans == null -> {
                                    LoadingCardBody(
                                        modifier = Modifier.fillMaxWidth(),
                                        text = stringResource(R.string.subscription_loading_plans),
                                        bodySize = bodySize,
                                        gap = smallGap,
                                        tightStyle = tightStyle,
                                    )
                                }
                                selectedPlan == null -> {
                                    EmptyCardBody(
                                        modifier = Modifier.fillMaxWidth(),
                                        text = stringResource(R.string.subscription_no_plans),
                                        bodySize = bodySize,
                                        tightStyle = tightStyle,
                                    )
                                }
                                else -> {
                                    Text(
                                        text = selectedPlan.title,
                                        fontSize = titleSize,
                                        fontWeight = FontWeight.Bold,
                                        style = tightStyle,
                                    )
                                    Spacer(modifier = Modifier.height((6 * scale).dp))
                                    if (selectedPlan.originalPriceDisplay != null &&
                                        selectedPlan.discountPercent > 0
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy((5 * scale).dp),
                                        ) {
                                            Text(
                                                text = selectedPlan.originalPriceDisplay,
                                                fontSize = labelSize,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textDecoration = TextDecoration.LineThrough,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = tightStyle,
                                            )
                                            Text(
                                                text = "−${selectedPlan.discountPercent}%",
                                                fontSize = labelSize,
                                                fontWeight = FontWeight.Bold,
                                                color = VpnGreen,
                                                maxLines = 1,
                                                softWrap = false,
                                                style = tightStyle,
                                            )
                                        }
                                        Spacer(modifier = Modifier.height((2 * scale).dp))
                                    }
                                    Text(
                                        text = selectedPlan.priceDisplay,
                                        fontSize = priceSize,
                                        fontWeight = FontWeight.Bold,
                                        color = VpnGreen,
                                        style = tightStyle,
                                    )
                                    Spacer(modifier = Modifier.height((6 * scale).dp))
                                    Text(
                                        text = selectedPlan.description,
                                        fontSize = bodySize,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = tightStyle,
                                    )
                                    if (externalPurchasesAllowed) {
                                        Spacer(modifier = Modifier.height(cardGap))
                                        SubscriptionActionButton(
                                            text = primaryButtonLabel,
                                            shortText = primaryButtonShortLabel,
                                            onClick = {
                                                if (qrUrl != null) {
                                                    showQr = true
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(purchaseActionFocusRequester),
                                            leftFocusRequester = leftPaneReturnFocusRequester
                                                ?: rememberedTariffFocusRequester,
                                            upFocusRequester = rememberedTariffFocusRequester,
                                            minHeight = buttonHeight,
                                            corner = planCardCorner,
                                            padding = PaddingValues(horizontal = buttonPadH, vertical = buttonPadV),
                                            borderWidth = borderWidth,
                                            textSize = buttonTextSize,
                                            textWeight = FontWeight.Bold,
                                            tightStyle = tightStyle,
                                        )

                                        // A long plan name wraps the button to two
                                        // lines: then the hint goes rather than being cut.
                                        FitOrHide {
                                            Text(
                                                text = stringResource(R.string.subscription_sync_hint),
                                                fontSize = labelSize,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = tightStyle,
                                                modifier = Modifier.padding(top = cardGap),
                                            )
                                        }
                                    } else {
                                        // Where external payment is not allowed, explain why
                                        // there is no button, naming the Google Play country.
                                        Spacer(modifier = Modifier.height(cardGap))
                                        Text(
                                            text = paymentUnavailableMessage(),
                                            fontSize = bodySize,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = tightStyle,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showQr && qrUrl != null && externalPurchasesAllowed) {
            PurchaseQrOverlay(
                qrUrl = qrUrl,
                onDismiss = { showQr = false },
            )
        }
    }
}

@Composable
private fun TariffTabs(
    tariffs: List<PurchaseTariff>,
    selectedTariffKey: String?,
    tabFocusRequesters: List<FocusRequester>,
    focusedTabIndex: Int?,
    onFocusedTabIndexChange: (Int) -> Unit,
    onSelect: (PurchaseTariff) -> Unit,
    modifier: Modifier = Modifier,
    tabCorner: Dp,
    tabTextPaddingH: Dp,
    tabTextPaddingV: Dp,
    minTabWidth: Dp,
    textSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    if (tariffs.isEmpty()) return

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    BoxWithConstraints(modifier = modifier) {
        val tabCount = tariffs.size
        val horizontalPaddingPx = with(density) { (tabTextPaddingH * 2).roundToPx() }
        val minTabWidthPx = with(density) { minTabWidth.roundToPx() }
        val safetyPx = with(density) { 8.dp.roundToPx() }
        val maxWidthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val naturalTabWidthsPx = remember(
            tariffs,
            textMeasurer,
            tightStyle,
            textSize,
            horizontalPaddingPx,
            minTabWidthPx,
            safetyPx,
        ) {
            tariffs.map { tariff ->
                maxOf(
                    measureTariffTitleWidthPx(
                        title = tariff.title,
                        textMeasurer = textMeasurer,
                        style = tightStyle,
                        fontSize = textSize,
                    ) + horizontalPaddingPx + safetyPx,
                    minTabWidthPx,
                )
            }
        }
        val naturalWidthPx = naturalTabWidthsPx.sum()
        val spareWidthPx = (maxWidthPx - naturalWidthPx).coerceAtLeast(0)
        val extraPerTabPx = spareWidthPx / tabCount
        val extraRemainderPx = spareWidthPx % tabCount
        val tabWidthsPx = naturalTabWidthsPx.mapIndexed { index, width ->
            width + extraPerTabPx + if (index < extraRemainderPx) 1 else 0
        }
        val tabWidths = tabWidthsPx.map { widthPx ->
            with(density) { widthPx.toDp() }
        }
        val tabStripWidthPx = tabWidthsPx.sum()
        val tabStripWidth = with(density) { tabStripWidthPx.toDp() }
        val scrollable = tabStripWidthPx > maxWidthPx
        // The edge cues follow the scroll over the fade's width instead of
        // switching on at the first pixel (same rule as the vertical lists).
        val tabEdgeCues = rememberVerticalScrollCueState(state = scrollState, fadeLength = 38.dp)
        val startFadeAlpha = if (scrollable) tabEdgeCues.topAlpha else 0f
        val endFadeAlpha = if (scrollable) tabEdgeCues.bottomAlpha else 0f
        val selectedSafeIndex = tariffs
            .indexOfFirst { it.key == selectedTariffKey }
            .takeIf { it >= 0 }
            ?: 0
        val selectedOffsetPx = tabWidthsPx.take(selectedSafeIndex).sum()
        val indicatorOffset by animateDpAsState(
            targetValue = with(density) { selectedOffsetPx.toDp() },
            animationSpec = tween(
                durationMillis = 360,
                easing = FastOutSlowInEasing,
            ),
            label = "TvTariffTabIndicatorOffset",
        )
        val indicatorWidth by animateDpAsState(
            targetValue = tabWidths.getOrElse(selectedSafeIndex) { minTabWidth },
            animationSpec = tween(
                durationMillis = 360,
                easing = FastOutSlowInEasing,
            ),
            label = "TvTariffTabIndicatorWidth",
        )

        val visibleSafeIndex = focusedTabIndex
            ?.takeIf { it in tariffs.indices }
            ?: selectedSafeIndex

        LaunchedEffect(scrollable, visibleSafeIndex, tabStripWidthPx, maxWidthPx) {
            if (!scrollable) return@LaunchedEffect
            val selectedStart = tabWidthsPx.take(visibleSafeIndex).sum()
            val selectedWidth = tabWidthsPx[visibleSafeIndex]
            val selectedEnd = selectedStart + selectedWidth
            val selectedCenter = selectedStart + selectedWidth / 2
            val visibleStart = scrollState.value
            val visibleEnd = visibleStart + maxWidthPx
            val edgeComfortPx = maxOf(maxWidthPx / 4, selectedWidth / 2)
            val centeredTarget = selectedCenter - maxWidthPx / 2
            val target = when {
                selectedStart < visibleStart -> centeredTarget
                selectedEnd > visibleEnd -> centeredTarget
                selectedCenter < visibleStart + edgeComfortPx -> centeredTarget
                selectedCenter > visibleEnd - edgeComfortPx -> centeredTarget
                else -> visibleStart
            }.coerceIn(0, scrollState.maxValue)
            if (target != visibleStart) {
                scrollState.animateScrollTo(
                    value = target,
                    animationSpec = tween(
                        durationMillis = 520,
                        easing = FastOutSlowInEasing,
                    ),
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalFadingEdges(
                        startAlpha = startFadeAlpha,
                        endAlpha = endFadeAlpha,
                        fadeWidth = 38.dp,
                    ),
            ) {
                Box(
                    modifier = Modifier.then(
                        if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier,
                    ),
                ) {
                    Column(modifier = Modifier.width(tabStripWidth)) {
                        Row(modifier = Modifier.width(tabStripWidth)) {
                            tariffs.forEachIndexed { index, tariff ->
                                val selected = selectedSafeIndex == index
                                var tabFocused by remember { mutableStateOf(false) }
                                val tabShape = RoundedCornerShape(tabCorner)
                                val titleColor by animateColorAsState(
                                    targetValue = when {
                                        selected -> MaterialTheme.colorScheme.onSurface
                                        tabFocused -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    animationSpec = tween(
                                        durationMillis = 220,
                                        easing = FastOutSlowInEasing,
                                    ),
                                    label = "TvTariffTabTitleColor",
                                )
                                val tabBackground by animateColorAsState(
                                    targetValue = when {
                                        tabFocused -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                                        else -> Color.Transparent
                                    },
                                    animationSpec = tween(
                                        durationMillis = 180,
                                        easing = FastOutSlowInEasing,
                                    ),
                                    label = "TvTariffTabFocusBackground",
                                )
                                val focusColor = MaterialTheme.colorScheme.onSurface
                                val borderColor by animateColorAsState(
                                    targetValue = if (tabFocused) {
                                        focusColor
                                    } else {
                                        Color.Transparent
                                    },
                                    animationSpec = tween(
                                        durationMillis = 120,
                                        easing = FastOutSlowInEasing,
                                    ),
                                    label = "TvTariffTabFocusBorder",
                                )
                                val requestNeighbourFocus: (Int) -> Boolean = { nextIndex ->
                                    if (nextIndex in tariffs.indices) {
                                        onFocusedTabIndexChange(nextIndex)
                                        tabFocusRequesters.getOrNull(nextIndex)?.requestFocus()
                                        true
                                    } else {
                                        false
                                    }
                                }

                                CompositionLocalProvider(
                                    LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
                                ) {
                                    OutlinedButton(
                                        onClick = { onSelect(tariff) },
                                        modifier = Modifier
                                            .width(tabWidths[index])
                                            .focusRequester(tabFocusRequesters[index])
                                            .onFocusChanged {
                                                tabFocused = it.isFocused
                                                if (it.isFocused) onFocusedTabIndexChange(index)
                                            }
                                            .onPreviewKeyEvent { event ->
                                                if (event.type == KeyEventType.KeyDown) {
                                                    when (event.key) {
                                                        Key.DirectionLeft -> requestNeighbourFocus(index - 1)
                                                        Key.DirectionRight -> requestNeighbourFocus(index + 1)
                                                        else -> false
                                                    }
                                                } else {
                                                    false
                                                }
                                            }
                                            .background(tabBackground, tabShape),
                                        shape = tabShape,
                                        border = BorderStroke(2.dp, borderColor),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            containerColor = Color.Transparent,
                                            contentColor = titleColor,
                                        ),
                                        contentPadding = PaddingValues(
                                            horizontal = tabTextPaddingH,
                                            vertical = tabTextPaddingV,
                                        ),
                                    ) {
                                        Text(
                                            text = withSmallerEmoji(tariff.title),
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Visible,
                                            fontSize = textSize,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = titleColor,
                                            style = tightStyle,
                                        )
                                    }
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .width(tabStripWidth)
                                .height(3.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .offset(x = indicatorOffset)
                                    .width(indicatorWidth)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                        }
                    }
                }
            }

            ScrollEdgeArrow(
                alpha = startFadeAlpha,
                isStart = true,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 2.dp),
            )
            ScrollEdgeArrow(
                alpha = endFadeAlpha,
                isStart = false,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 2.dp),
            )
        }
    }
}

@Composable
private fun ScrollEdgeArrow(
    alpha: Float,
    isStart: Boolean,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = if (isStart) {
            Icons.AutoMirrored.Filled.KeyboardArrowLeft
        } else {
            Icons.AutoMirrored.Filled.KeyboardArrowRight
        },
        contentDescription = null,
        modifier = modifier
            .size(22.dp)
            .graphicsLayer { this.alpha = alpha.coerceIn(0f, 1f) },
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun Modifier.horizontalFadingEdges(
    startAlpha: Float,
    endAlpha: Float,
    fadeWidth: Dp,
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()

        val fadeWidthPx = fadeWidth.toPx().coerceAtMost(size.width / 2f)
        if (fadeWidthPx <= 0f) return@drawWithContent

        val coercedStartAlpha = startAlpha.coerceIn(0f, 1f)
        if (coercedStartAlpha > 0.001f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 1f - coercedStartAlpha),
                        Color.Black,
                    ),
                    startX = 0f,
                    endX = fadeWidthPx,
                ),
                topLeft = Offset.Zero,
                size = Size(fadeWidthPx, size.height),
                blendMode = BlendMode.DstIn,
            )
        }

        val coercedEndAlpha = endAlpha.coerceIn(0f, 1f)
        if (coercedEndAlpha > 0.001f) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black,
                        Color.Black.copy(alpha = 1f - coercedEndAlpha),
                    ),
                    startX = size.width - fadeWidthPx,
                    endX = size.width,
                ),
                topLeft = Offset(size.width - fadeWidthPx, 0f),
                size = Size(fadeWidthPx, size.height),
                blendMode = BlendMode.DstIn,
            )
        }
    }

private fun measureTariffTitleWidthPx(
    title: String,
    textMeasurer: TextMeasurer,
    style: TextStyle,
    fontSize: androidx.compose.ui.unit.TextUnit,
): Int {
    return textMeasurer.measure(
        text = withSmallerEmoji(title),
        style = style.copy(
            fontSize = fontSize,
            fontWeight = FontWeight.Bold,
        ),
        maxLines = 1,
        softWrap = false,
    ).size.width
}

@Composable
private fun PurchaseQrOverlay(
    qrUrl: String,
    onDismiss: () -> Unit,
) {
    TvQrDialog(
        data = qrUrl,
        title = stringResource(R.string.subscription_qr_title),
        description = stringResource(R.string.subscription_qr_hint),
        supportingText = stringResource(R.string.subscription_sync_hint),
        actionLabel = stringResource(R.string.subscription_change_plan),
        onDismiss = onDismiss,
    )
}

@Composable
private fun SubscriptionActionButton(
    text: String,
    /** Said instead when [text] would take two lines (the plan's name is on the card anyway). */
    shortText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leftFocusRequester: FocusRequester? = null,
    upFocusRequester: FocusRequester? = null,
    minHeight: Dp,
    corner: Dp,
    padding: PaddingValues,
    borderWidth: Dp,
    textSize: androidx.compose.ui.unit.TextUnit,
    textWeight: FontWeight,
    tightStyle: TextStyle,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(corner)

    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
    ) {
        Button(
            onClick = onClick,
            modifier = modifier
                .defaultMinSize(minWidth = 1.dp, minHeight = minHeight)
                .then(
                    if (leftFocusRequester != null || upFocusRequester != null) {
                        Modifier.focusProperties {
                            if (leftFocusRequester != null) left = leftFocusRequester
                            if (upFocusRequester != null) up = upFocusRequester
                        }
                    } else {
                        Modifier
                    }
                )
                .then(
                    if (isFocused) Modifier.border(borderWidth, MaterialTheme.colorScheme.onSurface, shape)
                    else Modifier
                )
                .onFocusChanged { isFocused = it.isFocused },
            shape = shape,
            contentPadding = padding,
            colors = ButtonDefaults.buttonColors(),
        ) {
            val measurer = androidx.compose.ui.text.rememberTextMeasurer()
            androidx.compose.foundation.layout.BoxWithConstraints(
                contentAlignment = Alignment.Center,
            ) {
                val oneLine = remember(text, maxWidth, textSize) {
                    shortText == null || measurer.measure(
                        withSmallerEmoji(text),
                        style = tightStyle.copy(fontSize = textSize, fontWeight = textWeight),
                        maxLines = 1,
                        softWrap = false,
                    ).size.width <= constraints.maxWidth
                }
                Text(
                    text = withSmallerEmoji(if (oneLine) text else shortText!!),
                    fontSize = textSize,
                    fontWeight = textWeight,
                    style = tightStyle,
                )
            }
        }
    }
}

@Composable
private fun SubscriptionOutlinedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp,
    corner: Dp,
    padding: PaddingValues,
    borderWidth: Dp,
    textSize: androidx.compose.ui.unit.TextUnit,
    textWeight: FontWeight,
    tightStyle: TextStyle,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(corner)

    CompositionLocalProvider(
        LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
    ) {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier
                .defaultMinSize(minWidth = 1.dp, minHeight = minHeight)
                .then(
                    if (isFocused) Modifier.border(borderWidth, MaterialTheme.colorScheme.onSurface, shape)
                    else Modifier
                )
                .onFocusChanged { isFocused = it.isFocused },
            shape = shape,
            contentPadding = padding,
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = MaterialTheme.colorScheme.onBackground,
            ),
        ) {
            Text(
                text = text,
                fontSize = textSize,
                fontWeight = textWeight,
                color = MaterialTheme.colorScheme.onBackground,
                style = tightStyle,
            )
        }
    }
}

@Composable
private fun CurrentPlanCard(
    modifier: Modifier = Modifier,
    currentPlan: CurrentPlanUi,
    limits: CurrentPlanLimits?,
    trafficReset: TrafficResetText?,
    showLimits: Boolean,
    showLimitsLoading: Boolean,
    cardCorner: Dp,
    cardPad: Dp,
    iconSize: Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    bodySize: androidx.compose.ui.unit.TextUnit,
    labelSize: androidx.compose.ui.unit.TextUnit,
    statValueSize: androidx.compose.ui.unit.TextUnit,
    smallGap: Dp,
    tightStyle: TextStyle,
) {
    val trafficGb = limits?.trafficLimitBytes
        ?.takeIf { it > 0 }
        ?.let { (it / (1024L * 1024L * 1024L)).toInt() }
    val deviceLimit = limits?.deviceLimit?.takeIf { it > 0 }
    val hasLimits = showLimits && (trafficGb != null || deviceLimit != null)
    // "Current plan" and the expiry line: two steps above the 12 sp captions.
    val captionSize = labelSize * (14f / 12f)
    // The plan name: two steps above the 20 sp card titles.
    val planNameSize = titleSize * (22f / 20f)

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(cardCorner),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(cardPad),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.current_plan),
                    fontSize = captionSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.height(smallGap))
                Text(
                    text = withSmallerEmoji(currentPlan.title),
                    fontSize = planNameSize,
                    fontWeight = FontWeight.Bold,
                    color = currentPlan.accentColor,
                    style = tightStyle,
                )
                if (currentPlan.subtitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(smallGap))
                    Text(
                        text = currentPlan.subtitle,
                        // Between the caption and body sizes: with the reset
                        // pill on the right the body size crowded "Активна до …".
                        fontSize = captionSize,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = tightStyle,
                    )
                }
                // Without the limits block the reset gets its own chip.
                if (!hasLimits && trafficReset != null) {
                    Spacer(modifier = Modifier.height(smallGap))
                    TrafficResetPill(
                        text = trafficReset.chip,
                        textSize = labelSize,
                        tightStyle = tightStyle,
                    )
                }
            }

            if (hasLimits) {
                Spacer(modifier = Modifier.width(cardPad))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(cardPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (trafficGb != null) {
                        // The reset date replaces "per month" under the limit
                        // it renews.
                        LimitStat(
                            value = "$trafficGb ${stringResource(R.string.unit_gb)}",
                            label = stringResource(R.string.per_month_short),
                            resetPill = trafficReset?.dateTime,
                            valueSize = statValueSize,
                            labelSize = labelSize,
                            tightStyle = tightStyle,
                        )
                    }
                    if (trafficGb != null && deviceLimit != null) {
                        Text(
                            text = "·",
                            fontSize = statValueSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = tightStyle,
                        )
                    }
                    if (deviceLimit != null) {
                        LimitStat(
                            value = deviceLimit.toString(),
                            label = stringResource(R.string.devices_label),
                            valueSize = statValueSize,
                            labelSize = labelSize,
                            tightStyle = tightStyle,
                        )
                    }
                }
            } else if (showLimitsLoading) {
                Spacer(modifier = Modifier.width(cardPad))
                CircularProgressIndicator(
                    modifier = Modifier.size(iconSize),
                    strokeWidth = 2.dp,
                )
            }
        }
    }
}

@Composable
private fun LoadingCardBody(
    modifier: Modifier = Modifier,
    text: String,
    bodySize: androidx.compose.ui.unit.TextUnit,
    gap: Dp,
    tightStyle: TextStyle,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(gap))
        Text(
            text = text,
            fontSize = bodySize,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
    }
}

@Composable
private fun EmptyCardBody(
    modifier: Modifier = Modifier,
    text: String,
    bodySize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = bodySize,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
    }
}

@Composable
private fun LimitStat(
    value: String,
    label: String,
    valueSize: androidx.compose.ui.unit.TextUnit,
    labelSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
    resetPill: String? = null,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = valueSize,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            style = tightStyle,
        )
        if (resetPill != null) {
            Spacer(modifier = Modifier.height(2.dp))
            TrafficResetPill(text = resetPill, textSize = labelSize, tightStyle = tightStyle)
        } else {
            Text(
                text = label,
                fontSize = labelSize,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = tightStyle,
            )
        }
    }
}

/** "↻ 03.11 в 05:10": the traffic reset in a pill, icon as tall as the text. */
@Composable
private fun TrafficResetPill(
    text: String,
    textSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    val iconSize = with(LocalDensity.current) { textSize.toDp() }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(iconSize),
        )
        Text(
            text = text,
            fontSize = textSize,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            style = tightStyle,
        )
    }
}

@Composable
private fun PlanOptionCard(
    plan: PurchasePlan,
    selected: Boolean,
    focusRequester: FocusRequester,
    upFocusRequester: FocusRequester?,
    rightFocusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    corner: Dp,
    cardPad: Dp,
    borderWidth: Dp,
    titleSize: androidx.compose.ui.unit.TextUnit,
    labelSize: androidx.compose.ui.unit.TextUnit,
    tightStyle: TextStyle,
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(corner)
    val isLightTheme = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val defaultContainerColor = if (isLightTheme) {
        MaterialTheme.colorScheme.surface
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }
    val containerColor = if (selected) {
        VpnGreen.copy(alpha = if (isLightTheme) 0.16f else 0.18f)
    } else {
        defaultContainerColor
    }
    val borderColor = when {
        isFocused -> MaterialTheme.colorScheme.onSurface
        selected -> VpnGreen
        else -> Color.Transparent
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .then(
                Modifier.focusProperties {
                    if (upFocusRequester != null) up = upFocusRequester
                    right = rightFocusRequester
                }
            )
            .then(
                if (isFocused || selected) Modifier.border(borderWidth, borderColor, shape)
                else Modifier
            )
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .focusable()
            .onKeyEvent { event ->
                if (event.type == KeyEventType.KeyUp &&
                    (event.key == Key.DirectionCenter || event.key == Key.Enter)
                ) {
                    onClick()
                    true
                } else false
            },
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(cardPad),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plan.title,
                    fontSize = titleSize,
                    fontWeight = FontWeight.SemiBold,
                    style = tightStyle,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = plan.description,
                    fontSize = labelSize,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = tightStyle,
                )
            }
            Spacer(modifier = Modifier.width(cardPad))
            Column(horizontalAlignment = Alignment.End) {
                if (plan.originalPriceDisplay != null && plan.discountPercent > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = plan.originalPriceDisplay,
                            fontSize = labelSize,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textDecoration = TextDecoration.LineThrough,
                            maxLines = 1,
                            softWrap = false,
                            style = tightStyle,
                        )
                        Text(
                            text = "−${plan.discountPercent}%",
                            fontSize = labelSize,
                            fontWeight = FontWeight.Bold,
                            color = VpnGreen,
                            maxLines = 1,
                            softWrap = false,
                            style = tightStyle,
                        )
                    }
                }
                Text(
                    text = plan.priceDisplay,
                    fontSize = titleSize,
                    fontWeight = FontWeight.Bold,
                    color = VpnGreen,
                    style = tightStyle,
                )
            }
        }
    }
}

@Composable
private fun buildPlanDescription(trafficLimitGb: Int?, deviceLimit: Int?): String {
    val trafficPart = when {
        trafficLimitGb == null -> stringResource(R.string.plan_conditions_loading)
        trafficLimitGb <= 0 -> stringResource(R.string.plan_unlimited_traffic)
        else -> stringResource(R.string.plan_traffic_month_fmt, trafficLimitGb)
    }
    val devicePart = deviceLimit
        ?.takeIf { it > 0 }
        ?.let { stringResource(R.string.plan_devices_fmt, it) }
    return if (devicePart != null) "$trafficPart · $devicePart" else trafficPart
}

private data class DurationPriceDisplay(
    val finalPrice: String,
    val originalPrice: String? = null,
    val discountPercent: Int = 0,
)

private fun formatDurationPrice(
    duration: com.tobevpn.tv.data.remote.dto.PurchaseDurationDto,
    planDurations: List<com.tobevpn.tv.data.remote.dto.PurchaseDurationDto>,
    isRussian: Boolean,
    rubToUsdRate: Double?,
): DurationPriceDisplay {
    fun formatRub(amount: String): String {
        val value = amount.toDoubleOrNull() ?: return "$amount\u20BD"
        val intPart = value.toInt()
        val formatted = if (intPart >= 1000) "%,d".format(intPart).replace(',', ' ') else intPart.toString()
        return "$formatted\u20BD"
    }

    fun formatUsd(amount: String): String {
        val value = amount.toDoubleOrNull() ?: return "$$amount"
        return "$%.2f".format(Locale.US, value)
    }

    fun formatStars(amount: String): String {
        val value = amount.toDoubleOrNull() ?: return "$amount \u2B50"
        return "${value.toInt()} \u2B50"
    }

    fun formatAmount(currency: String, amount: String): String = when (currency.uppercase()) {
        "RUB" -> if (!isRussian) {
            val rubValue = amount.toDoubleOrNull()
            if (rubValue != null && rubToUsdRate != null) {
                "$%.2f".format(Locale.US, rubValue * rubToUsdRate)
            } else {
                formatRub(amount)
            }
        } else {
            formatRub(amount)
        }
        "USD" -> formatUsd(amount)
        "XTR" -> formatStars(amount)
        else -> "$amount $currency".trim()
    }

    val preferredCurrencies = if (isRussian) {
        listOf("RUB", "USD", "XTR")
    } else {
        listOf("USD", "RUB", "XTR")
    }
    val resolved = resolvePurchasePrice(duration, preferredCurrencies, planDurations)
        ?: return DurationPriceDisplay(finalPrice = "XXX")
    return DurationPriceDisplay(
        finalPrice = formatAmount(resolved.currency, resolved.finalAmount),
        originalPrice = resolved.originalAmount
            .takeIf { resolved.hasDiscount }
            ?.let { formatAmount(resolved.currency, it) },
        discountPercent = resolved.discountPercent.takeIf { resolved.hasDiscount } ?: 0,
    )
}

private fun planKey(days: Int): String = when (days) {
    1 -> "day"
    7 -> "week"
    30 -> "month"
    90 -> "3month"
    365 -> "year"
    else -> "d$days"
}

private fun sameTariffName(current: String?, selected: String?): Boolean {
    val currentName = normalizeTariffName(current)
    val selectedName = normalizeTariffName(selected)
    if (currentName.isBlank() || selectedName.isBlank()) return false
    return currentName == selectedName ||
        currentName.startsWith("$selectedName ") ||
        selectedName.startsWith("$currentName ")
}

private fun normalizeTariffName(value: String?): String {
    return value
        ?.trim()
        ?.lowercase(Locale.ROOT)
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()
}

@Composable
private fun planTitle(days: Int): String = when (days) {
    1 -> stringResource(R.string.plan_day)
    7 -> stringResource(R.string.plan_week)
    30 -> stringResource(R.string.plan_month)
    90 -> stringResource(R.string.plan_3month)
    365 -> stringResource(R.string.plan_year)
    else -> "$days"
}

@Composable
private fun currentPlanUi(authState: AuthState): CurrentPlanUi {
    return when (authState) {
        AuthState.Unauthenticated -> CurrentPlanUi(
            title = stringResource(R.string.plan_free),
            subtitle = AnnotatedString(stringResource(R.string.sign_in_required_hint)),
            accentColor = VpnOrange,
        )
        is AuthState.Authenticated -> {
            val serverPlanName = authState.planDisplayName?.takeIf {
                it.isNotBlank() && authState.plan != UserPlan.EXPIRED
            }
            val activeSubtitle = authState.planExpiresAt?.let { expiresAt ->
                val date = formatDate(expiresAt)
                val text = stringResource(R.string.plan_active_until, date)
                textWithAccentedDate(
                    text = text,
                    date = date,
                    dateColor = subscriptionExpiryDateColor(
                        expiresAtMillis = expiresAt,
                        normalColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                )
            } ?: AnnotatedString("")
            when (authState.plan) {
                UserPlan.PAID -> CurrentPlanUi(
                    title = serverPlanName ?: stringResource(R.string.plan_unknown_name),
                    subtitle = activeSubtitle,
                    accentColor = VpnGreen,
                )
                UserPlan.ADMIN -> CurrentPlanUi(
                    title = serverPlanName ?: stringResource(R.string.plan_unknown_name),
                    subtitle = activeSubtitle,
                    accentColor = VpnGreen,
                )
                UserPlan.EXPIRED -> CurrentPlanUi(
                    title = stringResource(R.string.plan_expired),
                    subtitle = AnnotatedString(
                        if (LocalExternalPurchasesAllowed.current) {
                            stringResource(R.string.renew_in_bot)
                        } else {
                            paymentUnavailableMessage()
                        },
                    ),
                    accentColor = VpnRed,
                )
                UserPlan.FREE_TRIAL -> CurrentPlanUi(
                    title = serverPlanName ?: stringResource(R.string.plan_free),
                    subtitle = if (authState.planExpiresAt != null) {
                        activeSubtitle
                    } else {
                        AnnotatedString(stringResource(R.string.plan_limited_traffic))
                    },
                    accentColor = VpnOrange,
                )
            }
        }
    }
}

private fun formatDate(epochMillis: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
    sdf.timeZone = TimeZone.getDefault()
    return sdf.format(Date(epochMillis))
}

/** Shows [content] only if it fits whole in the height it is given; else nothing (and no space). */
@Composable
private fun FitOrHide(content: @Composable () -> Unit) {
    androidx.compose.ui.layout.Layout(content = content) { measurables, constraints ->
        val placeables = measurables.map {
            it.measure(constraints.copy(minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
        }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        if (height > constraints.maxHeight) {
            layout(0, 0) {}
        } else {
            layout(placeables.maxOfOrNull { it.width } ?: 0, height) {
                placeables.forEach { it.place(0, 0) }
            }
        }
    }
}
