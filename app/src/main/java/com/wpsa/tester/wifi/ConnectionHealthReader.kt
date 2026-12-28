package com.wpsa.tester.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.SupplicantState
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-demand, read-only observer for a single Wi-Fi network's association,
 * usable local address availability, and Android internet validation.
 *
 * Uses existing permissions only (ACCESS_NETWORK_STATE, ACCESS_WIFI_STATE,
 * and ACCESS_FINE_LOCATION). Prefers network-scoped WifiInfo from
 * NetworkCapabilities.getTransportInfo() (API 29+) and rechecks both
 * network-scoped and legacy supplicant states after reading LinkProperties.
 * Performs no probes, polling, callbacks, scans, or root commands, and never
 * retains SSIDs, BSSIDs, or raw IP addresses.
 */
@Singleton
class ConnectionHealthReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val wifiManager =
        context.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    fun hasFineLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    @Suppress("DEPRECATION")
    fun observe(): ConnectionHealthSnapshot {
        val checkedAtElapsedMs = SystemClock.elapsedRealtime()
        val checkedAtWallMs = System.currentTimeMillis()
        val cm = connectivityManager
        val wifi = wifiManager
        if (cm == null || wifi == null) {
            return unavailableConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                permissionDenied = false
            )
        }
        return try {
            val wifiEnabledBefore = wifi.isWifiEnabled
            val permittedBefore = hasFineLocationPermission()
            val networkBefore = cm.activeNetwork
            val capsBefore = networkBefore?.let { cm.getNetworkCapabilities(it) }
            val transportWifi = capsBefore?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            val transportCellular = capsBefore?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val transportVpn = capsBefore?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            val hasInternet = capsBefore?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val hasValidated = capsBefore?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val hasCaptivePortal =
                capsBefore?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true

            val transportInfoBefore = extractTransportWifiInfo(capsBefore)
            val legacyInfoBefore = if (wifiEnabledBefore && permittedBefore) wifi.connectionInfo else null

            val isPureWifiDefault = networkBefore != null &&
                capsBefore != null &&
                transportWifi &&
                !transportVpn &&
                !transportCellular

            val linkProperties = if (wifiEnabledBefore && permittedBefore && isPureWifiDefault) {
                cm.getLinkProperties(networkBefore)
            } else {
                null
            }
            val addressSummary = linkProperties?.linkAddresses
                ?.mapNotNull { it.address }
                ?.let { classifyInetAddresses(it) }

            val wifiEnabledAfter = wifi.isWifiEnabled
            val permittedAfter = hasFineLocationPermission()
            val networkAfter = cm.activeNetwork
            val recheckCaps = wifiEnabledAfter && permittedAfter && isPureWifiDefault
            val capsAfter = if (recheckCaps) {
                networkAfter?.let { cm.getNetworkCapabilities(it) }
            } else {
                null
            }
            val transportInfoAfter = extractTransportWifiInfo(capsAfter)
            val legacyInfoAfter = if (wifiEnabledAfter && permittedAfter) wifi.connectionInfo else null

            evaluateConnectionHealth(
                input = ConnectionEvidenceInput(
                    sdkInt = Build.VERSION.SDK_INT,
                    wifiEnabled = wifiEnabledBefore,
                    hasFineLocationPermission = permittedBefore,
                    activeNetworkPresent = networkBefore != null,
                    activeNetworkIdBefore = networkBefore?.networkHandle?.toString(),
                    hasCapabilities = capsBefore != null,
                    transportWifi = transportWifi,
                    transportCellular = transportCellular,
                    transportVpn = transportVpn,
                    hasInternetCapability = hasInternet,
                    hasValidatedCapability = hasValidated,
                    hasCaptivePortalCapability = hasCaptivePortal,
                    hasTransportWifiInfoBefore = transportInfoBefore != null,
                    transportSupplicantPhaseBefore = mapSupplicantPhase(transportInfoBefore?.supplicantState),
                    transportBssidBefore = transportInfoBefore?.bssid,
                    hasLegacyWifiInfoBefore = legacyInfoBefore != null,
                    legacySupplicantPhaseBefore = mapSupplicantPhase(legacyInfoBefore?.supplicantState),
                    legacyBssidBefore = legacyInfoBefore?.bssid,
                    hasLinkProperties = linkProperties != null,
                    addressSummary = addressSummary,
                    wifiEnabledAfter = wifiEnabledAfter,
                    hasFineLocationPermissionAfter = permittedAfter,
                    activeNetworkIdAfter = networkAfter?.networkHandle?.toString(),
                    hasCapabilitiesAfter = if (recheckCaps) capsAfter != null else capsBefore != null,
                    transportWifiAfter = if (recheckCaps) {
                        capsAfter?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
                    } else {
                        transportWifi
                    },
                    transportCellularAfter = if (recheckCaps) {
                        capsAfter?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
                    } else {
                        transportCellular
                    },
                    transportVpnAfter = if (recheckCaps) {
                        capsAfter?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                    } else {
                        transportVpn
                    },
                    hasInternetCapabilityAfter = if (recheckCaps) {
                        capsAfter?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
                    } else {
                        hasInternet
                    },
                    hasValidatedCapabilityAfter = if (recheckCaps) {
                        capsAfter?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
                    } else {
                        hasValidated
                    },
                    hasCaptivePortalCapabilityAfter = if (recheckCaps) {
                        capsAfter?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
                    } else {
                        hasCaptivePortal
                    },
                    hasTransportWifiInfoAfter = transportInfoAfter != null,
                    transportSupplicantPhaseAfter = mapSupplicantPhase(transportInfoAfter?.supplicantState),
                    transportBssidAfter = transportInfoAfter?.bssid,
                    hasLegacyWifiInfoAfter = legacyInfoAfter != null,
                    legacySupplicantPhaseAfter = mapSupplicantPhase(legacyInfoAfter?.supplicantState),
                    legacyBssidAfter = legacyInfoAfter?.bssid
                ),
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs
            )
        } catch (_: SecurityException) {
            unavailableConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                permissionDenied = true
            )
        } catch (_: RuntimeException) {
            unavailableConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                permissionDenied = false
            )
        }
    }

    private fun extractTransportWifiInfo(caps: NetworkCapabilities?): WifiInfo? {
        if (caps == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return caps.transportInfo as? WifiInfo
    }
}

internal fun mapSupplicantPhase(state: SupplicantState?): ConnectionSupplicantPhase = when (state) {
    SupplicantState.COMPLETED -> ConnectionSupplicantPhase.COMPLETED
    SupplicantState.DISCONNECTED -> ConnectionSupplicantPhase.DISCONNECTED
    SupplicantState.SCANNING,
    SupplicantState.ASSOCIATING,
    SupplicantState.ASSOCIATED,
    SupplicantState.AUTHENTICATING,
    SupplicantState.FOUR_WAY_HANDSHAKE,
    SupplicantState.GROUP_HANDSHAKE,
    SupplicantState.DORMANT,
    SupplicantState.INACTIVE,
    SupplicantState.INTERFACE_DISABLED -> ConnectionSupplicantPhase.TRANSITIONAL
    SupplicantState.UNINITIALIZED,
    SupplicantState.INVALID,
    null -> ConnectionSupplicantPhase.UNKNOWN
}
