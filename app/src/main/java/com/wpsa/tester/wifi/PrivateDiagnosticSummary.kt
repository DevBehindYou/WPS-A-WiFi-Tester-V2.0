package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import android.os.Build
import android.os.SystemClock

private const val CHANNEL_WIDTH_320MHZ = 5

enum class SummaryBand(val label: String) {
    GHZ_2_4("2.4 GHz"),
    GHZ_5("5 GHz"),
    GHZ_6("6 GHz"),
    UNKNOWN("Unknown")
}

enum class SummaryChannelWidth(val label: String) {
    MHZ_20("20 MHz"),
    MHZ_40("40 MHz"),
    MHZ_80("80 MHz"),
    MHZ_160("160 MHz"),
    MHZ_80_PLUS_80("80+80 MHz"),
    MHZ_320("320 MHz"),
    UNKNOWN("Unknown")
}

enum class SummarySignalQuality(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    WEAK("Weak"),
    UNKNOWN("Unknown")
}

enum class SummaryFreshness(val label: String) {
    FRESH("Fresh scan result"),
    CACHED("Cached or unverified result")
}

enum class SummarySecurityLabel(val label: String) {
    ENHANCED_OPEN("Enhanced Open"),
    ENHANCED_OPEN_OWE("Enhanced Open (OWE)"),
    WPA3("WPA3"),
    WPA3_SAE("WPA3 (SAE)"),
    WPA2("WPA2"),
    WPA("WPA"),
    PSK("PSK"),
    WPA3_ENTERPRISE("WPA3 Enterprise"),
    WPA3_ENTERPRISE_192("WPA3 Enterprise (192-bit)"),
    WPA2_ENTERPRISE("WPA2 Enterprise"),
    WPA_ENTERPRISE("WPA Enterprise"),
    ENTERPRISE("Enterprise"),
    WEP("WEP"),
    OPEN("Open"),
    WAPI_PSK("WAPI PSK"),
    WAPI_CERT("WAPI Cert"),
    OSEN("OSEN"),
    PASSPOINT_R1_R2("Passpoint R1/R2"),
    PASSPOINT_R3("Passpoint R3"),
    EASY_CONNECT_DPP("Easy Connect (DPP)"),
    UNKNOWN("Unknown")
}

sealed interface SummaryConnectedSecurity {
    data class Matched(val mode: SummarySecurityLabel) : SummaryConnectedSecurity
    data object DifferentAccessPoint : SummaryConnectedSecurity
    data object Disconnected : SummaryConnectedSecurity
    data object UnsupportedApi : SummaryConnectedSecurity
    data object Unavailable : SummaryConnectedSecurity
}

/**
 * Strictly typed allowlist for shareable access point summaries.
 * Contains no arbitrary string fields so SSIDs, BSSIDs, IP addresses, PINs,
 * credentials, raw capabilities, and log lines cannot enter the summary.
 */
data class PrivateDiagnosticSummaryInput(
    val band: SummaryBand,
    val channel: Int?,
    val frequencyMhz: Int?,
    val channelWidth: SummaryChannelWidth,
    val rssiDbm: Int?,
    val signalQuality: SummarySignalQuality,
    val freshness: SummaryFreshness,
    val advertisedSecurity: List<SummarySecurityLabel>,
    val connectedSecurity: SummaryConnectedSecurity,
    val wpsAdvertisement: WpsAdvertisementStatus,
    val deviceWpsSupport: WpsDeviceSupportStatus,
    val androidApiLevel: Int
)

private val SECURITY_LABELS_BY_TEXT: Map<String, SummarySecurityLabel> =
    SummarySecurityLabel.entries.associateBy { it.label }

internal fun parseSummaryBand(frequencyMhz: Int): SummaryBand = when (frequencyMhz) {
    in 2400..2500 -> SummaryBand.GHZ_2_4
    in 4900..5900 -> SummaryBand.GHZ_5
    in 5925..7125 -> SummaryBand.GHZ_6
    else -> SummaryBand.UNKNOWN
}

