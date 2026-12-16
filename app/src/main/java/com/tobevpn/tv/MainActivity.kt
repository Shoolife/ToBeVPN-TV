package com.tobevpn.tv

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewConfiguration
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import androidx.core.content.ContextCompat
import com.tobevpn.tv.data.local.PrefsDataStore
import com.tobevpn.tv.data.local.dao.SessionDao
import com.tobevpn.tv.data.repository.AuthRepository
import com.tobevpn.tv.domain.model.AppThemeMode
import com.tobevpn.tv.presentation.navigation.AppNavHost
import com.tobevpn.tv.vpn.VpnConnectionManager
import dagger.Lazy
import com.tobevpn.tv.presentation.splash.SplashScreen
import com.tobevpn.tv.presentation.theme.ToBeVPNTvTheme
import com.tobevpn.tv.update.UpdateBannerCheck
import com.tobevpn.tv.update.UpdateBannerHost
import com.tobevpn.tv.update.MandatoryUpdateGate
import com.tobevpn.tv.billing.LocalExternalPurchasesAllowed
import com.tobevpn.tv.billing.LocalPlayBillingCountry
import com.tobevpn.tv.billing.PlayBillingCountry
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private var appNavController: NavHostController? = null
    private var backPressActive = false
    private var longBackHandled = false
    private var suppressTrailingBackEvents = false
    private var suppressActivationKeyEvents = false
    private val longBackRunnable = Runnable {
        if (backPressActive && !longBackHandled) {
            longBackHandled = returnToNavigationRoot()
        }
    }
    private val clearBackSuppressionRunnable = Runnable {
        suppressTrailingBackEvents = false
    }
    private val clearActivationSuppressionRunnable = Runnable {
        suppressActivationKeyEvents = false
    }

    @Inject
    lateinit var prefsDataStore: PrefsDataStore

    @Inject
    lateinit var sessionDao: SessionDao

    @Inject
    lateinit var authRepositoryLazy: Lazy<AuthRepository>

    @Inject
    lateinit var connectionManagerLazy: Lazy<VpnConnectionManager>

    @Inject
    lateinit var playBillingCountry: PlayBillingCountry

    @SuppressLint("GestureBackNavigation")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isActivationKey(event.keyCode) && suppressActivationKeyEvents) {
            // Holding OK/Enter on an on-screen Back button can leave repeat
            // events in flight after Home receives focus. Swallow the entire
            // tail so it cannot activate the connect button.
            extendActivationSuppression()
            return true
        }

        if (
            event.action == KeyEvent.ACTION_DOWN &&
            !isActivationKey(event.keyCode) &&
            suppressActivationKeyEvents
        ) {
            clearActivationSuppression()
        }

        if (event.keyCode != KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_DOWN && suppressTrailingBackEvents) {
                clearBackSuppression()
            }
            return super.dispatchKeyEvent(event)
        }

        if (suppressTrailingBackEvents && !backPressActive) {
            // Some TV remotes model one physical hold as several independent
            // Back clicks. Keep swallowing them until the stream has been
            // completely quiet, rather than trusting its first ACTION_UP.
            extendBackSuppression()
            return true
        }

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!backPressActive) {
                    backPressActive = true
                    longBackHandled = false
                    window.decorView.postDelayed(
                        longBackRunnable,
                        ViewConfiguration.getLongPressTimeout().toLong(),
                    )
                }

                // A repeat/long-press flag may arrive before the timer on some
                // remotes, so honour it immediately and cancel the timer.
                if ((event.repeatCount > 0 || event.isLongPress) && !longBackHandled) {
                    window.decorView.removeCallbacks(longBackRunnable)
                    longBackHandled = returnToNavigationRoot()
                }
                return true
            }

            KeyEvent.ACTION_UP -> {
                window.decorView.removeCallbacks(longBackRunnable)
                val wasActive = backPressActive
                backPressActive = false

                if (longBackHandled) {
                    longBackHandled = false
                    armBackSuppression()
                    return true
                }

                if (wasActive) {
                    // Raw key events are consumed above; dispatch exactly one
                    // normal Back request for a short click. The navigation-
                    // level callback below handles both key and system Back.
                    onBackPressedDispatcher.onBackPressed()
                    return true
                }
            }
        }
        return true
    }

    /**
     * Handles every Back source, including predictive/system Back events that
     * never reach [dispatchKeyEvent]. Once navigation lands on its root, a
     * quiet-period guard prevents the tail of a held remote key from exiting
     * the application.
     */
    private fun handleNavigationBack() {
        if (suppressTrailingBackEvents) {
            extendBackSuppression()
            return
        }

        val navController = appNavController
        if (navController?.previousBackStackEntry != null) {
            navController.popBackStack()
            if (navController.previousBackStackEntry == null) {
                armBackSuppression()
            }
            return
        }

        // A short Back click at the graph root follows the normal Android TV
        // convention and returns to the launcher without killing the process
        // (or an active VPN service). A held Back key never reaches this path:
        // dispatchKeyEvent marks it as longBackHandled and consumes ACTION_UP,
        // while the quiet-period guard swallows any trailing remote events.
        moveTaskToBack(true)
    }

    private fun armBackSuppression() {
        suppressTrailingBackEvents = true
        extendBackSuppression()
    }

    private fun extendBackSuppression() {
        window.decorView.removeCallbacks(clearBackSuppressionRunnable)
        window.decorView.postDelayed(
            clearBackSuppressionRunnable,
            BACK_RELEASE_QUIET_PERIOD_MS,
        )
    }

    private fun clearBackSuppression() {
        window.decorView.removeCallbacks(clearBackSuppressionRunnable)
        suppressTrailingBackEvents = false
    }

    private fun armActivationSuppression() {
        suppressActivationKeyEvents = true
        extendActivationSuppression()
    }

    private fun extendActivationSuppression() {
        window.decorView.removeCallbacks(clearActivationSuppressionRunnable)
        window.decorView.postDelayed(
            clearActivationSuppressionRunnable,
            ACTIVATION_RELEASE_QUIET_PERIOD_MS,
        )
    }

    private fun clearActivationSuppression() {
        window.decorView.removeCallbacks(clearActivationSuppressionRunnable)
        suppressActivationKeyEvents = false
    }

    private fun isActivationKey(keyCode: Int): Boolean {
        return keyCode == KeyEvent.KEYCODE_DPAD_CENTER ||
            keyCode == KeyEvent.KEYCODE_ENTER ||
            keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER ||
            keyCode == KeyEvent.KEYCODE_BUTTON_A ||
            keyCode == KeyEvent.KEYCODE_BUTTON_SELECT ||
            keyCode == KeyEvent.KEYCODE_SPACE
    }

    /**
     * A long Back press is a TV shortcut to the first screen in the current
     * navigation graph. For an authenticated session that is the Home screen.
     * Keeping this at the activity level makes the shortcut consistent across
     * every destination; ordinary Back still pops child screens, while the
     * graph root intentionally ignores it.
     */
    private fun returnToNavigationRoot(): Boolean {
        val navController = appNavController ?: return false
        while (navController.previousBackStackEntry != null) {
            if (!navController.popBackStack()) break
        }
        return true
    }

    override fun onDestroy() {
        window.decorView.removeCallbacks(longBackRunnable)
        window.decorView.removeCallbacks(clearBackSuppressionRunnable)
        window.decorView.removeCallbacks(clearActivationSuppressionRunnable)
        appNavController = null
        super.onDestroy()
    }

    private companion object {
        const val BACK_RELEASE_QUIET_PERIOD_MS = 500L
        const val ACTIVATION_RELEASE_QUIET_PERIOD_MS = 1_500L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        var splashFinished by mutableStateOf(false)
        // Home is built underneath the splash once its entrance has played,
        // and the splash fades only over a Home already drawn (it took a
        // weak TV a second or more to build Home after the splash, shown as
        // a black screen).
        var splashSettled by mutableStateOf(false)
        val homeDrawn = java.util.concurrent.atomic.AtomicBoolean(false)
        var startAuthenticated by mutableStateOf<Boolean?>(null)
        var onboardingNeeded by mutableStateOf<Boolean?>(null)

        // The first screen from a quick hint (no database on a clean start,
        // else the last start's answer), not from the encrypted database,
        // whose opening takes seconds on a weak TV box.
        startAuthenticated = com.tobevpn.tv.data.local.StartupHints.quickAuthenticated(this)
        // Sign-in first: nothing for the splash to wait for.
        if (startAuthenticated == false) com.tobevpn.tv.data.local.StartupHints.homeDataReady.set(true)
        lifecycleScope.launch {
            val authRepository = authRepositoryLazy.get()
            val cachedAuthenticated = withContext(Dispatchers.IO) {
                runCatching {
                    sessionDao.getSession()?.authState == "AUTHENTICATED"
                }.getOrDefault(false)
            }
            com.tobevpn.tv.data.local.StartupHints.rememberAuthenticated(this@MainActivity, cachedAuthenticated)
            // Build navigation from local state immediately. Remote device
            // validation must not leave the TV on a blank screen while offline.
            // (Set once: a later answer is followed by navigation itself.)
            if (startAuthenticated == null) {
                startAuthenticated = cachedAuthenticated
                if (!cachedAuthenticated) com.tobevpn.tv.data.local.StartupHints.homeDataReady.set(true)
            }

            withContext(Dispatchers.IO) {
                val linked = authRepository.syncDeviceSessionState().getOrNull()
                when (linked) {
                    true -> {
                        authRepository.syncSubscription()
                    }
                    false -> {
                        connectionManagerLazy.get().stopVpn()
                        authRepository.clearRemoteUnlinkedSession()
                    }
                    null -> {
                        if (cachedAuthenticated) {
                            runCatching { authRepository.syncSubscription() }
                        }
                    }
                }
            }
        }
        lifecycleScope.launch {
            val seen = prefsDataStore.onboardingSeen.first()
            onboardingNeeded = !seen
        }

        playBillingCountry.refresh()

        setContent {
            val externalPurchasesAllowed by playBillingCountry.externalPurchasesAllowed
                .collectAsStateWithLifecycle()
            val playCountry by playBillingCountry.country.collectAsStateWithLifecycle()
            val updateRequired by prefsDataStore.observeUpdateRequired()
                .collectAsStateWithLifecycle(initialValue = false)
            val notificationPermissionPrompted by prefsDataStore.notificationPermissionPrompted
                .collectAsStateWithLifecycle(initialValue = false)
            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) {
                lifecycleScope.launch {
                    prefsDataStore.setNotificationPermissionPrompted()
                }
            }
            LaunchedEffect(notificationPermissionPrompted) {
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !notificationPermissionPrompted &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            val savedThemeMode by prefsDataStore.themeModeOrNull.collectAsStateWithLifecycle(
                initialValue = null,
            )
            val systemThemeMode = if (isSystemInDarkTheme()) AppThemeMode.DARK else AppThemeMode.LIGHT
            val themeMode = savedThemeMode ?: systemThemeMode
            val dataReady = (splashFinished || splashSettled) && startAuthenticated != null && onboardingNeeded != null
            val mainAlpha by animateFloatAsState(
                targetValue = if (dataReady) 1f else 0f,
                animationSpec = tween(400),
                label = "mainAlpha",
            )

            androidx.compose.runtime.LaunchedEffect(updateRequired) {
                if (updateRequired) {
                    // A server minimum-version block also applies to a tunnel
                    // that was already active when the heartbeat discovered it.
                    connectionManagerLazy.get().stopVpn()
                }
            }

            Box(modifier = Modifier.fillMaxSize()) {
                CompositionLocalProvider(
                    LocalExternalPurchasesAllowed provides externalPurchasesAllowed,
                    LocalPlayBillingCountry provides playCountry,
                ) {
                ToBeVPNTvTheme(darkTheme = themeMode == AppThemeMode.DARK) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                    ) {
                        if (dataReady) {
                            val navController = rememberNavController()
                            DisposableEffect(navController) {
                                appNavController = navController
                                onDispose {
                                    if (appNavController === navController) {
                                        appNavController = null
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .alpha(mainAlpha)
                                    .drawWithContent {
                                        drawContent()
                                        homeDrawn.set(true)
                                    },
                            ) {
                                AppNavHost(
                                    navController = navController,
                                    startFromOnboarding = onboardingNeeded == true,
                                    startAuthenticated = startAuthenticated == true,
                                    onScreenBackActivated = ::armActivationSuppression,
                                )
                            }
                            // Declared after NavHost so this callback owns all
                            // activity-level Back sources and can distinguish
                            // an ordinary click from the tail of a held key.
                            BackHandler(onBack = ::handleNavigationBack)
                            // Updater overlay. UpdateBannerCheck triggers the
                            // automatic 7-day GitHub probe; UpdateBannerHost
                            // renders the modal dialog when state != Idle.
                            // Mounted at activity level so it covers any route.
                            if (BuildConfig.IN_APP_UPDATES_ENABLED) {
                                UpdateBannerCheck()
                                // The forced-update dialog on Home owns this
                                // state and must not be stacked under a second
                                // update dialog.
                                if (!updateRequired) {
                                    UpdateBannerHost(modifier = Modifier.alpha(mainAlpha))
                                }
                            }
                        }
                        if (splashFinished) {
                            // Keep the mandatory update overlay inside the same
                            // theme as the rest of the app. Dialog content keeps
                            // the CompositionLocals from its call site, so
                            // mounting it outside ToBeVPNTvTheme made a dark-app
                            // update prompt fall back to Material's light scheme.
                            MandatoryUpdateGate(
                                updateRequired = updateRequired,
                                onQuit = { finishAffinity() },
                            )
                        }
                    }
                }
                }

                if (!splashFinished) {
                    SplashScreen(
                        darkTheme = themeMode == AppThemeMode.DARK,
                        onFinished = { splashFinished = true },
                        onSettled = { splashSettled = true },
                        readyToLeave = {
                            homeDrawn.get() && (
                                com.tobevpn.tv.data.local.StartupHints.homeDataReady.get() ||
                                    onboardingNeeded == true
                                )
                        },
                    )
                }
            }
        }
    }
}
