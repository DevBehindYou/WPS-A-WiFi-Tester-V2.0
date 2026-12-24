package com.wpsa.tester.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.SupplicantState
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

// Verified against Android SDK 36 android.net.wifi.WifiInfo constants (API 31+; DPP is API 33+).
internal const val WIFI_SECURITY_UNKNOWN = -1
internal const val WIFI_SECURITY_OPEN = 0
internal const val WIFI_SECURITY_WEP = 1
internal const val WIFI_SECURITY_PSK = 2
internal const val WIFI_SECURITY_EAP = 3
internal const val WIFI_SECURITY_SAE = 4
internal const val WIFI_SECURITY_EAP_WPA3_ENTERPRISE_192_BIT = 5
internal const val WIFI_SECURITY_OWE = 6
internal const val WIFI_SECURITY_WAPI_PSK = 7
internal const val WIFI_SECURITY_WAPI_CERT = 8
internal const val WIFI_SECURITY_EAP_WPA3_ENTERPRISE = 9
internal const val WIFI_SECURITY_OSEN = 10
internal const val WIFI_SECURITY_PASSPOINT_R1_R2 = 11
internal const val WIFI_SECURITY_PASSPOINT_R3 = 12
internal const val WIFI_SECURITY_DPP = 13

private const val REDACTED_BSSID = "02:00:00:00:00:00"
private const val ZERO_BSSID = "00:00:00:00:00:00"
private val BSSID_REGEX = Regex("^[0-9a-fA-F]{2}(:[0-9a-fA-F]{2}){5}$")

sealed interface ConnectionSecurityState {
    data object UnsupportedApi : ConnectionSecurityState
    data object Disconnected : ConnectionSecurityState
    data object UnavailableOrRedacted : ConnectionSecurityState
    data class Connected(val bssid: String, val securityType: Int) : ConnectionSecurityState
}

data class ConnectionSnapshot(
    val state: ConnectionSecurityState,
    val checkedAtMs: Long = 0L
)

sealed interface ConnectedSecurityComparison {
    data class Matched(val securityLabel: String) : ConnectedSecurityComparison
    data object DifferentAccessPoint : ConnectedSecurityComparison
    data object Disconnected : ConnectedSecurityComparison
    data object UnsupportedApi : ConnectedSecurityComparison
    data object UnavailableOrRedacted : ConnectedSecurityComparison
}

internal fun normalizeValidBssid(raw: String?): String? {
    val trimmed = raw?.trim() ?: return null
    if (!BSSID_REGEX.matches(trimmed)) return null
    if (trimmed.equals(REDACTED_BSSID, ignoreCase = true)) return null
    if (trimmed.equals(ZERO_BSSID, ignoreCase = true)) return null
    return trimmed.lowercase(Locale.ROOT)
}

internal fun connectedSecurityLabel(
    securityType: Int,
    sdkInt: Int = Build.VERSION.SDK_INT
): String = when (securityType) {
    WIFI_SECURITY_OPEN -> "Open"
    WIFI_SECURITY_WEP -> "WEP"
    WIFI_SECURITY_PSK -> "PSK"
    WIFI_SECURITY_EAP -> "Enterprise"
    WIFI_SECURITY_SAE -> "WPA3 (SAE)"
    WIFI_SECURITY_EAP_WPA3_ENTERPRISE_192_BIT -> "WPA3 Enterprise (192-bit)"
    WIFI_SECURITY_OWE -> "Enhanced Open (OWE)"
    WIFI_SECURITY_WAPI_PSK -> "WAPI PSK"
    WIFI_SECURITY_WAPI_CERT -> "WAPI Cert"
    WIFI_SECURITY_EAP_WPA3_ENTERPRISE -> "WPA3 Enterprise"
    WIFI_SECURITY_OSEN -> "OSEN"
    WIFI_SECURITY_PASSPOINT_R1_R2 -> "Passpoint R1/R2"
    WIFI_SECURITY_PASSPOINT_R3 -> "Passpoint R3"
    WIFI_SECURITY_DPP -> if (sdkInt >= 33) "Easy Connect (DPP)" else "Unknown"
    else -> "Unknown"
}

internal fun mapConnectionState(
    sdkInt: Int,
    wifiEnabled: Boolean,
    hasWifiInfo: Boolean,
    supplicantDisconnected: Boolean,
    rawBssid: String?,
    securityType: Int?
): ConnectionSecurityState {
    if (!wifiEnabled) return ConnectionSecurityState.Disconnected
    if (hasWifiInfo && supplicantDisconnected) return ConnectionSecurityState.Disconnected
    if (sdkInt < 31) return ConnectionSecurityState.UnsupportedApi
    if (!hasWifiInfo) return ConnectionSecurityState.UnavailableOrRedacted
    val validBssid = normalizeValidBssid(rawBssid) ?: return ConnectionSecurityState.UnavailableOrRedacted
    return ConnectionSecurityState.Connected(
        bssid = validBssid,
        securityType = securityType ?: WIFI_SECURITY_UNKNOWN
    )
}

