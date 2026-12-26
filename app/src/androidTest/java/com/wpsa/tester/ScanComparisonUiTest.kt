package com.wpsa.tester

import android.net.wifi.ScanResult
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.AccessPointDetailsDialog
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.SaveBaselineResult
import com.wpsa.tester.wifi.ScanBaseline
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.createScanBaseline
import com.wpsa.tester.wifi.wifiChannelNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
            channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ,
            channel = wifiChannelNumber(2437)
        )
        val newerNetwork = initialNetwork.copy(
            rssi = -58,
            frequency = 5180,
            isWpsAvailable = true,
            seenAtMs = (now - 1_000L).coerceAtLeast(2L),
            channelWidth = ScanResult.CHANNEL_WIDTH_80MHZ,
            channel = wifiChannelNumber(5180)
        )
        assertEquals(6, initialNetwork.channel)
        assertEquals(36, newerNetwork.channel)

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
        ui.onNodeWithText("6 (2437 MHz) → 36 (5180 MHz)").performScrollTo().assertIsDisplayed()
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

    @Test fun saveBaselineRemainsReadableWithoutOverflowWithLargeText() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val now = SystemClock.elapsedRealtime()
        val synthetic = WifiNetwork(
            ssid = "CompactLargeTextAP",
            bssid = "AA:BB:CC:DD:EE:88",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -62,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = (now - 5_000L).coerceAtLeast(1L),
            channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ,
            channel = wifiChannelNumber(2437)
        )

        // AlertDialog reads window configuration in its own Dialog window; pass real 320dp + 1.3x via
        // `wm density 540` and `settings put system font_scale 1.3` when running on device.
        ui.setContent {
            AccessPointDetailsDialog(
                network = synthetic,
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                onRefreshConnection = {},
                onDismiss = {}
            )
        }

        val saveLabel = context.getString(R.string.action_save_baseline)
        val saveNode = ui.onNodeWithText(saveLabel).performScrollTo().assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        val gotLayout = saveNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
            .action?.invoke(layouts) == true
        assertTrue("Expected text layout result for Save baseline", gotLayout && layouts.isNotEmpty())
        val layout = layouts.first()
        val maxLineWidth = (0 until layout.lineCount)
            .maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
        val anyEllipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
        val lastLineEnd = layout.getLineEnd(layout.lineCount - 1)
        val details = "size=${layout.size} constraints=${layout.layoutInput.constraints} " +
            "fontScale=${layout.layoutInput.density.fontScale} density=${layout.layoutInput.density.density} " +
            "lineCount=${layout.lineCount} maxLineW=$maxLineWidth ellipsized=$anyEllipsized " +
            "lineEnd=$lastLineEnd/${saveLabel.length} overflowH=${layout.didOverflowHeight} " +
            "mpW=${layout.multiParagraph.width} mpH=${layout.multiParagraph.height}"
        android.util.Log.i("ScanComparisonUiTest", "saveBaseline layout: $details")
        assertTrue("Save baseline exceeded width constraint: $details", layout.size.width <= layout.layoutInput.constraints.maxWidth)
        assertFalse("Save baseline overflowed vertically: $details", layout.didOverflowHeight)
        assertFalse("Save baseline was ellipsized: $details", anyEllipsized)
        assertTrue("Save baseline line exceeded drawn width: $details", maxLineWidth <= layout.size.width + 1f)
        assertEquals("Save baseline did not render full label: $details", saveLabel.length, lastLineEnd)
    }
}
