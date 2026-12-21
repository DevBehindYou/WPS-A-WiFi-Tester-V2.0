package com.wpsa.tester.wifi

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class LinkObservation(
    val bssid: String?,
    val localAddress: Boolean,
    val validated: Boolean
) {
    fun confirmsNewLink(previous: LinkObservation?, target: String): Boolean =
        target.isNotBlank() && previous != null && previous.bssid != null &&
            !previous.bssid.equals(target, true) && target.equals(bssid, true) && localAddress
}

@Singleton
class ConnectivityVerifier @Inject constructor(@ApplicationContext context: Context) {
    private val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifi = context.getSystemService(Context.WIFI_SERVICE) as WifiManager

    @Suppress("DEPRECATION")
    fun observe(): LinkObservation? {
        return try {
            val info = wifi.connectionInfo ?: return null
            // Empty means explicitly disconnected. Null means identity was withheld.
            if (info.networkId == -1 && info.supplicantState == android.net.wifi.SupplicantState.DISCONNECTED) {
                return LinkObservation("", false, false)
            }
            val bssid = info.bssid?.takeUnless { it == "02:00:00:00:00:00" || it.isBlank() } ?: return null
            val network = cm.activeNetwork ?: return null
            val caps = cm.getNetworkCapabilities(network) ?: return null
            if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            ) return null
            val hasIp = cm.getLinkProperties(network)?.linkAddresses.orEmpty().any {
                !it.address.isLoopbackAddress && !it.address.isLinkLocalAddress && !it.address.isAnyLocalAddress
            }
            if (network != cm.activeNetwork || wifi.connectionInfo?.bssid != bssid) return null
            LinkObservation(bssid, hasIp, caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
        } catch (_: SecurityException) {
            null
        }
    }
}
