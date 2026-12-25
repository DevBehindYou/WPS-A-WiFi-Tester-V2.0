package com.wpsa.tester

import android.net.wifi.ScanResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.AccessPointDetailsDialog
import com.wpsa.tester.ui.screens.NetworkCard
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.WIFI_SECURITY_PSK
import com.wpsa.tester.wifi.WifiNetwork
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AccessPointDetailsDialogTest {
    @get:Rule val ui = createComposeRule()

    @Test fun opensShowsCachedMetadataAndSecurityComparisonAndClosesCleanly() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val network = WifiNetwork(
            ssid = "SyntheticAP",
            bssid = "AA:BB:CC:DD:EE:55",
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]",
            rssi = -60,
            frequency = 2413,
            isWpsAvailable = false,
            seenAtMs = 0L,
            channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ
        )
        var connection by mutableStateOf(
            ConnectionSnapshot(
                state = ConnectionSecurityState.Connected(
                    bssid = "aa:bb:cc:dd:ee:55",
                    securityType = WIFI_SECURITY_PSK
                ),
                checkedAtMs = 0L
            )
        )
        var cardClicks = 0
        var refreshClicks = 0
        var showDetails by mutableStateOf(false)
        val staleLabel = "Scan declined or throttled. Showing cached results."

        ui.setContent {
            NetworkCard(
                network = network,
                onCardClick = { cardClicks += 1 },
                onDetailsClick = { showDetails = true }
            )
            if (showDetails) {
                AccessPointDetailsDialog(
                    network = network,
                    fresh = false,
                    statusMessage = staleLabel,
                    connection = connection,
                    manufacturer = ManufacturerLookupResult.LocallyAdministered,
                    onRefreshConnection = {
                        refreshClicks += 1
                        connection = ConnectionSnapshot(
                            state = ConnectionSecurityState.Connected(
                                bssid = "aa:bb:cc:dd:ee:99",
                                securityType = WIFI_SECURITY_PSK
                            ),
                            checkedAtMs = 0L
                        )
                    },
                    onDismiss = { showDetails = false }
                )
            }
        }

        val unknown = context.getString(R.string.unknown)
        ui.onNodeWithText(context.getString(R.string.action_details)).performClick()
        ui.onNodeWithText(context.getString(R.string.cached_result_heading)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(staleLabel).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("2.4 GHz").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.unknown_channel_frequency_format, unknown, 2413)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("20 MHz").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.signal_strength_format, -60, "Good")).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(unknown).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.label_last_observation)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.label_likely_manufacturer)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.manufacturer_locally_administered)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.label_advertised_security)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("WPA3 / WPA2").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.label_connected_security)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("PSK").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.connected_security_not_checked)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.wps_compatibility_heading)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.wps_ad_not_observed)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.wps_support_unknown_unchecked)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.wps_session_outcome_unavailable)).performScrollTo().assertIsDisplayed()

        ui.onNodeWithText(context.getString(R.string.action_refresh_connection)).performClick()
        ui.onNodeWithText(context.getString(R.string.connected_security_different_ap)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("PSK").assertDoesNotExist()
        ui.runOnIdle {
            assertEquals(1, refreshClicks)
            assertEquals(0, cardClicks)
        }

        ui.onNodeWithText(context.getString(R.string.close)).performClick()
        ui.onNodeWithText(context.getString(R.string.cached_result_heading)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.action_details)).assertIsDisplayed()
    }
}
