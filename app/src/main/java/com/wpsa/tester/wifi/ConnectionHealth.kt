package com.wpsa.tester.wifi

import android.os.Build
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.text.DateFormat
import java.util.Date

enum class DefaultRouteContext {
    WIFI,
    CELLULAR,
    VPN,
    OTHER,
    NONE,
    UNAVAILABLE
}

enum class WifiAssociationStatus {
    ASSOCIATED,
    DISCONNECTED,
    WIFI_OFF,
    PERMISSION_MISSING,
    REDACTED_OR_UNAVAILABLE,
    NETWORK_CHANGED_MID_READ,
    CONTRADICTORY_EVIDENCE,
    UNSUPPORTED_API,
    UNAVAILABLE
}

enum class LocalAddressStatus {
    IPV4_ONLY,
    IPV6_ONLY,
    IPV4_AND_IPV6,
    NONE,
    ONLY_NON_USABLE,
    NOT_INSPECTED_NOT_WIFI_DEFAULT,
    NOT_INSPECTED_VPN_DEFAULT,
    NOT_INSPECTED_PERMISSION_MISSING,
    NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
    NETWORK_CHANGED_MID_READ,
    CONTRADICTORY_EVIDENCE,
    UNSUPPORTED_API,
    UNAVAILABLE
}

enum class InternetValidationStatus {
    VALIDATED,
    NOT_VALIDATED,
    CAPTIVE_PORTAL,
    NO_INTERNET_CAPABILITY,
    NOT_ATTRIBUTED_CELLULAR_DEFAULT,
    NOT_ATTRIBUTED_VPN_DEFAULT,
    NOT_ATTRIBUTED_OTHER_DEFAULT,
    NOT_INSPECTED_NO_DEFAULT,
    NOT_INSPECTED_PERMISSION_MISSING,
    NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
    NETWORK_CHANGED_MID_READ,
    CONTRADICTORY_EVIDENCE,
    UNSUPPORTED_API,
    UNAVAILABLE
}

enum class RouterReviewItem {
    WPS_DISABLED,
    WPA2_OR_WPA3_ENFORCED,
    ADMIN_PASSWORD_CHANGED,
    FIRMWARE_UPDATED,
    GUEST_NETWORK_REVIEWED,
    CHANNEL_WIDTH_REVIEWED
}

data class AddressSummary(
    val hasUsableIpv4: Boolean,
    val hasUsableIpv6: Boolean,
    val sawAnyAddress: Boolean
)

/**
 * Raw inputs collected from a single on-demand snapshot read.
 * `rawBssidBefore`, `rawBssidAfter`, `activeNetworkIdBefore`, and `activeNetworkIdAfter`
 * are used solely for identity verification and never leave `evaluateConnectionHealth`.
 */
data class ConnectionEvidenceInput(
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val wifiEnabled: Boolean,
    val hasFineLocationPermission: Boolean,
    val hasWifiInfo: Boolean,
    val supplicantDisconnected: Boolean,
    val rawBssidBefore: String?,
    val activeNetworkPresent: Boolean,
    val activeNetworkIdBefore: String?,
    val hasCapabilities: Boolean,
    val transportWifi: Boolean,
    val transportCellular: Boolean,
    val transportVpn: Boolean,
    val hasInternetCapability: Boolean,
    val hasValidatedCapability: Boolean,
    val hasCaptivePortalCapability: Boolean,
    val hasLinkProperties: Boolean,
    val addressSummary: AddressSummary?,
    val wifiEnabledAfter: Boolean = wifiEnabled,
    val hasFineLocationPermissionAfter: Boolean = hasFineLocationPermission,
    val activeNetworkIdAfter: String? = activeNetworkIdBefore,
    val rawBssidAfter: String? = rawBssidBefore
)

/**
 * Privacy-safe snapshot containing only typed enum states and timestamps.
 * No SSID, BSSID, MAC, IP, DNS, gateway, or route string is stored.
 */
data class ConnectionHealthSnapshot(
    val checkedAtElapsedMs: Long,
    val checkedAtWallMs: Long,
    val defaultRoute: DefaultRouteContext,
    val wifiAssociation: WifiAssociationStatus,
    val localAddress: LocalAddressStatus,
    val internetValidation: InternetValidationStatus,
    val singleNetworkVerified: Boolean,
    val androidApiLevel: Int
)

/**
 * Strictly typed allowlist for the private connection health and manual review preview.
 * Contains no arbitrary string fields so identifiers and raw addresses cannot enter previews.
 */
