package com.wpsa.tester

import android.content.res.Configuration
import android.net.wifi.ScanResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.ChannelOverlapDialog
import com.wpsa.tester.wifi.OVERLAP_CHANNEL_WIDTH_320MHZ
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.wifiChannelNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class ChannelOverlapUiTest {

    @get:Rule
    val ui = createComposeRule()

    private fun syntheticNetwork(
        ssid: String,
        bssid: String,
        frequency: Int,
        width: Int? = ScanResult.CHANNEL_WIDTH_20MHZ,
        centerFreq0: Int? = null,
        centerFreq1: Int? = null,
        seenAtMs: Long = 15_000L
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        capabilities = "[WPA2-PSK-CCMP][ESS]",
        rssi = -60,
        frequency = frequency,
        isWpsAvailable = false,
        seenAtMs = seenAtMs,
        channelWidth = width,
        channel = wifiChannelNumber(frequency),
        centerFreq0 = centerFreq0,
        centerFreq1 = centerFreq1
    )

    @Test fun showsEmptyStateAndDisclaimerWithNoExportActions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.setContent {
            ChannelOverlapDialog(
                networks = emptyList(),
                fresh = false,
                statusMessage = null,
                nowElapsedMs = 20_000L,
                sdkInt = 34,
                onDismiss = {}
            )
        }

        ui.onNodeWithText(context.getString(R.string.overlap_title)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.overlap_disclaimer)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.overlap_empty_state)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_copy)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.action_share)).assertDoesNotExist()
    }

    @Test fun rendersBandsSplitSegmentsUnknownCachedAndAccessibleLabels() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val networks = listOf(
            syntheticNetwork("Net24A", "AA:BB:CC:DD:EE:01", frequency = 2412, seenAtMs = 15_000L),
            syntheticNetwork("Net24B", "AA:BB:CC:DD:EE:02", frequency = 2422, seenAtMs = 12_000L),
            syntheticNetwork(
                "Split80", "AA:BB:CC:DD:EE:03", frequency = 5180,
                width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ,
                centerFreq0 = 5210, centerFreq1 = 5775, seenAtMs = 15_000L
            ),
            syntheticNetwork("Sec5", "AA:BB:CC:DD:EE:04", frequency = 5745, seenAtMs = 14_000L),
            syntheticNetwork(
                "Six320", "AA:BB:CC:DD:EE:05", frequency = 5955,
                width = OVERLAP_CHANNEL_WIDTH_320MHZ, centerFreq0 = 6105, seenAtMs = 16_000L
            ),
            syntheticNetwork(
                "MissingCenter", "AA:BB:CC:DD:EE:06", frequency = 5180,
                width = ScanResult.CHANNEL_WIDTH_80MHZ, centerFreq0 = null, seenAtMs = 15_000L
            )
        )

        ui.setContent {
            ChannelOverlapDialog(
                networks = networks,
                fresh = false,
                statusMessage = "Scan includes cached results.",
                nowElapsedMs = 20_000L,
                sdkInt = 34,
                onDismiss = {}
            )
        }

        ui.onNodeWithText(context.getString(R.string.cached_result_heading)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.band_2_4_ghz)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.band_5_ghz)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.overlap_split_segment_note)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.band_6_ghz)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.overlap_unknown_heading, 1)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.overlap_reason_missing_center)).performScrollTo().assertIsDisplayed()

        val expectedSplitLabel = context.getString(
            R.string.overlap_chart_bar_accessibility,
            context.getString(R.string.band_5_ghz),
            "36",
            "80+80 MHz",
            context.getString(R.string.overlap_two_segments_format, "5170–5250 MHz", "5735–5815 MHz"),
            context.getString(R.string.overlap_status_one),
            context.getString(R.string.overlap_age_seconds, 5L),
            context.getString(R.string.overlap_cached_label)
        )
        ui.onNodeWithContentDescription(expectedSplitLabel).assertExists()
        assertFalse(expectedSplitLabel.contains("AA:BB:CC:DD:EE:03"))
        ui.onNodeWithText("AA:BB:CC:DD:EE:03").assertDoesNotExist()
    }

    @Test fun localizedSpanishAndItalianAccessibilityStringsFormatCleanly() {
        val baseContext = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(Locale("es") to "se superpone con 1 observación", Locale("it") to "si sovrappone a 1 osservazione")
            .forEach { (locale, expectedOverlap) ->
                val config = Configuration(baseContext.resources.configuration).apply { setLocale(locale) }
                val localized = baseContext.createConfigurationContext(config)
                val barLabel = localized.getString(
                    R.string.overlap_chart_bar_accessibility,
                    localized.getString(R.string.band_5_ghz),
                    "36",
                    "80+80 MHz",
                    localized.getString(R.string.overlap_two_segments_format, "5170–5250 MHz", "5735–5815 MHz"),
                    localized.getString(R.string.overlap_status_one),
                    localized.getString(R.string.overlap_age_seconds, 5L),
                    localized.getString(R.string.overlap_cached_label)
                )
                assertTrue("Missing localized overlap text for $locale: $barLabel", barLabel.contains(expectedOverlap))
                assertTrue("Disclaimer empty for $locale", localized.getString(R.string.overlap_disclaimer).isNotBlank())
                assertTrue("Missing-center text empty for $locale", localized.getString(R.string.overlap_reason_missing_center).isNotBlank())
                assertTrue("Split-segment note empty for $locale", localized.getString(R.string.overlap_split_segment_note).isNotBlank())
            }
    }

    @Test fun compactLargeTextLayoutKeepsChannelOverlapReadableWithoutOverflow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val networks = listOf(
            syntheticNetwork(
                "CompactSplit", "AA:BB:CC:DD:EE:51", frequency = 5180,
                width = ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ,
                centerFreq0 = 5210, centerFreq1 = 5775, seenAtMs = 15_000L
            )
        )
        // Real 320dp + 1.3x font scale is supplied via `wm density 540` and `settings put system font_scale 1.3`.
        ui.setContent {
            ChannelOverlapDialog(
                networks = networks,
                fresh = false,
                statusMessage = "Scan includes cached results.",
                nowElapsedMs = 20_000L,
                sdkInt = 34,
                onDismiss = {}
            )
        }

        val title = context.getString(R.string.overlap_title)
        val note = context.getString(R.string.overlap_split_segment_note)
        val close = context.getString(R.string.close)

        listOf(title, note, close).forEach { label ->
            val node = if (label == note) {
                ui.onNodeWithText(label).performScrollTo().assertIsDisplayed()
            } else {
                ui.onNodeWithText(label).assertIsDisplayed()
            }
            val layouts = mutableListOf<TextLayoutResult>()
            val got = node.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
                .action?.invoke(layouts) == true
            assertTrue("Expected layout result for '$label'", got && layouts.isNotEmpty())
            val layout = layouts.first()
            val maxLineW = (0 until layout.lineCount)
                .maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val anyEllipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            val lastLineEnd = layout.getLineEnd(layout.lineCount - 1)
            val details = "label='$label' size=${layout.size} constraints=${layout.layoutInput.constraints} " +
                "fontScale=${layout.layoutInput.density.fontScale} density=${layout.layoutInput.density.density} " +
                "lineCount=${layout.lineCount} maxLineW=$maxLineW ellipsized=$anyEllipsized " +
                "lineEnd=$lastLineEnd/${label.length} overflowH=${layout.didOverflowHeight}"
            android.util.Log.i("ChannelOverlapUiTest", details)
            assertTrue("Exceeded width constraint: $details", layout.size.width <= layout.layoutInput.constraints.maxWidth)
            assertFalse("Overflowed vertically: $details", layout.didOverflowHeight)
            assertFalse("Ellipsized text: $details", anyEllipsized)
            assertTrue("Line exceeded drawn width: $details", maxLineW <= layout.size.width + 1f)
            assertEquals("Did not render full label: $details", label.length, lastLineEnd)
        }
    }
}
