package com.tobevpn.tv.data.local

import android.content.Context

/**
 * Plain (not secret) facts the start can use before the encrypted database
 * is open: opening it costs a key derivation that takes seconds on a weak TV
 * box, and the first screen waited for it (a long black screen after the
 * splash, longest on a clean start).
 */
object StartupHints {
    /**
     * Home has what it shows (signed in, the server chosen): only then does
     * the splash leave, so Home appears filled in, not with placeholders.
     * Screens with nothing to load (sign-in, onboarding) set it at once.
     */
    val homeDataReady = java.util.concurrent.atomic.AtomicBoolean(false)

    const val PREFS = "startup_hints"
    /** The database file has passed the once-only compatibility check. */
    const val CIPHER_CHECKED = "cipher_checked"
    /** Signed in at the last start (Home or sign-in first). */
    private const val AUTHENTICATED = "authenticated"
    private const val DB_NAME = "tobevpn_tv.db"

    /**
     * Whether to start on Home, known at once: no database yet (a clean
     * start) is never signed in; else the last start's answer, if any. Null:
     * the database has to say. A wrong guess corrects itself: navigation
     * follows the signed-in state as the database reports it.
     */
    fun quickAuthenticated(context: Context): Boolean? {
        if (!context.getDatabasePath(DB_NAME).exists()) return false
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (prefs.contains(AUTHENTICATED)) prefs.getBoolean(AUTHENTICATED, false) else null
    }

    fun rememberAuthenticated(context: Context, authenticated: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(AUTHENTICATED, authenticated).apply()
    }
}
