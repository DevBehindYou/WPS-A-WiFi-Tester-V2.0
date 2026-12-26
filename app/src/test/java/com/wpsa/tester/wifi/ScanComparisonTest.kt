package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import com.wpsa.tester.root.RootState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanComparisonTest {

    private fun ap(
        ssid: String = "SyntheticNet",
        bssid: String = "AA:BB:CC:DD:EE:10",
        security: String = "WPA2 / WPA3",
        isWps: Boolean = false,
        frequency: Int = 2437,
        width: Int? = ScanResult.CHANNEL_WIDTH_20MHZ,
        rssi: Int = -62,
        seenAtMs: Long = 10_000L
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        capabilities = "[ESS]",
        rssi = rssi,
        frequency = frequency,
        isWpsAvailable = isWps,
        security = security,
        seenAtMs = seenAtMs,
        channelWidth = width
    )

    @Test fun saveBaselineRequiresValidFreshUniquePresentObservation() {
        val valid = ap()
        assertTrue(createScanBaseline(valid, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 20_000L) is SaveBaselineResult.Saved)

        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.AMBIGUOUS_IDENTITY),
            createScanBaseline(ap(bssid = "02:00:00:00:00:00"), true, "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.AMBIGUOUS_IDENTITY),
            createScanBaseline(ap(bssid = "00:00:00:00:00:00"), true, "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.AMBIGUOUS_IDENTITY),
            createScanBaseline(ap(bssid = "not-a-bssid"), true, "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.NOT_FRESH),
            createScanBaseline(valid, fresh = false, statusMessage = "Cached.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.NOT_FRESH),
            createScanBaseline(ap(seenAtMs = 0L), fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.NOT_FRESH),
            createScanBaseline(ap(seenAtMs = 30_000L), fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.MISSING_IN_LATEST_SCAN),
            createScanBaseline(valid, fresh = true, statusMessage = "Scan complete.", missingInLatestScan = true, nowElapsedMs = 20_000L)
        )
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.DUPLICATE_OBSERVATION),
            createScanBaseline(valid, fresh = true, statusMessage = "Scan complete.", duplicateCount = 2, nowElapsedMs = 20_000L)
        )
    }

    @Test fun comparesFreshNewerSameBssidCaseInsensitivelyAndComputesSignedDelta() {
        val saved = (createScanBaseline(
            ap(bssid = "AA:BB:CC:DD:EE:10", security = "WPA2 / WPA3", isWps = false, frequency = 2437, width = ScanResult.CHANNEL_WIDTH_20MHZ, rssi = -62, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 15_000L
        ) as SaveBaselineResult.Saved).baseline

        val newer = ap(
            bssid = "aa:bb:cc:dd:ee:10",
            security = "WPA3",
            isWps = true,
            frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_80MHZ,
            rssi = -54,
            seenAtMs = 20_000L
        )
        val result = compareWithBaseline(saved, newer, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 25_000L)
        assertTrue(result is ScanComparisonResult.Compared)
        val diff = (result as ScanComparisonResult.Compared).diff
        assertTrue(diff.anyChanged)
        assertTrue(diff.securityChanged)
        assertTrue(diff.wpsChanged)
        assertTrue(diff.channelChanged)
        assertTrue(diff.widthChanged)
        assertTrue(diff.rssiChanged)
        assertEquals(8, diff.rssiDeltaDb)

        // Negative delta
        val weaker = newer.copy(rssi = -70, seenAtMs = 22_000L)
        val weakerResult = compareWithBaseline(saved, weaker, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 25_000L) as ScanComparisonResult.Compared
        assertEquals(-8, weakerResult.diff.rssiDeltaDb)
    }

    @Test fun treatsReorderedEquivalentSecurityLabelsAsEqual() {
        val saved = (createScanBaseline(
            ap(security = "WPA2 / WPA3", seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 15_000L
        ) as SaveBaselineResult.Saved).baseline

        val equivalent = ap(security = " wpa3 / WPA2 ", seenAtMs = 20_000L)
        val result = compareWithBaseline(saved, equivalent, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 25_000L) as ScanComparisonResult.Compared
        assertFalse(result.diff.securityChanged)
        assertFalse(result.diff.anyChanged)
        assertEquals(0, result.diff.rssiDeltaDb)
    }

    @Test fun rejectsSameSsidDifferentBssidAndExplainsMissingCachedOlderDuplicateAmbiguous() {
        val saved = (createScanBaseline(
            ap(ssid = "SharedOffice", bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 15_000L
        ) as SaveBaselineResult.Saved).baseline

        assertEquals(
            ScanComparisonResult.NoBaseline,
            compareWithBaseline(null, ap(), true, "Scan complete.", nowElapsedMs = 20_000L)
        )
        assertEquals(
            ScanComparisonResult.AmbiguousCandidate,
            compareWithBaseline(saved, ap(ssid = "SharedOffice", bssid = "02:00:00:00:00:00", seenAtMs = 20_000L), true, "Scan complete.", nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.DifferentAccessPoint(sameSsid = true),
            compareWithBaseline(saved, ap(ssid = "SharedOffice", bssid = "AA:BB:CC:DD:EE:20", seenAtMs = 20_000L), true, "Scan complete.", nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.DifferentAccessPoint(sameSsid = false),
            compareWithBaseline(saved, ap(ssid = "OtherNet", bssid = "AA:BB:CC:DD:EE:20", seenAtMs = 20_000L), true, "Scan complete.", nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.MissingInLatestScan,
            compareWithBaseline(saved, ap(bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 20_000L), true, "Scan complete.", missingInLatestScan = true, nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.DuplicateObservation(2),
            compareWithBaseline(saved, ap(bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 20_000L), true, "Scan complete.", duplicateCount = 2, nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.CachedOrUnverified,
            compareWithBaseline(saved, ap(bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 20_000L), fresh = false, statusMessage = "Cached.", nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.NotNewerObservation,
            compareWithBaseline(saved, ap(bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 10_000L), true, "Scan complete.", nowElapsedMs = 25_000L)
        )
        assertEquals(
            ScanComparisonResult.NotNewerObservation,
            compareWithBaseline(saved, ap(bssid = "AA:BB:CC:DD:EE:10", seenAtMs = 9_000L), true, "Scan complete.", nowElapsedMs = 25_000L)
        )
    }

    @Test fun invalidMetadataProducesUnknownValuesAndNoRssiDelta() {
        val saved = (createScanBaseline(
            ap(frequency = 2413, width = null, rssi = 0, seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 15_000L
        ) as SaveBaselineResult.Saved).baseline
        assertNull(saved.channel)
        assertNull(saved.channelWidth)
        assertNull(saved.rssiDbm)

        val newer = ap(frequency = 2437, width = ScanResult.CHANNEL_WIDTH_20MHZ, rssi = -60, seenAtMs = 20_000L)
        val result = compareWithBaseline(saved, newer, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 25_000L) as ScanComparisonResult.Compared
        assertNull(result.diff.rssiDeltaDb)
        assertTrue(result.diff.rssiChanged)
        assertTrue(result.diff.channelChanged)
        assertTrue(result.diff.widthChanged)

        // Private summary stays completely free of baseline/comparison/delta strings.
        val summary = formatPrivateDiagnosticSummary(
            buildPrivateDiagnosticSummaryInput(
                network = newer,
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                deviceEvidence = WpsDeviceEvidence(rootStatus = RootState.UNKNOWN),
                nowElapsedMs = 25_000L,
                sdkInt = 34
            )
        )
        listOf("baseline", "comparison", "delta", "AA:BB:CC:DD:EE:10", "SyntheticNet").forEach { forbidden ->
            assertFalse("Summary leaked '$forbidden':\n$summary", summary.contains(forbidden, ignoreCase = true))
        }
    }

    @Test fun sameChannelNumberOnDifferentBandsCountsAsChanged() {
        val band24 = ap(frequency = 2417, seenAtMs = 10_000L) // Channel 2 on 2.4 GHz
        val band6 = ap(frequency = 5935, seenAtMs = 20_000L)  // Channel 2 on 6 GHz
        assertEquals(2, band24.channel)
        assertEquals(2, band6.channel)

        val saved = (createScanBaseline(
            band24,
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 15_000L
        ) as SaveBaselineResult.Saved).baseline

        val result = compareWithBaseline(
            saved, band6, fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 25_000L
        ) as ScanComparisonResult.Compared
        assertTrue(result.diff.channelChanged)
        assertTrue(result.diff.anyChanged)
        assertEquals(2417, result.diff.beforeFrequencyMhz)
        assertEquals(5935, result.diff.afterFrequencyMhz)
    }

    @Test fun scannerDeduplicationPreservesIdenticalAndMixedCaseDuplicateCounts() {
        val mapped = listOfNotNull(
            mapScanResult("DupOne", "AA:BB:CC:DD:EE:40", "[WPA2-PSK-CCMP][ESS]", -65, 2437, 10_000_000L, ScanResult.CHANNEL_WIDTH_20MHZ),
            mapScanResult("DupOne", "AA:BB:CC:DD:EE:40", "[WPA2-PSK-CCMP][ESS]", -58, 2437, 20_000_000L, ScanResult.CHANNEL_WIDTH_20MHZ),
            mapScanResult("DupMixed", "AA:BB:CC:DD:EE:50", "[WPA2-PSK-CCMP][ESS]", -70, 5180, 15_000_000L, ScanResult.CHANNEL_WIDTH_80MHZ),
            mapScanResult("DupMixed", "aa:bb:cc:dd:ee:50", "[WPA2-PSK-CCMP][ESS]", -60, 5180, 25_000_000L, ScanResult.CHANNEL_WIDTH_80MHZ),
            mapScanResult("UniqueAP", "AA:BB:CC:DD:EE:60", "[WPA2-PSK-CCMP][ESS]", -55, 2412, 30_000_000L, ScanResult.CHANNEL_WIDTH_20MHZ)
        )
        val (visible, duplicateCounts) = processScanResults(mapped)

        // One visible row per normalized BSSID, keeping newest observation.
        assertEquals(3, visible.size)
        assertEquals(20_000L, visible.first { normalizeValidBssid(it.bssid) == "aa:bb:cc:dd:ee:40" }.seenAtMs)
        assertEquals(25_000L, visible.first { normalizeValidBssid(it.bssid) == "aa:bb:cc:dd:ee:50" }.seenAtMs)
        assertEquals(2, duplicateCounts["aa:bb:cc:dd:ee:40"])
        assertEquals(2, duplicateCounts["aa:bb:cc:dd:ee:50"])
        assertNull(duplicateCounts["aa:bb:cc:dd:ee:60"])

        // Preserved duplicate count rejects ambiguous baseline save and comparison even with 1 visible row.
        val dupRow = visible.first { normalizeValidBssid(it.bssid) == "aa:bb:cc:dd:ee:50" }
        assertEquals(
            SaveBaselineResult.Rejected(BaselineSaveIssue.DUPLICATE_OBSERVATION),
            createScanBaseline(
                dupRow,
                fresh = true,
                statusMessage = "Scan complete.",
                duplicateCount = duplicateCounts[scanIdentityKey(dupRow.bssid)] ?: 1,
                nowElapsedMs = 35_000L
            )
        )
        val savedUnique = (createScanBaseline(
            dupRow.copy(seenAtMs = 10_000L),
            fresh = true,
            statusMessage = "Scan complete.",
            duplicateCount = 1,
            nowElapsedMs = 35_000L
        ) as SaveBaselineResult.Saved).baseline
        assertEquals(
            ScanComparisonResult.DuplicateObservation(2),
            compareWithBaseline(
                savedUnique,
                dupRow,
                fresh = true,
                statusMessage = "Scan complete.",
                duplicateCount = duplicateCounts[scanIdentityKey(dupRow.bssid)] ?: 1,
                nowElapsedMs = 35_000L
            )
        )
    }
}
