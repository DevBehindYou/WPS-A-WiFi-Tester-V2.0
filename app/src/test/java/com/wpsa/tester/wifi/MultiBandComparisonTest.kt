package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import com.wpsa.tester.root.RootState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiBandComparisonTest {

    private fun ap(
        ssid: String = "SharedRouter",
        bssid: String,
        frequency: Int,
        security: String = "WPA2 / WPA3",
        isWps: Boolean = false,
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

    @Test fun comparesAllThreeBandPairsExplicitly() {
        val band24 = ap(bssid = "AA:BB:CC:DD:EE:01", frequency = 2437, width = ScanResult.CHANNEL_WIDTH_20MHZ, rssi = -68, isWps = true, seenAtMs = 15_000L)
        val band5 = ap(bssid = "AA:BB:CC:DD:EE:02", frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, rssi = -56, isWps = false, seenAtMs = 12_000L)
        val band6 = ap(bssid = "AA:BB:CC:DD:EE:03", frequency = 5955, width = ScanResult.CHANNEL_WIDTH_160MHZ, rssi = -72, isWps = false, seenAtMs = 18_000L)

        val snap = buildMultiBandSnapshot(listOf(band24, band5, band6), emptyMap(), true, "Scan complete.", 20_000L, 34)
        assertTrue(snap.snapshotFresh)
        assertEquals(2L, snap.newestAgeSeconds)
        assertEquals(8L, snap.oldestAgeSeconds)

        // 2.4 <-> 5
        val r245 = compareMultiBandSelection(snap.candidates, 1, 2) as MultiBandComparisonResult.Ready
        assertEquals(WifiBand.GHZ_2_4, r245.data.first.band)
        assertEquals(WifiBand.GHZ_5, r245.data.second.band)
        assertTrue(r245.data.sameSsidNotice)
        assertTrue(r245.data.wpsDiffers)
        assertTrue(r245.data.channelDiffers)
        assertTrue(r245.data.frequencyDiffers)
        assertTrue(r245.data.widthDiffers)
        assertTrue(r245.data.rssiDiffers)
        assertEquals(12, r245.data.rssiDeltaDb)
        assertTrue(r245.data.ageDiffers)
        assertFalse(r245.data.securityDiffers)

        // 2.4 <-> 6
        val r246 = compareMultiBandSelection(snap.candidates, 1, 3) as MultiBandComparisonResult.Ready
        assertEquals(WifiBand.GHZ_2_4, r246.data.first.band)
        assertEquals(WifiBand.GHZ_6, r246.data.second.band)
        assertEquals(-4, r246.data.rssiDeltaDb)

        // 5 <-> 6
        val r56 = compareMultiBandSelection(snap.candidates, 2, 3) as MultiBandComparisonResult.Ready
        assertEquals(WifiBand.GHZ_5, r56.data.first.band)
        assertEquals(WifiBand.GHZ_6, r56.data.second.band)
        assertFalse(r56.data.wpsDiffers)
        assertEquals(-16, r56.data.rssiDeltaDb)
    }

    @Test fun treatsReorderedSecurityAsEqualAndUnknownValuesAsNonDifferences() {
        val a = ap(
            ssid = "", bssid = "AA:BB:CC:DD:EE:11", frequency = 2413, // unmapped channel
            security = "WPA2 / WPA3", width = null, rssi = 0, seenAtMs = 0L
        )
        val b = ap(
            ssid = "<Hidden SSID>", bssid = "AA:BB:CC:DD:EE:12", frequency = 5180,
            security = " wpa3 / WPA2 ", width = ScanResult.CHANNEL_WIDTH_80MHZ, rssi = -58, seenAtMs = 15_000L
        )
        val c = ap(
            ssid = "Other", bssid = "AA:BB:CC:DD:EE:13", frequency = 5955,
            security = "Unknown", width = OVERLAP_CHANNEL_WIDTH_320MHZ, rssi = -60, seenAtMs = 25_000L // future ts
        )

        val snap = buildMultiBandSnapshot(listOf(a, b, c), emptyMap(), fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 20_000L, sdkInt = 32)
        assertFalse(snap.snapshotFresh)

        val ab = compareMultiBandSelection(snap.candidates, 1, 2) as MultiBandComparisonResult.Ready
        assertFalse(ab.data.sameSsidNotice) // Hidden SSIDs must not trigger same-name notice
        assertTrue(ab.data.securityKnown)
        assertFalse(ab.data.securityDiffers) // Reordered equivalent tokens
        assertNull(ab.data.first.channel) // Unmapped 2413 MHz
        assertNull(ab.data.first.validFrequencyMhz) // Unmapped 2413 MHz treated as unknown
        assertFalse(ab.data.channelDiffers) // a.channel is null
        assertFalse(ab.data.frequencyDiffers) // a.validFrequencyMhz is null
        assertFalse(ab.data.widthDiffers) // a.width is null
        assertFalse(ab.data.rssiDiffers) // a.rssi is invalid (0)
        assertNull(ab.data.rssiDeltaDb)
        assertFalse(ab.data.ageDiffers) // a.seenAtMs is 0 -> null age
        assertFalse(ab.data.first.isFresh)
        assertTrue(ab.data.second.isFresh)

        val bc = compareMultiBandSelection(snap.candidates, 2, 3) as MultiBandComparisonResult.Ready
        assertFalse(bc.data.securityKnown)
        assertFalse(bc.data.securityDiffers) // Unknown security never highlighted as different
        assertFalse(bc.data.widthDiffers) // 320 MHz unsupported on API 32 -> null width
        assertFalse(bc.data.ageDiffers) // Future timestamp -> null age
        assertFalse(bc.data.second.isFresh)

        // API 34: impossible widths (80 MHz on 2.4 GHz, 320 MHz on 5 GHz) are Unknown;
        // valid 6 GHz 320 MHz and valid widths without center metadata are preserved.
        val bad24 = ap(bssid = "AA:BB:CC:DD:EE:14", frequency = 2412, width = ScanResult.CHANNEL_WIDTH_80MHZ)
        val bad5 = ap(bssid = "AA:BB:CC:DD:EE:15", frequency = 5180, width = OVERLAP_CHANNEL_WIDTH_320MHZ)
        val valid5NoCenter = ap(bssid = "AA:BB:CC:DD:EE:16", frequency = 5200, width = ScanResult.CHANNEL_WIDTH_80MHZ) // centerFreq0 = null
        val valid6w320 = ap(bssid = "AA:BB:CC:DD:EE:17", frequency = 5955, width = OVERLAP_CHANNEL_WIDTH_320MHZ)
        val api34Snap = buildMultiBandSnapshot(
            listOf(bad24, bad5, valid5NoCenter, valid6w320),
            emptyMap(),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        assertNull(api34Snap.candidates[0].width)
        assertNull(api34Snap.candidates[0].widthLabel)
        assertNull(api34Snap.candidates[1].width)
        assertNull(api34Snap.candidates[1].widthLabel)
        assertEquals(ScanResult.CHANNEL_WIDTH_80MHZ, api34Snap.candidates[2].width)
        assertEquals("80 MHz", api34Snap.candidates[2].widthLabel)
        assertEquals(OVERLAP_CHANNEL_WIDTH_320MHZ, api34Snap.candidates[3].width)
        assertEquals("320 MHz", api34Snap.candidates[3].widthLabel)
        val impossiblePair = compareMultiBandSelection(api34Snap.candidates, 1, 2) as MultiBandComparisonResult.Ready
        assertFalse(impossiblePair.data.widthDiffers)
        val validPair = compareMultiBandSelection(api34Snap.candidates, 3, 4) as MultiBandComparisonResult.Ready
        assertTrue(validPair.data.widthDiffers)
    }

    @Test fun rejectsIdentityConflictsSameBandDuplicatesAndUnknownBand() {
        val valid24 = ap(bssid = "AA:BB:CC:DD:EE:21", frequency = 2412)
        val sameBand24 = ap(bssid = "AA:BB:CC:DD:EE:22", frequency = 2462)
        val mixedCaseDupA = ap(bssid = "AA:BB:CC:DD:EE:23", frequency = 5180)
        val mixedCaseDupB = ap(bssid = "aa:bb:cc:dd:ee:23", frequency = 5955)
        val redacted = ap(bssid = "02:00:00:00:00:00", frequency = 5200)
        val unknownBand = ap(bssid = "AA:BB:CC:DD:EE:24", frequency = 900)
        val preservedDup = ap(bssid = "AA:BB:CC:DD:EE:25", frequency = 5975)

        val singleSnap = buildMultiBandSnapshot(listOf(valid24), emptyMap(), true, "Scan complete.", 20_000L, 34)
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.INSUFFICIENT_CANDIDATES),
            compareMultiBandSelection(singleSnap.candidates, 1, 1)
        )

        val snap = buildMultiBandSnapshot(
            listOf(valid24, sameBand24, mixedCaseDupA, mixedCaseDupB, redacted, unknownBand, preservedDup),
            scanDuplicateCounts = mapOf("aa:bb:cc:dd:ee:25" to 2),
            fresh = false,
            statusMessage = "Cached.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        assertFalse(snap.snapshotFresh)
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.MISSING_SELECTION),
            compareMultiBandSelection(snap.candidates, 1, null)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.SAME_ACCESS_POINT),
            compareMultiBandSelection(snap.candidates, 1, 1)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.SAME_BAND),
            compareMultiBandSelection(snap.candidates, 1, 2)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.DUPLICATE_IDENTITY),
            compareMultiBandSelection(snap.candidates, 1, 3)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.DUPLICATE_IDENTITY),
            compareMultiBandSelection(snap.candidates, 3, 4)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.AMBIGUOUS_IDENTITY),
            compareMultiBandSelection(snap.candidates, 1, 5)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.UNKNOWN_BAND),
            compareMultiBandSelection(snap.candidates, 1, 6)
        )
        assertEquals(
            MultiBandComparisonResult.Invalid(MultiBandIssue.DUPLICATE_IDENTITY),
            compareMultiBandSelection(snap.candidates, 1, 7)
        )

        // Private summary stays independent of multi-band comparison and identifiers.
        val summary = formatPrivateDiagnosticSummary(
            buildPrivateDiagnosticSummaryInput(
                network = valid24,
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                deviceEvidence = WpsDeviceEvidence(rootStatus = RootState.UNKNOWN),
                nowElapsedMs = 20_000L,
                sdkInt = 34
            )
        )
        listOf("multiband", "multi-band", "SharedRouter", "AA:BB:CC:DD:EE:21").forEach { forbidden ->
            assertFalse("Summary leaked '$forbidden':\n$summary", summary.contains(forbidden, ignoreCase = true))
        }
    }
}
