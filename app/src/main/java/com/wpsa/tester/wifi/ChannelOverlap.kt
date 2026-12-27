package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import android.os.Build
import android.os.SystemClock

internal const val OVERLAP_CHANNEL_WIDTH_320MHZ = 5

private val VALID_5GHZ_40MHZ_CENTERS = setOf(
    5190, 5230, 5270, 5310,
    5510, 5550, 5590, 5630, 5670, 5710,
    5755, 5795, 5835, 5875
)
private val VALID_5GHZ_80MHZ_CENTERS = setOf(5210, 5290, 5530, 5610, 5690, 5775, 5855)
private val VALID_5GHZ_160MHZ_CENTERS = setOf(5250, 5570, 5815)

internal fun isWidthAllowedInBand(width: Int, band: WifiBand): Boolean = when (band) {
    WifiBand.GHZ_2_4 -> width == ScanResult.CHANNEL_WIDTH_20MHZ || width == ScanResult.CHANNEL_WIDTH_40MHZ
    WifiBand.GHZ_5 -> width != OVERLAP_CHANNEL_WIDTH_320MHZ
    WifiBand.GHZ_6 -> true
    WifiBand.UNKNOWN -> false
}

private fun isValidCenterForBandAndWidth(centerMhz: Int, band: WifiBand, width: Int): Boolean {
    if (centerMhz <= 0 || resolveWifiBand(centerMhz) != band) return false
    return when (band) {
        WifiBand.GHZ_2_4 -> width == ScanResult.CHANNEL_WIDTH_40MHZ &&
            centerMhz in 2422..2462 &&
            wifiChannelNumber(centerMhz - 10) != null &&
            wifiChannelNumber(centerMhz + 10) != null
        WifiBand.GHZ_5 -> when (width) {
            ScanResult.CHANNEL_WIDTH_40MHZ -> centerMhz in VALID_5GHZ_40MHZ_CENTERS
            ScanResult.CHANNEL_WIDTH_80MHZ,
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> centerMhz in VALID_5GHZ_80MHZ_CENTERS
            ScanResult.CHANNEL_WIDTH_160MHZ -> centerMhz in VALID_5GHZ_160MHZ_CENTERS
            else -> false
        }
        WifiBand.GHZ_6 -> when (width) {
            ScanResult.CHANNEL_WIDTH_40MHZ -> centerMhz in 5965..7085 && (centerMhz - 5965) % 40 == 0
            ScanResult.CHANNEL_WIDTH_80MHZ,
            ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> centerMhz in 5985..7025 && (centerMhz - 5985) % 80 == 0
            ScanResult.CHANNEL_WIDTH_160MHZ -> centerMhz in 6025..6985 && (centerMhz - 6025) % 160 == 0
            OVERLAP_CHANNEL_WIDTH_320MHZ -> centerMhz in 6105..6905 && (centerMhz - 6105) % 160 == 0
            else -> false
        }
        WifiBand.UNKNOWN -> false
    }
}

enum class WifiBand(
    val label: String,
    val validMinMhz: Int,
    val validMaxMhz: Int,
    val chartMinMhz: Int,
    val chartMaxMhz: Int
) {
    GHZ_2_4("2.4 GHz", 2400, 2500, 2400, 2500),
    GHZ_5("5 GHz", 4900, 5925, 5150, 5900),
    GHZ_6("6 GHz", 5925, 7125, 5925, 7125),
    UNKNOWN("Unknown", 0, 0, 0, 0)
}

enum class UnknownIntervalReason {
    UNKNOWN_BAND,
    UNKNOWN_CHANNEL,
    UNKNOWN_WIDTH,
    MISSING_CENTER,
    INCONSISTENT_METADATA
}

data class ChannelSegment(
    val startMhz: Int,
    val endMhz: Int,
    val centerMhz: Int,
    val isPrimarySegment: Boolean
)

data class ChannelIntervalResult(
    val band: WifiBand,
    val channel: Int?,
    val widthLabel: String?,
    val segments: List<ChannelSegment>,
    val unknownReason: UnknownIntervalReason?
)

data class ChannelOverlapEntry(
    val index: Int,
    val network: WifiNetwork,
    val band: WifiBand,
    val channel: Int?,
    val widthLabel: String?,
    val segments: List<ChannelSegment>,
    val unknownReason: UnknownIntervalReason?,
    val overlappingIndices: Set<Int>,
    val observationAgeSeconds: Long?,
    val isFresh: Boolean
)

data class BandOverlapGroup(
    val band: WifiBand,
    val chartMinMhz: Int,
    val chartMaxMhz: Int,
    val entries: List<ChannelOverlapEntry>
)