internal fun compareConnectionSecurity(
    selectedBssid: String?,
    connectionState: ConnectionSecurityState,
    sdkInt: Int = Build.VERSION.SDK_INT
): ConnectedSecurityComparison = when (connectionState) {
    ConnectionSecurityState.UnsupportedApi -> ConnectedSecurityComparison.UnsupportedApi
    ConnectionSecurityState.Disconnected -> ConnectedSecurityComparison.Disconnected
    ConnectionSecurityState.UnavailableOrRedacted -> ConnectedSecurityComparison.UnavailableOrRedacted
    is ConnectionSecurityState.Connected -> {
        val target = normalizeValidBssid(selectedBssid)
        val current = normalizeValidBssid(connectionState.bssid)
        when {
            target == null || current == null -> ConnectedSecurityComparison.UnavailableOrRedacted
            target != current -> ConnectedSecurityComparison.DifferentAccessPoint
            else -> ConnectedSecurityComparison.Matched(
                connectedSecurityLabel(connectionState.securityType, sdkInt)
            )
        }
    }
}

internal class CurrentWifiTracker {
    private val observations = linkedMapOf<Any, ConnectionSecurityState>()
    private var currentKey: Any? = null
    private var currentState: ConnectionSecurityState = ConnectionSecurityState.Disconnected

    fun seed(key: Any?, state: ConnectionSecurityState, checkedAtMs: Long): ConnectionSnapshot {
        currentKey = key
        currentState = state
        if (key != null) {
            observations[key] = state
        }
        return ConnectionSnapshot(currentState, checkedAtMs)
    }

    /**
     * Records a network event and updates the current snapshot only when [isPrimary] is true.
     * Secondary callbacks are cached solely in case that network is later promoted to primary.
     */
    fun onNetworkChanged(
        key: Any,
        state: ConnectionSecurityState,
        isPrimary: Boolean,
        checkedAtMs: Long
    ): ConnectionSnapshot? {
        observations[key] = state
        if (!isPrimary) return null
        currentKey = key
        currentState = state
        return ConnectionSnapshot(currentState, checkedAtMs)
    }

    /**
     * Handles loss of [key]. Losing a secondary network never alters the current snapshot.
     * Losing the primary promotes [nextPrimaryKey] if one exists, or resolves to [fallbackState].
     */
    fun onNetworkLost(
        key: Any,
        nextPrimaryKey: Any?,
        fallbackState: ConnectionSecurityState,
        checkedAtMs: Long
    ): ConnectionSnapshot? {
        observations.remove(key)
        if (key != currentKey) return null
        return if (nextPrimaryKey != null) {
            currentKey = nextPrimaryKey
            val cached = observations[nextPrimaryKey]
            currentState = if (cached is ConnectionSecurityState.Connected) cached else fallbackState
            observations[nextPrimaryKey] = currentState
            ConnectionSnapshot(currentState, checkedAtMs)
        } else {
            currentKey = null
            currentState = fallbackState
            ConnectionSnapshot(currentState, checkedAtMs)
        }
    }

    fun resolveLostFallback(
        lostState: ConnectionSecurityState?,
        observedState: ConnectionSecurityState
    ): ConnectionSecurityState {
        if (observedState !is ConnectionSecurityState.Connected) return observedState
        val lostBssid = (lostState as? ConnectionSecurityState.Connected)?.let { normalizeValidBssid(it.bssid) }
        val observedBssid = normalizeValidBssid(observedState.bssid)
        // If WifiManager still briefly reports the BSSID whose Network was just lost, treat it as disconnected.
        return if (lostBssid != null && lostBssid == observedBssid) {
            ConnectionSecurityState.Disconnected
        } else {
            observedState
        }
    }

    fun stateFor(key: Any): ConnectionSecurityState? = observations[key]
    fun currentNetworkKey(): Any? = currentKey
}

