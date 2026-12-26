package com.wpsa.tester

import android.net.wifi.ScanResult
import android.os.SystemClock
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
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.SaveBaselineResult
import com.wpsa.tester.wifi.ScanBaseline
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.createScanBaseline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ScanComparisonUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun saveCompareClearBaselineWorksAndPrivateSummaryExcludesBaselineData() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = SystemClock.elapsedRealtime()
        val copied = mutableListOf<String>()

        val initialNetwork = WifiNetwork(
            ssid = "SyntheticBaselineAP",
            bssid = "AA:BB:CC:DD:EE:77",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -66,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = (now - 10_000L).coerceAtLeast(1L),
            channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val newerNetwork = initialNetwork.copy(
            rssi = -58,
            frequency = 5180,
            isWpsAvailable = true,
            seenAtMs = (now - 1_000L).coerceAtLeast(2L),
            channelWidth = ScanResult.CHANNEL_WIDTH_80MHZ
        )

        var network by mutableStateOf(initialNetwork)
        var baseline by mutableStateOf<ScanBaseline?>(null)

        ui.setContent {
            AccessPointDetailsDialog(
                network = network,
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                manufacturer = ManufacturerLookupResult.Known("ExampleVendorCorp"),
                baseline = baseline,
                onSaveBaseline = {
                    val res = createScanBaseline(network, fresh = true, statusMessage = "Scan complete.")
                    if (res is SaveBaselineResult.Saved) {
                        baseline = res.baseline
                    }
                },
                onClearBaseline = { baseline = null },
                onRefreshConnection = {},
                onDismiss = {},
                onCopySummary = { copied.add(it) }
            )
        }

        // Save baseline, swap in newer observation, and open Compare.
        ui.onNodeWithText(context.getString(R.string.action_save_baseline)).performScrollTo().performClick()
        ui.runOnIdle {
            network = newerNetwork
        }
        ui.onNodeWithText(context.getString(R.string.action_compare)).performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.compare_signal_delta_format, "+8")).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.compare_disclaimer)).performScrollTo().assertIsDisplayed()

        // Private summary must exclude baseline/comparison/delta/identifier/manufacturer data.
        ui.onNodeWithText(context.getString(R.string.action_preview_summary)).performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.action_copy)).performClick()
        ui.runOnIdle {
            assertEquals(1, copied.size)
            val text = copied.single()
            listOf("Baseline", "Delta", "+8 dB", "ExampleVendorCorp", "SyntheticBaselineAP", "AA:BB:CC:DD:EE:77")
                .forEach { forbidden ->
                    assertFalse("Summary leaked '$forbidden'", text.contains(forbidden, ignoreCase = true))
                }
        }

        // Clear baseline resets comparison state cleanly.
        ui.onNodeWithText(context.getString(R.string.action_clear_baseline)).performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.compare_disclaimer)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.compare_signal_delta_format, "+8")).assertDoesNotExist()
    }
}
