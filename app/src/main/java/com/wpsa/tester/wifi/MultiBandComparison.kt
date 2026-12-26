package com.wpsa.tester.wifi

import android.os.Build
import android.os.SystemClock
import java.util.Locale

enum class MultiBandIssue {
    INSUFFICIENT_CANDIDATES,
    MISSING_SELECTION,
    SAME_ACCESS_POINT,
    AMBIGUOUS_IDENTITY,
    DUPLICATE_IDENTITY,
    UNKNOWN_BAND,
    SAME_BAND
}

data class MultiBandCandidate(
    val rowNumber: Int,
    val network: WifiNetwork,
    val normalizedBssid: String?,
    val band: WifiBand,
    val channel: Int?,
    val validFrequencyMhz: Int?,
    val width: Int?,
    val widthLabel: String?,
    val rssiDbm: Int?,
    val observationAgeSeconds: Long?,
    val isFresh: Boolean,
    val duplicateCount: Int,
    val eligibilityIssue: MultiBandIssue?
)

data class MultiBandSnapshot(
    val candidates: List<MultiBandCandidate>,
    val snapshotFresh: Boolean,
    val statusMessage: String?,
    val oldestAgeSeconds: Long?,
    val newestAgeSeconds: Long?
)

data class MultiBandComparisonData(
    val first: MultiBandCandidate,
    val second: MultiBandCandidate,
    val securityDiffers: Boolean,
    val securityKnown: Boolean,
    val wpsDiffers: Boolean,
    val channelDiffers: Boolean,
    val frequencyDiffers: Boolean,
    val widthDiffers: Boolean,
    val rssiDiffers: Boolean,
    val rssiDeltaDb: Int?,
    val ageDiffers: Boolean,
    val sameSsidNotice: Boolean
)

sealed interface MultiBandComparisonResult {
    data class Ready(val data: MultiBandComparisonData) : MultiBandComparisonResult
    data class Invalid(val issue: MultiBandIssue) : MultiBandComparisonResult
}

private fun cleanSsidForMatch(raw: String?): String? {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty() || trimmed.equals("<Hidden SSID>", ignoreCase = true)) return null
    return trimmed.lowercase(Locale.ROOT)
}

internal fun buildMultiBandSnapshot(
    networks: List<WifiNetwork>,
    scanDuplicateCounts: Map<String, Int>,
    fresh: Boolean,
    statusMessage: String?,
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    sdkInt: Int = Build.VERSION.SDK_INT
): MultiBandSnapshot {
    val visibleCounts = HashMap<String, Int>()
    for (network in networks) {
        val norm = normalizeValidBssid(network.bssid) ?: continue
        visibleCounts[norm] = (visibleCounts[norm] ?: 0) + 1
    }

    val candidates = networks.mapIndexed { index, network ->
        val normalized = normalizeValidBssid(network.bssid)
        val band = resolveWifiBand(network.frequency)
        val rawFreq = network.frequency.takeIf { it > 0 }
        val mappedChannel = rawFreq?.let { wifiChannelNumber(it) }
        val primaryConsistent = rawFreq != null && mappedChannel != null &&
            (network.channel == null || network.channel == mappedChannel)
        val channel = if (primaryConsistent) mappedChannel else null
        val validFreq = if (primaryConsistent) rawFreq else null
        // Validate width against the shared band/width rules while preserving valid widths if only center metadata is missing.
        val validWidth = network.channelWidth
            ?.let { mapChannelWidth(it, sdkInt) }
            ?.takeIf { isWidthAllowedInBand(it, band) }
        val widthLabel = channelWidthLabel(validWidth)
        val rssiDbm = network.rssi.takeIf { isValidRssi(it) }
        val age = observationAgeSeconds(network.seenAtMs, nowElapsedMs)
        val obsStatus = resolveObservationStatus(fresh, statusMessage, network.seenAtMs, nowElapsedMs)
        val duplicateCount = if (normalized == null) {
            1
        } else {
            maxOf(visibleCounts[normalized] ?: 1, scanDuplicateCounts[normalized] ?: 1)
        }
        val eligibilityIssue = when {
            normalized == null -> MultiBandIssue.AMBIGUOUS_IDENTITY
            duplicateCount > 1 -> MultiBandIssue.DUPLICATE_IDENTITY
            band == WifiBand.UNKNOWN -> MultiBandIssue.UNKNOWN_BAND
            else -> null
        }
        MultiBandCandidate(
            rowNumber = index + 1,
            network = network,
            normalizedBssid = normalized,
            band = band,
            channel = channel,
            validFrequencyMhz = validFreq,
            width = validWidth,
            widthLabel = widthLabel,
            rssiDbm = rssiDbm,
            observationAgeSeconds = age,
            isFresh = obsStatus.isFresh,
            duplicateCount = duplicateCount,
            eligibilityIssue = eligibilityIssue
        )
    }

    val ages = candidates.mapNotNull { it.observationAgeSeconds }
    val trimmedStatus = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
    val snapshotFresh = fresh && candidates.isNotEmpty() && candidates.all { it.isFresh }
    val effectiveMessage = when {
        snapshotFresh -> trimmedStatus
        trimmedStatus != null && !trimmedStatus.equals("Scan complete.", ignoreCase = true) -> trimmedStatus
        else -> null
    }

    return MultiBandSnapshot(
        candidates = candidates,
        snapshotFresh = snapshotFresh,
        statusMessage = effectiveMessage,
        oldestAgeSeconds = ages.maxOrNull(),
        newestAgeSeconds = ages.minOrNull()
    )
}

