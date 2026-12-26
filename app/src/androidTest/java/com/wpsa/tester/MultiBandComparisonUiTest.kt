package com.wpsa.tester

import android.content.res.Configuration
import android.net.wifi.ScanResult
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.MultiBandComparisonDialog
import com.wpsa.tester.wifi.OVERLAP_CHANNEL_WIDTH_320MHZ
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.wifiChannelNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class MultiBandComparisonUiTest {

    @get:Rule
    val ui = createComposeRule()

    private fun syntheticAp(
        ssid: String,
        bssid: String,
        frequency: Int,
        security: String = "WPA2 / WPA3",
        rssi: Int = -60,
        width: Int? = ScanResult.CHANNEL_WIDTH_20MHZ,
        seenAtMs: Long = 15_000L
    ) = WifiNetwork(
        ssid = ssid,
        bssid = bssid,
        capabilities = "[ESS]",
        rssi = rssi,
        frequency = frequency,
        isWpsAvailable = false,
        security = security,
        seenAtMs = seenAtMs,
        channelWidth = width,
        channel = wifiChannelNumber(frequency)
    )

    @Test fun showsEmptyStateAndDisclaimerWithNoExportActions() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.setContent {
            MultiBandComparisonDialog(
                networks = emptyList(),
                duplicateCounts = emptyMap(),
                fresh = false,
                statusMessage = null,
                firstRowNumber = null,
                secondRowNumber = null,
                onSelectFirst = {},
                onSelectSecond = {},
                onReset = {},
                onDismiss = {},
                nowElapsedMs = 20_000L,
                sdkInt = 34
            )
        }

        ui.onNodeWithText(context.getString(R.string.multiband_title)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.multiband_disclaimer)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.multiband_empty_state)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_copy)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.action_share)).assertDoesNotExist()
    }

    @Test fun selectsTwoBandsShowsSameNameNoticeCachedLabelDeltaAndResetWorks() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val ap24 = syntheticAp("SharedName", "AA:BB:CC:DD:EE:01", 2437, rssi = -68, seenAtMs = 15_000L)
        val ap5 = syntheticAp("SharedName", "AA:BB:CC:DD:EE:02", 5180, rssi = -56, width = ScanResult.CHANNEL_WIDTH_80MHZ, seenAtMs = 12_000L)
        var first by mutableStateOf<Int?>(null)
        var second by mutableStateOf<Int?>(null)

        ui.setContent {
            MultiBandComparisonDialog(
                networks = listOf(ap24, ap5),
                duplicateCounts = emptyMap(),
                fresh = false,
                statusMessage = "Scan includes cached results.",
                firstRowNumber = first,
                secondRowNumber = second,
                onSelectFirst = { first = it },
                onSelectSecond = { second = it },
                onReset = {
                    first = null
                    second = null
                },
                onDismiss = {},
                nowElapsedMs = 20_000L,
                sdkInt = 34
            )
        }

        ui.onNodeWithText(context.getString(R.string.cached_result_heading)).performScrollTo().assertIsDisplayed()
        val hasRadioRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton)
        val slotA1Label = context.getString(
            R.string.multiband_candidate_accessibility,
            context.getString(R.string.multiband_slot_a),
            1, "SharedName", context.getString(R.string.band_2_4_ghz), "6",
            context.getString(R.string.overlap_cached_label)
        )
        val slotA2Label = context.getString(
            R.string.multiband_candidate_accessibility,
            context.getString(R.string.multiband_slot_a),
            2, "SharedName", context.getString(R.string.band_5_ghz), "36",
            context.getString(R.string.overlap_cached_label)
        )
        val slotB2Label = context.getString(
            R.string.multiband_candidate_accessibility,
            context.getString(R.string.multiband_slot_b),
            2, "SharedName", context.getString(R.string.band_5_ghz), "36",
            context.getString(R.string.overlap_cached_label)
        )

        // Verify unselected state & RadioButton role before selection.
        ui.onNodeWithContentDescription(slotA1Label).assert(hasRadioRole).assertIsNotSelected()
        ui.onNodeWithContentDescription(slotA2Label).assert(hasRadioRole).assertIsNotSelected()
        ui.onNodeWithContentDescription(slotB2Label).assert(hasRadioRole).assertIsNotSelected()

        // Explicit selection in Slot A (#1) and Slot B (#2).
        ui.onNodeWithContentDescription(slotA1Label).performScrollTo().performClick()
        ui.onNodeWithContentDescription(slotB2Label).performScrollTo().performClick()
        ui.onNodeWithContentDescription(slotA1Label).assertIsSelected()
        ui.onNodeWithContentDescription(slotA2Label).assertIsNotSelected()
        ui.onNodeWithContentDescription(slotB2Label).assertIsSelected()

        ui.onNodeWithText(context.getString(R.string.multiband_same_name_notice)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.compare_signal_delta_format, "+12")).performScrollTo().assertIsDisplayed()
        val expectedSignalRow = context.getString(
            R.string.multiband_row_accessibility_different,
            context.getString(R.string.label_signal),
            context.getString(R.string.multiband_column_header, 1, context.getString(R.string.band_2_4_ghz)),
            context.getString(R.string.signal_dbm_format, -68),
            context.getString(R.string.multiband_column_header, 2, context.getString(R.string.band_5_ghz)),
            context.getString(R.string.signal_dbm_format, -56),
            context.getString(R.string.multiband_different_badge)
        )
        ui.onNodeWithContentDescription(expectedSignalRow).assertExists()
        assertFalse(expectedSignalRow.contains("AA:BB:CC:DD:EE"))
        ui.onNodeWithText("AA:BB:CC:DD:EE:01").assertDoesNotExist()
        ui.onNodeWithText("AA:BB:CC:DD:EE:02").assertDoesNotExist()

        // Tap-to-deselect Slot A (#1) clears its selection state and comparison.
        ui.onNodeWithContentDescription(slotA1Label).performScrollTo().performClick()
        ui.onNodeWithContentDescription(slotA1Label).assertIsNotSelected()
        ui.onNodeWithContentDescription(slotB2Label).assertIsSelected()
        ui.onNodeWithText(context.getString(R.string.multiband_issue_select_two)).performScrollTo().assertIsDisplayed()

        // Re-select Slot A (#1), then Reset clears both slots.
        ui.onNodeWithContentDescription(slotA1Label).performScrollTo().performClick()
        ui.onNodeWithContentDescription(slotA1Label).assertIsSelected()
        ui.onNodeWithText(context.getString(R.string.action_reset_selection)).performClick()
        assertEquals(null, first)
        assertEquals(null, second)
        ui.onNodeWithContentDescription(slotA1Label).assertIsNotSelected()
        ui.onNodeWithContentDescription(slotB2Label).assertIsNotSelected()
        ui.onNodeWithText(context.getString(R.string.multiband_issue_select_two)).performScrollTo().assertIsDisplayed()
    }

    @Test fun renderedUnknownValuesSuppressDifferenceBadgesForUnmappedAndImpossibleWidths() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val unknown = context.getString(R.string.unknown)
        val apBad24 = syntheticAp(
            ssid = "Unmapped24", bssid = "AA:BB:CC:DD:EE:41", frequency = 2413,
            security = "Unknown", rssi = 0, width = ScanResult.CHANNEL_WIDTH_80MHZ, seenAtMs = 0L
        )
        val apBad5 = syntheticAp(
            ssid = "BadWidth5", bssid = "AA:BB:CC:DD:EE:42", frequency = 5180,
            security = "WPA2", rssi = -58, width = OVERLAP_CHANNEL_WIDTH_320MHZ, seenAtMs = 15_000L
        ).copy(isWpsAvailable = true)

        ui.setContent {
            MultiBandComparisonDialog(
                networks = listOf(apBad24, apBad5),
                duplicateCounts = emptyMap(),
                fresh = true,
                statusMessage = "Scan complete.",
                firstRowNumber = 1,
                secondRowNumber = 2,
                onSelectFirst = {},
                onSelectSecond = {},
                onReset = {},
                onDismiss = {},
                nowElapsedMs = 20_000L,
                sdkInt = 34
            )
        }

        ui.onNodeWithText(context.getString(R.string.multiband_result_heading)).performScrollTo().assertIsDisplayed()
        // Only WPS differs (false vs true); Security, Channel, Frequency, Width, Signal, and Age badges are suppressed.
        val diffNodes = ui.onAllNodesWithText(context.getString(R.string.multiband_different_badge)).fetchSemanticsNodes()
        assertEquals(1, diffNodes.size)
        val headerA = context.getString(R.string.multiband_column_header, 1, context.getString(R.string.band_2_4_ghz))
        val headerB = context.getString(R.string.multiband_column_header, 2, context.getString(R.string.band_5_ghz))
        val expectedFreqRow = context.getString(
            R.string.multiband_row_accessibility_same,
            context.getString(R.string.multiband_label_frequency),
            headerA, unknown,
            headerB, context.getString(R.string.overlap_axis_mhz, 5180)
        )
        val expectedWidthRow = context.getString(
            R.string.multiband_row_accessibility_same,
            context.getString(R.string.label_channel_width),
            headerA, unknown,
            headerB, unknown
        )
        ui.onNodeWithContentDescription(expectedFreqRow).assertExists()
        ui.onNodeWithContentDescription(expectedWidthRow).assertExists()
        ui.onNodeWithText(context.getString(R.string.overlap_axis_mhz, 2413)).assertDoesNotExist()
        ui.onNodeWithText("80 MHz").assertDoesNotExist()
        ui.onNodeWithText("320 MHz").assertDoesNotExist()
    }

    @Test fun localizedSpanishAndItalianMultiBandStringsFormatCleanly() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            Locale.forLanguageTag("es") to "Diferente",
            Locale.forLanguageTag("it") to "Diverso"
        ).forEach { (locale, expectedBadge) ->
            val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized = base.createConfigurationContext(config)
            val row = localized.getString(
                R.string.multiband_row_accessibility_different,
                localized.getString(R.string.label_signal),
                localized.getString(R.string.multiband_column_header, 1, localized.getString(R.string.band_2_4_ghz)),
                "-68 dBm",
                localized.getString(R.string.multiband_column_header, 2, localized.getString(R.string.band_5_ghz)),
                "-56 dBm",
                localized.getString(R.string.multiband_different_badge)
            )
            assertTrue("Missing '$expectedBadge' for $locale: $row", row.contains(expectedBadge))
            assertTrue(localized.getString(R.string.multiband_disclaimer).isNotBlank())
            assertTrue(localized.getString(R.string.multiband_same_name_notice).isNotBlank())
            assertTrue(localized.getString(R.string.multiband_issue_same_band).isNotBlank())
            assertTrue(localized.getString(R.string.multiband_issue_duplicate).isNotBlank())
        }
    }

    @Test fun compactLargeTextLayoutKeepsMultiBandReadableWithoutOverflow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val ap24 = syntheticAp("CompactA", "AA:BB:CC:DD:EE:31", 2437, rssi = -68, seenAtMs = 15_000L)
        val ap6 = syntheticAp("CompactB", "AA:BB:CC:DD:EE:32", 5955, rssi = -60, width = ScanResult.CHANNEL_WIDTH_160MHZ, seenAtMs = 16_000L)

        // Real 320dp + 1.3x font scale supplied via `wm density 540` and `settings put system font_scale 1.3`.
        ui.setContent {
            MultiBandComparisonDialog(
                networks = listOf(ap24, ap6),
                duplicateCounts = emptyMap(),
                fresh = true,
                statusMessage = "Scan complete.",
                firstRowNumber = 1,
                secondRowNumber = 2,
                onSelectFirst = {},
                onSelectSecond = {},
                onReset = {},
                onDismiss = {},
                nowElapsedMs = 20_000L,
                sdkInt = 34
            )
        }

        val labels = listOf(
            context.getString(R.string.multiband_title),
            context.getString(R.string.multiband_result_heading),
            context.getString(R.string.action_reset_selection),
            context.getString(R.string.close)
        )
        labels.forEach { label ->
            val node = if (label == context.getString(R.string.multiband_result_heading)) {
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
            android.util.Log.i("MultiBandComparisonUiTest", details)
            assertTrue("Exceeded width constraint: $details", layout.size.width <= layout.layoutInput.constraints.maxWidth)
            assertFalse("Overflowed vertically: $details", layout.didOverflowHeight)
            assertFalse("Ellipsized text: $details", anyEllipsized)
            assertTrue("Line exceeded drawn width: $details", maxLineW <= layout.size.width + 1f)
            assertEquals("Did not render full label: $details", label.length, lastLineEnd)
        }
    }
}
