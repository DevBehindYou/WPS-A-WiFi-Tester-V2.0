package com.wpsa.tester.diagnostics

import com.wpsa.tester.root.RootCapabilityDetector
import com.wpsa.tester.root.SuCommandExecutor
import com.wpsa.tester.wifi.GuidanceKind
import com.wpsa.tester.wifi.WifiInterfaceDetector
import com.wpsa.tester.wifi.WifiScanner
import com.wpsa.tester.wifi.resolveDiagnosticsGuidance
import com.wpsa.tester.wps.CommandAvailabilityDetector
import com.wpsa.tester.wps.WpaSupplicantDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions

class DiagnosticsTest {

    @Test
    fun testDeviceDiagnosticsToMarkdown() {
        val data = DeviceDiagnosticsData(
            manufacturer = "Xiaomi",
            model = "23076RN4BI",
            brand = "Redmi",
            board = "sky",
            osVersion = "14",
            apiLevel = 34,
            securityPatch = "2024-05-01",
            isRootGranted = true,
            rootVersion = "27.0:MAGISKSU",
            seLinuxMode = "Enforcing",
            activeInterface = "wlan1",
            macAddress = "02:00:00:00:00:00",
            isWifiEnabled = true,
            isLocationEnabled = true,
            pbcSupported = true,
            pinSupported = true,
            discoveredSockets = listOf("/data/vendor/wifi/wpa/sockets"),
            wpaCliPath = "/system/bin/wpa_cli",
            availableCommands = mapOf("iw" to true, "ip" to true, "wpa_cli" to true)
        )

        val md = data.toMarkdown()

        assertTrue(md.contains("# WPS/A Tester — Device Diagnostics Report"))
        assertTrue(md.contains("- **Manufacturer:** Xiaomi"))
        assertTrue(md.contains("- **Model:** 23076RN4BI"))
        assertTrue(md.contains("- **Android:** 14 (API 34)"))
        assertTrue(md.contains("- **Root Granted:** true"))
        assertTrue(md.contains("- **Root Version:** 27.0:MAGISKSU"))
        assertTrue(md.contains("- **SELinux Mode:** Enforcing"))
        assertTrue(md.contains("- **Active Interface:** wlan1"))
        assertTrue(md.contains("- **wpa_cli Path:** /system/bin/wpa_cli"))
        assertTrue(md.contains("- **iw:** Available"))
    }

    @Test
    fun testDiagnosticsFallbackValues() {
        val data = DeviceDiagnosticsData(
            manufacturer = "Unknown",
            model = "Generic",
            brand = "Generic",
            board = "unknown",
            osVersion = "13",
            apiLevel = 33,
            securityPatch = "Unknown",
            isRootGranted = false,
            rootVersion = null,
            seLinuxMode = "Permissive",
            activeInterface = null,
            macAddress = null,
            isWifiEnabled = false,
            isLocationEnabled = false,
            pbcSupported = false,
            pinSupported = false,
            discoveredSockets = emptyList(),
            wpaCliPath = null,
            availableCommands = emptyMap()
        )

        val md = data.toMarkdown()

        assertTrue(md.contains("- **Root Version:** N/A"))
        assertTrue(md.contains("- **Active Interface:** Not Detected"))
        assertTrue(md.contains("- **Candidate directories:** None"))
        assertTrue(md.contains("- **wpa_cli Path:** Not found"))
    }