internal fun compareMultiBandSelection(
    candidates: List<MultiBandCandidate>,
    firstRowNumber: Int?,
    secondRowNumber: Int?
): MultiBandComparisonResult {
    if (candidates.size < 2) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.INSUFFICIENT_CANDIDATES)
    }
    val first = firstRowNumber?.let { row -> candidates.firstOrNull { it.rowNumber == row } }
        ?: return MultiBandComparisonResult.Invalid(MultiBandIssue.MISSING_SELECTION)
    val second = secondRowNumber?.let { row -> candidates.firstOrNull { it.rowNumber == row } }
        ?: return MultiBandComparisonResult.Invalid(MultiBandIssue.MISSING_SELECTION)

    if (first.normalizedBssid == null || second.normalizedBssid == null) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.AMBIGUOUS_IDENTITY)
    }
    if (first.duplicateCount > 1 || second.duplicateCount > 1) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.DUPLICATE_IDENTITY)
    }
    if (first.rowNumber == second.rowNumber || first.normalizedBssid == second.normalizedBssid) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.SAME_ACCESS_POINT)
    }
    if (first.band == WifiBand.UNKNOWN || second.band == WifiBand.UNKNOWN) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.UNKNOWN_BAND)
    }
    if (first.band == second.band) {
        return MultiBandComparisonResult.Invalid(MultiBandIssue.SAME_BAND)
    }

    val firstTokens = normalizeSecurityTokens(first.network.security)
    val secondTokens = normalizeSecurityTokens(second.network.security)
    val securityKnown = firstTokens.isNotEmpty() && secondTokens.isNotEmpty()
    val securityDiffers = securityKnown && firstTokens != secondTokens

    val channelDiffers = first.channel != null && second.channel != null && first.channel != second.channel
    val frequencyDiffers = first.validFrequencyMhz != null && second.validFrequencyMhz != null &&
        first.validFrequencyMhz != second.validFrequencyMhz
    val widthDiffers = first.width != null && second.width != null && first.width != second.width
    val rssiKnown = first.rssiDbm != null && second.rssiDbm != null
    val rssiDiffers = rssiKnown && first.rssiDbm != second.rssiDbm
    val rssiDeltaDb = if (rssiKnown) second.rssiDbm!! - first.rssiDbm!! else null
    val ageDiffers = first.observationAgeSeconds != null && second.observationAgeSeconds != null &&
        first.observationAgeSeconds != second.observationAgeSeconds

    val ssidA = cleanSsidForMatch(first.network.ssid)
    val ssidB = cleanSsidForMatch(second.network.ssid)
    val sameSsidNotice = ssidA != null && ssidB != null && ssidA == ssidB

    return MultiBandComparisonResult.Ready(
        MultiBandComparisonData(
            first = first,
            second = second,
            securityDiffers = securityDiffers,
            securityKnown = securityKnown,
            wpsDiffers = first.network.isWpsAvailable != second.network.isWpsAvailable,
            channelDiffers = channelDiffers,
            frequencyDiffers = frequencyDiffers,
            widthDiffers = widthDiffers,
            rssiDiffers = rssiDiffers,
            rssiDeltaDb = rssiDeltaDb,
            ageDiffers = ageDiffers,
            sameSsidNotice = sameSsidNotice
        )
    )
}
