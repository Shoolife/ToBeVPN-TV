package com.tobevpn.tv.presentation.servers

import com.tobevpn.tv.domain.model.Server
import com.tobevpn.tv.domain.model.ServerProtocol
import com.tobevpn.tv.presentation.serverDisplayName
import java.util.Locale

/**
 * The id a selection is saved under: the profile's own id, unique within the
 * list (see [assignStandardServerIds]).
 */
fun stableServerId(server: Server): String = server.id

/**
 * The id as it was before profiles sharing an address were told apart:
 * `address:port:sni`, Hysteria2 with "hy2:" in front. Selections saved then
 * keep working (see [resolveSelectedServer]).
 */
internal fun legacyStandardServerId(server: Server): String =
    (if (server.protocol == ServerProtocol.HYSTERIA2) "hy2:" else "") +
        "${server.address}:${server.port}:${server.sni}"

private fun legacyIdMatches(server: Server, selectedId: String): Boolean =
    legacyStandardServerId(server) == selectedId ||
        "${server.address}:${server.port}:${server.sni}" == selectedId ||
        server.uuid == selectedId

/** A profile renamed since its id was saved: the same address, port, SNI and route. */
private fun samePlaceAs(server: Server, selectedId: String): Boolean =
    selectedId.startsWith("${legacyStandardServerId(server)}:${vlessRouteId(server)}:")

/**
 * Ids for the profiles, one per profile, unique in the list, as on the phone:
 * `address:port:sni:route:name` ("hy2:" in front for Hysteria2). `route` is
 * the VLESS route id (the UUID's 7th and 8th bytes, Xray's `vlessRoute`; 0
 * for Hysteria2). Profiles on one host — the same address, port and SNI —
 * are told apart by their route and name, never replace one another in the
 * cache, and a choice of one never lands on the other. Exact duplicates get
 * a number.
 */
fun assignStandardServerIds(servers: List<Server>): List<Server> {
    val used = HashMap<String, Int>()
    return servers.map { server ->
        val base = listOf(
            legacyStandardServerId(server),
            vlessRouteId(server).toString(),
            server.name.trim().replace(Regex("\\s+"), " "),
        ).joinToString(":")
        val n = used.merge(base, 1, Int::plus) ?: 1
        server.copy(id = if (n == 1) base else "$base~$n")
    }
}

/** The VLESS route id: the UUID's 7th–8th bytes as a big-endian number (Xray's `vlessRoute`). */
internal fun vlessRouteId(server: Server): Int {
    if (server.protocol != ServerProtocol.VLESS) return 0
    val groups = server.uuid.trim().split('-')
    if (groups.size != 5 || groups[2].length != 4) return 0
    return groups[2].toIntOrNull(16) ?: 0
}

/**
 * Durable identity of a panel entry. Some special profiles rotate their
 * endpoint while retaining the same user-facing name; using only endpoint ID
 * makes a manual selection disappear after the next profile refresh.
 */
fun serverSelectionKey(server: Server): String =
    serverDisplayName(server.name, server.country)
        .trim()
        .replace(Regex("\\s+"), " ")
        .lowercase(Locale.ROOT)

fun isSelectedServer(
    server: Server,
    selectedId: String?,
    selectedKey: String?,
): Boolean {
    // One profile on its own can't tell a shared address or name from its
    // own: where the list is at hand, ask [resolveSelectedServer] instead.
    val idMatches = selectedId != null && (server.id == selectedId || legacyIdMatches(server, selectedId))
    val keyMatches = selectedKey != null && serverSelectionKey(server) == selectedKey
    return if (selectedId != null && selectedKey != null) idMatches && keyMatches else idMatches || keyMatches
}

/**
 * The one profile a saved selection means, or null. The list, Home and the
 * connection all ask this, so the profile shown selected is the one connected.
 * The exact id first; then an id saved before profiles sharing an address
 * were told apart, narrowed by the saved name when it fits several; then the
 * saved name alone (the address changed); then the same place under a new
 * name. Nothing that still fits several profiles is guessed at.
 */
fun resolveSelectedServer(
    servers: List<Server>,
    selectedId: String?,
    selectedKey: String?,
    allowFallback: Boolean,
): Server? {
    val available = servers.filter { it.isAvailable }
    if (selectedId == null && selectedKey == null) {
        return available.firstOrNull().takeIf { allowFallback }
    }
    return exactSelection(available, selectedId, selectedKey)
        ?: available.firstOrNull().takeIf { allowFallback }
}

private fun exactSelection(servers: List<Server>, selectedId: String?, selectedKey: String?): Server? {
    if (selectedId != null) {
        servers.firstOrNull { it.id == selectedId }?.let { return it }
    }
    val byKey = { list: List<Server> -> list.filter { selectedKey != null && serverSelectionKey(it) == selectedKey } }
    if (selectedId != null) {
        val legacy = servers.filter { legacyIdMatches(it, selectedId) }
        when {
            legacy.size == 1 -> return legacy.single()
            legacy.size > 1 -> return byKey(legacy).singleOrNull()
        }
    }
    // Its name, if only one profile has it (the profile moved)...
    byKey(servers).singleOrNull()?.let { return it }
    // ...else the same place under a new name, if only one is there.
    if (selectedId != null) {
        return servers.filter { samePlaceAs(it, selectedId) }.singleOrNull()
    }
    return null
}

/**
 * Before the explicit end-to-end Xray check the panel's order stays, but
 * servers already known to be unavailable (a failed quick ping) go to the
 * bottom at once, as after the check. Afterwards confirmed profiles are
 * placed first by real delay, unmeasured entries follow them, and
 * failed/offline profiles stay at the bottom.
 */
fun sortVerifiedServersForDisplay(
    servers: List<Server>,
    pingsMeasured: Boolean,
): List<Server> {
    if (!pingsMeasured) {
        val (down, up) = servers.partition { !it.isAvailable || it.ping < 0L }
        return up + down
    }
    return servers.withIndex()
        .sortedWith(
            compareBy<IndexedValue<Server>> { indexed ->
                when {
                    !indexed.value.isAvailable || indexed.value.ping < 0L -> 2
                    indexed.value.ping == 0L -> 1
                    else -> 0
                }
            }.thenBy { indexed ->
                indexed.value.ping.takeIf { it > 0L } ?: Long.MAX_VALUE
            }.thenBy(IndexedValue<Server>::index),
        )
        .map(IndexedValue<Server>::value)
}

/**
 * Compose list identity must not include asynchronously enriched country or
 * ping metadata, otherwise TV focus is recreated while the user presses OK.
 */
internal fun serverListItemKey(server: Server): String = listOf(
    serverSelectionKey(server),
    server.address,
    server.port.toString(),
    server.uuid,
    server.sni,
    server.publicKey,
    server.shortId,
    server.protocol.name,
).joinToString("|")
