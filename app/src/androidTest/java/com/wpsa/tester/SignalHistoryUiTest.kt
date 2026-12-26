package com.wpsa.tester

import android.content.res.Configuration
import android.net.wifi.ScanResult
import android.os.SystemClock
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.AccessPointDetailsDialog
import com.wpsa.tester.ui.components.TrackedHistoryMissingBanner
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.SignalHistoryEvent
import com.wpsa.tester.wifi.SignalHistoryState
import com.wpsa.tester.wifi.SignalReading
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.wifiChannelNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class SignalHistoryUiTest {

    @get:Rule
    val ui = createComposeRule()

    private fun syntheticAp(bssid: String = "AA:BB:CC:DD:EE:90") = WifiNetwork(
        ssid = "HistoryTestAP",
        bssid = bssid,
        capabilities = "[WPA2-PSK-CCMP][ESS]",
        rssi = -62,
        frequency = 2437,
        isWpsAvailable = false,
        seenAtMs = (SystemClock.elapsedRealtime() - 5_000L).coerceAtLeast(1L),
        channelWidth = ScanResult.CHANNEL_WIDTH_20MHZ,
        channel = wifiChannelNumber(2437)
    )

    @Test fun optInControlsFireStartStopAndClearCallbacks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var starts = 0
        var stops = 0
        var clears = 0

        ui.setContent {
            AccessPointDetailsDialog(
                network = syntheticAp(),
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                signalHistory = null,
                onStartSignalHistory = { starts += 1 },
                onStopSignalHistory = { stops += 1 },
                onClearSignalHistory = { clears += 1 },
                onRefreshConnection = {},
                onDismiss = {}
            )
        }

        ui.onNodeWithText(context.getString(R.string.history_heading)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_lifetime_note)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_start_history)).performScrollTo().performClick()
        assertEquals(1, starts)
        assertEquals(0, stops)
        assertEquals(0, clears)
    }

    @Test fun rendersGapDistinctFromWeakSignalAccessibleLabelsAndStopClear() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var stops = 0
        var clears = 0
        val history = SignalHistoryState(
            normalizedBssid = "aa:bb:cc:dd:ee:90",
            isTracking = true,
            startedAtElapsedMs = 10_000L,
            readings = listOf(
                SignalReading(rssiDbm = -62, seenAtMs = 10_000L),
                SignalReading(rssiDbm = -95, seenAtMs = 50_000L)
            ),
            missingTimestampsMs = listOf(30_000L),
            lastEvent = SignalHistoryEvent.RECORDED
        )

        ui.setContent {
            AccessPointDetailsDialog(
                network = syntheticAp("AA:BB:CC:DD:EE:90"),
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                signalHistory = history,
                onStopSignalHistory = { stops += 1 },
                onClearSignalHistory = { clears += 1 },
                onRefreshConnection = {},
                onDismiss = {}
            )
        }

        ui.onNodeWithText(context.getString(R.string.history_counts_format, 2, 30, 1))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_entry_reading_format, -62, 0L))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_entry_missing_format, 20L))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_entry_reading_format, -95, 40L))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_fluctuation_note))
            .performScrollTo().assertIsDisplayed()

        val expectedChartLabel = context.getString(
            R.string.history_chart_accessibility_with_values,
            context.getString(R.string.history_status_tracking),
            2, 30, 1, 0, -95, -95, -62, 40L
        )
        ui.onNodeWithContentDescription(expectedChartLabel).assertExists()
        assertFalse(expectedChartLabel.contains("aa:bb:cc:dd:ee:90", ignoreCase = true))

        ui.onNodeWithText(context.getString(R.string.action_stop_history)).performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.action_clear_history)).performScrollTo().performClick()
        assertEquals(1, stops)
        assertEquals(1, clears)
    }

    @Test fun localizedSpanishAndItalianHistoryStringsFormatCleanly() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            Locale.forLanguageTag("es") to "ausencias",
            Locale.forLanguageTag("it") to "assenze"
        ).forEach { (locale, expectedMissingWord) ->
            val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized = base.createConfigurationContext(config)
            val chart = localized.getString(
                R.string.history_chart_accessibility_with_values,
                localized.getString(R.string.history_status_tracking),
                2, 30, 1, 1, -95, -95, -62, 40L
            )
            assertTrue("Missing '$expectedMissingWord' for $locale: $chart", chart.contains(expectedMissingWord))
            assertTrue(localized.getString(R.string.history_entry_reading_format, -62, 0L).contains("-62"))
            assertTrue(localized.getString(R.string.history_entry_missing_format, 20L).contains("20"))
            assertTrue(localized.getString(R.string.history_entry_pause_format, 11L).contains("11"))
            assertTrue(localized.getString(R.string.history_missing_banner_title).isNotBlank())
            assertTrue(localized.getString(R.string.history_missing_banner_body_tracking).isNotBlank())
            assertTrue(localized.getString(R.string.history_lifetime_note).isNotBlank())
            assertTrue(localized.getString(R.string.history_fluctuation_note).isNotBlank())
            assertTrue(localized.getString(R.string.action_stop_history).isNotBlank())
            assertTrue(localized.getString(R.string.action_clear_history).isNotBlank())
        }
    }

    @Test fun rendersPauseBreakDistinctFromMissingGap() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val pausedHistory = SignalHistoryState(
            normalizedBssid = "aa:bb:cc:dd:ee:90",
            isTracking = true,
            startedAtElapsedMs = 10_000L,
            readings = listOf(
                SignalReading(rssiDbm = -60, seenAtMs = 10_000L),
                SignalReading(rssiDbm = -68, seenAtMs = 30_000L)
            ),
            missingTimestampsMs = emptyList(),
            pauseTimestampsMs = listOf(21_000L),
            resumeAfterMs = 21_000L,
            lastEvent = SignalHistoryEvent.RECORDED
        )

        ui.setContent {
            AccessPointDetailsDialog(
                network = syntheticAp("AA:BB:CC:DD:EE:90"),
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                signalHistory = pausedHistory,
                onRefreshConnection = {},
                onDismiss = {}
            )
        }

        ui.onNodeWithText(context.getString(R.string.history_counts_with_pauses_format, 2, 30, 0, 1))
            .performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.history_entry_pause_format, 11L))
            .performScrollTo().assertIsDisplayed()
        val expectedChartLabel = context.getString(
            R.string.history_chart_accessibility_with_values,
            context.getString(R.string.history_status_tracking),
            2, 30, 0, 1, -68, -68, -60, 20L
        )
        ui.onNodeWithContentDescription(expectedChartLabel).assertExists()
    }

    @Test fun missingBannerShowsNoIdentifiersAndFiresStopAndClearControls() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var bannerStops = 0
        var bannerClears = 0
        val trackingState = androidx.compose.runtime.mutableStateOf(true)

        ui.setContent {
            TrackedHistoryMissingBanner(
                isTracking = trackingState.value,
                onStop = {
                    bannerStops += 1
                    trackingState.value = false
                },
                onClear = { bannerClears += 1 }
            )
        }

        val title = context.getString(R.string.history_missing_banner_title)
        val bodyTracking = context.getString(R.string.history_missing_banner_body_tracking)
        ui.onNodeWithText(title).assertIsDisplayed()
        ui.onNodeWithText(bodyTracking).assertIsDisplayed()
        assertFalse(title.contains("BSSID", ignoreCase = true))
        assertFalse(bodyTracking.contains("BSSID", ignoreCase = true))
        assertFalse(bodyTracking.contains("HistoryTestAP", ignoreCase = true))

        ui.onNodeWithText(context.getString(R.string.action_stop_history)).performClick()
        assertEquals(1, bannerStops)
        ui.onNodeWithText(context.getString(R.string.action_stop_history)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.history_missing_banner_body_stopped)).assertIsDisplayed()

        ui.onNodeWithText(context.getString(R.string.action_clear_history)).performClick()
        assertEquals(1, bannerClears)
    }

    @Test fun compactLargeTextLayoutKeepsHistoryControlsAndLabelsReadable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val history = SignalHistoryState(
            normalizedBssid = "aa:bb:cc:dd:ee:90",
            isTracking = true,
            startedAtElapsedMs = 10_000L,
            readings = listOf(
                SignalReading(rssiDbm = -62, seenAtMs = 10_000L),
                SignalReading(rssiDbm = -88, seenAtMs = 30_000L)
            ),
            missingTimestampsMs = listOf(20_000L),
            lastEvent = SignalHistoryEvent.RECORDED
        )
        // Real 320dp + 1.3x font scale is supplied via `wm density 540` and `settings put system font_scale 1.3`.
        ui.setContent {
            AccessPointDetailsDialog(
                network = syntheticAp("AA:BB:CC:DD:EE:90"),
                fresh = true,
                statusMessage = "Scan complete.",
                connection = ConnectionSnapshot(ConnectionSecurityState.Disconnected),
                signalHistory = history,
                onRefreshConnection = {},
                onDismiss = {}
            )
        }

        val labels = listOf(
            context.getString(R.string.action_stop_history),
            context.getString(R.string.action_clear_history),
            context.getString(R.string.history_entry_missing_format, 10L)
        )
        labels.forEach { label ->
            val node = ui.onNodeWithText(label).performScrollTo().assertIsDisplayed()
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
            android.util.Log.i("SignalHistoryUiTest", details)
            assertTrue("Exceeded width constraint: $details", layout.size.width <= layout.layoutInput.constraints.maxWidth)
            assertFalse("Overflowed vertically: $details", layout.didOverflowHeight)
            assertFalse("Ellipsized text: $details", anyEllipsized)
            assertTrue("Line exceeded drawn width: $details", maxLineW <= layout.size.width + 1f)
            assertEquals("Did not render full label: $details", label.length, lastLineEnd)
        }
    }
}
