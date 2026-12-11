package com.tobevpn.tv.newyear

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tobevpn.tv.BuildConfig
import com.tobevpn.tv.R
import kotlinx.coroutines.delay

/**
 * The New Year's chip over Home's cards: in December the days left (the
 * hours, minutes and seconds on the last day), opening Santa's workshop; from 1
 * to 14 January «Ваши итоги 2026 года», opening the year's summary. Debug
 * builds: a long press on OK opens the summary any day, to try it.
 */
@Composable
fun NewYearChip(
    scale: Float,
    onOpenWorkshop: () -> Unit,
    onOpenSummary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var now by remember { mutableLongStateOf(NewYear.nowMillis()) }
    val summary = remember(now / 60_000L) { NewYear.summaryShown() }
    val target = remember { NewYear.nextNewYear() }
    val left = (target - now).coerceAtLeast(0L)
    val lastDay = !summary && left <= 86_400_000L
    LaunchedEffect(lastDay) {
        while (true) {
            delay(if (lastDay) 1000 else 30_000)
            now = NewYear.nowMillis()
        }
    }
    val (emoji, label) = if (summary) {
        "🎁" to stringResource(R.string.year_summary_chip_long, NewYear.summaryYear())
    } else {
        val short = if (lastDay) {
            val s = left / 1000
            "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
        } else {
            val days = NewYear.daysToNewYear(now)
            pluralStringResource(R.plurals.newyear_days, days, days)
        }
        "🎄" to stringResource(R.string.newyear_countdown_long, short)
    }
    var focused by remember { mutableStateOf(false) }
    var longPressed by remember { mutableStateOf(false) }
    Surface(
        onClick = if (summary) onOpenSummary else onOpenWorkshop,
        modifier = modifier
            .defaultMinSize(minHeight = 1.dp)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                // Debug builds: a long press on OK opens the summary out of season
                // (and the rest of that press, its letting go included, is not a click).
                val center = event.key == Key.DirectionCenter || event.key == Key.Enter
                when {
                    !BuildConfig.DEBUG || !center -> false
                    event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount >= 1 -> {
                        if (!longPressed) {
                            longPressed = true
                            onOpenSummary()
                        }
                        true
                    }
                    event.type == KeyEventType.KeyUp && longPressed -> {
                        longPressed = false
                        true
                    }
                    else -> false
                }
            },
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(
            (if (focused) 2 else 1).times(scale).dp,
            if (focused) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = (20 * scale).dp, vertical = (9 * scale).dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(emoji, fontSize = (16 * scale).sp)
            Spacer(Modifier.width((10 * scale).dp))
            Text(
                text = label,
                fontSize = (16 * scale).sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            )
        }
    }
}
