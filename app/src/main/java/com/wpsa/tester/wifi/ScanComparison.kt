package com.wpsa.tester.wifi

import android.os.SystemClock
import java.util.Locale

data class ScanBaseline(
    val normalizedBssid: String,
    val ssidLabel: String,
    val securityTokens: Set<String>,
    val advertisedSecurityLabel: String,
    val isWpsObserved: Boolean,
    val channel: Int?,
    val frequencyMhz: Int?,
    val channelWidth: Int?,
    val rssiDbm: Int?,
    val seenAtMs: Long
)

enum class BaselineSaveIssue {
    AMBIGUOUS_IDENTITY,
    NOT_FRESH,
    MISSING_IN_LATEST_SCAN,
    DUPLICATE_OBSERVATION
}

sealed interface SaveBaselineResult {
    data class Saved(val baseline: ScanBaseline) : SaveBaselineResult
    data class Rejected(val issue: BaselineSaveIssue) : SaveBaselineResult
}

data class ScanComparisonDiff(
    val beforeSecurity: String,
    val afterSecurity: String,
    val securityChanged: Boolean,
    val beforeWpsObserved: Boolean,
    val afterWpsObserved: Boolean,
    val wpsChanged: Boolean,
    val beforeChannel: Int?,
    val beforeFrequencyMhz: Int?,
    val afterChannel: Int?,
    val afterFrequencyMhz: Int?,
    val channelChanged: Boolean,
    val beforeWidth: Int?,
    val afterWidth: Int?,
    val widthChanged: Boolean,
    val beforeRssiDbm: Int?,
    val afterRssiDbm: Int?,
    val rssiDeltaDb: Int?,
    val rssiChanged: Boolean
) {
    val anyChanged: Boolean
        get() = securityChanged || wpsChanged || channelChanged || widthChanged || rssiChanged
}

sealed interface ScanComparisonResult {
    data object NoBaseline : ScanComparisonResult
    data object AmbiguousCandidate : ScanComparisonResult
    data class DifferentAccessPoint(val sameSsid: Boolean) : ScanComparisonResult
    data object MissingInLatestScan : ScanComparisonResult
    data class DuplicateObservation(val count: Int) : ScanComparisonResult
    data object CachedOrUnverified : ScanComparisonResult
    data object NotNewerObservation : ScanComparisonResult
    data class Compared(
        val diff: ScanComparisonDiff,
        val baselineSeenAtMs: Long,
        val currentSeenAtMs: Long
    ) : ScanComparisonResult
}

internal fun normalizeSecurityTokens(label: String?): Set<String> {
    if (label.isNullOrBlank()) return emptySet()
    return label.split(" / ")
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.equals("Unknown", ignoreCase = true) }
        .map { it.uppercase(Locale.ROOT) }
        .toSet()
}

private fun sanitizeDisplaySsid(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.isEmpty() || trimmed.equals("<Hidden SSID>", ignoreCase = true)) {
        ""
    } else {
        trimmed
    }
}

internal fun createScanBaseline(
    network: WifiNetwork,
    fresh: Boolean,
    statusMessage: String?,
    duplicateCount: Int = 1,
    missingInLatestScan: Boolean = false,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): SaveBaselineResult {
    val validBssid = normalizeValidBssid(network.bssid)
        ?: return SaveBaselineResult.Rejected(BaselineSaveIssue.AMBIGUOUS_IDENTITY)
    if (missingInLatestScan) {
        return SaveBaselineResult.Rejected(BaselineSaveIssue.MISSING_IN_LATEST_SCAN)
    }
    if (duplicateCount > 1) {
        return SaveBaselineResult.Rejected(BaselineSaveIssue.DUPLICATE_OBSERVATION)
    }
    val status = resolveObservationStatus(
        fresh = fresh,
        statusMessage = statusMessage,
        seenAtMs = network.seenAtMs,
        nowElapsedMs = nowElapsedMs
    )
    if (!status.isFresh) {
        return SaveBaselineResult.Rejected(BaselineSaveIssue.NOT_FRESH)
    }

    val validChannel = network.channel?.takeIf { it in 1..233 }
    val validFrequency = network.frequency.takeIf { it in 2400..7125 }
    val validWidth = network.channelWidth?.takeIf { channelWidthLabel(it) != null }
    val validRssi = network.rssi.takeIf { isValidRssi(it) }
    val tokens = normalizeSecurityTokens(network.security)

    return SaveBaselineResult.Saved(
        ScanBaseline(
            normalizedBssid = validBssid,
            ssidLabel = sanitizeDisplaySsid(network.ssid),
            securityTokens = tokens,
            advertisedSecurityLabel = if (tokens.isEmpty()) "" else network.security.trim(),
            isWpsObserved = network.isWpsAvailable,
            channel = validChannel,
            frequencyMhz = validFrequency,
            channelWidth = validWidth,
            rssiDbm = validRssi,
            seenAtMs = network.seenAtMs
        )
    )
}

