package com.wpsa.tester.wifi

import android.os.SystemClock

internal const val MAX_SIGNAL_HISTORY_READINGS = 30

enum class SignalHistoryEvent {
    WAITING,
    RECORDED,
    MISSING,
    CACHED,
    NOT_NEWER,
    DUPLICATE,
    INVALID_RSSI,
    STOPPED
}

enum class SignalHistoryStartIssue {
    AMBIGUOUS_IDENTITY
}

data class SignalReading(
    val rssiDbm: Int,
    val seenAtMs: Long
)

sealed class SignalTimelineItem {
    abstract val timestampMs: Long

    data class Reading(val reading: SignalReading) : SignalTimelineItem() {
        override val timestampMs: Long get() = reading.seenAtMs
    }

    data class Missing(override val timestampMs: Long) : SignalTimelineItem()

    data class Pause(override val timestampMs: Long) : SignalTimelineItem()
}

data class SignalHistoryState(
    val normalizedBssid: String,
    val isTracking: Boolean,
    val startedAtElapsedMs: Long,
    val readings: List<SignalReading> = emptyList(),
    val missingTimestampsMs: List<Long> = emptyList(),
    val pauseTimestampsMs: List<Long> = emptyList(),
    val resumeAfterMs: Long? = null,
    val lastEvent: SignalHistoryEvent = SignalHistoryEvent.WAITING
) {
    val originTimeMs: Long?
        get() = listOfNotNull(
            readings.minOfOrNull { it.seenAtMs },
            missingTimestampsMs.minOrNull(),
            pauseTimestampsMs.minOrNull()
        ).minOrNull()

    val latestTimeMs: Long?
        get() = listOfNotNull(
            readings.maxOfOrNull { it.seenAtMs },
            missingTimestampsMs.maxOrNull(),
            pauseTimestampsMs.maxOrNull()
        ).maxOrNull()

    fun timelineAscending(): List<SignalTimelineItem> {
        val items = ArrayList<SignalTimelineItem>(
            readings.size + missingTimestampsMs.size + pauseTimestampsMs.size
        )
        readings.forEach { items.add(SignalTimelineItem.Reading(it)) }
        missingTimestampsMs.forEach { items.add(SignalTimelineItem.Missing(it)) }
        pauseTimestampsMs.forEach { items.add(SignalTimelineItem.Pause(it)) }
        return items.sortedWith(
            compareBy(
                { it.timestampMs },
                {
                    when (it) {
                        is SignalTimelineItem.Reading -> 0
                        is SignalTimelineItem.Pause -> 1
                        is SignalTimelineItem.Missing -> 2
                    }
                }
            )
        )
    }
}

sealed class SignalHistoryStartResult {
    data class Started(val state: SignalHistoryState) : SignalHistoryStartResult()
    data class Rejected(val issue: SignalHistoryStartIssue) : SignalHistoryStartResult()
}

internal fun startOrResumeSignalHistory(
    existing: SignalHistoryState?,
    network: WifiNetwork,
    fresh: Boolean,
    statusMessage: String?,
    duplicateCount: Int,
    missingInLatestScan: Boolean,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): SignalHistoryStartResult {
    val normalized = normalizeValidBssid(network.bssid)
        ?: return SignalHistoryStartResult.Rejected(SignalHistoryStartIssue.AMBIGUOUS_IDENTITY)

    // Resuming the same target preserves prior readings, marks a pause break, and waits for a new observation.
    if (existing != null && existing.normalizedBssid == normalized) {
        if (existing.isTracking) return SignalHistoryStartResult.Started(existing)
        val nextPauses = if (nowElapsedMs > 0L && existing.pauseTimestampsMs.lastOrNull() != nowElapsedMs) {
            (existing.pauseTimestampsMs + nowElapsedMs).takeLast(MAX_SIGNAL_HISTORY_READINGS)
        } else {
            existing.pauseTimestampsMs
        }
        val minNextSeenMs = maxOf(
            existing.resumeAfterMs ?: 0L,
            existing.readings.lastOrNull()?.seenAtMs ?: 0L,
            nowElapsedMs
        )
        return SignalHistoryStartResult.Started(
            existing.copy(
                isTracking = true,
                pauseTimestampsMs = nextPauses,
                resumeAfterMs = minNextSeenMs,
                lastEvent = SignalHistoryEvent.WAITING
            )
        )
    }

    val base = SignalHistoryState(
        normalizedBssid = normalized,
        isTracking = true,
        startedAtElapsedMs = nowElapsedMs,
        lastEvent = SignalHistoryEvent.WAITING
    )

    val candidate = if (missingInLatestScan) null else network
    return SignalHistoryStartResult.Started(
        recordSignalHistoryCandidate(
            state = base,
            candidate = candidate,
            duplicateCount = duplicateCount,
            fresh = fresh,
            statusMessage = statusMessage,
            nowElapsedMs = nowElapsedMs
        )
    )
}

