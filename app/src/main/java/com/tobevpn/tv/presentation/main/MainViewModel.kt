package com.tobevpn.tv.presentation.main

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tobevpn.tv.data.local.PrefsDataStore
import com.tobevpn.tv.data.local.SubscriptionReminderSnooze
import com.tobevpn.tv.data.repository.AuthRepository
import com.tobevpn.tv.data.repository.ServerQualityRepository
import com.tobevpn.tv.data.repository.VpnRepository
import com.tobevpn.tv.domain.model.AuthState
import com.tobevpn.tv.domain.model.ConnectionState
import com.tobevpn.tv.domain.model.Server
import com.tobevpn.tv.domain.model.UsageInfo
import com.tobevpn.tv.presentation.servers.isSelectedServer
import com.tobevpn.tv.presentation.servers.resolveSelectedServer
import com.tobevpn.tv.presentation.servers.serverSelectionKey
import com.tobevpn.tv.presentation.servers.stableServerId
import com.tobevpn.tv.vpn.VpnConnectionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class SelectedServerSnapshot(
    val server: Server?,
    val selectionKey: String?,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val connectionManager: VpnConnectionManager,
    private val vpnRepository: VpnRepository,
    private val authRepository: AuthRepository,
    private val prefsDataStore: PrefsDataStore,
    private val serverQualityRepository: ServerQualityRepository,
) : ViewModel() {

    val connectionState: StateFlow<ConnectionState> = connectionManager.connectionState
    val usageInfo: StateFlow<UsageInfo> = connectionManager.usageInfo
    val sessionTimeSeconds: StateFlow<Long> = connectionManager.sessionTimeSeconds
    val sessionBytes: StateFlow<Long> = connectionManager.sessionBytes

    private val _serverPing = MutableStateFlow<Long>(0)

    private val selectedServerSnapshot: StateFlow<SelectedServerSnapshot> = combine(
        prefsDataStore.serverSelection,
        vpnRepository.observeServers(),
        _serverPing,
    ) { selection, servers, ping ->
        val server = resolveSelectedServer(
            servers = servers,
            selectedId = selection.selectedId,
            selectedKey = selection.selectedKey,
            allowFallback = selection.automatic,
        )
        val selectionKey = server?.let {
            "${if (selection.automatic) "auto" else "manual"}:" +
                (selection.selectedKey ?: selection.selectedId ?: stableServerId(it))
        }
        SelectedServerSnapshot(
            server = server?.copy(ping = if (ping >= 0) ping else server.ping),
            selectionKey = selectionKey,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SelectedServerSnapshot(null, null))

    val currentServer: StateFlow<Server?> = selectedServerSnapshot
        .map { it.server }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** Next traffic limit reset from the current plan, shown under the traffic bar. */
    val trafficResetAt: StateFlow<Long?> = prefsDataStore.trafficResetAt
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val automaticServerSelection: StateFlow<Boolean> = prefsDataStore.automaticServerSelection
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val authState: StateFlow<AuthState> = authRepository.observeAuthState()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthState.Unauthenticated)

    val subscriptionUsageBlocked: StateFlow<Boolean> = authRepository.observeSubscriptionUsageBlocked()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val updateRequired: StateFlow<Boolean> = authRepository.observeUpdateRequired()
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val subscriptionReminderSnooze: StateFlow<SubscriptionReminderSnooze> =
        prefsDataStore.subscriptionReminderSnooze
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000),
                SubscriptionReminderSnooze(),
            )

    private val screenActive = MutableStateFlow(false)

    private var initialized = false
    private var lastSyncTime = 0L

    init {
        viewModelScope.launch {
            authRepository.getOrCreateDeviceId()
            migrateLegacyServerSelection()
            // Start the subscription/server request immediately. Bot account
            // sync may be slow or unavailable and must not postpone learning
            // which VPN endpoints are usable.
            val servers = coroutineScope {
                val serversDeferred = async { vpnRepository.refreshServers() }
                authRepository.syncSubscription()
                runCatching { authRepository.pingHwidOnly() }
                serversDeferred.await().getOrNull().orEmpty()
            }
            ensureAutomaticServerSelected(servers, forceSelection = true)
            lastSyncTime = System.currentTimeMillis()
            initialized = true
        }
        // Periodic block re-check (every 30s) so a ban applied mid-session is
        // picked up without requiring the user to background the app.
        viewModelScope.launch {
            while (true) {
                delay(30_000)
                if (!screenActive.value) continue
                runCatching { authRepository.pingHwidOnly() }
            }
        }
        viewModelScope.launch {
            var lastSnapshot: SelectedServerSnapshot? = null
            selectedServerSnapshot.collect { snapshot ->
                val server = snapshot.server ?: return@collect
                val previous = lastSnapshot
                lastSnapshot = snapshot

                val selectionChanged = previous != null &&
                    previous.selectionKey != snapshot.selectionKey
                if (previous == null || selectionChanged) {
                    _serverPing.value = serverQualityRepository.measurePing(server, force = true)
                }
                if (!selectionChanged) return@collect

                val state = connectionState.value
                val managedServer = connectionManager.currentServer.value
                if ((state is ConnectionState.Connected || state is ConnectionState.Connecting) &&
                    managedServer?.hasSameVpnConfig(server) != true
                ) {
                    connectionManager.switchServer(server)
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                // 60s when idle is enough to keep the ping label fresh without the
                // app firing two TCP probes per minute on a TV that's just sitting on
                // the home screen all day.
                delay(60_000)
                if (!screenActive.value) continue
                if (connectionState.value is ConnectionState.Connected) continue
                val server = currentServer.value ?: continue
                val ping = serverQualityRepository.measurePing(server, force = true)
                _serverPing.value = ping
            }
        }
    }

    private suspend fun ensureAutomaticServerSelected(
        servers: List<Server>,
        forceSelection: Boolean = false,
    ) {
        if (!prefsDataStore.isAutomaticServerSelection()) return
        val selection = prefsDataStore.getServerSelection()
        if (!forceSelection && resolveSelectedServer(
                servers = servers,
                selectedId = selection.selectedId,
                selectedKey = selection.selectedKey,
                allowFallback = false,
            ) != null
        ) {
            return
        }
        val best = serverQualityRepository.selectBestServer(servers) ?: return
        prefsDataStore.setAutomaticSelectedServer(
            id = stableServerId(best),
            key = serverSelectionKey(best),
        )
    }

    private suspend fun selectAutomaticServer(excludeServerId: String? = null): Server? {
        if (!prefsDataStore.isAutomaticServerSelection()) return null
        val best = serverQualityRepository.selectBestServer(
            servers = vpnRepository.getServers(),
            excludeServerId = excludeServerId,
            forceProbe = true,
        ) ?: return null
        prefsDataStore.setAutomaticSelectedServer(
            id = stableServerId(best),
            key = serverSelectionKey(best),
        )
        return best
    }

    /** Backfill the durable key before the first refresh can replace old rows. */
    private suspend fun migrateLegacyServerSelection() {
        val selection = prefsDataStore.getServerSelection()
        val selectedId = selection.selectedId ?: return
        if (selection.selectedKey != null) return
        val cached = vpnRepository.getServers().firstOrNull {
            isSelectedServer(
                server = it,
                selectedId = selectedId,
                selectedKey = null,
            )
        } ?: return
        prefsDataStore.setSelectedServer(
            id = stableServerId(cached),
            key = serverSelectionKey(cached),
        )
    }

    fun toggleConnection() {
        viewModelScope.launch {
            when (connectionState.value) {
                is ConnectionState.Disconnected, is ConnectionState.Error -> {
                    if (prefsDataStore.isUpdateRequired()) return@launch
                    // Refuse to start a tunnel for a blocked subscription.
                    // The UI shows the block dialog reactively off the flag.
                    if (subscriptionUsageBlocked.value) return@launch
                    val selected = currentServer.value ?: return@launch
                    val automatic = prefsDataStore.isAutomaticServerSelection()
                    if (!automatic && !selected.isAvailable) return@launch
                    // VpnConnectionManager is the single authority for the access
                    // check, the fresh server list and AUTO selection. Preparing the
                    // same connection here used to perform a second full TCP probe
                    // immediately before the manager repeated it.
                    connectionManager.startVpn(selected)
                }
                is ConnectionState.Connected, is ConnectionState.Connecting -> {
                    connectionManager.stopVpn()
                }
            }
        }
    }

    fun onPause() {
        screenActive.value = false
    }

    /** The New Year offer accepted: the dark theme the decor is made for. */
    fun setDarkThemeForNewYear() {
        viewModelScope.launch { prefsDataStore.setThemeMode(com.tobevpn.tv.domain.model.AppThemeMode.DARK) }
    }

    fun snoozeSubscriptionReminder(expiresAtMillis: Long?) {
        viewModelScope.launch {
            val nowMillis = System.currentTimeMillis()
            prefsDataStore.setSubscriptionReminderSnooze(
                untilMillis = subscriptionReminderSnoozeUntil(nowMillis, expiresAtMillis),
                expiresAtMillis = expiresAtMillis,
            )
        }
    }

    /** Re-sync subscription & servers when app returns to foreground (throttled to 5s). */
    fun onResume() {
        screenActive.value = true
        if (!initialized) return
        val now = System.currentTimeMillis()
        if (now - lastSyncTime < 5_000) return
        lastSyncTime = now
        viewModelScope.launch {
            val isActive = connectionState.value is ConnectionState.Connected ||
                connectionState.value is ConnectionState.Connecting
            if (isActive) {
                authRepository.syncSubscription(overwriteUsage = false)
                runCatching { authRepository.pingHwidOnly() }
                return@launch
            }
            val servers = coroutineScope {
                val serversDeferred = async { vpnRepository.refreshServers() }
                authRepository.syncSubscription(overwriteUsage = true)
                runCatching { authRepository.pingHwidOnly() }
                serversDeferred.await().getOrNull().orEmpty()
            }
            ensureAutomaticServerSelected(servers)
        }
    }

    fun getVpnPermissionIntent(activity: Activity): Intent? {
        return VpnService.prepare(activity)
    }
}