data class ConnectionHealthReviewInput(
    val snapshot: ConnectionHealthSnapshot?,
    val confirmedItems: Set<RouterReviewItem>,
    val androidApiLevel: Int
)

data class ConnectionHealthPreviewLabels(
    val title: String = "WPS/A Tester — Connection Health & Review Summary",
    val privacyNotice: String = "Identifiers and raw addresses omitted (no SSID, BSSID, IP, DNS, gateway, or logs)",
    val sectionAndroid: String = "Android observations (on-demand)",
    val sectionUserConfirmed: String = "User-confirmed router changes (manual — not verified by Android)",
    val labelCheckedAt: String = "Checked at",
    val valueNotChecked: String = "Not checked",
    val labelDefaultRoute: String = "Default route",
    val labelWifiAssociation: String = "Wi-Fi association",
    val labelLocalAddresses: String = "Local addresses",
    val labelInternetValidation: String = "Internet validation",
    val labelSingleNetwork: String = "Single Wi-Fi network verified",
    val labelAndroidApi: String = "Android API",
    val valueYes: String = "Yes",
    val valueNo: String = "No",
    val valueConfirmed: String = "Confirmed",
    val valueNotConfirmed: String = "Not confirmed",
    val valueUnknown: String = "Unknown",
    val defaultRouteLabel: (DefaultRouteContext) -> String = ::defaultRouteEnglishLabel,
    val associationLabel: (WifiAssociationStatus) -> String = ::associationEnglishLabel,
    val localAddressLabel: (LocalAddressStatus) -> String = ::localAddressEnglishLabel,
    val validationLabel: (InternetValidationStatus) -> String = ::validationEnglishLabel,
    val checklistLabel: (RouterReviewItem) -> String = ::checklistEnglishLabel
)

internal fun classifyInetAddresses(addresses: Iterable<InetAddress>): AddressSummary {
    var hasV4 = false
    var hasV6 = false
    var sawAny = false
    for (address in addresses) {
        sawAny = true
        if (
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isAnyLocalAddress ||
            address.isMulticastAddress
        ) {
            continue
        }
        when (address) {
            is Inet4Address -> hasV4 = true
            is Inet6Address -> hasV6 = true
        }
    }
    return AddressSummary(
        hasUsableIpv4 = hasV4,
        hasUsableIpv6 = hasV6,
        sawAnyAddress = sawAny
    )
}

