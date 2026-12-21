package com.wpsa.tester.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.net.wifi.WifiManager
import androidx.core.location.LocationManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import javax.inject.Inject
import javax.inject.Singleton

data class WifiNetwork(
    val ssid: String,
    val bssid: String,
    val capabilities: String,
    val rssi: Int,
    val frequency: Int,
    val isWpsAvailable: Boolean,
    val security: String = securityLabel(capabilities),
    val seenAtMs: Long = 0
) {
    val band: String get() = when {
        frequency in 2400..2500 -> "2.4 GHz"
        frequency in 4900..5900 -> "5 GHz"
        frequency in 5925..7125 -> "6 GHz"
        else -> "Unknown Band"
    }

    val signalStrength: String get() = when {
        rssi >= -50 -> "Excellent"
        rssi >= -65 -> "Good"
        rssi >= -80 -> "Fair"
        else -> "Weak"
    }
}

internal fun securityLabel(flags: String, types: Set<Int> = emptySet()): String {
    val caps = flags.uppercase()
    val modes = mutableListOf<String>()
    val sae = "SAE" in caps || (types.isNotEmpty() && WifiInfo.SECURITY_TYPE_SAE in types)
    val personal = "PSK" in caps || (types.isNotEmpty() && WifiInfo.SECURITY_TYPE_PSK in types)
    val enterprise = "EAP" in caps || (types.isNotEmpty() && WifiInfo.SECURITY_TYPE_EAP in types)
    if (WifiInfo.SECURITY_TYPE_OWE in types || "OWE" in caps) modes += "Enhanced Open"
    if (sae) modes += "WPA3"
    if (personal) {
        if ("WPA2" in caps || "RSN" in caps) modes += "WPA2"
        if ("[WPA-" in caps) modes += "WPA"
        if ("WPA" !in caps && "RSN" !in caps) modes += "PSK"
    }
    if (WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE in types ||
        WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT in types || "SUITE_B_192" in caps ||
        ("WPA3" in caps && enterprise)
    ) modes += "WPA3 Enterprise"
    if (enterprise && (modes.isEmpty() || WifiInfo.SECURITY_TYPE_EAP in types)) {
        modes += when {
            "WPA2" in caps -> "WPA2 Enterprise"
            "[WPA-" in caps -> "WPA Enterprise"
            else -> "Enterprise"
        }
    }
    if (WifiInfo.SECURITY_TYPE_WEP in types || "WEP" in caps) modes += "WEP"
    if (modes.isEmpty()) {
        if ("WPA3" in caps) modes += "WPA3"
        if ("WPA2" in caps) modes += "WPA2"
        if ("[WPA-" in caps) modes += "WPA"
    }
    if (WifiInfo.SECURITY_TYPE_OPEN in types || "OWE_TRANSITION" in caps ||
        (types.isEmpty() && caps == "[ESS]")
    ) modes += "Open"
    return modes.distinct().joinToString(" / ").ifEmpty { "Unknown" }
}

data class ScanSnapshot(val networks: List<WifiNetwork>, val message: String, val fresh: Boolean = false, val needsPermission: Boolean = false)

@Singleton
class WifiScanner @Inject constructor(@ApplicationContext private val context: Context) {
    private val wifi = context.getSystemService(Context.WIFI_SERVICE) as WifiManager
    private val location = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager

    fun isWifiEnabled() = wifi.isWifiEnabled
    fun isLocationEnabled() = LocationManagerCompat.isLocationEnabled(location)
    fun permitted() = ContextCompat.checkSelfPermission(
        context, android.Manifest.permission.ACCESS_FINE_LOCATION
    ) == android.content.pm.PackageManager.PERMISSION_GRANTED

    fun blocker(): String? = when {
        !isWifiEnabled() -> "Wi-Fi is off."
        !permitted() -> "Allow precise location in App settings to scan for Wi-Fi."
        !isLocationEnabled() -> "Turn on Location for Android Wi-Fi scans."
        else -> null
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    suspend fun scan(): ScanSnapshot {
        blocker()?.let { return ScanSnapshot(emptyList(), it, needsPermission = !permitted()) }
        val signal = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action == WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) {
                    signal.complete(intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false))
                }
            }
        }
        return try {
            ContextCompat.registerReceiver(
                context, receiver, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
                ContextCompat.RECEIVER_EXPORTED
            )
            val started = SystemClock.elapsedRealtime()
            val message = try {
                when {
                    !wifi.startScan() -> "Scan declined or throttled"
                    withTimeoutOrNull(12_000) { signal.await() } != true -> "No scan update"
                    else -> null
                }
            } finally {
                context.unregisterReceiver(receiver)
            }
            blocker()?.let { return ScanSnapshot(emptyList(), it, needsPermission = !permitted()) }
            val rows = withContext(Dispatchers.IO) {
                wifi.scanResults.mapNotNull { result ->
                    val bssid = result.BSSID?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val flags = result.capabilities.orEmpty()
                    val types = if (Build.VERSION.SDK_INT >= 33) result.securityTypes.toSet() else emptySet()
                    WifiNetwork(
                        result.SSID?.ifBlank { null } ?: "<Hidden SSID>", bssid, flags,
                        result.level, result.frequency, "[WPS]" in flags.uppercase(),
                        securityLabel(flags, types), result.timestamp / 1000L
                    )
                }.sortedByDescending { it.seenAtMs }.distinctBy { it.bssid }.sortedByDescending { it.rssi }
            }
            val current = message == null && rows.all { it.seenAtMs >= started }
            val status = when {
                message != null && rows.isEmpty() -> "$message. No cached results."
                message != null -> "$message. Showing cached results."
                rows.isEmpty() -> "Scan complete. No nearby networks found."
                !current -> "Scan includes cached results."
                else -> "Scan complete."
            }
            ScanSnapshot(rows, status, current)
        } catch (_: SecurityException) {
            ScanSnapshot(emptyList(), "Scan permission unavailable. Check App settings.", needsPermission = true)
        } catch (e: RuntimeException) {
            if (e is CancellationException) throw e
            ScanSnapshot(emptyList(), "Android could not return scan results.")
        }
    }
}