@Singleton
class WifiConnectionReader @Inject constructor(@ApplicationContext context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifi = context.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @Suppress("DEPRECATION")
    fun observe(): ConnectionSnapshot {
        val checkedAt = SystemClock.elapsedRealtime()
        val state = try {
            toConnectionState(wifi.connectionInfo)
        } catch (_: SecurityException) {
            ConnectionSecurityState.UnavailableOrRedacted
        } catch (_: RuntimeException) {
            ConnectionSecurityState.UnavailableOrRedacted
        }
        return ConnectionSnapshot(state = state, checkedAtMs = checkedAt)
    }

    @SuppressLint("MissingPermission")
    fun changes(): Flow<ConnectionSnapshot> = callbackFlow {
        val tracker = CurrentWifiTracker()
        val lock = Any()
        val initialPrimary = primaryWifiNetwork()
        val initialSnapshot = observe()
        synchronized(lock) {
            tracker.seed(initialPrimary, initialSnapshot.state, initialSnapshot.checkedAtMs)
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val callback = if (Build.VERSION.SDK_INT >= 31) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    handleEvent(network, callbackInfo = null)
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    handleEvent(network, callbackInfo = caps.transportInfo as? WifiInfo)
                }

                override fun onLost(network: Network) {
                    handleLoss(network)
                }

                override fun onUnavailable() {
                    val primary = primaryWifiNetwork()
                    val snapshot = synchronized(lock) {
                        if (primary == null && tracker.currentNetworkKey() == null) {
                            tracker.seed(null, ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime())
                        } else null
                    }
                    if (snapshot != null) trySend(snapshot)
                }

                private fun handleEvent(network: Network, callbackInfo: WifiInfo?) {
                    val primary = primaryWifiNetwork()
                    val isPrimary = primary != null && network == primary
                    val checkedAt = SystemClock.elapsedRealtime()
                    val eventState = if (callbackInfo != null) {
                        toConnectionState(callbackInfo)
                    } else if (isPrimary) {
                        observe().state
                    } else {
                        null
                    }
                    val update = synchronized(lock) {
                        if (primary == null) {
                            // VPN or no-internet Wi-Fi: use the same WifiManager primary read as observe().
                            tracker.seed(null, observe().state, checkedAt)
                        } else if (eventState != null) {
                            tracker.onNetworkChanged(network, eventState, isPrimary = isPrimary, checkedAtMs = checkedAt)
                        } else {
                            null
                        }
                    }
                    if (update != null) trySend(update)
                }

                private fun handleLoss(network: Network) {
                    val nextPrimary = primaryWifiNetwork()
                    val checkedAt = SystemClock.elapsedRealtime()
                    val observed = observe().state
                    val update = synchronized(lock) {
                        val lostState = tracker.stateFor(network)
                        val fallback = if (nextPrimary != null) {
                            observed
                        } else {
                            tracker.resolveLostFallback(lostState, observed)
                        }
                        if (tracker.currentNetworkKey() == null && nextPrimary == null) {
                            tracker.seed(null, fallback, checkedAt)
                        } else {
                            tracker.onNetworkLost(network, nextPrimary, fallback, checkedAt)
                        }
                    }
                    if (update != null) trySend(update)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val primary = primaryWifiNetwork()
                    val checkedAt = SystemClock.elapsedRealtime()
                    val observed = observe().state
                    val update = synchronized(lock) {
                        if (primary == null) {
                            tracker.seed(null, observed, checkedAt)
                        } else {
                            tracker.onNetworkChanged(network, observed, isPrimary = network == primary, checkedAtMs = checkedAt)
                        }
                    }
                    if (update != null) trySend(update)
                }

                override fun onLost(network: Network) {
                    val nextPrimary = primaryWifiNetwork()
                    val checkedAt = SystemClock.elapsedRealtime()
                    val observed = observe().state
                    val update = synchronized(lock) {
                        val fallback = if (nextPrimary != null) observed else tracker.resolveLostFallback(tracker.stateFor(network), observed)
                        if (tracker.currentNetworkKey() == null && nextPrimary == null) {
                            tracker.seed(null, fallback, checkedAt)
                        } else {
                            tracker.onNetworkLost(network, nextPrimary, fallback, checkedAt)
                        }
                    }
                    if (update != null) trySend(update)
                }

                override fun onUnavailable() {
                    if (primaryWifiNetwork() == null) {
                        val snapshot = synchronized(lock) {
                            tracker.seed(null, ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime())
                        }
                        trySend(snapshot)
                    }
                }
            }
        }

        val registered = try {
            cm.registerNetworkCallback(request, callback)
            true
        } catch (_: SecurityException) {
            trySend(ConnectionSnapshot(ConnectionSecurityState.UnavailableOrRedacted, SystemClock.elapsedRealtime()))
            false
        } catch (_: RuntimeException) {
            trySend(ConnectionSnapshot(ConnectionSecurityState.UnavailableOrRedacted, SystemClock.elapsedRealtime()))
            false
        }

        awaitClose {
            if (registered) {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: IllegalArgumentException) {
                    // Already unregistered.
                }
            }
        }
    }

    private fun primaryWifiNetwork(): Network? {
        return try {
            val active = cm.activeNetwork ?: return null
            val caps = cm.getNetworkCapabilities(active) ?: return null
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) &&
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            ) {
                active
            } else {
                null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: RuntimeException) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun toConnectionState(info: WifiInfo?): ConnectionSecurityState {
        val securityType = if (Build.VERSION.SDK_INT >= 31 && info != null) {
            info.currentSecurityType
        } else {
            null
        }
        return mapConnectionState(
            sdkInt = Build.VERSION.SDK_INT,
            wifiEnabled = wifi.isWifiEnabled,
            hasWifiInfo = info != null,
            supplicantDisconnected = info?.supplicantState == SupplicantState.DISCONNECTED,
            rawBssid = info?.bssid,
            securityType = securityType
        )
    }
}
