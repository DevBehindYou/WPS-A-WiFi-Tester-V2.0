package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelOverlapTest {

    private fun ap(
        ssid: String = "SyntheticAP",
        bssid: String = "AA:BB:CC:DD:EE:01",
        frequency: Int,
        width: Int? = ScanResult.CHANNEL_WIDTH_20MHZ,
        centerFreq0: Int? = null,
        centerFreq1: Int? = null,
        channel: Int? = wifiChannelNumber(frequency),
        seenAtMs: Long = 10_000L
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        capabilities = "[WPA2-PSK-CCMP][ESS]",
        rssi = -60,
        frequency = frequency,
        isWpsAvailable = false,
        seenAtMs = seenAtMs,
        channelWidth = width,
        channel = channel,
        centerFreq0 = centerFreq0,
        centerFreq1 = centerFreq1
    )

    @Test fun twentyMhzUsesPrimaryFrequencyAcrossBandsAndIgnoresCenterFreq() {
        val ch1 = resolveChannelInterval(ap(frequency = 2412, centerFreq0 = 5210, centerFreq1 = 5775))
        assertNull(ch1.unknownReason)
        assertEquals(WifiBand.GHZ_2_4, ch1.band)
        assertEquals(1, ch1.channel)
        assertEquals(listOf(ChannelSegment(2402, 2422, 2412, true)), ch1.segments)

        val ch36 = resolveChannelInterval(ap(frequency = 5180, centerFreq0 = 2437))
        assertNull(ch36.unknownReason)
        assertEquals(WifiBand.GHZ_5, ch36.band)
        assertEquals(listOf(ChannelSegment(5170, 5190, 5180, true)), ch36.segments)

        val sixCh2 = resolveChannelInterval(ap(frequency = 5935, centerFreq0 = 0))
        assertNull(sixCh2.unknownReason)
        assertEquals(WifiBand.GHZ_6, sixCh2.band)
        assertEquals(2, sixCh2.channel)
        assertEquals(listOf(ChannelSegment(5925, 5945, 5935, true)), sixCh2.segments)
    }

    @Test fun overlappingEdgeTouchingAndDisjointAcross24Ghz() {
        val ch1 = ap(ssid = "Ch1", bssid = "AA:BB:CC:DD:EE:01", frequency = 2412) // 2402..2422
        val ch3 = ap(ssid = "Ch3", bssid = "AA:BB:CC:DD:EE:02", frequency = 2422) // 2412..2432 (overlaps ch1 & ch5)
        val ch5 = ap(ssid = "Ch5", bssid = "AA:BB:CC:DD:EE:03", frequency = 2432) // 2422..2442 (edge-touches ch1)
        val ch11 = ap(ssid = "Ch11", bssid = "AA:BB:CC:DD:EE:04", frequency = 2462) // 2452..2472 (disjoint)

        val snapshot = analyzeChannelOverlap(
            networks = listOf(ch1, ch3, ch5, ch11),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        val entries = snapshot.bandGroups.single().entries.associateBy { it.network.ssid }
        assertEquals(setOf(1), entries.getValue("Ch1").overlappingIndices)
        assertEquals(setOf(0, 2), entries.getValue("Ch3").overlappingIndices)
        assertEquals(setOf(1), entries.getValue("Ch5").overlappingIndices) // edge-touch with Ch1 is NOT overlap
        assertTrue(entries.getValue("Ch11").overlappingIndices.isEmpty())
        assertEquals(3, snapshot.overlappingCount)

        // 40 MHz on 2.4 GHz using reported centerFreq0
        val wide = ap(
            ssid = "Wide40", bssid = "AA:BB:CC:DD:EE:05", frequency = 2412,
            width = ScanResult.CHANNEL_WIDTH_40MHZ, centerFreq0 = 2422 // 2402..2442
        )
        val ch6 = ap(ssid = "Ch6", bssid = "AA:BB:CC:DD:EE:06", frequency = 2437) // 2427..2447
        val wideSnap = analyzeChannelOverlap(listOf(wide, ch6), true, "Scan complete.", 20_000L, 34)
        assertEquals(2, wideSnap.overlappingCount)
    }

    @Test fun overlappingEdgeTouchingAndDisjointAcross5Ghz() {
        val ch36 = ap(ssid = "Ch36", bssid = "AA:BB:CC:DD:EE:11", frequency = 5180) // 5170..5190
        val ch40 = ap(ssid = "Ch40", bssid = "AA:BB:CC:DD:EE:12", frequency = 5200) // 5190..5210 (edge-touches ch36)
        val ch36w80 = ap(
            ssid = "Ch36_80", bssid = "AA:BB:CC:DD:EE:13", frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 5210 // 5170..5250
        )
        val ch100 = ap(ssid = "Ch100", bssid = "AA:BB:CC:DD:EE:14", frequency = 5500) // 5490..5510 (disjoint)
        val ch36w160 = ap(
            ssid = "Ch36_160", bssid = "AA:BB:CC:DD:EE:15", frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_160MHZ, centerFreq0 = 5250 // 5170..5330
        )

        val snap = analyzeChannelOverlap(
            listOf(ch36, ch40, ch36w80, ch100, ch36w160),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        val byName = snap.bandGroups.single().entries.associateBy { it.network.ssid }
        assertEquals(setOf(2, 4), byName.getValue("Ch36").overlappingIndices) // NOT index 1 (ch40 edge-touch)
        assertEquals(setOf(2, 4), byName.getValue("Ch40").overlappingIndices) // NOT index 0 (ch36 edge-touch)
        assertTrue(byName.getValue("Ch100").overlappingIndices.isEmpty())
        assertEquals(4, snap.overlappingCount)
    }

    @Test fun overlappingEdgeTouchingAndDisjointAcross6GhzIncluding320Mhz() {
        val ch2 = ap(ssid = "Six2", bssid = "AA:BB:CC:DD:EE:21", frequency = 5935) // 5925..5945
        val ch1 = ap(ssid = "Six1", bssid = "AA:BB:CC:DD:EE:22", frequency = 5955) // 5945..5965 (edge-touches ch2)
        val w320a = ap(
            ssid = "W320A", bssid = "AA:BB:CC:DD:EE:23", frequency = 5955,
            width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 6105 // 5945..6265
        )
        val w320Overlap = ap(
            ssid = "W320B", bssid = "AA:BB:CC:DD:EE:24", frequency = 6115,
            width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 6265 // 6105..6425 (overlaps A)
        )
        val w320Edge = ap(
            ssid = "W320C", bssid = "AA:BB:CC:DD:EE:25", frequency = 6275,
            width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 6425 // 6265..6585 (edge-touches A, overlaps B)
        )
        val w320Disjoint = ap(
            ssid = "W320D", bssid = "AA:BB:CC:DD:EE:26", frequency = 6755,
            width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 6905 // 6745..7065
        )

        val snap = analyzeChannelOverlap(
            listOf(ch2, ch1, w320a, w320Overlap, w320Edge, w320Disjoint),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 20_000L,
            sdkInt = 33
        )
        val byName = snap.bandGroups.single().entries.associateBy { it.network.ssid }
        assertTrue(byName.getValue("Six2").overlappingIndices.isEmpty()) // edge-touch with Six1 & W320A
        assertEquals(setOf(2), byName.getValue("Six1").overlappingIndices)
        assertEquals(setOf(1, 3), byName.getValue("W320A").overlappingIndices) // edge-touch with W320C is false
        assertEquals(setOf(2, 4), byName.getValue("W320B").overlappingIndices)
        assertEquals(setOf(3), byName.getValue("W320C").overlappingIndices)
        assertTrue(byName.getValue("W320D").overlappingIndices.isEmpty())

        // API 32 does not support 320 MHz width
        val api32 = resolveChannelInterval(w320a, sdkInt = 32)
        assertEquals(UnknownIntervalReason.UNKNOWN_WIDTH, api32.unknownReason)
        assertTrue(api32.segments.isEmpty())

        // 320 MHz on 5 GHz is inconsistent
        val invalid320On5 = resolveChannelInterval(
            ap(frequency = 5180, width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 5250),
            sdkInt = 33
        )
        assertEquals(UnknownIntervalReason.INCONSISTENT_METADATA, invalid320On5.unknownReason)
    }

    @Test fun eightyPlusEightyUsesTwoSeparateSegmentsAndRespectsGap() {
        val split = ap(
            ssid = "Split", bssid = "AA:BB:CC:DD:EE:31", frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5775
        )
        val inGap = ap(ssid = "Gap", bssid = "AA:BB:CC:DD:EE:32", frequency = 5500) // 5490..5510
        val inSecondary = ap(ssid = "SecHit", bssid = "AA:BB:CC:DD:EE:33", frequency = 5745) // 5735..5755

        val interval = resolveChannelInterval(split, sdkInt = 34)
        assertNull(interval.unknownReason)
        assertEquals(
            listOf(
                ChannelSegment(5170, 5250, 5210, isPrimarySegment = true),
                ChannelSegment(5735, 5815, 5775, isPrimarySegment = false)
            ),
            interval.segments
        )

        val snap = analyzeChannelOverlap(listOf(split, inGap, inSecondary), true, "Scan complete.", 20_000L, 34)
        val byName = snap.bandGroups.single().entries.associateBy { it.network.ssid }
        assertEquals(setOf(2), byName.getValue("Split").overlappingIndices)
        assertTrue(byName.getValue("Gap").overlappingIndices.isEmpty())
        assertEquals(setOf(0), byName.getValue("SecHit").overlappingIndices)

        // Upper primary segment still sorts lower secondary segment first while preserving isPrimarySegment.
        val upperPrimary = resolveChannelInterval(
            ap(
                frequency = 5745,
                width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ,
                centerFreq0 = 5775,
                centerFreq1 = 5210
            ),
            sdkInt = 34
        )
        assertEquals(
            listOf(
                ChannelSegment(5170, 5250, 5210, isPrimarySegment = false),
                ChannelSegment(5735, 5815, 5775, isPrimarySegment = true)
            ),
            upperPrimary.segments
        )
    }

    @Test fun missingAndInconsistentMetadataFlaggedUnknown() {
        assertEquals(
            UnknownIntervalReason.UNKNOWN_BAND,
            resolveChannelInterval(ap(frequency = 900)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.UNKNOWN_CHANNEL,
            resolveChannelInterval(ap(frequency = 2413)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(ap(frequency = 2437, channel = 11)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.UNKNOWN_WIDTH,
            resolveChannelInterval(ap(frequency = 5180, width = null)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.UNKNOWN_WIDTH,
            resolveChannelInterval(ap(frequency = 5180, width = 99)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.MISSING_CENTER,
            resolveChannelInterval(ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = null)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.MISSING_CENTER,
            resolveChannelInterval(ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 0)).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.MISSING_CENTER,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = null)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = -5210)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 2437)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5745, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 5210)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 5215) // off 20 MHz grid
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5210)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 5180, width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5250)
            ).unknownReason
        )
        assertEquals(
            UnknownIntervalReason.INCONSISTENT_METADATA,
            resolveChannelInterval(
                ap(frequency = 2412, width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 2432) // exits 2.4 GHz band
            ).unknownReason
        )
    }

    @Test fun rejectsInvalidBandWidthAndSecondaryCenterAndExcludesFromOverlapCounts() {
        val bad24Wide = ap(
            ssid = "Bad24_80", bssid = "AA:BB:CC:DD:EE:61", frequency = 2412,
            width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 2442
        )
        val valid24 = ap(
            ssid = "Valid24", bssid = "AA:BB:CC:DD:EE:62", frequency = 2437,
            width = ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val badSplitSecondary = ap(
            ssid = "BadSplit", bssid = "AA:BB:CC:DD:EE:63", frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5601
        )
        val validSplit = ap(
            ssid = "ValidSplit", bssid = "AA:BB:CC:DD:EE:64", frequency = 5180,
            width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5775
        )
        val valid5Peer = ap(
            ssid = "Peer5", bssid = "AA:BB:CC:DD:EE:65", frequency = 5600,
            width = ScanResult.CHANNEL_WIDTH_20MHZ
        )

        assertEquals(UnknownIntervalReason.INCONSISTENT_METADATA, resolveChannelInterval(bad24Wide, sdkInt = 34).unknownReason)
        assertEquals(UnknownIntervalReason.INCONSISTENT_METADATA, resolveChannelInterval(badSplitSecondary, sdkInt = 34).unknownReason)

        val snap = analyzeChannelOverlap(
            networks = listOf(bad24Wide, valid24, badSplitSecondary, validSplit, valid5Peer),
            fresh = true,
            statusMessage = "Scan complete.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        // Only Valid24, ValidSplit, and Peer5 are plotted; neither invalid entry enters bandGroups or overlap counts.
        assertEquals(2, snap.unknownEntries.size)
        assertTrue(snap.unknownEntries.all { it.unknownReason == UnknownIntervalReason.INCONSISTENT_METADATA })
        assertEquals(0, snap.overlappingCount)
        assertEquals(listOf("Valid24"), snap.bandGroups.first { it.band == WifiBand.GHZ_2_4 }.entries.map { it.network.ssid })
        assertEquals(
            setOf("ValidSplit", "Peer5"),
            snap.bandGroups.first { it.band == WifiBand.GHZ_5 }.entries.map { it.network.ssid }.toSet()
        )
        // Verify valid 5210/5775 split segments remain intact.
        val splitEntry = snap.bandGroups.first { it.band == WifiBand.GHZ_5 }.entries.first { it.network.ssid == "ValidSplit" }
        assertEquals(
            listOf(
                ChannelSegment(5170, 5250, 5210, isPrimarySegment = true),
                ChannelSegment(5735, 5815, 5775, isPrimarySegment = false)
            ),
            splitEntry.segments
        )
    }

    @Test fun emptyCachedAgeAndMapScanResultForwardCenterFrequencies() {
        val empty = analyzeChannelOverlap(emptyList(), fresh = false, statusMessage = null, nowElapsedMs = 20_000L, sdkInt = 34)
        assertEquals(0, empty.totalCount)
        assertTrue(empty.bandGroups.isEmpty())
        assertTrue(empty.unknownEntries.isEmpty())
        assertFalse(empty.snapshotFresh)
        assertNull(empty.oldestAgeSeconds)
        assertNull(empty.newestAgeSeconds)

        val mappedZero = mapScanResult(
            ssid = "ZeroCenter", bssid = "AA:BB:CC:DD:EE:41", capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -60, frequencyMhz = 5180, timestampUs = 15_000_000L,
            rawChannelWidth = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = 0, centerFreq1 = 0
        )!!
        assertNull(mappedZero.centerFreq0)
        assertNull(mappedZero.centerFreq1)

        val mappedValid = mapScanResult(
            ssid = "SplitMapped", bssid = "AA:BB:CC:DD:EE:42", capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -58, frequencyMhz = 5180, timestampUs = 8_000_000L,
            rawChannelWidth = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ, centerFreq0 = 5210, centerFreq1 = 5775
        )!!
        assertEquals(5210, mappedValid.centerFreq0)
        assertEquals(5775, mappedValid.centerFreq1)

        val cached = analyzeChannelOverlap(
            listOf(mappedZero, mappedValid),
            fresh = false,
            statusMessage = "Scan includes cached results.",
            nowElapsedMs = 20_000L,
            sdkInt = 34
        )
        assertFalse(cached.snapshotFresh)
        assertEquals(5L, cached.newestAgeSeconds)
        assertEquals(12L, cached.oldestAgeSeconds)
        assertEquals(1, cached.bandGroups.size)
        assertEquals(1, cached.unknownEntries.size)
        assertEquals(UnknownIntervalReason.MISSING_CENTER, cached.unknownEntries.single().unknownReason)

        // Zero and future timestamps yield null age and cached status even when fresh=true
        val badTs = ap(frequency = 2412, seenAtMs = 25_000L)
        val badTsZero = ap(frequency = 2437, seenAtMs = 0L)
        val badSnap = analyzeChannelOverlap(listOf(badTs, badTsZero), fresh = true, statusMessage = "Scan complete.", nowElapsedMs = 20_000L, sdkInt = 34)
        assertFalse(badSnap.snapshotFresh)
        assertNull(badSnap.oldestAgeSeconds)
        assertNull(badSnap.newestAgeSeconds)
        assertTrue(badSnap.bandGroups.single().entries.all { !it.isFresh && it.observationAgeSeconds == null })
    }
}
