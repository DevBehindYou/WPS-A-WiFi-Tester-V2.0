package com.wpsa.tester

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.DeveloperDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class DeveloperDialogTest {
    @get:Rule val ui = createComposeRule()

    @Test fun onlyOpensRequestedLinkAndShowsAddressIfNoBrowserIsAvailable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val opened = mutableListOf<String>()
        ui.setContent {
            DeveloperDialog(onDismiss = {}) { url ->
                opened.add(url)
                false
            }
        }
        ui.runOnIdle { assertEquals(emptyList<String>(), opened) }
        ui.onNodeWithText(context.getString(R.string.support_on_kofi)).performScrollTo().performClick()
        val address = "https://ko-fi.com/devbehindyou"
        ui.runOnIdle { assertEquals(listOf(address), opened) }
        ui.onNodeWithText(address).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("GitHub").performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.developer_website)).performScrollTo().performClick()
        ui.runOnIdle {
            assertEquals(
                listOf(
                    address,
                    "https://github.com/DevBehindYou/WPS-A-WiFi-Tester-V2.0",
                    "https://www.devbehindyou.com"
                ),
                opened
            )
        }
    }
}
