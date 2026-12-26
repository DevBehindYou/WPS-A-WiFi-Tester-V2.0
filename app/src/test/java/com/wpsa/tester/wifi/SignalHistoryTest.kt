package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import com.wpsa.tester.root.RootState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalHistoryTest {

    private fun ap(
        ssid: String = "SyntheticAP",
        bssid: String = "AA:BB:CC:DD:EE:10",
        rssi: Int = -62,
        seenAtMs: Long = 10_000L
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        capabilities = "[WPA2-PSK-CCMP][ESS]",
        rssi = rssi,
        frequency = 2437,
        isWpsAvailable = false,
        seenAtMs = seenAtMs,
        channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ
    )

    @Test fun matchesNormalizedMixedCaseBssidAndIgnoresSameNameDifferentBssid() {
        val started = (startOrResumeSignalHistory(
            existing = null,
            network = ap(ssid = "OfficeWifi", bssid = "AA:BB:CC:DD:EE:10", rssi = -60, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 11_000L
        ) as SignalHistoryStartResult.Started).state
        assertEquals("aa:bb:cc:dd:ee:10", started.normalizedBssid)
        assertEquals(listOf(SignalReading(-60, 10_000L)), started.readings)

        // Same SSID with different BSSID does not match -> treated as missing gap for the tracked AP.
        val afterImpostor = recordSignalHistoryScan(
            state = started,
            networks = listOf(ap(ssid = "OfficeWifi", bssid = "AA:BB:CC:DD:EE:99", rssi = -40, seenAtMs = 20_000L)),
            scanDuplicateCounts = emptyMap(),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 21_000L
        )
        assertEquals(1, afterImpostor.readings.size)
        assertEquals(SignalHistoryEvent.MISSING, afterImpostor.lastEvent)
        assertEquals(listOf(21_000L), afterImpostor.missingTimestampsMs)

        // Mixed-case matching BSSID records normally.
        val afterMixedCase = recordSignalHistoryScan(
            state = afterImpostor,
            networks = listOf(ap(ssid = "RenamedOffice", bssid = "aa:bb:cc:dd:ee:10", rssi = -67, seenAtMs = 30_000L)),
            scanDuplicateCounts = emptyMap(),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 31_000L
        )
        assertEquals(SignalHistoryEvent.RECORDED, afterMixedCase.lastEvent)
        assertEquals(
            listOf(SignalReading(-60, 10_000L), SignalReading(-67, 30_000L)),
            afterMixedCase.readings
        )
    }

    @Test fun rejectsAmbiguousInvalidOrRedactedBssidOnStart() {
        listOf("02:00:00:00:00:00", "00:00:00:00:00:00", "", "invalid-mac").forEach { bad ->
            assertEquals(
                SignalHistoryStartResult.Rejected(SignalHistoryStartIssue.AMBIGUOUS_IDENTITY),
                startOrResumeSignalHistory(
                    existing = null,
                    network = ap(bssid = bad),
                    fresh = true,
                    statusMessage = "Scan complete.",
                    duplicateCount = 1,
                    missingInLatestScan = false,
                    nowElapsedMs = 15_000L
                )
            )
        }
    }

    @Test fun ignoresCachedDuplicateOutOfOrderAndInvalidRssiWithoutCorruptingHistory() {
        val base = (startOrResumeSignalHistory(
            existing = null,
            network = ap(rssi = -60, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 11_000L
        ) as SignalHistoryStartResult.Started).state

        // Cached scan
        val cached = recordSignalHistoryScan(base, listOf(ap(rssi = -55, seenAtMs = 20_000L)), emptyMap(), false, "Cached.", 21_000L)
        assertEquals(SignalHistoryEvent.CACHED, cached.lastEvent)
        assertEquals(base.readings, cached.readings)

        // Future timestamp (marked unverified/cached)
        val future = recordSignalHistoryScan(base, listOf(ap(rssi = -55, seenAtMs = 30_000L)), emptyMap(), true, "Scan complete.", 20_000L)
        assertEquals(SignalHistoryEvent.CACHED, future.lastEvent)
        assertEquals(base.readings, future.readings)

        // Preserved duplicate count from scanner deduplication with 1 visible row
        val dup = recordSignalHistoryScan(
            base,
            listOf(ap(bssid = "aa:bb:cc:dd:ee:10", rssi = -55, seenAtMs = 20_000L)),
            mapOf("aa:bb:cc:dd:ee:10" to 2),
            true,
            "Scan complete.",
            21_000L
        )
        assertEquals(SignalHistoryEvent.DUPLICATE, dup.lastEvent)
        assertEquals(base.readings, dup.readings)

        // Two rows in scan snapshot
        val twoRows = recordSignalHistoryScan(
            base,
            listOf(ap(rssi = -55, seenAtMs = 20_000L), ap(bssid = "aa:bb:cc:dd:ee:10", rssi = -58, seenAtMs = 20_000L)),
            emptyMap(),
            true,
            "Scan complete.",
            21_000L
        )
        assertEquals(SignalHistoryEvent.DUPLICATE, twoRows.lastEvent)
        assertEquals(base.readings, twoRows.readings)

        // Equal and older timestamps
        val equal = recordSignalHistoryScan(base, listOf(ap(rssi = -55, seenAtMs = 10_000L)), emptyMap(), true, "Scan complete.", 21_000L)
        assertEquals(SignalHistoryEvent.NOT_NEWER, equal.lastEvent)
        val older = recordSignalHistoryScan(base, listOf(ap(rssi = -55, seenAtMs = 9_000L)), emptyMap(), true, "Scan complete.", 21_000L)
        assertEquals(SignalHistoryEvent.NOT_NEWER, older.lastEvent)
        assertEquals(base.readings, older.readings)

        // Invalid RSSI values
        listOf(0, -127, 5).forEach { badRssi ->
            val bad = recordSignalHistoryScan(base, listOf(ap(rssi = badRssi, seenAtMs = 20_000L)), emptyMap(), true, "Scan complete.", 21_000L)
            assertEquals(SignalHistoryEvent.INVALID_RSSI, bad.lastEvent)
            assertEquals(base.readings, bad.readings)
        }
    }

    @Test fun preservesTimeGapsAndDistinguishesMissingFromWeakSignal() {
        var state = (startOrResumeSignalHistory(
            existing = null,
            network = ap(rssi = -58, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 11_000L
        ) as SignalHistoryStartResult.Started).state

        // Cached missing scan must NOT add a false gap marker.
        state = recordSignalHistoryScan(state, emptyList(), emptyMap(), fresh = false, "Cached.", 15_000L)
        assertEquals(SignalHistoryEvent.CACHED, state.lastEvent)
        assertTrue(state.missingTimestampsMs.isEmpty())

        // Fresh missing scan records a distinct gap marker at 20,000 ms.
        state = recordSignalHistoryScan(state, emptyList(), emptyMap(), fresh = true, "Scan complete.", 20_000L)
        assertEquals(SignalHistoryEvent.MISSING, state.lastEvent)
        assertEquals(listOf(20_000L), state.missingTimestampsMs)
        assertEquals(1, state.readings.size)

        // Very weak but valid reading (-98 dBm) records as a Reading, distinct from Missing.
        state = recordSignalHistoryScan(state, listOf(ap(rssi = -98, seenAtMs = 35_000L)), emptyMap(), true, "Scan complete.", 36_000L)
        assertEquals(SignalHistoryEvent.RECORDED, state.lastEvent)
        val timeline = state.timelineAscending()
        assertEquals(3, timeline.size)
        assertEquals(SignalReading(-58, 10_000L), (timeline[0] as SignalTimelineItem.Reading).reading)
        assertEquals(20_000L, (timeline[1] as SignalTimelineItem.Missing).timestampMs)
        assertEquals(SignalReading(-98, 35_000L), (timeline[2] as SignalTimelineItem.Reading).reading)
    }

    @Test fun capsValidReadingsAt30AndTrimsEvictedGaps() {
        var state = (startOrResumeSignalHistory(
            existing = null,
            network = ap(rssi = -60, seenAtMs = 1_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 1_500L
        ) as SignalHistoryStartResult.Started).state

        // Add an early gap (between reading 1 at 1s and reading 2 at 3s) that will be evicted later.
        state = recordSignalHistoryScan(state, emptyList(), emptyMap(), fresh = true, "Scan complete.", 2_000L)
        for (i in 2..35) {
            val ts = i * 1_000L + 1_000L
            state = recordSignalHistoryScan(
                state,
                listOf(ap(rssi = -50 - (i % 20), seenAtMs = ts)),
                emptyMap(),
                fresh = true,
                statusMessage = "Scan complete.",
                nowElapsedMs = ts + 500L
            )
            if (i == 20) {
                // Keep a gap inside the retained window.
                state = recordSignalHistoryScan(state, emptyList(), emptyMap(), fresh = true, "Scan complete.", ts + 600L)
            }
        }

        assertEquals(MAX_SIGNAL_HISTORY_READINGS, state.readings.size)
        assertEquals(7_000L, state.readings.first().seenAtMs) // Readings 1..5 (1s, 3s, 4s, 5s, 6s) evicted.
        assertEquals(36_000L, state.readings.last().seenAtMs)
        // Early gap at 2,000 ms trimmed; mid gap at 21,600 ms retained.
        assertEquals(listOf(21_600L), state.missingTimestampsMs)
    }

    @Test fun stopFreezesHistoryResumeKeepsReadingsAndTargetChangeClearsOldTarget() {
        // Initial Start behavior records a valid fresh reading immediately.
        val state = (startOrResumeSignalHistory(
            existing = null,
            network = ap(bssid = "AA:BB:CC:DD:EE:10", rssi = -60, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 10_500L
        ) as SignalHistoryStartResult.Started).state
        assertEquals(listOf(SignalReading(-60, 10_000L)), state.readings)

        // Stop freezes history; a 20 s scan taken while stopped is ignored.
        val stopped = state.copy(isTracking = false, lastEvent = SignalHistoryEvent.STOPPED)
        val scanAt20 = ap(bssid = "aa:bb:cc:dd:ee:10", rssi = -45, seenAtMs = 20_000L)
        val ignored = recordSignalHistoryScan(stopped, listOf(scanAt20), emptyMap(), true, "Scan complete.", 20_500L)
        assertEquals(stopped, ignored)

        // Resume at 21 s preserves the 10 s reading, does NOT backfill 20 s, and records a Pause break.
        val resumed = (startOrResumeSignalHistory(
            existing = stopped,
            network = scanAt20,
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 21_000L
        ) as SignalHistoryStartResult.Started).state
        assertTrue(resumed.isTracking)
        assertEquals(SignalHistoryEvent.WAITING, resumed.lastEvent)
        assertEquals(listOf(SignalReading(-60, 10_000L)), resumed.readings)
        assertEquals(listOf(21_000L), resumed.pauseTimestampsMs)
        assertTrue(resumed.missingTimestampsMs.isEmpty())

        // Re-delivering the 20 s reading after resuming at 21 s is rejected.
        val rejectedStale = recordSignalHistoryScan(resumed, listOf(scanAt20), emptyMap(), true, "Scan complete.", 22_000L)
        assertEquals(SignalHistoryEvent.NOT_NEWER, rejectedStale.lastEvent)
        assertEquals(listOf(SignalReading(-60, 10_000L)), rejectedStale.readings)

        // Fresh reading at 30 s is recorded; only 10 s and 30 s remain, separated by a Pause marker (distinct from Missing).
        val after30 = recordSignalHistoryScan(
            resumed,
            listOf(ap(bssid = "aa:bb:cc:dd:ee:10", rssi = -63, seenAtMs = 30_000L)),
            emptyMap(),
            true,
            "Scan complete.",
            30_500L
        )
        assertEquals(SignalHistoryEvent.RECORDED, after30.lastEvent)
        assertEquals(
            listOf(SignalReading(-60, 10_000L), SignalReading(-63, 30_000L)),
            after30.readings
        )
        val timeline = after30.timelineAscending()
        assertEquals(3, timeline.size)
        assertEquals(SignalReading(-60, 10_000L), (timeline[0] as SignalTimelineItem.Reading).reading)
        assertEquals(21_000L, (timeline[1] as SignalTimelineItem.Pause).timestampMs)
        assertEquals(SignalReading(-63, 30_000L), (timeline[2] as SignalTimelineItem.Reading).reading)

        // Switching target clears the previous target's readings, gaps, and pauses.
        val switched = (startOrResumeSignalHistory(
            existing = after30,
            network = ap(bssid = "AA:BB:CC:DD:EE:20", rssi = -72, seenAtMs = 35_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            missingInLatestScan = false,
            nowElapsedMs = 35_500L
        ) as SignalHistoryStartResult.Started).state
        assertEquals("aa:bb:cc:dd:ee:20", switched.normalizedBssid)
        assertEquals(listOf(SignalReading(-72, 35_000L)), switched.readings)
        assertTrue(switched.missingTimestampsMs.isEmpty())
        assertTrue(switched.pauseTimestampsMs.isEmpty())

        // Private summary stays completely free of history terms or identifiers.
        val summary = formatPrivateDiagnosticSummary(
            buildPrivateDiagnosticSummaryInput(
                network = ap(ssid = "PrivateNet", bssid = "AA:BB:CC:DD:EE:20", rssi = -72, seenAtMs = 30_000L),
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                deviceEvidence = WpsDeviceEvidence(rootStatus = RootState.UNKNOWN),
                nowElapsedMs = 31_000L,
                sdkInt = 34
            )
        )
        listOf("history", "missing gap", "PrivateNet", "AA:BB:CC:DD:EE:20").forEach { forbidden ->
            assertFalse("Summary leaked '$forbidden':\n$summary", summary.contains(forbidden, ignoreCase = true))
        }
        assertNull(normalizeValidBssid("02:00:00:00:00:00"))
    }
}
