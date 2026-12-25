package com.wpsa.tester

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.diagnostics.DeviceDiagnosticsData
import com.wpsa.tester.ui.screens.DiagnosticsDetailsContent
import org.junit.Rule
import org.junit.Test

class DiagnosticsGuidanceUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun updatingWifiAndLocationFlagsUpdatesWarningsAndDisplayedValuesTogether() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var state by mutableStateOf(
            DeviceDiagnosticsData(
                manufacturer = "Fixture",
                model = "TestDevice",
                brand = "Test",
                board = "board",
                osVersion = "14",
                apiLevel = 34,
                securityPatch = "2026-01-01",
                isRootGranted = true,
                rootVersion = "1.0",
                seLinuxMode = "Enforcing",
                activeInterface = "wlan0",
                macAddress = null,
                isWifiEnabled = false,
                isLocationEnabled = false,
                pbcSupported = true,
                pinSupported = false,
                discoveredSockets = emptyList(),
                wpaCliPath = "/system/bin/wpa_cli",
                availableCommands = emptyMap()
            )
        )

        ui.setContent {
            DiagnosticsDetailsContent(state = state)
        }

        // Initially both Wi-Fi and Location are off.
        ui.onNodeWithText(context.getString(R.string.guidance_wifi_off)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.enable_location_for_wifi)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.enable_wifi)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.open_location_settings)).assertIsDisplayed()
        ui.onNodeWithText("Disabled").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Disabled (Required)").performScrollTo().assertIsDisplayed()

        // Simulate returning from Settings with Wi-Fi on and Location still off.
        ui.runOnIdle {
            state = state.withSystemFlags(isWifiEnabled = true, isLocationEnabled = false)
        }
        ui.onNodeWithText(context.getString(R.string.guidance_wifi_off)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.enable_wifi)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.enable_location_for_wifi)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.open_location_settings)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Enabled").performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Disabled (Required)").performScrollTo().assertIsDisplayed()

        // Simulate returning from Settings with both Wi-Fi and Location on.
        ui.runOnIdle {
            state = state.withSystemFlags(isWifiEnabled = true, isLocationEnabled = true)
        }
        ui.onNodeWithText(context.getString(R.string.compatibility_guidance_heading)).assertDoesNotExist()
        ui.onNodeWithText(context.getString(R.string.enable_location_for_wifi)).assertDoesNotExist()
        ui.onNodeWithText("Active").performScrollTo().assertIsDisplayed()
    }
}