internal fun evaluateConnectionHealth(
    input: ConnectionEvidenceInput,
    checkedAtElapsedMs: Long,
    checkedAtWallMs: Long
): ConnectionHealthSnapshot {
    if (input.sdkInt < 23) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.UNAVAILABLE,
            wifiAssociation = WifiAssociationStatus.UNSUPPORTED_API,
            localAddress = LocalAddressStatus.UNSUPPORTED_API,
            internetValidation = InternetValidationStatus.UNSUPPORTED_API,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    val contradictoryTransports =
        input.activeNetworkPresent && input.hasCapabilities &&
            input.transportWifi && input.transportCellular && !input.transportVpn

    val defaultRoute = when {
        !input.activeNetworkPresent -> DefaultRouteContext.NONE
        !input.hasCapabilities -> DefaultRouteContext.UNAVAILABLE
        contradictoryTransports -> DefaultRouteContext.UNAVAILABLE
        input.transportVpn -> DefaultRouteContext.VPN
        input.transportWifi -> DefaultRouteContext.WIFI
        input.transportCellular -> DefaultRouteContext.CELLULAR
        else -> DefaultRouteContext.OTHER
    }

    val bssidBefore = if (input.hasWifiInfo) normalizeValidBssid(input.rawBssidBefore) else null
    val bssidAfter = normalizeValidBssid(input.rawBssidAfter)
    val bssidChanged = input.wifiEnabled &&
        input.hasFineLocationPermission &&
        !(input.hasWifiInfo && input.supplicantDisconnected) &&
        bssidBefore != bssidAfter

    val changedMidRead =
        input.wifiEnabled != input.wifiEnabledAfter ||
            input.hasFineLocationPermission != input.hasFineLocationPermissionAfter ||
            input.activeNetworkIdBefore != input.activeNetworkIdAfter ||
            bssidChanged

    if (changedMidRead) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.NETWORK_CHANGED_MID_READ,
            localAddress = LocalAddressStatus.NETWORK_CHANGED_MID_READ,
            internetValidation = InternetValidationStatus.NETWORK_CHANGED_MID_READ,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (contradictoryTransports) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.UNAVAILABLE,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
            internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (!input.wifiEnabled && defaultRoute == DefaultRouteContext.WIFI) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
            internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (
        input.wifiEnabled &&
        input.hasFineLocationPermission &&
        input.hasWifiInfo &&
        input.supplicantDisconnected &&
        defaultRoute == DefaultRouteContext.WIFI
    ) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
            internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (!input.wifiEnabled) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.WIFI_OFF,
            localAddress = nonWifiLocalAddressStatus(defaultRoute),
            internetValidation = nonWifiValidationStatus(defaultRoute),
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (!input.hasFineLocationPermission) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.PERMISSION_MISSING,
            localAddress = LocalAddressStatus.NOT_INSPECTED_PERMISSION_MISSING,
            internetValidation = InternetValidationStatus.NOT_INSPECTED_PERMISSION_MISSING,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (input.hasWifiInfo && input.supplicantDisconnected) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.DISCONNECTED,
            localAddress = nonWifiLocalAddressStatus(defaultRoute),
            internetValidation = nonWifiValidationStatus(defaultRoute),
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (bssidBefore == null) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.REDACTED_OR_UNAVAILABLE,
            localAddress = nonWifiLocalAddressStatus(defaultRoute),
            internetValidation = if (defaultRoute == DefaultRouteContext.WIFI) {
                InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK
            } else {
                nonWifiValidationStatus(defaultRoute)
            },
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (defaultRoute != DefaultRouteContext.WIFI) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.ASSOCIATED,
            localAddress = nonWifiLocalAddressStatus(defaultRoute),
            internetValidation = nonWifiValidationStatus(defaultRoute),
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    val localAddress = evaluateLocalAddress(input.hasLinkProperties, input.addressSummary)
    val internetValidation = evaluateInternetValidation(
        hasInternet = input.hasInternetCapability,
        hasValidated = input.hasValidatedCapability,
        hasCaptivePortal = input.hasCaptivePortalCapability
    )

    return ConnectionHealthSnapshot(
        checkedAtElapsedMs = checkedAtElapsedMs,
        checkedAtWallMs = checkedAtWallMs,
        defaultRoute = DefaultRouteContext.WIFI,
        wifiAssociation = WifiAssociationStatus.ASSOCIATED,
        localAddress = localAddress,
        internetValidation = internetValidation,
        singleNetworkVerified = true,
        androidApiLevel = input.sdkInt
    )
}

private fun nonWifiLocalAddressStatus(defaultRoute: DefaultRouteContext): LocalAddressStatus = when (defaultRoute) {
    DefaultRouteContext.VPN -> LocalAddressStatus.NOT_INSPECTED_VPN_DEFAULT
    DefaultRouteContext.CELLULAR,
    DefaultRouteContext.OTHER -> LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT
    DefaultRouteContext.NONE,
    DefaultRouteContext.WIFI -> LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK
    DefaultRouteContext.UNAVAILABLE -> LocalAddressStatus.UNAVAILABLE
}

private fun nonWifiValidationStatus(defaultRoute: DefaultRouteContext): InternetValidationStatus = when (defaultRoute) {
    DefaultRouteContext.VPN -> InternetValidationStatus.NOT_ATTRIBUTED_VPN_DEFAULT
    DefaultRouteContext.CELLULAR -> InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT
    DefaultRouteContext.OTHER -> InternetValidationStatus.NOT_ATTRIBUTED_OTHER_DEFAULT
    DefaultRouteContext.NONE -> InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT
    DefaultRouteContext.WIFI -> InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK
    DefaultRouteContext.UNAVAILABLE -> InternetValidationStatus.UNAVAILABLE
}

private fun evaluateLocalAddress(
    hasLinkProperties: Boolean,
    summary: AddressSummary?
): LocalAddressStatus = when {
    !hasLinkProperties || summary == null -> LocalAddressStatus.UNAVAILABLE
    summary.hasUsableIpv4 && summary.hasUsableIpv6 -> LocalAddressStatus.IPV4_AND_IPV6
    summary.hasUsableIpv4 -> LocalAddressStatus.IPV4_ONLY
    summary.hasUsableIpv6 -> LocalAddressStatus.IPV6_ONLY
    summary.sawAnyAddress -> LocalAddressStatus.ONLY_NON_USABLE
    else -> LocalAddressStatus.NONE
}

