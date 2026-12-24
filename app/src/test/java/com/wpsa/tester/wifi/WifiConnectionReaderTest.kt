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

    @Test
    fun interleavedDualWifiEventsKeepPrimaryAndHandleLossCorrectly() {
        val tracker = CurrentWifiTracker()
        val primaryState = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_SAE)
        val primaryUpdated = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_PSK)
        val secondaryState = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:02", WIFI_SECURITY_OPEN)
        val secondaryUpdated = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:02", WIFI_SECURITY_PSK)

        // Initial read seeds primary network "net1".
        val initial = tracker.seed(key = "net1", state = primaryState, checkedAtMs = 1_000L)
        assertEquals(primaryState, initial.state)

        // Secondary network "net2" arrives and updates; neither event may replace "net1".
        assertNull(tracker.onNetworkChanged("net2", secondaryState, isPrimary = false, checkedAtMs = 1_100L))
        assertNull(tracker.onNetworkChanged("net2", secondaryUpdated, isPrimary = false, checkedAtMs = 1_200L))
        assertEquals("net1", tracker.currentNetworkKey())
        assertEquals(primaryState, tracker.stateFor("net1"))

        // Primary network "net1" changes security mode; UI updates to the primary's new state.
        val afterPrimaryUpdate = tracker.onNetworkChanged("net1", primaryUpdated, isPrimary = true, checkedAtMs = 1_300L)
        assertEquals(ConnectionSnapshot(primaryUpdated, 1_300L), afterPrimaryUpdate)

        // Losing secondary "net2" does not clear or alter primary "net1".
        assertNull(
            tracker.onNetworkLost(
                key = "net2",
                nextPrimaryKey = "net1",
                fallbackState = ConnectionSecurityState.Disconnected,
                checkedAtMs = 1_400L
            )
        )
        assertEquals("net1", tracker.currentNetworkKey())
        assertEquals(primaryUpdated, tracker.stateFor("net1"))

        // Secondary "net2" reconnects, then primary "net1" is lost while "net2" is promoted to primary.
        assertNull(tracker.onNetworkChanged("net2", secondaryUpdated, isPrimary = false, checkedAtMs = 1_500L))
        val afterPromote = tracker.onNetworkLost(
            key = "net1",
            nextPrimaryKey = "net2",
            fallbackState = ConnectionSecurityState.Disconnected,
            checkedAtMs = 1_600L
        )
        assertEquals(ConnectionSnapshot(secondaryUpdated, 1_600L), afterPromote)
        assertEquals("net2", tracker.currentNetworkKey())

        // Losing the promoted primary with no replacement clears to Disconnected even if WifiManager lags with its old BSSID.
        val staleObserved = tracker.resolveLostFallback(
            lostState = tracker.stateFor("net2"),
            observedState = secondaryUpdated
        )
        assertEquals(ConnectionSecurityState.Disconnected, staleObserved)
        val afterClear = tracker.onNetworkLost(
            key = "net2",
            nextPrimaryKey = null,
            fallbackState = staleObserved,
            checkedAtMs = 1_700L
        )
        assertEquals(ConnectionSnapshot(ConnectionSecurityState.Disconnected, 1_700L), afterClear)
        assertNull(tracker.currentNetworkKey())
    }

    @Test
    fun losingPrimaryWhenNoReplacementExistsClearsEvenIfSecondaryRemainsCached() {
        val tracker = CurrentWifiTracker()
        val primary = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_SAE)
        val secondary = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:02", WIFI_SECURITY_PSK)

        tracker.seed(key = "net1", state = primary, checkedAtMs = 2_000L)
        assertNull(tracker.onNetworkChanged("net2", secondary, isPrimary = false, checkedAtMs = 2_100L))

        val fallback = tracker.resolveLostFallback(lostState = tracker.stateFor("net1"), observedState = primary)
        val afterPrimaryLoss = tracker.onNetworkLost(
            key = "net1",
            nextPrimaryKey = null,
            fallbackState = fallback,
            checkedAtMs = 2_200L
        )
        assertEquals(ConnectionSnapshot(ConnectionSecurityState.Disconnected, 2_200L), afterPrimaryLoss)
        assertNull(tracker.currentNetworkKey())
    }
}
