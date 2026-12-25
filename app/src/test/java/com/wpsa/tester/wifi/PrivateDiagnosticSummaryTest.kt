package com.wpsa.tester.wifi

import android.net.wifi.ScanResult
import com.wpsa.tester.root.RootState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PrivateDiagnosticSummaryTest {

    @Test
    fun summaryExcludesIdentifiersSecretsRawCapabilitiesAndLogs() {
        val syntheticSsid = "CorpSecretOffice-5G"
        val syntheticBssid = "DE:AD:BE:EF:12:34"
        val syntheticIpv4 = "192.168.42.17"
        val syntheticIpv6 = "fe80::1234:5678:9abc:def0"
        val syntheticPin = "PIN=12345670"
        val syntheticCredential = "psk=SuperSecretPassphrase!"
        val syntheticLog = "E/wpa_supplicant: iface=wlan0 cmd=WPS_PIN fail"
        val syntheticIface = "wlan9_secret_iface"
        val syntheticStatus = "Scan note ssid=$syntheticSsid bssid=$syntheticBssid ip=$syntheticIpv4"

        val network = WifiNetwork(
            ssid = syntheticSsid,
            bssid = syntheticBssid,
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS][$syntheticIpv4][$syntheticIpv6][$syntheticPin][$syntheticCredential][$syntheticLog]",
            rssi = -52,
            frequency = 2437,
            isWpsAvailable = true,
            security = "WPA3 / WPA2 / $syntheticSsid\n$syntheticIpv4\n$syntheticCredential",
            seenAtMs = 1_000L,
            channelWidth = ScanResult.CHANNEL_WIDTH_40MHZ
        )
        val connection = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected(
                bssid = syntheticBssid.lowercase(),
                securityType = WIFI_SECURITY_SAE
            ),
            checkedAtMs = 1_500L
        )
        val evidence = WpsDeviceEvidence(
            rootStatus = RootState.GRANTED,
            activeInterface = syntheticIface,
            methodsChecked = true,
            pbcListed = true,
            pinListed = true
        )

        val input = buildPrivateDiagnosticSummaryInput(
            network = network,
            fresh = true,
            statusMessage = syntheticStatus,
            connection = connection,
            deviceEvidence = evidence,
            nowElapsedMs = 2_000L,
            sdkInt = 34
        )
        val summary = formatPrivateDiagnosticSummary(input)

        listOf(
            syntheticSsid,
            syntheticBssid,
            syntheticBssid.lowercase(),
            syntheticIpv4,
            syntheticIpv6,
            syntheticPin,
            "12345670",
            syntheticCredential,
            "SuperSecretPassphrase",
            syntheticLog,
            "wpa_supplicant",
            syntheticIface,
            syntheticStatus,
            "WPS_PIN"
        ).forEach { forbidden ->
            assertFalse("Summary leaked forbidden value: $forbidden\n$summary", summary.contains(forbidden, ignoreCase = true))
        }

        val expected = listOf(
            "WPS/A Tester — Private Access Point Summary",
            "Identifiers omitted (no SSID, BSSID, IP, credentials, or logs)",
            "",
            "Band: 2.4 GHz",
            "Channel: 6 (2437 MHz)",
            "Channel width: 40 MHz",
            "Signal: -52 dBm (Good)",
            "Observation: Fresh scan result",
            "Advertised security: WPA3 / WPA2",
            "Connected security: WPA3 (SAE)",
            "WPS advertisement: Observed in scan",
            "Device WPS support: Listed (PBC, PIN)",
            "Session outcome: Unavailable (not run)",
            "Android API: 34"
        ).joinToString("\n")
        assertEquals(expected, summary)
    }

    @Test
    fun cachedAndMissingMetadataFormatAsUnknownAndPreserveFreshness() {
        val network = WifiNetwork(
            ssid = "HiddenLab",
            bssid = "AA:BB:CC:DD:EE:11",
            capabilities = "[ESS]",
            rssi = 0,
            frequency = 2413,
            isWpsAvailable = false,
            security = "   \n10.0.0.1\nsecret=abc",
            seenAtMs = 0L,
            channelWidth = null
        )
        val input = buildPrivateDiagnosticSummaryInput(
            network = network,
            fresh = true, // invalid seenAtMs forces cached/unverified status
            statusMessage = "Scan complete.",
            connection = ConnectionSnapshot(
                state = ConnectionSecurityState.Connected(
                    bssid = "AA:BB:CC:DD:EE:22",
                    securityType = WIFI_SECURITY_PSK
                )
            ),
            deviceEvidence = WpsDeviceEvidence(rootStatus = RootState.DENIED),
            nowElapsedMs = 5_000L,
            sdkInt = 34
        )
        val summary = formatPrivateDiagnosticSummary(input)

        val expected = listOf(
            "WPS/A Tester — Private Access Point Summary",
            "Identifiers omitted (no SSID, BSSID, IP, credentials, or logs)",
            "",
            "Band: 2.4 GHz",
            "Channel: Unknown (2413 MHz)",
            "Channel width: Unknown",
            "Signal: Unknown",
            "Observation: Cached or unverified result",
            "Advertised security: Unknown",
            "Connected security: Connected to another access point",
            "WPS advertisement: Not observed in scan",
            "Device WPS support: Unknown (root unavailable)",
            "Session outcome: Unavailable (not run)",
            "Android API: 34"
        ).joinToString("\n")
        assertEquals(expected, summary)
    }

    @Test
    fun securityLabelParserDropsUnknownMultilineAndInjectedTokens() {
        assertEquals(
            listOf(SummarySecurityLabel.WPA3, SummarySecurityLabel.WPA2),
            parseSummarySecurityLabels("WPA3 / secret\n192.168.0.1 / WPA2 / PIN=12345670 / WPA3")
        )
        assertEquals(
            listOf(SummarySecurityLabel.UNKNOWN),
            parseSummarySecurityLabels("CustomRouter\npassword=1234 / 172.16.0.1")
        )
        assertEquals(
            listOf(SummarySecurityLabel.UNKNOWN),
            parseSummarySecurityLabels("")
        )
        assertEquals(SummarySecurityLabel.UNKNOWN, parseSummarySecurityLabel("WPA2\nleak"))
        assertEquals(SummarySecurityLabel.EASY_CONNECT_DPP, parseSummarySecurityLabel("Easy Connect (DPP)"))
    }

    @Test
    fun formatterClampsInvalidNumbersAndHandlesAllConnectionStates() {
        val malformed = PrivateDiagnosticSummaryInput(
            band = parseSummaryBand(9999),
            channel = 999,
            frequencyMhz = 9999,
            channelWidth = parseSummaryChannelWidth(99),
            rssiDbm = -200,
            signalQuality = parseSummarySignalQuality(-200),
            freshness = SummaryFreshness.CACHED,
            advertisedSecurity = emptyList(),
            connectedSecurity = SummaryConnectedSecurity.UnsupportedApi,
            wpsAdvertisement = WpsAdvertisementStatus.NotObserved,
            deviceWpsSupport = WpsDeviceSupportStatus.UnknownInterfaceMissing,
            androidApiLevel = 29
        )
        val unsupportedSummary = formatPrivateDiagnosticSummary(malformed)
        assertEquals(
            listOf(
                "WPS/A Tester — Private Access Point Summary",
                "Identifiers omitted (no SSID, BSSID, IP, credentials, or logs)",
                "",
                "Band: Unknown",
                "Channel: Unknown",
                "Channel width: Unknown",
                "Signal: Unknown",
                "Observation: Cached or unverified result",
                "Advertised security: Unknown",
                "Connected security: Unavailable (requires Android 12+)",
                "WPS advertisement: Not observed in scan",
                "Device WPS support: Unknown (interface missing)",
                "Session outcome: Unavailable (not run)",
                "Android API: 29"
            ).joinToString("\n"),
            unsupportedSummary
        )

        val disconnected = formatPrivateDiagnosticSummary(
            malformed.copy(
                band = parseSummaryBand(5180),
                channel = 36,
                frequencyMhz = 5180,
                channelWidth = parseSummaryChannelWidth(5), // 320 MHz constant
                rssiDbm = -45,
                signalQuality = parseSummarySignalQuality(-45),
                connectedSecurity = SummaryConnectedSecurity.Disconnected,
                deviceWpsSupport = WpsDeviceSupportStatus.ListedPbcOnly,
                androidApiLevel = 33
            )
        )
        assertEquals(true, disconnected.contains("Band: 5 GHz"))
        assertEquals(true, disconnected.contains("Channel: 36 (5180 MHz)"))
        assertEquals(true, disconnected.contains("Channel width: 320 MHz"))
        assertEquals(true, disconnected.contains("Signal: -45 dBm (Excellent)"))
        assertEquals(true, disconnected.contains("Connected security: Not connected"))
        assertEquals(true, disconnected.contains("Device WPS support: Listed (PBC only)"))

        val unavailable = formatPrivateDiagnosticSummary(
            malformed.copy(
                connectedSecurity = SummaryConnectedSecurity.Unavailable,
                deviceWpsSupport = WpsDeviceSupportStatus.NotListed,
                androidApiLevel = 34
            )
        )
        assertEquals(true, unavailable.contains("Connected security: Unavailable (redacted or missing)"))
        assertEquals(true, unavailable.contains("Device WPS support: Not listed by device tool"))
    }
}