private fun evaluateInternetValidation(
    hasInternet: Boolean,
    hasValidated: Boolean,
    hasCaptivePortal: Boolean
): InternetValidationStatus = when {
    hasCaptivePortal && hasValidated -> InternetValidationStatus.CONTRADICTORY_EVIDENCE
    hasValidated && !hasInternet -> InternetValidationStatus.CONTRADICTORY_EVIDENCE
    hasCaptivePortal && !hasInternet -> InternetValidationStatus.CONTRADICTORY_EVIDENCE
    hasCaptivePortal -> InternetValidationStatus.CAPTIVE_PORTAL
    !hasInternet -> InternetValidationStatus.NO_INTERNET_CAPABILITY
    hasValidated -> InternetValidationStatus.VALIDATED
    else -> InternetValidationStatus.NOT_VALIDATED
}

internal fun unavailableConnectionHealthSnapshot(
    checkedAtElapsedMs: Long,
    checkedAtWallMs: Long,
    permissionDenied: Boolean,
    sdkInt: Int = Build.VERSION.SDK_INT
): ConnectionHealthSnapshot = ConnectionHealthSnapshot(
    checkedAtElapsedMs = checkedAtElapsedMs,
    checkedAtWallMs = checkedAtWallMs,
    defaultRoute = DefaultRouteContext.UNAVAILABLE,
    wifiAssociation = if (permissionDenied) {
        WifiAssociationStatus.PERMISSION_MISSING
    } else {
        WifiAssociationStatus.UNAVAILABLE
    },
    localAddress = if (permissionDenied) {
        LocalAddressStatus.NOT_INSPECTED_PERMISSION_MISSING
    } else {
        LocalAddressStatus.UNAVAILABLE
    },
    internetValidation = if (permissionDenied) {
        InternetValidationStatus.NOT_INSPECTED_PERMISSION_MISSING
    } else {
        InternetValidationStatus.UNAVAILABLE
    },
    singleNetworkVerified = false,
    androidApiLevel = sdkInt
)

internal fun formatConnectionHealthReview(
    input: ConnectionHealthReviewInput,
    labels: ConnectionHealthPreviewLabels = ConnectionHealthPreviewLabels(),
    timeFormatter: (Date) -> String = { DateFormat.getTimeInstance().format(it) }
): String {
    val snapshot = input.snapshot
    val checkedText = snapshot?.checkedAtWallMs
        ?.takeIf { it > 0L }
        ?.let { timeFormatter(Date(it)) }
        ?: labels.valueNotChecked
    val apiText = (snapshot?.androidApiLevel ?: input.androidApiLevel)
        .takeIf { it > 0 }
        ?.toString()
        ?: labels.valueUnknown

    return buildString {
        appendLine(labels.title)
        appendLine(labels.privacyNotice)
        appendLine()
        appendLine("## ${labels.sectionAndroid}")
        appendLine("${labels.labelCheckedAt}: $checkedText")
        if (snapshot == null) {
            appendLine("${labels.labelDefaultRoute}: ${labels.valueNotChecked}")
            appendLine("${labels.labelWifiAssociation}: ${labels.valueNotChecked}")
            appendLine("${labels.labelLocalAddresses}: ${labels.valueNotChecked}")
            appendLine("${labels.labelInternetValidation}: ${labels.valueNotChecked}")
            appendLine("${labels.labelSingleNetwork}: ${labels.valueNo}")
        } else {
            appendLine("${labels.labelDefaultRoute}: ${labels.defaultRouteLabel(snapshot.defaultRoute)}")
            appendLine("${labels.labelWifiAssociation}: ${labels.associationLabel(snapshot.wifiAssociation)}")
            appendLine("${labels.labelLocalAddresses}: ${labels.localAddressLabel(snapshot.localAddress)}")
            appendLine("${labels.labelInternetValidation}: ${labels.validationLabel(snapshot.internetValidation)}")
            appendLine("${labels.labelSingleNetwork}: ${if (snapshot.singleNetworkVerified) labels.valueYes else labels.valueNo}")
        }
        appendLine("${labels.labelAndroidApi}: $apiText")
        appendLine()
        appendLine("## ${labels.sectionUserConfirmed}")
        RouterReviewItem.entries.forEach { item ->
            val stateLabel = if (item in input.confirmedItems) {
                labels.valueConfirmed
            } else {
                labels.valueNotConfirmed
            }
            append("- ${labels.checklistLabel(item)}: $stateLabel")
            if (item != RouterReviewItem.entries.last()) {
                appendLine()
            }
        }
    }
}