data class ChannelOverlapSnapshot(
    val bandGroups: List<BandOverlapGroup>,
    val unknownEntries: List<ChannelOverlapEntry>,
    val totalCount: Int,
    val overlappingCount: Int,
    val snapshotFresh: Boolean,
    val statusMessage: String?,
    val oldestAgeSeconds: Long?,
    val newestAgeSeconds: Long?
)

internal fun resolveWifiBand(frequencyMhz: Int): WifiBand = when (frequencyMhz) {
    in 2400..2500 -> WifiBand.GHZ_2_4
    in 4900..5900 -> WifiBand.GHZ_5
    in 5925..7125 -> WifiBand.GHZ_6
    else -> WifiBand.UNKNOWN
}

internal fun segmentsOverlap(first: ChannelSegment, second: ChannelSegment): Boolean =
    first.startMhz < second.endMhz && second.startMhz < first.endMhz

internal fun resolveChannelInterval(
    network: WifiNetwork,
    sdkInt: Int = Build.VERSION.SDK_INT
): ChannelIntervalResult {
    val freq = network.frequency
    val band = resolveWifiBand(freq)
    val mappedChannel = wifiChannelNumber(freq)
    val validWidth = network.channelWidth?.let { mapChannelWidth(it, sdkInt) }
    val widthLabel = channelWidthLabel(validWidth)

    if (band == WifiBand.UNKNOWN) {
        return ChannelIntervalResult(band, null, widthLabel, emptyList(), UnknownIntervalReason.UNKNOWN_BAND)
    }
    if (mappedChannel == null) {
        return ChannelIntervalResult(band, null, widthLabel, emptyList(), UnknownIntervalReason.UNKNOWN_CHANNEL)
    }
    if (network.channel != null && network.channel != mappedChannel) {
        return ChannelIntervalResult(band, null, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA)
    }
    if (validWidth == null) {
        return ChannelIntervalResult(band, mappedChannel, null, emptyList(), UnknownIntervalReason.UNKNOWN_WIDTH)
    }
    if (!isWidthAllowedInBand(validWidth, band)) {
        return ChannelIntervalResult(
            band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
        )
    }

    val primaryStart = freq - 10
    val primaryEnd = freq + 10
    if (primaryStart < band.validMinMhz || primaryEnd > band.validMaxMhz) {
        return ChannelIntervalResult(
            band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
        )
    }

    fun isValidSubchannelSegment(segment: ChannelSegment): Boolean {
        if (segment.startMhz < band.validMinMhz || segment.endMhz > band.validMaxMhz) return false
        if (primaryStart < segment.startMhz || primaryEnd > segment.endMhz) return false
        return (primaryStart - segment.startMhz) % 20 == 0
    }

    val halfWidth = when (validWidth) {
        ScanResult.CHANNEL_WIDTH_20MHZ -> {
            // Android ScanResult#centerFreq0 is unused for 20 MHz channels; use primary frequency.
            val seg = ChannelSegment(primaryStart, primaryEnd, freq, isPrimarySegment = true)
            return ChannelIntervalResult(band, mappedChannel, widthLabel, listOf(seg), null)
        }
        ScanResult.CHANNEL_WIDTH_40MHZ -> 20
        ScanResult.CHANNEL_WIDTH_80MHZ -> 40
        ScanResult.CHANNEL_WIDTH_160MHZ -> 80
        OVERLAP_CHANNEL_WIDTH_320MHZ -> 160
        ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> {
            val c0 = network.centerFreq0
            val c1 = network.centerFreq1
            if (c0 == null || c0 == 0 || c1 == null || c1 == 0) {
                return ChannelIntervalResult(
                    band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.MISSING_CENTER
                )
            }
            if (!isValidCenterForBandAndWidth(c0, band, validWidth) ||
                !isValidCenterForBandAndWidth(c1, band, validWidth)
            ) {
                return ChannelIntervalResult(
                    band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
                )
            }
            val seg0 = ChannelSegment(c0 - 40, c0 + 40, c0, isPrimarySegment = true)
            val seg1 = ChannelSegment(c1 - 40, c1 + 40, c1, isPrimarySegment = false)
            val seg1InBand = seg1.startMhz >= band.validMinMhz && seg1.endMhz <= band.validMaxMhz
            if (!isValidSubchannelSegment(seg0) || !seg1InBand || segmentsOverlap(seg0, seg1)) {
                return ChannelIntervalResult(
                    band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
                )
            }
            return ChannelIntervalResult(
                band, mappedChannel, widthLabel, listOf(seg0, seg1).sortedBy { it.startMhz }, null
            )
        }
        else -> {
            return ChannelIntervalResult(
                band, mappedChannel, null, emptyList(), UnknownIntervalReason.UNKNOWN_WIDTH
            )
        }
    }

    val c0 = network.centerFreq0
    if (c0 == null || c0 == 0) {
        return ChannelIntervalResult(
            band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.MISSING_CENTER
        )
    }
    if (!isValidCenterForBandAndWidth(c0, band, validWidth)) {
        return ChannelIntervalResult(
            band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
        )
    }
    val segment = ChannelSegment(c0 - halfWidth, c0 + halfWidth, c0, isPrimarySegment = true)
    if (!isValidSubchannelSegment(segment)) {
        return ChannelIntervalResult(
            band, mappedChannel, widthLabel, emptyList(), UnknownIntervalReason.INCONSISTENT_METADATA
        )
    }
    return ChannelIntervalResult(band, mappedChannel, widthLabel, listOf(segment), null)
}

