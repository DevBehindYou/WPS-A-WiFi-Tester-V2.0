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
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.root.RootState
import com.wpsa.tester.ui.components.AccessPointDetailsDialog
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.WIFI_SECURITY_PSK
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.WpsDeviceEvidence
import com.wpsa.tester.wifi.buildPrivateDiagnosticSummaryInput
import com.wpsa.tester.wifi.formatPrivateDiagnosticSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class PrivateDiagnosticSummaryUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun previewCopiesExactSnapshotAndCancelOrDismissProducesNoWrites() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val copiedTexts = mutableListOf<String>()

        val syntheticSsid = "SyntheticSecretSSID"
        val syntheticBssid = "AA:BB:CC:DD:EE:55"
        val syntheticIp = "192.168.99.42"
        val syntheticCredential = "psk=SyntheticSecret!"
        val syntheticPin = "PIN=87654321"
        val syntheticLog = "E/wpa_supplicant: synthetic log leak"
        val syntheticVendor = "ExampleVendorCorp"
        val syntheticStatus = "Scan throttled bssid=$syntheticBssid ip=$syntheticIp"

        val initialNetwork = WifiNetwork(
            ssid = syntheticSsid,
            bssid = syntheticBssid,
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS][$syntheticIp][$syntheticCredential][$syntheticPin][$syntheticLog]",
            rssi = -60,
            frequency = 2413,
            isWpsAvailable = false,
            seenAtMs = 0L,
            channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val initialConnection = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected(
                bssid = syntheticBssid.lowercase(),
                securityType = WIFI_SECURITY_PSK
            ),
            checkedAtMs = 0L
        )
        val initialEvidence = WpsDeviceEvidence(rootStatus = RootState.UNKNOWN)

        val expectedInitialSnapshot = formatPrivateDiagnosticSummary(
            buildPrivateDiagnosticSummaryInput(
                network = initialNetwork,
                fresh = false,
                statusMessage = syntheticStatus,
                connection = initialConnection,
                deviceEvidence = initialEvidence
            )
        )

        val updatedNetwork = initialNetwork.copy(
            rssi = -44,
            frequency = 5180,
            isWpsAvailable = true,
            channelWidth = ScanResult.CHANNEL_WIDTH_80MHZ
        )
        val updatedConnection = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected(
                bssid = "aa:bb:cc:dd:ee:99",
                securityType = WIFI_SECURITY_PSK
            ),
            checkedAtMs = 0L
        )
        val expectedUpdatedSnapshot = formatPrivateDiagnosticSummary(
            buildPrivateDiagnosticSummaryInput(
                network = updatedNetwork,
                fresh = false,
                statusMessage = "Scan complete.",
                connection = updatedConnection,
                deviceEvidence = initialEvidence
            )
        )

        var network by mutableStateOf(initialNetwork)
        var statusMessage by mutableStateOf<String?>(syntheticStatus)
        var connection by mutableStateOf(initialConnection)

        ui.setContent {
            AccessPointDetailsDialog(
                network = network,
                fresh = false,
                statusMessage = statusMessage,
                connection = connection,
                deviceEvidence = initialEvidence,
                manufacturer = ManufacturerLookupResult.Known(syntheticVendor),
                onRefreshConnection = {},
                onDismiss = {},
                onCopySummary = { copiedTexts.add(it) }
            )
        }

        // 1. Open preview, mutate underlying state while open, verify preview stays frozen, then Cancel.
        ui.onNodeWithText(context.getString(R.string.label_likely_manufacturer)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(syntheticVendor).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_preview_summary)).performScrollTo().performClick()
        ui.onNodeWithText("Review before copying").assertIsDisplayed()
        ui.onNodeWithText(expectedInitialSnapshot).assertIsDisplayed()

        ui.runOnIdle {
            network = updatedNetwork
            statusMessage = "Scan complete."
            connection = updatedConnection
        }

        ui.onNodeWithText(expectedInitialSnapshot).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.cancel)).performClick()
        ui.onNodeWithText("Review before copying").assertDoesNotExist()
        ui.runOnIdle {
            assertEquals(emptyList<String>(), copiedTexts)
        }

        // 2. Re-open preview (now uses updated observation), dismiss via Back, verify zero writes.
        ui.onNodeWithText(context.getString(R.string.action_preview_summary)).performScrollTo().performClick()
        ui.onNodeWithText("Review before copying").assertIsDisplayed()
        ui.onNodeWithText(expectedUpdatedSnapshot).assertIsDisplayed()
        Espresso.pressBack()
        ui.waitForIdle()
        ui.onNodeWithText("Review before copying").assertDoesNotExist()
        ui.runOnIdle {
            assertEquals(emptyList<String>(), copiedTexts)
        }

        // 3. Re-open preview, mutate state again while open, tap Copy, verify exact frozen preview text is passed.
        ui.onNodeWithText(context.getString(R.string.action_preview_summary)).performScrollTo().performClick()
        ui.onNodeWithText(expectedUpdatedSnapshot).assertIsDisplayed()
        ui.runOnIdle {
            network = initialNetwork.copy(rssi = -79, frequency = 2437, isWpsAvailable = false)
        }
        ui.onNodeWithText(expectedUpdatedSnapshot).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_copy)).performClick()
        ui.onNodeWithText("Review before copying").assertDoesNotExist()

        ui.runOnIdle {
            assertEquals(listOf(expectedUpdatedSnapshot), copiedTexts)
            val copied = copiedTexts.single()
            listOf(
                syntheticSsid,
                syntheticBssid,
                syntheticIp,
                syntheticCredential,
                syntheticPin,
                syntheticLog,
                syntheticVendor,
                "Likely manufacturer",
                "wpa_supplicant",
                "-79 dBm"
            ).forEach { forbidden ->
                assertFalse("Copied text leaked $forbidden", copied.contains(forbidden, ignoreCase = true))
            }
        }
    }
}
