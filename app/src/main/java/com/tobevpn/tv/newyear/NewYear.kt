package com.tobevpn.tv.newyear

import android.content.Context
import android.content.SharedPreferences
import com.tobevpn.tv.BuildConfig
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The New Year decor on the TV (the phone's NewYear, lighter): on by itself from
 * 1 December to 14 January, unless turned off in Settings. Everything seasonal
 * asks only this object. The dates go by the server's clock, so moving the TV's
 * clock moves neither the countdown nor the holidays.
 *
 * Debug builds show the decor any day (the countdown and the summary still go
 * by the real dates; a long press on the chip opens the summary to try it).
 */
object NewYear {
    data class State(
        /** The user's switch (on unless turned off). */
        val enabled: Boolean = true,
        /** The decor shows now: the switch on and inside the holidays. */
        val active: Boolean = false,
    )

    private const val PREFS = "newyear"
    private const val KEY_DECOR = "decor"
    private const val KEY_OFFSET = "server_offset"
    private const val KEY_OFFER = "offer_year"
    private const val WINDOW_END_DAY_IN_JANUARY = 14

    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Whether the frost shows now, as Compose state (read while drawing). */
    val decorOn = androidx.compose.runtime.mutableStateOf(false)

    fun init(context: Context) {
        if (prefs != null) return
        appContext = context.applicationContext
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        savedOffset = prefs?.getLong(KEY_OFFSET, 0L) ?: 0L
        refresh()
    }

    // ---- The server's time: each answer from the app's server carries it (the
    // Date header), tied to the time since boot, which no clock change touches.
    @Volatile private var anchorServer = 0L
    @Volatile private var anchorElapsed = 0L
    @Volatile private var savedOffset = 0L

    fun nowMillis(): Long =
        if (anchorElapsed != 0L) anchorServer + (android.os.SystemClock.elapsedRealtime() - anchorElapsed)
        else System.currentTimeMillis() + savedOffset

    fun nowCalendar(): Calendar = Calendar.getInstance().apply { timeInMillis = nowMillis() }

    fun learnServerTime(serverMillis: Long) {
        if (serverMillis <= 0L) return
        anchorServer = serverMillis
        anchorElapsed = android.os.SystemClock.elapsedRealtime()
        val offset = serverMillis - System.currentTimeMillis()
        if (kotlin.math.abs(offset - savedOffset) > 5_000L) {
            val far = kotlin.math.abs(offset - savedOffset) > 60_000L
            savedOffset = offset
            prefs?.edit()?.putLong(KEY_OFFSET, offset)?.apply()
            if (far) android.os.Handler(android.os.Looper.getMainLooper()).post { refresh() }
        }
    }

    /** Debug builds: the decor any day of the year. */
    internal val preview get() = BuildConfig.DEBUG

    fun inWindow(now: Calendar = nowCalendar()): Boolean {
        if (preview) return true
        val month = now.get(Calendar.MONTH)
        return month == Calendar.DECEMBER ||
            (month == Calendar.JANUARY && now.get(Calendar.DAY_OF_MONTH) <= WINDOW_END_DAY_IN_JANUARY)
    }

    /** The year's summary: 1–14 January, for the year just gone. */
    fun summaryShown(now: Calendar = nowCalendar()): Boolean =
        now.get(Calendar.MONTH) == Calendar.JANUARY &&
            now.get(Calendar.DAY_OF_MONTH) <= WINDOW_END_DAY_IN_JANUARY

    fun summaryYear(now: Calendar = nowCalendar()): Int =
        if (now.get(Calendar.MONTH) == Calendar.JANUARY) now.get(Calendar.YEAR) - 1 else now.get(Calendar.YEAR)

    /** Midnight of the coming 1 January, local time. */
    fun nextNewYear(now: Calendar = nowCalendar()): Long {
        val c = Calendar.getInstance()
        c.clear()
        c.set(now.get(Calendar.YEAR) + 1, Calendar.JANUARY, 1, 0, 0, 0)
        return c.timeInMillis
    }

    /** Whole days left until the New Year, counting today. */
    fun daysToNewYear(nowMillis: Long = nowMillis()): Int =
        maxOf(1, Math.ceil((nextNewYear() - nowMillis) / 86_400_000.0).toInt())

    /**
     * As on the phone: in December a signed-in user with a paid plan is asked
     * once a season to turn the New Year mood on, here when it is not fully on
     * (the decor switched off, or the light theme: the decor is made for the
     * dark one). Debug builds: any month.
     */
    fun offerDue(paid: Boolean, lightTheme: Boolean, now: java.util.Calendar = nowCalendar()): Boolean {
        val p = prefs ?: return false
        if (!paid || (state.value.enabled && !lightTheme)) return false
        if (!preview && now.get(Calendar.MONTH) != Calendar.DECEMBER) return false
        return p.getInt(KEY_OFFER, 0) != offerSeason(now)
    }

    private fun offerSeason(now: Calendar = nowCalendar()): Int =
        Calendar.getInstance().apply { timeInMillis = nextNewYear(now) }.get(Calendar.YEAR)

    fun markOfferAnswered() {
        prefs?.edit()?.putInt(KEY_OFFER, offerSeason())?.apply()
    }

    /** Accepting: the decor on (the dark theme is set by the caller). */
    fun acceptOffer() {
        markOfferAnswered()
        setEnabled(true)
    }

    fun refresh() {
        val p = prefs ?: return
        val enabled = p.getString(KEY_DECOR, null) != "off"
        _state.value = State(enabled = enabled, active = enabled && inWindow())
        decorOn.value = _state.value.active
        if (decorOn.value) appContext?.let { FrostAtlas.ensure(it) }
    }

    fun setEnabled(enabled: Boolean) {
        prefs?.edit()?.putString(KEY_DECOR, if (enabled) "on" else "off")?.apply()
        refresh()
    }
}