internal fun parseSummaryChannelWidth(width: Int?): SummaryChannelWidth = when (width) {
    ScanResult.CHANNEL_WIDTH_20MHZ -> SummaryChannelWidth.MHZ_20
    ScanResult.CHANNEL_WIDTH_40MHZ -> SummaryChannelWidth.MHZ_40
    ScanResult.CHANNEL_WIDTH_80MHZ -> SummaryChannelWidth.MHZ_80
    ScanResult.CHANNEL_WIDTH_160MHZ -> SummaryChannelWidth.MHZ_160
    ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> SummaryChannelWidth.MHZ_80_PLUS_80
    CHANNEL_WIDTH_320MHZ -> SummaryChannelWidth.MHZ_320
    else -> SummaryChannelWidth.UNKNOWN
}

internal fun parseSummarySignalQuality(rssiDbm: Int): SummarySignalQuality = when {
    !isValidRssi(rssiDbm) -> SummarySignalQuality.UNKNOWN
    rssiDbm >= -50 -> SummarySignalQuality.EXCELLENT
    rssiDbm >= -65 -> SummarySignalQuality.GOOD
    rssiDbm >= -80 -> SummarySignalQuality.FAIR
    else -> SummarySignalQuality.WEAK
}

internal fun parseSummarySecurityLabel(label: String?): SummarySecurityLabel {
    val trimmed = label?.trim() ?: return SummarySecurityLabel.UNKNOWN
    return SECURITY_LABELS_BY_TEXT[trimmed] ?: SummarySecurityLabel.UNKNOWN
}

internal fun parseSummarySecurityLabels(label: String?): List<SummarySecurityLabel> {
    if (label.isNullOrBlank()) return listOf(SummarySecurityLabel.UNKNOWN)
    val parsed = label.split(" / ")
        .mapNotNull { token -> SECURITY_LABELS_BY_TEXT[token.trim()] }
        .filter { it != SummarySecurityLabel.UNKNOWN }
        .distinct()
    return parsed.ifEmpty { listOf(SummarySecurityLabel.UNKNOWN) }
}

internal fun buildPrivateDiagnosticSummaryInput(
    network: WifiNetwork,
    fresh: Boolean,
    statusMessage: String?,
    connection: ConnectionSnapshot,
    deviceEvidence: WpsDeviceEvidence = WpsDeviceEvidence(),
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    sdkInt: Int = Build.VERSION.SDK_INT
): PrivateDiagnosticSummaryInput {
    val observationStatus = resolveObservationStatus(
        fresh = fresh,
        statusMessage = statusMessage,
        seenAtMs = network.seenAtMs,
        nowElapsedMs = nowElapsedMs
    )
    val comparison = compareConnectionSecurity(network.bssid, connection.state, sdkInt)
    val connectedSummary = when (comparison) {
        is ConnectedSecurityComparison.Matched ->
            SummaryConnectedSecurity.Matched(parseSummarySecurityLabel(comparison.securityLabel))
        ConnectedSecurityComparison.DifferentAccessPoint ->
            SummaryConnectedSecurity.DifferentAccessPoint
        ConnectedSecurityComparison.Disconnected ->
            SummaryConnectedSecurity.Disconnected
        ConnectedSecurityComparison.UnsupportedApi ->
            SummaryConnectedSecurity.UnsupportedApi
        ConnectedSecurityComparison.UnavailableOrRedacted ->
            SummaryConnectedSecurity.Unavailable
    }
    val wps = resolveWpsCompatibility(network.isWpsAvailable, deviceEvidence)
    return PrivateDiagnosticSummaryInput(
        band = parseSummaryBand(network.frequency),
        channel = network.channel?.takeIf { it in 1..233 },
        frequencyMhz = network.frequency.takeIf { it in 2400..7125 },
        channelWidth = parseSummaryChannelWidth(network.channelWidth),
        rssiDbm = network.rssi.takeIf { isValidRssi(it) },
        signalQuality = parseSummarySignalQuality(network.rssi),
        freshness = if (observationStatus.isFresh) SummaryFreshness.FRESH else SummaryFreshness.CACHED,
        advertisedSecurity = parseSummarySecurityLabels(network.security),
        connectedSecurity = connectedSummary,
        wpsAdvertisement = wps.advertisement,
        deviceWpsSupport = wps.deviceSupport,
        androidApiLevel = sdkInt
    )
}

