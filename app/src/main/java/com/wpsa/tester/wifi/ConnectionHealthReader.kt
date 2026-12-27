package com.wpsa.tester.wifi

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.SupplicantState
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
 * and ACCESS_FINE_LOCATION). Performs no probes, polling, callbacks, scans,
 * or root commands, and never retains SSIDs, BSSIDs, or raw IP addresses.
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
            val caps = networkBefore?.let { cm.getNetworkCapabilities(it) }
            val transportWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            val transportCellular = caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
            val transportVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            val hasInternet = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            val hasValidated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            val hasCaptivePortal =
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true

            val wifiInfoBefore = if (wifiEnabledBefore && permittedBefore) wifi.connectionInfo else null
            val supplicantDisconnected =
                wifiInfoBefore?.supplicantState == SupplicantState.DISCONNECTED
            val bssidBefore = wifiInfoBefore?.bssid

            val isPureWifiDefault = networkBefore != null &&
                caps != null &&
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
            val bssidAfter = if (wifiEnabledAfter && permittedAfter) wifi.connectionInfo?.bssid else null

            evaluateConnectionHealth(
                input = ConnectionEvidenceInput(
                    sdkInt = Build.VERSION.SDK_INT,
                    wifiEnabled = wifiEnabledBefore,
                    hasFineLocationPermission = permittedBefore,
                    hasWifiInfo = wifiInfoBefore != null,
                    supplicantDisconnected = supplicantDisconnected,
                    rawBssidBefore = bssidBefore,
                    activeNetworkPresent = networkBefore != null,
                    activeNetworkIdBefore = networkBefore?.networkHandle?.toString(),
                    hasCapabilities = caps != null,
                    transportWifi = transportWifi,
                    transportCellular = transportCellular,
                    transportVpn = transportVpn,
                    hasInternetCapability = hasInternet,
                    hasValidatedCapability = hasValidated,
                    hasCaptivePortalCapability = hasCaptivePortal,
                    hasLinkProperties = linkProperties != null,
                    addressSummary = addressSummary,
                    wifiEnabledAfter = wifiEnabledAfter,
                    hasFineLocationPermissionAfter = permittedAfter,
                    activeNetworkIdAfter = networkAfter?.networkHandle?.toString(),
                    rawBssidAfter = bssidAfter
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
}
