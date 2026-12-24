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

@Singleton
class WifiConnectionReader @Inject constructor(@ApplicationContext context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifi = context.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @Suppress("DEPRECATION")
    fun observe(): ConnectionSnapshot {
        val checkedAt = SystemClock.elapsedRealtime()
        val state = try {
            val info = wifi.connectionInfo
            toConnectionState(info)
        } catch (_: SecurityException) {
            ConnectionSecurityState.UnavailableOrRedacted
        } catch (_: RuntimeException) {
            ConnectionSecurityState.UnavailableOrRedacted
        }
        return ConnectionSnapshot(state = state, checkedAtMs = checkedAt)
    }

    @SuppressLint("MissingPermission")
    fun changes(): Flow<ConnectionSnapshot> = callbackFlow {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        val activeWifiNetworks = mutableSetOf<Network>()

        val callback = if (Build.VERSION.SDK_INT >= 31) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    activeWifiNetworks.add(network)
                    trySend(observe())
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    activeWifiNetworks.add(network)
                    val info = caps.transportInfo as? WifiInfo
                    val snapshot = if (info != null) {
                        ConnectionSnapshot(toConnectionState(info), SystemClock.elapsedRealtime())
                    } else {
                        observe()
                    }
                    trySend(snapshot)
                }

                override fun onLost(network: Network) {
                    activeWifiNetworks.remove(network)
                    val resolved = if (activeWifiNetworks.isEmpty()) {
                        ConnectionSnapshot(ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime())
                    } else {
                        observe()
                    }
                    trySend(resolved)
                }

                override fun onUnavailable() {
                    trySend(ConnectionSnapshot(ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime()))
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    activeWifiNetworks.add(network)
                    trySend(observe())
                }

                override fun onLost(network: Network) {
                    activeWifiNetworks.remove(network)
                    if (activeWifiNetworks.isEmpty()) {
                        trySend(ConnectionSnapshot(ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime()))
                    } else {
                        trySend(observe())
                    }
                }

                override fun onUnavailable() {
                    trySend(ConnectionSnapshot(ConnectionSecurityState.Disconnected, SystemClock.elapsedRealtime()))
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
