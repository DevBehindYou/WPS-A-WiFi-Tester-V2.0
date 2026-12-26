package com.wpsa.tester

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.wpsa.tester.core.logging.LogLevel
import org.junit.Rule
import org.junit.Test

class PatchDeviceTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun startsWithoutRequestingRoot() {
        ui.onNodeWithText("Check root").assertExists()
        ui.onNodeWithText("Ready").assertDoesNotExist()
        ui.onNodeWithText("WPS/A Tester").assertExists()
        val activity = ui.activity
        val location = requireNotNull(activity.getSystemService(android.location.LocationManager::class.java))
        val wifi = requireNotNull(activity.applicationContext.getSystemService(android.net.wifi.WifiManager::class.java))
        val hasFineLocation = activity.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        // Verify exactly one primary warning in priority order: Wi-Fi off -> missing permission -> Location off.
        when {
            !wifi.isWifiEnabled -> {
                ui.onNodeWithText("Wi-Fi is turned off").assertIsDisplayed()
                ui.onNodeWithText(activity.getString(R.string.grant_permissions)).assertDoesNotExist()
                ui.onNodeWithText(activity.getString(R.string.location_services_disabled)).assertDoesNotExist()
            }
            !hasFineLocation -> {
                ui.onNodeWithText(activity.getString(R.string.grant_permissions)).assertExists()
                ui.onNodeWithText("Wi-Fi is turned off").assertDoesNotExist()
                ui.onNodeWithText(activity.getString(R.string.location_services_disabled)).assertDoesNotExist()
            }
            !androidx.core.location.LocationManagerCompat.isLocationEnabled(location) -> {
                ui.onNodeWithText(activity.getString(R.string.location_services_disabled)).assertIsDisplayed()
                ui.onNodeWithText("Wi-Fi is turned off").assertDoesNotExist()
                ui.onNodeWithText(activity.getString(R.string.grant_permissions)).assertDoesNotExist()
            }
        }
    }

    @Test fun settingsShowAppVersionAndControls() {
        ui.onNodeWithText(ui.activity.getString(R.string.nav_settings)).performClick()
        ui.onNodeWithText("Keep screen awake during WPS").assertExists()
        ui.onNodeWithText("Version ${BuildConfig.VERSION_NAME}").performScrollTo().assertIsDisplayed()
    }

    @Test fun developerOpensBelowAboutAndClosesBackToSettings() {
        val developer = ui.activity.getString(R.string.developer)
        val support = ui.activity.getString(R.string.support_on_kofi)
        ui.onNodeWithText(ui.activity.getString(R.string.nav_settings)).performClick()
        ui.onNodeWithText(developer).performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText(support).performScrollTo().assertIsDisplayed().assertHasClickAction()
        ui.onNodeWithText(ui.activity.getString(R.string.close)).performClick()
        ui.onNodeWithText(support).assertDoesNotExist()
        ui.onNodeWithText(developer).assertIsDisplayed()
    }

    @Test fun previewUsesFilteredRowsAndMasksInputs() {
        ui.runOnIdle {
            ui.activity.appLogger.log("Fixture", "visible", "sample 1234", level = LogLevel.WARN)
            ui.activity.appLogger.log("Fixture", "excluded", "private row", level = LogLevel.INFO)
        }
        ui.onNodeWithText(ui.activity.getString(R.string.nav_logs)).performClick()
        ui.onAllNodesWithText("WARN").onFirst().performClick()
        ui.onNodeWithContentDescription("Copy logs").performClick()
        ui.onNodeWithText("Review before copying").assertExists()
        ui.onNodeWithText("sample 1234", substring = true).assertDoesNotExist()
        ui.onNodeWithText("private row", substring = true).assertDoesNotExist()
        ui.onNodeWithText(ui.activity.getString(R.string.cancel)).performClick()
    }
}