internal fun recordSignalHistoryScan(
    state: SignalHistoryState,
    networks: List<WifiNetwork>,
    scanDuplicateCounts: Map<String, Int>,
    fresh: Boolean,
    statusMessage: String?,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): SignalHistoryState {
    if (!state.isTracking) return state
    val matches = networks.filter { normalizeValidBssid(it.bssid) == state.normalizedBssid }
    val duplicateCount = if (matches.isEmpty()) {
        0
    } else {
        maxOf(matches.size, scanDuplicateCounts[state.normalizedBssid] ?: 1)
    }
    return recordSignalHistoryCandidate(
        state = state,
        candidate = matches.firstOrNull(),
        duplicateCount = duplicateCount,
        fresh = fresh,
        statusMessage = statusMessage,
        nowElapsedMs = nowElapsedMs
    )
}

internal fun recordSignalHistoryCandidate(
    state: SignalHistoryState,
    candidate: WifiNetwork?,
    duplicateCount: Int,
    fresh: Boolean,
    statusMessage: String?,
    nowElapsedMs: Long = SystemClock.elapsedRealtime()
): SignalHistoryState {
    if (!state.isTracking) return state

    if (candidate == null) {
        if (!fresh) {
            return state.copy(lastEvent = SignalHistoryEvent.CACHED)
        }
        val nextMissing = if (nowElapsedMs > 0L && state.missingTimestampsMs.lastOrNull() != nowElapsedMs) {
            (state.missingTimestampsMs + nowElapsedMs).takeLast(MAX_SIGNAL_HISTORY_READINGS)
        } else {
            state.missingTimestampsMs
        }
        return state.copy(
            missingTimestampsMs = nextMissing,
            lastEvent = SignalHistoryEvent.MISSING
        )
    }

    if (duplicateCount > 1) {
        return state.copy(lastEvent = SignalHistoryEvent.DUPLICATE)
    }

    val status = resolveObservationStatus(
        fresh = fresh,
        statusMessage = statusMessage,
        seenAtMs = candidate.seenAtMs,
        nowElapsedMs = nowElapsedMs
    )
    if (!status.isFresh) {
        return state.copy(lastEvent = SignalHistoryEvent.CACHED)
    }

    val latestSeen = state.readings.lastOrNull()?.seenAtMs
    val floorTimestamp = listOfNotNull(latestSeen, state.resumeAfterMs).maxOrNull()
    if (floorTimestamp != null && candidate.seenAtMs <= floorTimestamp) {
        return state.copy(lastEvent = SignalHistoryEvent.NOT_NEWER)
    }

    if (!isValidRssi(candidate.rssi)) {
        return state.copy(lastEvent = SignalHistoryEvent.INVALID_RSSI)
    }

    val nextReadings = (state.readings + SignalReading(candidate.rssi, candidate.seenAtMs))
        .takeLast(MAX_SIGNAL_HISTORY_READINGS)
    val oldestRetainedMs = nextReadings.first().seenAtMs
    val nextMissing = state.missingTimestampsMs
        .filter { it >= oldestRetainedMs }
        .takeLast(MAX_SIGNAL_HISTORY_READINGS)
    val nextPauses = state.pauseTimestampsMs
        .filter { it >= oldestRetainedMs }
        .takeLast(MAX_SIGNAL_HISTORY_READINGS)

    return state.copy(
        readings = nextReadings,
        missingTimestampsMs = nextMissing,
        pauseTimestampsMs = nextPauses,
        lastEvent = SignalHistoryEvent.RECORDED
    )
}
