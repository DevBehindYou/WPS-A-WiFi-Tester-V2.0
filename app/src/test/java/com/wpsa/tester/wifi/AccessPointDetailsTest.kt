package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class AccessPointDetailsTest {

    @Test
    fun mapsStandardChannelsAcrossBands() {
        assertEquals(1, wifiChannelNumber(2412))
        assertEquals(6, wifiChannelNumber(2437))
        assertEquals(13, wifiChannelNumber(2472))
        assertEquals(14, wifiChannelNumber(2484))

        assertEquals(36, wifiChannelNumber(5180))
        assertEquals(64, wifiChannelNumber(5320))
        assertEquals(100, wifiChannelNumber(5500))
        assertEquals(144, wifiChannelNumber(5720))
        assertEquals(149, wifiChannelNumber(5745))
        assertEquals(177, wifiChannelNumber(5885))

        assertEquals(2, wifiChannelNumber(5935))
        assertEquals(1, wifiChannelNumber(5955))
        assertEquals(33, wifiChannelNumber(6115))
        assertEquals(233, wifiChannelNumber(7115))
    }

    @Test
    fun returnsNullForMissingOrUnmappedFrequencies() {
        assertNull(wifiChannelNumber(0))
        assertNull(wifiChannelNumber(-1))
        assertNull(wifiChannelNumber(2413))
        assertNull(wifiChannelNumber(5165))
        assertNull(wifiChannelNumber(5340))
        assertNull(wifiChannelNumber(5940))
        assertNull(wifiChannelNumber(7120))
    }

    @Test
    fun mapsKnownChannelWidthsAndRejectsUnknownValues() {
        assertEquals("20 MHz", channelWidthLabel(ScanResult.CHANNEL_WIDTH_20MHZ))
        assertEquals("40 MHz", channelWidthLabel(ScanResult.CHANNEL_WIDTH_40MHZ))
        assertEquals("80 MHz", channelWidthLabel(ScanResult.CHANNEL_WIDTH_80MHZ))
        assertEquals("160 MHz", channelWidthLabel(ScanResult.CHANNEL_WIDTH_160MHZ))
        assertEquals("80+80 MHz", channelWidthLabel(ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ))
        assertEquals("320 MHz", channelWidthLabel(5))

        assertNull(channelWidthLabel(null))
        assertNull(channelWidthLabel(-1))
        assertNull(channelWidthLabel(99))
    }

    @Test
    fun validatesRssiAndHandlesMissingValues() {
        assertTrue(isValidRssi(-45))
        assertTrue(isValidRssi(-90))
        assertTrue(isValidRssi(-1))
        assertTrue(isValidRssi(-126))

        assertFalse(isValidRssi(0))
        assertFalse(isValidRssi(12))
        assertFalse(isValidRssi(-127))
        assertFalse(isValidRssi(Int.MIN_VALUE))
    }

    @Test
    fun formatsObservationTimeAndRejectsMissingOrFutureTimestamps() {
        var capturedWallTime: Long? = null
        val formatted = formatObservationTime(
            seenAtMs = 30_000L,
            nowElapsedMs = 45_000L,
            nowWallMs = 1_700_000_015_000L,
            formatter = { date: Date ->
                capturedWallTime = date.time
                "formatted-time"
            }
        )
        assertEquals("formatted-time", formatted)
        assertEquals(1_700_000_000_000L, capturedWallTime)

        assertNull(formatObservationTime(seenAtMs = 0L, nowElapsedMs = 45_000L, nowWallMs = 1_700_000_015_000L))
        assertNull(formatObservationTime(seenAtMs = -5L, nowElapsedMs = 45_000L, nowWallMs = 1_700_000_015_000L))
        assertNull(formatObservationTime(seenAtMs = 50_000L, nowElapsedMs = 45_000L, nowWallMs = 1_700_000_015_000L))
        assertNull(formatObservationTime(seenAtMs = 1_000L, nowElapsedMs = 5_000_000L, nowWallMs = 1_000L))
    }

    @Test
    fun preservesStaleLabelsAndNeverTreatsUnverifiedDataAsFresh() {
        val throttled = resolveObservationStatus(
            fresh = false,
            statusMessage = "Scan declined or throttled. Showing cached results.",
            seenAtMs = 20_000L,
            nowElapsedMs = 40_000L
        )
        assertFalse(throttled.isFresh)
        assertEquals("Scan declined or throttled. Showing cached results.", throttled.message)

        val mixed = resolveObservationStatus(
            fresh = false,
            statusMessage = "Scan includes cached results.",
            seenAtMs = 20_000L,
            nowElapsedMs = 40_000L
        )
        assertFalse(mixed.isFresh)
        assertEquals("Scan includes cached results.", mixed.message)

        val staleComplete = resolveObservationStatus(
            fresh = false,
            statusMessage = "Scan complete.",
            seenAtMs = 20_000L,
            nowElapsedMs = 40_000L
        )
        assertFalse(staleComplete.isFresh)
        assertNull(staleComplete.message)

        val freshWithoutTimestamp = resolveObservationStatus(
            fresh = true,
            statusMessage = "Scan complete.",
            seenAtMs = 0L,
            nowElapsedMs = 40_000L
        )
        assertFalse(freshWithoutTimestamp.isFresh)
        assertNull(freshWithoutTimestamp.message)

        val freshWithFutureTimestamp = resolveObservationStatus(
            fresh = true,
            statusMessage = "Scan complete.",
            seenAtMs = 50_000L,
            nowElapsedMs = 40_000L
        )
        assertFalse(freshWithFutureTimestamp.isFresh)
        assertNull(freshWithFutureTimestamp.message)

        val freshValid = resolveObservationStatus(
            fresh = true,
            statusMessage = "Scan complete.",
            seenAtMs = 39_000L,
            nowElapsedMs = 40_000L
        )
        assertTrue(freshValid.isFresh)
        assertEquals("Scan complete.", freshValid.message)
    }

    @Test
    fun wifiNetworkPopulatesChannelAndLeavesUnknownWidthNullByDefault() {
        val standard = WifiNetwork(
            ssid = "LabAP",
            bssid = "02:00:00:00:00:01",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -58,
            frequency = 5180,
            isWpsAvailable = false,
            channelWidth = ScanResult.CHANNEL_WIDTH_80MHZ
        )
        assertEquals("5 GHz", standard.band)
        assertEquals(36, standard.channel)
        assertEquals("80 MHz", channelWidthLabel(standard.channelWidth))
        assertEquals("Good", standard.signalStrength)

        val missing = WifiNetwork(
            ssid = "",
            bssid = "02:00:00:00:00:02",
            capabilities = "",
            rssi = 0,
            frequency = 0,
            isWpsAvailable = false
        )
        assertEquals("Unknown Band", missing.band)
        assertNull(missing.channel)
        assertNull(missing.channelWidth)
        assertFalse(isValidRssi(missing.rssi))
        assertEquals(0L, missing.seenAtMs)
    }

    @Test
    fun mapScanResultReturnsNullChannelForUnmappedFrequenciesAcrossApiLevels() {
        val unmapped = listOf(0, -1, 2413, 2477, 5165, 5340, 5940, 7120)
        for (sdk in listOf(24, 30, 31, 33, 34, 36)) {
            for (freq in unmapped) {
                val mapped = mapScanResult(
                    ssid = "SyntheticAP",
                    bssid = "02:00:00:00:00:99",
                    capabilities = "[WPA2-PSK-CCMP][ESS]",
                    rssi = -60,
                    frequencyMhz = freq,
                    timestampUs = 50_000_000L,
                    rawChannelWidth = ScanResult.CHANNEL_WIDTH_20MHZ,
                    sdkInt = sdk
                )
                assertNull("Expected null channel for $freq MHz on API $sdk", mapped?.channel)
            }
        }
    }

    @Test
    fun mapScanResultMapsStandardFieldsAndGuards320MhzToApi33() {
        val api32 = mapScanResult(
            ssid = "",
            bssid = "02:00:00:00:00:42",
            capabilities = "[RSN-SAE-CCMP][WPS][ESS]",
            rssi = -54,
            frequencyMhz = 5955,
            timestampUs = 123_456_000L,
            rawChannelWidth = 5,
            sdkInt = 32
        )
        assertEquals("<Hidden SSID>", api32?.ssid)
        assertEquals(1, api32?.channel)
        assertEquals("6 GHz", api32?.band)
        assertNull(api32?.channelWidth)
        assertEquals(123_456L, api32?.seenAtMs)
        assertTrue(api32?.isWpsAvailable == true)

        val api33 = mapScanResult(
            ssid = "WiFi7Lab",
            bssid = "02:00:00:00:00:43",
            capabilities = "[RSN-SAE-CCMP][ESS]",
            rssi = -54,
            frequencyMhz = 5955,
            timestampUs = 123_456_000L,
            rawChannelWidth = 5,
            sdkInt = 33
        )
        assertEquals(1, api33?.channel)
        assertEquals("320 MHz", channelWidthLabel(api33?.channelWidth))

        assertNull(
            mapScanResult(
                ssid = "NoBssid",
                bssid = " ",
                capabilities = "[ESS]",
                rssi = -60,
                frequencyMhz = 2412,
                timestampUs = 1_000L,
                rawChannelWidth = ScanResult.CHANNEL_WIDTH_20MHZ
            )
        )
    }
}