    @Test
    fun refreshSystemFlagsUpdatesWifiAndLocationWithoutReRunningFullDiagnostics() {
        val root = mock(RootCapabilityDetector::class.java)
        val iface = mock(WifiInterfaceDetector::class.java)
        val supplicant = mock(WpaSupplicantDetector::class.java)
        val commands = mock(CommandAvailabilityDetector::class.java)
        val scanner = mock(WifiScanner::class.java)
        val executor = mock(SuCommandExecutor::class.java)
        val diagnostics = DeviceDiagnostics(root, iface, supplicant, commands, scanner, executor)

        val initial = DeviceDiagnosticsData(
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
            discoveredSockets = listOf("/data/vendor/wifi/wpa/sockets"),
            wpaCliPath = "/system/bin/wpa_cli",
            availableCommands = mapOf("iw" to true)
        )

        // Initially both Wi-Fi and Location warnings are present.
        assertEquals(
            listOf(GuidanceKind.WIFI_OFF, GuidanceKind.LOCATION_OFF),
            resolveDiagnosticsGuidance(
                initial.isWifiEnabled, initial.isLocationEnabled, initial.isRootGranted,
                initial.activeInterface, initial.wpaCliPath, initial.pbcSupported,
                initial.pinSupported, initial.apiLevel
            )
        )

        // User turns Wi-Fi on while Location remains off and returns from Settings.
        `when`(scanner.isWifiEnabled()).thenReturn(true)
        `when`(scanner.isLocationEnabled()).thenReturn(false)
        val afterWifiOn = diagnostics.refreshSystemFlags(initial)
        assertTrue(afterWifiOn.isWifiEnabled)
        assertFalse(afterWifiOn.isLocationEnabled)
        assertEquals(
            listOf(GuidanceKind.LOCATION_OFF),
            resolveDiagnosticsGuidance(
                afterWifiOn.isWifiEnabled, afterWifiOn.isLocationEnabled, afterWifiOn.isRootGranted,
                afterWifiOn.activeInterface, afterWifiOn.wpaCliPath, afterWifiOn.pbcSupported,
                afterWifiOn.pinSupported, afterWifiOn.apiLevel
            )
        )
        // Other fields remain unchanged and no root/shell/supplicant probe ran.
        assertEquals(initial.rootVersion, afterWifiOn.rootVersion)
        assertEquals(initial.activeInterface, afterWifiOn.activeInterface)
        assertEquals(initial.wpaCliPath, afterWifiOn.wpaCliPath)
        assertEquals(initial.availableCommands, afterWifiOn.availableCommands)
        verifyNoInteractions(root, iface, supplicant, commands, executor)
    }

    @Test
    fun refreshSystemFlagsFromLocationOffToOnKeepsMissingDeviceEvidenceWarning() {
        val scanner = mock(WifiScanner::class.java)
        val diagnostics = DeviceDiagnostics(
            mock(RootCapabilityDetector::class.java),
            mock(WifiInterfaceDetector::class.java),
            mock(WpaSupplicantDetector::class.java),
            mock(CommandAvailabilityDetector::class.java),
            scanner,
            mock(SuCommandExecutor::class.java)
        )
        val initial = DeviceDiagnosticsData(
            manufacturer = "Fixture",
            model = "TestDevice",
            brand = "Test",
            board = "board",
            osVersion = "14",
            apiLevel = 34,
            securityPatch = "2026-01-01",
            isRootGranted = false,
            rootVersion = null,
            seLinuxMode = "Unknown",
            activeInterface = null,
            macAddress = null,
            isWifiEnabled = true,
            isLocationEnabled = false,
            pbcSupported = null,
            pinSupported = null,
            discoveredSockets = emptyList(),
            wpaCliPath = null,
            availableCommands = emptyMap()
        )

        `when`(scanner.isWifiEnabled()).thenReturn(true)
        `when`(scanner.isLocationEnabled()).thenReturn(true)
        val updated = diagnostics.refreshSystemFlags(initial)
        assertTrue(updated.isWifiEnabled)
        assertTrue(updated.isLocationEnabled)
        assertEquals(
            listOf(GuidanceKind.DEVICE_EVIDENCE_MISSING),
            resolveDiagnosticsGuidance(
                updated.isWifiEnabled, updated.isLocationEnabled, updated.isRootGranted,
                updated.activeInterface, updated.wpaCliPath, updated.pbcSupported,
                updated.pinSupported, updated.apiLevel
            )
        )
    }
}
