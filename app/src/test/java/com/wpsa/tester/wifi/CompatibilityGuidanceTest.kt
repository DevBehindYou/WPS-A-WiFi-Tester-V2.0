package com.wpsa.tester.wifi

import com.wpsa.tester.root.RootState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityGuidanceTest {

    @Test
    fun scannerGuidancePrioritizesWifiOffThenPermissionThenLocationThenCached() {
        val wifiOff = resolveScannerGuidance(
            isWifiEnabled = false,
            needsPermission = true,
            isLocationEnabled = false,
            isScanning = false,
            fresh = false,
            hasNetworks = true,
            sdkInt = 34
        )
        assertEquals(GuidanceKind.WIFI_OFF, wifiOff.primary)
        assertTrue(wifiOff.notes.isEmpty())

        val permissionMissing = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = true,
            isLocationEnabled = false,
            isScanning = false,
            fresh = false,
            hasNetworks = true,
            sdkInt = 34
        )
        assertEquals(GuidanceKind.PERMISSION_MISSING, permissionMissing.primary)

        val locationOff = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = false,
            isLocationEnabled = false,
            isScanning = false,
            fresh = false,
            hasNetworks = true,
            sdkInt = 34
        )
        assertEquals(GuidanceKind.LOCATION_OFF, locationOff.primary)

        val cached = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = false,
            isLocationEnabled = true,
            isScanning = false,
            fresh = false,
            hasNetworks = true,
            sdkInt = 34
        )
        assertEquals(GuidanceKind.CACHED_RESULTS, cached.primary)

        val fresh = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = false,
            isLocationEnabled = true,
            isScanning = false,
            fresh = true,
            hasNetworks = true,
            sdkInt = 34
        )
        assertNull(fresh.primary)

        val whileScanning = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = false,
            isLocationEnabled = true,
            isScanning = true,
            fresh = false,
            hasNetworks = true,
            sdkInt = 34
        )
        assertNull(whileScanning.primary)
    }

    @Test
    fun flagsUnavailableAndroidApiBelow31InScannerAndDiagnostics() {
        val scannerApi30 = resolveScannerGuidance(
            isWifiEnabled = true,
            needsPermission = false,
            isLocationEnabled = true,
            isScanning = false,
            fresh = true,
            hasNetworks = true,
            sdkInt = 30
        )
        assertEquals(listOf(GuidanceKind.ANDROID_API_UNAVAILABLE), scannerApi30.notes)

        val diagnosticsApi30 = resolveDiagnosticsGuidance(
            isWifiEnabled = true,
            isLocationEnabled = true,
            isRootGranted = true,
            activeInterface = "wlan0",
            wpaCliPath = "/system/bin/wpa_cli",
            pbcSupported = true,
            pinSupported = false,
            apiLevel = 30
        )
        assertEquals(listOf(GuidanceKind.ANDROID_API_UNAVAILABLE), diagnosticsApi30)
    }

    @Test
    fun diagnosticsGuidanceReportsMissingDeviceEvidenceAndSystemBlockers() {
        val allGood = resolveDiagnosticsGuidance(
            isWifiEnabled = true,
            isLocationEnabled = true,
            isRootGranted = true,
            activeInterface = "wlan0",
            wpaCliPath = "/system/bin/wpa_cli",
            pbcSupported = true,
            pinSupported = true,
            apiLevel = 34
        )
        assertTrue(allGood.isEmpty())

        val noRoot = resolveDiagnosticsGuidance(
            isWifiEnabled = false,
            isLocationEnabled = false,
            isRootGranted = false,
            activeInterface = null,
            wpaCliPath = null,
            pbcSupported = null,
            pinSupported = null,
            apiLevel = 34
        )
        assertEquals(
            listOf(GuidanceKind.WIFI_OFF, GuidanceKind.LOCATION_OFF, GuidanceKind.DEVICE_EVIDENCE_MISSING),
            noRoot
        )

        val missingWpaCli = resolveDiagnosticsGuidance(
            isWifiEnabled = true,
            isLocationEnabled = true,
            isRootGranted = true,
            activeInterface = "wlan0",
            wpaCliPath = null,
            pbcSupported = null,
            pinSupported = null,
            apiLevel = 34
        )
        assertEquals(listOf(GuidanceKind.DEVICE_EVIDENCE_MISSING), missingWpaCli)
    }

    @Test
    fun wpsCompatibilityKeepsAdvertisementAndDeviceSupportDistinct() {
        val observedUnchecked = resolveWpsCompatibility(
            wpsAdvertised = true,
            evidence = WpsDeviceEvidence(rootStatus = RootState.UNKNOWN)
        )
        assertEquals(WpsAdvertisementStatus.Observed, observedUnchecked.advertisement)
        assertEquals(WpsDeviceSupportStatus.UnknownNotChecked, observedUnchecked.deviceSupport)

        val notObservedDenied = resolveWpsCompatibility(
            wpsAdvertised = false,
            evidence = WpsDeviceEvidence(rootStatus = RootState.DENIED)
        )
        assertEquals(WpsAdvertisementStatus.NotObserved, notObservedDenied.advertisement)
        assertEquals(WpsDeviceSupportStatus.UnknownRootUnavailable, notObservedDenied.deviceSupport)

        val noInterface = resolveWpsCompatibility(
            wpsAdvertised = true,
            evidence = WpsDeviceEvidence(rootStatus = RootState.GRANTED, activeInterface = null, methodsChecked = true)
        )
        assertEquals(WpsDeviceSupportStatus.UnknownInterfaceMissing, noInterface.deviceSupport)

        val bothListed = resolveWpsCompatibility(
            wpsAdvertised = true,
            evidence = WpsDeviceEvidence(RootState.GRANTED, "wlan0", methodsChecked = true, pbcListed = true, pinListed = true)
        )
        assertEquals(WpsDeviceSupportStatus.ListedBoth, bothListed.deviceSupport)

        val pbcOnly = resolveWpsCompatibility(
            wpsAdvertised = false,
            evidence = WpsDeviceEvidence(RootState.GRANTED, "wlan0", methodsChecked = true, pbcListed = true, pinListed = false)
        )
        assertEquals(WpsAdvertisementStatus.NotObserved, pbcOnly.advertisement)
        assertEquals(WpsDeviceSupportStatus.ListedPbcOnly, pbcOnly.deviceSupport)

        val pinOnly = resolveWpsCompatibility(
            wpsAdvertised = true,
            evidence = WpsDeviceEvidence(RootState.GRANTED, "wlan0", methodsChecked = true, pbcListed = false, pinListed = true)
        )
        assertEquals(WpsDeviceSupportStatus.ListedPinOnly, pinOnly.deviceSupport)

        val noneListed = resolveWpsCompatibility(
            wpsAdvertised = true,
            evidence = WpsDeviceEvidence(RootState.GRANTED, "wlan0", methodsChecked = true, pbcListed = false, pinListed = false)
        )
        assertEquals(WpsDeviceSupportStatus.NotListed, noneListed.deviceSupport)
    }
}
