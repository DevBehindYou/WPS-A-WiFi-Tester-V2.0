package com.wpsa.tester.wifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiConnectionReaderTest {

    @Test
    fun mixedWpa2Wpa3AdvertisementShowsObservedSaeAndObservedPskSeparately() {
        val advertised = securityLabel("[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]")
        assertTrue("WPA3" in advertised && "WPA2" in advertised)

        val sae = compareConnectionSecurity(
            selectedBssid = "AA:BB:CC:DD:EE:01",
            connectionState = ConnectionSecurityState.Connected(
                bssid = "aa:bb:cc:dd:ee:01",
                securityType = WIFI_SECURITY_SAE
            ),
            sdkInt = 34
        )
        assertEquals(ConnectedSecurityComparison.Matched("WPA3 (SAE)"), sae)

        val psk = compareConnectionSecurity(
            selectedBssid = "AA:BB:CC:DD:EE:01",
            connectionState = ConnectionSecurityState.Connected(
                bssid = "aa:bb:cc:dd:ee:01",
                securityType = WIFI_SECURITY_PSK
            ),
            sdkInt = 34
        )
        assertEquals(ConnectedSecurityComparison.Matched("PSK"), psk)
    }

    @Test
    fun equalSsidsWithDifferentBssidsReportDifferentAccessPoint() {
        val selected = WifiNetwork(
            ssid = "SharedOffice",
            bssid = "AA:BB:CC:DD:EE:01",
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]",
            rssi = -55,
            frequency = 5180,
            isWpsAvailable = false
        )
        val connectedOtherAp = ConnectionSecurityState.Connected(
            bssid = "AA:BB:CC:DD:EE:02",
            securityType = WIFI_SECURITY_SAE
        )

        assertEquals(
            ConnectedSecurityComparison.DifferentAccessPoint,
            compareConnectionSecurity(selected.bssid, connectedOtherAp, sdkInt = 34)
        )
    }

    @Test
    fun rejectsRedactedZeroBlankAndMalformedBssids() {
        val invalid = listOf(
            null,
            "",
            "   ",
            "02:00:00:00:00:00",
            "02:00:00:00:00:00".uppercase(),
            "00:00:00:00:00:00",
            "not-a-bssid",
            "AA:BB:CC:DD:EE"
        )
        for (raw in invalid) {
            assertNull("Expected null for '$raw'", normalizeValidBssid(raw))
            val state = mapConnectionState(
                sdkInt = 34,
                wifiEnabled = true,
                hasWifiInfo = true,
                supplicantDisconnected = false,
                rawBssid = raw,
                securityType = WIFI_SECURITY_SAE
            )
            assertEquals(ConnectionSecurityState.UnavailableOrRedacted, state)
            assertEquals(
                ConnectedSecurityComparison.UnavailableOrRedacted,
                compareConnectionSecurity(
                    selectedBssid = raw,
                    connectionState = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_PSK),
                    sdkInt = 34
                )
            )
        }
    }

    @Test
    fun mapsAllKnownSecurityTypesAndUnknownFallback() {
        assertEquals("Open", connectedSecurityLabel(WIFI_SECURITY_OPEN, sdkInt = 31))
        assertEquals("WEP", connectedSecurityLabel(WIFI_SECURITY_WEP, sdkInt = 31))
        assertEquals("PSK", connectedSecurityLabel(WIFI_SECURITY_PSK, sdkInt = 31))
        assertEquals("Enterprise", connectedSecurityLabel(WIFI_SECURITY_EAP, sdkInt = 31))
        assertEquals("WPA3 (SAE)", connectedSecurityLabel(WIFI_SECURITY_SAE, sdkInt = 31))
        assertEquals("WPA3 Enterprise (192-bit)", connectedSecurityLabel(WIFI_SECURITY_EAP_WPA3_ENTERPRISE_192_BIT, sdkInt = 31))
        assertEquals("Enhanced Open (OWE)", connectedSecurityLabel(WIFI_SECURITY_OWE, sdkInt = 31))
        assertEquals("WAPI PSK", connectedSecurityLabel(WIFI_SECURITY_WAPI_PSK, sdkInt = 31))
        assertEquals("WAPI Cert", connectedSecurityLabel(WIFI_SECURITY_WAPI_CERT, sdkInt = 31))
        assertEquals("WPA3 Enterprise", connectedSecurityLabel(WIFI_SECURITY_EAP_WPA3_ENTERPRISE, sdkInt = 31))
        assertEquals("OSEN", connectedSecurityLabel(WIFI_SECURITY_OSEN, sdkInt = 31))
        assertEquals("Passpoint R1/R2", connectedSecurityLabel(WIFI_SECURITY_PASSPOINT_R1_R2, sdkInt = 31))
        assertEquals("Passpoint R3", connectedSecurityLabel(WIFI_SECURITY_PASSPOINT_R3, sdkInt = 31))
        assertEquals("Easy Connect (DPP)", connectedSecurityLabel(WIFI_SECURITY_DPP, sdkInt = 33))
        assertEquals("Unknown", connectedSecurityLabel(WIFI_SECURITY_DPP, sdkInt = 32))
        assertEquals("Unknown", connectedSecurityLabel(WIFI_SECURITY_UNKNOWN, sdkInt = 34))
        assertEquals("Unknown", connectedSecurityLabel(999, sdkInt = 34))

        val unknownMatched = compareConnectionSecurity(
            selectedBssid = "aa:bb:cc:dd:ee:01",
            connectionState = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_UNKNOWN),
            sdkInt = 34
        )
        assertEquals(ConnectedSecurityComparison.Matched("Unknown"), unknownMatched)
    }

    @Test
    fun handlesApi24Through30FallbackAndDisconnectDistinction() {
        for (sdk in listOf(24, 28, 30)) {
            assertEquals(
                ConnectionSecurityState.UnsupportedApi,
                mapConnectionState(
                    sdkInt = sdk,
                    wifiEnabled = true,
                    hasWifiInfo = true,
                    supplicantDisconnected = false,
                    rawBssid = "aa:bb:cc:dd:ee:01",
                    securityType = null
                )
            )
            assertEquals(
                ConnectionSecurityState.Disconnected,
                mapConnectionState(
                    sdkInt = sdk,
                    wifiEnabled = false,
                    hasWifiInfo = false,
                    supplicantDisconnected = false,
                    rawBssid = null,
                    securityType = null
                )
            )
            assertEquals(
                ConnectionSecurityState.Disconnected,
                mapConnectionState(
                    sdkInt = sdk,
                    wifiEnabled = true,
                    hasWifiInfo = true,
                    supplicantDisconnected = true,
                    rawBssid = "02:00:00:00:00:00",
                    securityType = null
                )
            )
        }
        assertEquals(
            ConnectedSecurityComparison.UnsupportedApi,
            compareConnectionSecurity("aa:bb:cc:dd:ee:01", ConnectionSecurityState.UnsupportedApi, sdkInt = 30)
        )
        assertEquals(
            ConnectedSecurityComparison.Disconnected,
            compareConnectionSecurity("aa:bb:cc:dd:ee:01", ConnectionSecurityState.Disconnected, sdkInt = 34)
        )
        assertEquals(
            ConnectionSecurityState.UnavailableOrRedacted,
            mapConnectionState(
                sdkInt = 34,
                wifiEnabled = true,
                hasWifiInfo = false,
                supplicantDisconnected = false,
                rawBssid = null,
                securityType = null
            )
        )
    }
}