internal fun formatPrivateDiagnosticSummary(input: PrivateDiagnosticSummaryInput): String {
    val validChannel = input.channel?.takeIf { it in 1..233 }
    val validFrequency = input.frequencyMhz?.takeIf { it in 2400..7125 }
    val channelText = when {
        validChannel != null && validFrequency != null -> "$validChannel ($validFrequency MHz)"
        validChannel != null -> validChannel.toString()
        validFrequency != null -> "Unknown ($validFrequency MHz)"
        else -> "Unknown"
    }
    val validRssi = input.rssiDbm?.takeIf { isValidRssi(it) }
    val signalText = if (validRssi != null && input.signalQuality != SummarySignalQuality.UNKNOWN) {
        "$validRssi dBm (${input.signalQuality.label})"
    } else {
        "Unknown"
    }
    val advertisedText = input.advertisedSecurity
        .distinct()
        .ifEmpty { listOf(SummarySecurityLabel.UNKNOWN) }
        .joinToString(" / ") { it.label }
    val connectedText = when (val connected = input.connectedSecurity) {
        is SummaryConnectedSecurity.Matched -> connected.mode.label
        SummaryConnectedSecurity.DifferentAccessPoint -> "Connected to another access point"
        SummaryConnectedSecurity.Disconnected -> "Not connected"
        SummaryConnectedSecurity.UnsupportedApi -> "Unavailable (requires Android 12+)"
        SummaryConnectedSecurity.Unavailable -> "Unavailable (redacted or missing)"
    }
    val wpsAdText = when (input.wpsAdvertisement) {
        WpsAdvertisementStatus.Observed -> "Observed in scan"
        WpsAdvertisementStatus.NotObserved -> "Not observed in scan"
    }
    val wpsSupportText = when (input.deviceWpsSupport) {
        WpsDeviceSupportStatus.UnknownNotChecked -> "Unknown (not checked)"
        WpsDeviceSupportStatus.UnknownRootUnavailable -> "Unknown (root unavailable)"
        WpsDeviceSupportStatus.UnknownInterfaceMissing -> "Unknown (interface missing)"
        WpsDeviceSupportStatus.ListedBoth -> "Listed (PBC, PIN)"
        WpsDeviceSupportStatus.ListedPbcOnly -> "Listed (PBC only)"
        WpsDeviceSupportStatus.ListedPinOnly -> "Listed (PIN only)"
        WpsDeviceSupportStatus.NotListed -> "Not listed by device tool"
    }
    val apiText = input.androidApiLevel.takeIf { it > 0 }?.toString() ?: "Unknown"

    return listOf(
        "WPS/A Tester — Private Access Point Summary",
        "Identifiers omitted (no SSID, BSSID, IP, credentials, or logs)",
        "",
        "Band: ${input.band.label}",
        "Channel: $channelText",
        "Channel width: ${input.channelWidth.label}",
        "Signal: $signalText",
        "Observation: ${input.freshness.label}",
        "Advertised security: $advertisedText",
        "Connected security: $connectedText",
        "WPS advertisement: $wpsAdText",
        "Device WPS support: $wpsSupportText",
        "Session outcome: Unavailable (not run)",
        "Android API: $apiText"
    ).joinToString("\n")
}