internal fun compareWithBaseline(
    baseline: ScanBaseline?,
    network: WifiNetwork,
    fresh: Boolean,
    statusMessage: String?,
    duplicateCount: Int = 1,
    missingInLatestScan: Boolean = false,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): ScanComparisonResult {
    baseline ?: return ScanComparisonResult.NoBaseline
    val candidateBssid = normalizeValidBssid(network.bssid)
        ?: return ScanComparisonResult.AmbiguousCandidate
    if (candidateBssid != baseline.normalizedBssid) {
        val baselineSsid = sanitizeDisplaySsid(baseline.ssidLabel)
        val candidateSsid = sanitizeDisplaySsid(network.ssid)
        val sameSsid = baselineSsid.isNotEmpty() && baselineSsid == candidateSsid
        return ScanComparisonResult.DifferentAccessPoint(sameSsid = sameSsid)
    }
    if (missingInLatestScan) {
        return ScanComparisonResult.MissingInLatestScan
    }
    if (duplicateCount > 1) {
        return ScanComparisonResult.DuplicateObservation(duplicateCount)
    }
    val status = resolveObservationStatus(
        fresh = fresh,
        statusMessage = statusMessage,
        seenAtMs = network.seenAtMs,
        nowElapsedMs = nowElapsedMs
    )
    if (!status.isFresh) {
        return ScanComparisonResult.CachedOrUnverified
    }
    if (network.seenAtMs <= baseline.seenAtMs) {
        return ScanComparisonResult.NotNewerObservation
    }

    val afterChannel = network.channel?.takeIf { it in 1..233 }
    val afterFrequency = network.frequency.takeIf { it in 2400..7125 }
    val afterWidth = network.channelWidth?.takeIf { channelWidthLabel(it) != null }
    val afterRssi = network.rssi.takeIf { isValidRssi(it) }
    val afterTokens = normalizeSecurityTokens(network.security)

    val channelChanged = if (baseline.channel != null && afterChannel != null) {
        baseline.channel != afterChannel
    } else {
        baseline.frequencyMhz != afterFrequency
    }
    val rssiDelta = if (baseline.rssiDbm != null && afterRssi != null) {
        afterRssi - baseline.rssiDbm
    } else {
        null
    }

    val diff = ScanComparisonDiff(
        beforeSecurity = baseline.advertisedSecurityLabel,
        afterSecurity = if (afterTokens.isEmpty()) "" else network.security.trim(),
        securityChanged = baseline.securityTokens != afterTokens,
        beforeWpsObserved = baseline.isWpsObserved,
        afterWpsObserved = network.isWpsAvailable,
        wpsChanged = baseline.isWpsObserved != network.isWpsAvailable,
        beforeChannel = baseline.channel,
        beforeFrequencyMhz = baseline.frequencyMhz,
        afterChannel = afterChannel,
        afterFrequencyMhz = afterFrequency,
        channelChanged = channelChanged,
        beforeWidth = baseline.channelWidth,
        afterWidth = afterWidth,
        widthChanged = baseline.channelWidth != afterWidth,
        beforeRssiDbm = baseline.rssiDbm,
        afterRssiDbm = afterRssi,
        rssiDeltaDb = rssiDelta,
        rssiChanged = baseline.rssiDbm != afterRssi
    )
    return ScanComparisonResult.Compared(
        diff = diff,
        baselineSeenAtMs = baseline.seenAtMs,
        currentSeenAtMs = network.seenAtMs
    )
}
