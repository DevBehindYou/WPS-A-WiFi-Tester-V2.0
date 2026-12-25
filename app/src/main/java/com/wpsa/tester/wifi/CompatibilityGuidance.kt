package com.wpsa.tester.wifi

import android.os.Build
import com.wpsa.tester.root.RootState

enum class GuidanceKind {
    WIFI_OFF,
    PERMISSION_MISSING,
    LOCATION_OFF,
    CACHED_RESULTS,
    ANDROID_API_UNAVAILABLE,
    DEVICE_EVIDENCE_MISSING
}

data class ScannerGuidance(
    val primary: GuidanceKind?,
    val notes: List<GuidanceKind> = emptyList()
)

data class WpsDeviceEvidence(
    val rootStatus: RootState = RootState.UNKNOWN,
    val activeInterface: String? = null,
    val methodsChecked: Boolean = false,
    val pbcListed: Boolean = false,
    val pinListed: Boolean = false
)

sealed interface WpsAdvertisementStatus {
    data object Observed : WpsAdvertisementStatus
    data object NotObserved : WpsAdvertisementStatus
}

sealed interface WpsDeviceSupportStatus {
    data object UnknownNotChecked : WpsDeviceSupportStatus
    data object UnknownRootUnavailable : WpsDeviceSupportStatus
    data object UnknownInterfaceMissing : WpsDeviceSupportStatus
    data object ListedBoth : WpsDeviceSupportStatus
    data object ListedPbcOnly : WpsDeviceSupportStatus
    data object ListedPinOnly : WpsDeviceSupportStatus
    data object NotListed : WpsDeviceSupportStatus
}

data class WpsCompatibilitySummary(
    val advertisement: WpsAdvertisementStatus,
    val deviceSupport: WpsDeviceSupportStatus
)

internal fun resolveScannerGuidance(
    isWifiEnabled: Boolean,
    needsPermission: Boolean,
    isLocationEnabled: Boolean,
    isScanning: Boolean,
    fresh: Boolean,
    hasNetworks: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT
): ScannerGuidance {
    val primary = when {
        !isWifiEnabled -> GuidanceKind.WIFI_OFF
        needsPermission -> GuidanceKind.PERMISSION_MISSING
        !isLocationEnabled -> GuidanceKind.LOCATION_OFF
        !isScanning && !fresh && hasNetworks -> GuidanceKind.CACHED_RESULTS
        else -> null
    }
    val notes = buildList {
        if (sdkInt < 31) add(GuidanceKind.ANDROID_API_UNAVAILABLE)
    }
    return ScannerGuidance(primary = primary, notes = notes)
}

internal fun resolveDiagnosticsGuidance(
    isWifiEnabled: Boolean,
    isLocationEnabled: Boolean,
    isRootGranted: Boolean,
    activeInterface: String?,
    wpaCliPath: String?,
    pbcSupported: Boolean?,
    pinSupported: Boolean?,
    apiLevel: Int = Build.VERSION.SDK_INT
): List<GuidanceKind> = buildList {
    if (!isWifiEnabled) add(GuidanceKind.WIFI_OFF)
    if (!isLocationEnabled) add(GuidanceKind.LOCATION_OFF)
    if (apiLevel < 31) add(GuidanceKind.ANDROID_API_UNAVAILABLE)
    val missingDeviceEvidence = !isRootGranted ||
        activeInterface.isNullOrBlank() ||
        wpaCliPath.isNullOrBlank() ||
        pbcSupported == null ||
        pinSupported == null
    if (missingDeviceEvidence) add(GuidanceKind.DEVICE_EVIDENCE_MISSING)
}

internal fun resolveWpsCompatibility(
    wpsAdvertised: Boolean,
    evidence: WpsDeviceEvidence
): WpsCompatibilitySummary {
    val advertisement = if (wpsAdvertised) {
        WpsAdvertisementStatus.Observed
    } else {
        WpsAdvertisementStatus.NotObserved
    }
    val support = when {
        evidence.rootStatus == RootState.DENIED || evidence.rootStatus == RootState.UNAVAILABLE ->
            WpsDeviceSupportStatus.UnknownRootUnavailable
        evidence.rootStatus != RootState.GRANTED || !evidence.methodsChecked ->
            WpsDeviceSupportStatus.UnknownNotChecked
        evidence.activeInterface.isNullOrBlank() ->
            WpsDeviceSupportStatus.UnknownInterfaceMissing
        evidence.pbcListed && evidence.pinListed -> WpsDeviceSupportStatus.ListedBoth
        evidence.pbcListed -> WpsDeviceSupportStatus.ListedPbcOnly
        evidence.pinListed -> WpsDeviceSupportStatus.ListedPinOnly
        else -> WpsDeviceSupportStatus.NotListed
    }
    return WpsCompatibilitySummary(advertisement = advertisement, deviceSupport = support)
}
