package com.wpsa.tester.wifi

import android.annotation.SuppressLint
import android.content.Context
import android.location.LocationManager
import android.net.wifi.ScanResult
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

private const val CHANNEL_WIDTH_320MHZ = 5

data class WifiNetwork(
    val ssid: String,
    val bssid: String,
    val capabilities: String,
    val rssi: Int,
    val frequency: Int,
    val isWpsAvailable: Boolean,
    val security: String = securityLabel(capabilities),
    val seenAtMs: Long = 0,
    val channelWidth: Int? = null,
    val channel: Int? = wifiChannelNumber(frequency),
    val centerFreq0: Int? = null,
    val centerFreq1: Int? = null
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

data class ObservationStatus(
    val isFresh: Boolean,
    val message: String?
)

internal fun wifiChannelNumber(frequencyMhz: Int): Int? = when {
    frequencyMhz == 2484 -> 14
    frequencyMhz in 2412..2472 && (frequencyMhz - 2407) % 5 == 0 -> (frequencyMhz - 2407) / 5
    frequencyMhz in 5180..5320 && (frequencyMhz - 5180) % 20 == 0 -> (frequencyMhz - 5000) / 5
    frequencyMhz in 5500..5720 && (frequencyMhz - 5500) % 20 == 0 -> (frequencyMhz - 5000) / 5
    frequencyMhz in 5745..5885 && (frequencyMhz - 5745) % 20 == 0 -> (frequencyMhz - 5000) / 5
    frequencyMhz == 5935 -> 2
    frequencyMhz in 5955..7115 && (frequencyMhz - 5955) % 20 == 0 -> (frequencyMhz - 5950) / 5
    else -> null
}

internal fun mapChannelWidth(rawChannelWidth: Int, sdkInt: Int = Build.VERSION.SDK_INT): Int? = when (rawChannelWidth) {
    ScanResult.CHANNEL_WIDTH_20MHZ,
    ScanResult.CHANNEL_WIDTH_40MHZ,
    ScanResult.CHANNEL_WIDTH_80MHZ,
    ScanResult.CHANNEL_WIDTH_160MHZ,
    ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> rawChannelWidth
    CHANNEL_WIDTH_320MHZ -> if (sdkInt >= 33) rawChannelWidth else null
    else -> null
}

internal fun mapScanResult(
    ssid: String?,
    bssid: String?,
    capabilities: String?,
    rssi: Int,
    frequencyMhz: Int,
    timestampUs: Long,
    rawChannelWidth: Int,
    securityTypes: Set<Int> = emptySet(),
    sdkInt: Int = Build.VERSION.SDK_INT,
    centerFreq0: Int? = null,
    centerFreq1: Int? = null
): WifiNetwork? {
    val validBssid = bssid?.takeIf { it.isNotBlank() } ?: return null
    val flags = capabilities.orEmpty()
    return WifiNetwork(
        ssid = ssid?.ifBlank { null } ?: "<Hidden SSID>",
        bssid = validBssid,
        capabilities = flags,
        rssi = rssi,
        frequency = frequencyMhz,
        isWpsAvailable = "[WPS]" in flags.uppercase(),
        security = securityLabel(flags, securityTypes),
        seenAtMs = timestampUs / 1000L,
        channelWidth = mapChannelWidth(rawChannelWidth, sdkInt),
        channel = wifiChannelNumber(frequencyMhz),
        centerFreq0 = centerFreq0?.takeIf { it != 0 },
        centerFreq1 = centerFreq1?.takeIf { it != 0 }
    )
}

internal fun channelWidthLabel(width: Int?): String? = when (width) {
    ScanResult.CHANNEL_WIDTH_20MHZ -> "20 MHz"
    ScanResult.CHANNEL_WIDTH_40MHZ -> "40 MHz"
    ScanResult.CHANNEL_WIDTH_80MHZ -> "80 MHz"
    ScanResult.CHANNEL_WIDTH_160MHZ -> "160 MHz"
    ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> "80+80 MHz"
    CHANNEL_WIDTH_320MHZ -> "320 MHz"
    else -> null
}

internal fun isValidRssi(rssi: Int): Boolean = rssi in -126..-1

internal fun formatObservationTime(
    seenAtMs: Long,
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    nowWallMs: Long = System.currentTimeMillis(),
    formatter: (java.util.Date) -> String = { java.text.DateFormat.getTimeInstance().format(it) }
): String? {
    if (seenAtMs <= 0L || seenAtMs > nowElapsedMs) return null
    val wallTimeMs = nowWallMs - (nowElapsedMs - seenAtMs)
    if (wallTimeMs <= 0L) return null
    return formatter(java.util.Date(wallTimeMs))
}

internal fun resolveObservationStatus(
    fresh: Boolean,
    statusMessage: String?,
    seenAtMs: Long,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): ObservationStatus {
    val trimmed = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
    val validTimestamp = seenAtMs > 0L && seenAtMs <= nowElapsedMs
    val effectivelyFresh = fresh && validTimestamp
    val message = when {
        effectivelyFresh -> trimmed
        trimmed != null && !trimmed.equals("Scan complete.", ignoreCase = true) -> trimmed
        else -> null
    }
    return ObservationStatus(isFresh = effectivelyFresh, message = message)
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

data class ScanSnapshot(
    val networks: List<WifiNetwork>,
    val message: String,
    val fresh: Boolean = false,
    val needsPermission: Boolean = false,
    val duplicateCounts: Map<String, Int> = emptyMap()
)

internal fun scanIdentityKey(bssid: String): String =
    normalizeValidBssid(bssid) ?: bssid

internal fun processScanResults(rows: List<WifiNetwork>): Pair<List<WifiNetwork>, Map<String, Int>> {
    val counts = HashMap<String, Int>()
    for (row in rows) {
        val key = scanIdentityKey(row.bssid)
        counts[key] = (counts[key] ?: 0) + 1
    }
    val duplicates = counts.filterValues { it > 1 }
    val deduplicated = rows
        .sortedByDescending { it.seenAtMs }
        .distinctBy { scanIdentityKey(it.bssid) }
        .sortedByDescending { it.rssi }
    return deduplicated to duplicates
}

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
            val (rows, duplicateCounts) = withContext(Dispatchers.IO) {
                val mapped = wifi.scanResults.mapNotNull { result ->
                    val types = if (Build.VERSION.SDK_INT >= 33) result.securityTypes.toSet() else emptySet()
                    mapScanResult(
                        ssid = result.SSID,
                        bssid = result.BSSID,
                        capabilities = result.capabilities,
                        rssi = result.level,
                        frequencyMhz = result.frequency,
                        timestampUs = result.timestamp,
                        rawChannelWidth = result.channelWidth,
                        securityTypes = types,
                        centerFreq0 = result.centerFreq0,
                        centerFreq1 = result.centerFreq1
                    )
                }
                processScanResults(mapped)
            }
            val current = message == null && rows.all { it.seenAtMs >= started }
            val status = when {
                message != null && rows.isEmpty() -> "$message. No cached results."
                message != null -> "$message. Showing cached results."
                rows.isEmpty() -> "Scan complete. No nearby networks found."
                !current -> "Scan includes cached results."
                else -> "Scan complete."
            }
            ScanSnapshot(rows, status, current, duplicateCounts = duplicateCounts)
        } catch (_: SecurityException) {
            ScanSnapshot(emptyList(), "Scan permission unavailable. Check App settings.", needsPermission = true)
        } catch (e: RuntimeException) {
            if (e is CancellationException) throw e
            ScanSnapshot(emptyList(), "Android could not return scan results.")
        }
    }
}