private fun defaultRouteEnglishLabel(context: DefaultRouteContext): String = when (context) {
    DefaultRouteContext.WIFI -> "Wi-Fi"
    DefaultRouteContext.CELLULAR -> "Cellular"
    DefaultRouteContext.VPN -> "VPN"
    DefaultRouteContext.OTHER -> "Other transport"
    DefaultRouteContext.NONE -> "None"
    DefaultRouteContext.UNAVAILABLE -> "Unavailable"
}

private fun associationEnglishLabel(status: WifiAssociationStatus): String = when (status) {
    WifiAssociationStatus.ASSOCIATED -> "Associated"
    WifiAssociationStatus.DISCONNECTED -> "Disconnected"
    WifiAssociationStatus.WIFI_OFF -> "Wi-Fi is off"
    WifiAssociationStatus.PERMISSION_MISSING -> "Precise location permission missing"
    WifiAssociationStatus.REDACTED_OR_UNAVAILABLE -> "Unavailable or redacted"
    WifiAssociationStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (re-check)"
    WifiAssociationStatus.CONTRADICTORY_EVIDENCE -> "Contradictory system state"
    WifiAssociationStatus.UNSUPPORTED_API -> "Unavailable on this Android version"
    WifiAssociationStatus.UNAVAILABLE -> "Unavailable"
}

private fun localAddressEnglishLabel(status: LocalAddressStatus): String = when (status) {
    LocalAddressStatus.IPV4_ONLY -> "IPv4 only"
    LocalAddressStatus.IPV6_ONLY -> "IPv6 only"
    LocalAddressStatus.IPV4_AND_IPV6 -> "IPv4 and IPv6"
    LocalAddressStatus.NONE -> "None assigned"
    LocalAddressStatus.ONLY_NON_USABLE -> "Link-local or non-routable only"
    LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT -> "Not inspected (Wi-Fi is not the default network)"
    LocalAddressStatus.NOT_INSPECTED_VPN_DEFAULT -> "Not inspected (VPN is the default network)"
    LocalAddressStatus.NOT_INSPECTED_PERMISSION_MISSING -> "Not inspected (permission missing)"
    LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> "Not inspected (no single Wi-Fi network)"
    LocalAddressStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (re-check)"
    LocalAddressStatus.CONTRADICTORY_EVIDENCE -> "Contradictory system state"
    LocalAddressStatus.UNSUPPORTED_API -> "Unavailable on this Android version"
    LocalAddressStatus.UNAVAILABLE -> "Unavailable"
}

private fun validationEnglishLabel(status: InternetValidationStatus): String = when (status) {
    InternetValidationStatus.VALIDATED -> "Validated by Android"
    InternetValidationStatus.NOT_VALIDATED -> "Not validated"
    InternetValidationStatus.CAPTIVE_PORTAL -> "Captive portal detected"
    InternetValidationStatus.NO_INTERNET_CAPABILITY -> "Local-only (no internet capability)"
    InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT -> "Not attributed to Wi-Fi (cellular default)"
    InternetValidationStatus.NOT_ATTRIBUTED_VPN_DEFAULT -> "Not attributed to Wi-Fi (VPN default)"
    InternetValidationStatus.NOT_ATTRIBUTED_OTHER_DEFAULT -> "Not attributed to Wi-Fi (other default)"
    InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT -> "Not inspected (no default network)"
    InternetValidationStatus.NOT_INSPECTED_PERMISSION_MISSING -> "Not inspected (permission missing)"
    InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> "Not inspected (no single Wi-Fi network)"
    InternetValidationStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (re-check)"
    InternetValidationStatus.CONTRADICTORY_EVIDENCE -> "Contradictory system state"
    InternetValidationStatus.UNSUPPORTED_API -> "Unavailable on this Android version"
    InternetValidationStatus.UNAVAILABLE -> "Unavailable"
}

private fun checklistEnglishLabel(item: RouterReviewItem): String = when (item) {
    RouterReviewItem.WPS_DISABLED -> "WPS disabled in router settings"
    RouterReviewItem.WPA2_OR_WPA3_ENFORCED -> "WPA2/WPA3 (AES/SAE) selected"
    RouterReviewItem.ADMIN_PASSWORD_CHANGED -> "Default router admin password changed"
    RouterReviewItem.FIRMWARE_UPDATED -> "Router firmware checked or updated"
    RouterReviewItem.GUEST_NETWORK_REVIEWED -> "Guest or IoT network isolation reviewed"
    RouterReviewItem.CHANNEL_WIDTH_REVIEWED -> "Channel and channel width reviewed"
}