internal fun observationAgeSeconds(seenAtMs: Long, nowElapsedMs: Long): Long? {
    if (seenAtMs <= 0L || seenAtMs > nowElapsedMs) return null
    return (nowElapsedMs - seenAtMs) / 1000L
}

internal fun analyzeChannelOverlap(
    networks: List<WifiNetwork>,
    fresh: Boolean,
    statusMessage: String?,
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    sdkInt: Int = Build.VERSION.SDK_INT
): ChannelOverlapSnapshot {
    val rawEntries = networks.mapIndexed { index, network ->
        val interval = resolveChannelInterval(network, sdkInt = sdkInt)
        val status = resolveObservationStatus(
            fresh = fresh,
            statusMessage = statusMessage,
            seenAtMs = network.seenAtMs,
            nowElapsedMs = nowElapsedMs
        )
        ChannelOverlapEntry(
            index = index,
            network = network,
            band = interval.band,
            channel = interval.channel,
            widthLabel = interval.widthLabel,
            segments = interval.segments,
            unknownReason = interval.unknownReason,
            overlappingIndices = emptySet(),
            observationAgeSeconds = observationAgeSeconds(network.seenAtMs, nowElapsedMs),
            isFresh = status.isFresh
        )
    }

    val overlapsByIndex = mutableMapOf<Int, MutableSet<Int>>()
    val plottable = rawEntries.filter { it.segments.isNotEmpty() }
    for (i in plottable.indices) {
        val a = plottable[i]
        for (j in i + 1 until plottable.size) {
            val b = plottable[j]
            if (a.band != b.band) continue
            val overlaps = a.segments.any { segA -> b.segments.any { segB -> segmentsOverlap(segA, segB) } }
            if (overlaps) {
                overlapsByIndex.getOrPut(a.index) { mutableSetOf() }.add(b.index)
                overlapsByIndex.getOrPut(b.index) { mutableSetOf() }.add(a.index)
            }
        }
    }

    val resolvedEntries = rawEntries.map { entry ->
        val peers = overlapsByIndex[entry.index]?.toSet().orEmpty()
        entry.copy(overlappingIndices = peers)
    }

    val bandOrder = listOf(WifiBand.GHZ_2_4, WifiBand.GHZ_5, WifiBand.GHZ_6)
    val bandGroups = bandOrder.mapNotNull { band ->
        val entriesInBand = resolvedEntries
            .filter { it.band == band && it.segments.isNotEmpty() }
            .sortedWith(compareBy({ it.segments.first().startMhz }, { it.channel ?: Int.MAX_VALUE }, { it.index }))
        if (entriesInBand.isEmpty()) return@mapNotNull null
        val minStart = entriesInBand.minOf { entry -> entry.segments.minOf { it.startMhz } }
        val maxEnd = entriesInBand.maxOf { entry -> entry.segments.maxOf { it.endMhz } }
        BandOverlapGroup(
            band = band,
            chartMinMhz = minOf(band.chartMinMhz, minStart),
            chartMaxMhz = maxOf(band.chartMaxMhz, maxEnd),
            entries = entriesInBand
        )
    }

    val unknownEntries = resolvedEntries.filter { it.unknownReason != null }
    val ages = resolvedEntries.mapNotNull { it.observationAgeSeconds }
    val trimmedStatus = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
    val snapshotFresh = fresh && resolvedEntries.isNotEmpty() && resolvedEntries.all { it.isFresh }
    val effectiveMessage = when {
        snapshotFresh -> trimmedStatus
        trimmedStatus != null && !trimmedStatus.equals("Scan complete.", ignoreCase = true) -> trimmedStatus
        else -> null
    }

    return ChannelOverlapSnapshot(
        bandGroups = bandGroups,
        unknownEntries = unknownEntries,
        totalCount = resolvedEntries.size,
        overlappingCount = resolvedEntries.count { it.overlappingIndices.isNotEmpty() },
        snapshotFresh = snapshotFresh,
        statusMessage = effectiveMessage,
        oldestAgeSeconds = ages.maxOrNull(),
        newestAgeSeconds = ages.minOrNull()
    )
}
