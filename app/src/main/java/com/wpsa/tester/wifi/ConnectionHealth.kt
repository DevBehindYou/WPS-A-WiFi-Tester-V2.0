package com.wpsa.tester.wifi

import android.os.Build
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.text.DateFormat
import java.util.Date

private const val REDACTED_BSSID = "02:00:00:00:00:00"

enum class DefaultRouteContext {
    WIFI,
    CELLULAR,
    VPN,
    OTHER,
    NONE,
    UNAVAILABLE
}

enum class ConnectionSupplicantPhase {
    COMPLETED,
    DISCONNECTED,
    TRANSITIONAL,
    UNKNOWN
}

enum class NetworkBindingStatus {
    VERIFIED_NETWORK_SCOPED,
    LEGACY_FALLBACK_UNAVAILABLE,
    NETWORK_SCOPED_MISSING,
    NETWORK_SCOPED_REDACTED,
    NETWORK_SCOPED_UNVERIFIED,
    MISMATCHED_EVIDENCE,
    NOT_APPLICABLE
}

enum class WifiAssociationStatus {
    ASSOCIATED,
    NOT_COMPLETED,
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
    NOT_INSPECTED_BINDING_UNVERIFIED,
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
    NOT_INSPECTED_BINDING_UNVERIFIED,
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
 * All BSSID strings and network handle tokens are used solely for equality/identity
 * verification inside `evaluateConnectionHealth` and never leave it.
 */
data class ConnectionEvidenceInput(
    val sdkInt: Int = Build.VERSION.SDK_INT,
    val wifiEnabled: Boolean,
    val hasFineLocationPermission: Boolean,
    val activeNetworkPresent: Boolean,
    val activeNetworkIdBefore: String?,
    val hasCapabilities: Boolean,
    val transportWifi: Boolean,
    val transportCellular: Boolean,
    val transportVpn: Boolean,
    val hasInternetCapability: Boolean,
    val hasValidatedCapability: Boolean,
    val hasCaptivePortalCapability: Boolean,
    val hasTransportWifiInfoBefore: Boolean = false,
    val transportSupplicantPhaseBefore: ConnectionSupplicantPhase = ConnectionSupplicantPhase.UNKNOWN,
    val transportBssidBefore: String? = null,
    val hasLegacyWifiInfoBefore: Boolean = false,
    val legacySupplicantPhaseBefore: ConnectionSupplicantPhase = ConnectionSupplicantPhase.UNKNOWN,
    val legacyBssidBefore: String? = null,
    val hasLinkProperties: Boolean,
    val addressSummary: AddressSummary?,
    val wifiEnabledAfter: Boolean = wifiEnabled,
    val hasFineLocationPermissionAfter: Boolean = hasFineLocationPermission,
    val activeNetworkIdAfter: String? = activeNetworkIdBefore,
    val hasCapabilitiesAfter: Boolean = hasCapabilities,
    val transportWifiAfter: Boolean = transportWifi,
    val transportCellularAfter: Boolean = transportCellular,
    val transportVpnAfter: Boolean = transportVpn,
    val hasInternetCapabilityAfter: Boolean = hasInternetCapability,
    val hasValidatedCapabilityAfter: Boolean = hasValidatedCapability,
    val hasCaptivePortalCapabilityAfter: Boolean = hasCaptivePortalCapability,
    val hasTransportWifiInfoAfter: Boolean = hasTransportWifiInfoBefore,
    val transportSupplicantPhaseAfter: ConnectionSupplicantPhase = transportSupplicantPhaseBefore,
    val transportBssidAfter: String? = transportBssidBefore,
    val hasLegacyWifiInfoAfter: Boolean = hasLegacyWifiInfoBefore,
    val legacySupplicantPhaseAfter: ConnectionSupplicantPhase = legacySupplicantPhaseBefore,
    val legacyBssidAfter: String? = legacyBssidBefore
)

/**
 * Privacy-safe snapshot containing only typed enum states, booleans, and timestamps.
 * No SSID, BSSID, MAC, IP, DNS, gateway, or route string is stored.
 */
data class ConnectionHealthSnapshot(
    val checkedAtElapsedMs: Long,
    val checkedAtWallMs: Long,
    val defaultRoute: DefaultRouteContext,
    val wifiAssociation: WifiAssociationStatus,
    val localAddress: LocalAddressStatus,
    val internetValidation: InternetValidationStatus,
    val bindingStatus: NetworkBindingStatus,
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
    val privacyNotice: String = "Identifiers and raw addresses omitted (no SSID, BSSID, IP, DNS, gateway, or logs).",
    val sectionAndroid: String = "Android observations (on-demand)",
    val sectionUserConfirmed: String = "User-confirmed router changes (manual — not verified by Android)",
    val labelCheckedAt: String = "Checked at",
    val valueNotChecked: String = "Not checked",
    val labelDefaultRoute: String = "Default route",
    val labelWifiAssociation: String = "Wi-Fi association",
    val labelLocalAddresses: String = "Local addresses",
    val labelLocalAddressesDefaultWifi: String = "Local addresses (default Wi-Fi)",
    val labelInternetValidation: String = "Internet validation",
    val labelInternetValidationDefaultWifi: String = "Internet validation (default Wi-Fi)",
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
    val bindingExplanation: (NetworkBindingStatus) -> String = ::bindingExplanationEnglish,
    val checklistLabel: (RouterReviewItem) -> String = ::checklistEnglishLabel
)

internal fun usesDefaultWifiScopeLabel(snapshot: ConnectionHealthSnapshot?): Boolean =
    snapshot != null &&
        snapshot.defaultRoute == DefaultRouteContext.WIFI &&
        snapshot.bindingStatus == NetworkBindingStatus.NETWORK_SCOPED_REDACTED

private fun isRedactedOrOmittedBssid(raw: String?): Boolean =
    raw.isNullOrBlank() || raw.trim().equals(REDACTED_BSSID, ignoreCase = true)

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
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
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

    val supportsTransportInfo = input.sdkInt >= 29
    val checkTransportBefore = supportsTransportInfo && defaultRoute == DefaultRouteContext.WIFI &&
        input.hasTransportWifiInfoBefore
    val checkTransportAfter = supportsTransportInfo && defaultRoute == DefaultRouteContext.WIFI &&
        input.hasTransportWifiInfoAfter

    val transportBssidBefore = if (checkTransportBefore) normalizeValidBssid(input.transportBssidBefore) else null
    val transportBssidAfter = if (checkTransportAfter) normalizeValidBssid(input.transportBssidAfter) else null
    val legacyBssidBefore = if (input.hasLegacyWifiInfoBefore) normalizeValidBssid(input.legacyBssidBefore) else null
    val legacyBssidAfter = if (input.hasLegacyWifiInfoAfter) normalizeValidBssid(input.legacyBssidAfter) else null

    val wifiEvidenceChanged = input.wifiEnabled && input.hasFineLocationPermission && (
        checkTransportBefore != checkTransportAfter ||
            (checkTransportBefore && (
                transportBssidBefore != transportBssidAfter ||
                    input.transportSupplicantPhaseBefore != input.transportSupplicantPhaseAfter
                )) ||
            input.hasLegacyWifiInfoBefore != input.hasLegacyWifiInfoAfter ||
            (input.hasLegacyWifiInfoBefore && (
                legacyBssidBefore != legacyBssidAfter ||
                    input.legacySupplicantPhaseBefore != input.legacySupplicantPhaseAfter
                ))
        )

    val capabilitiesChanged = defaultRoute == DefaultRouteContext.WIFI &&
        input.wifiEnabled && input.hasFineLocationPermission && (
            input.hasCapabilities != input.hasCapabilitiesAfter ||
                input.transportWifi != input.transportWifiAfter ||
                input.transportCellular != input.transportCellularAfter ||
                input.transportVpn != input.transportVpnAfter ||
                input.hasInternetCapability != input.hasInternetCapabilityAfter ||
                input.hasValidatedCapability != input.hasValidatedCapabilityAfter ||
                input.hasCaptivePortalCapability != input.hasCaptivePortalCapabilityAfter
            )

    val changedMidRead =
        input.wifiEnabled != input.wifiEnabledAfter ||
            input.hasFineLocationPermission != input.hasFineLocationPermissionAfter ||
            input.activeNetworkIdBefore != input.activeNetworkIdAfter ||
            capabilitiesChanged ||
            wifiEvidenceChanged

    if (changedMidRead) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.NETWORK_CHANGED_MID_READ,
            localAddress = LocalAddressStatus.NETWORK_CHANGED_MID_READ,
            internetValidation = InternetValidationStatus.NETWORK_CHANGED_MID_READ,
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (contradictoryTransports || (!input.wifiEnabled && defaultRoute == DefaultRouteContext.WIFI)) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
            internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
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
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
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
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    if (defaultRoute != DefaultRouteContext.WIFI) {
        val assoc = when (input.legacySupplicantPhaseBefore) {
            ConnectionSupplicantPhase.DISCONNECTED -> WifiAssociationStatus.DISCONNECTED
            ConnectionSupplicantPhase.TRANSITIONAL -> WifiAssociationStatus.NOT_COMPLETED
            ConnectionSupplicantPhase.UNKNOWN -> WifiAssociationStatus.REDACTED_OR_UNAVAILABLE
            ConnectionSupplicantPhase.COMPLETED ->
                if (legacyBssidBefore != null) WifiAssociationStatus.ASSOCIATED
                else WifiAssociationStatus.REDACTED_OR_UNAVAILABLE
        }
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = defaultRoute,
            wifiAssociation = assoc,
            localAddress = nonWifiLocalAddressStatus(defaultRoute),
            internetValidation = nonWifiValidationStatus(defaultRoute),
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    // defaultRoute == WIFI: detect stable mismatch between network-scoped and legacy WifiInfo.
    val bssidMismatch = transportBssidBefore != null &&
        legacyBssidBefore != null &&
        transportBssidBefore != legacyBssidBefore
    val phaseMismatch = checkTransportBefore &&
        input.hasLegacyWifiInfoBefore &&
        input.transportSupplicantPhaseBefore != ConnectionSupplicantPhase.UNKNOWN &&
        input.legacySupplicantPhaseBefore != ConnectionSupplicantPhase.UNKNOWN &&
        input.transportSupplicantPhaseBefore != input.legacySupplicantPhaseBefore
    if (bssidMismatch || phaseMismatch) {
        return ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.WIFI,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
            internetValidation = InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
            bindingStatus = NetworkBindingStatus.MISMATCHED_EVIDENCE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }

    val stableNetworkHandle = input.activeNetworkIdBefore != null &&
        input.activeNetworkIdBefore == input.activeNetworkIdAfter

    // Prefer network-scoped WifiInfo from NetworkCapabilities.getTransportInfo() (API 29+).
    if (checkTransportBefore) {
        return when (input.transportSupplicantPhaseBefore) {
            ConnectionSupplicantPhase.DISCONNECTED -> ConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                defaultRoute = DefaultRouteContext.WIFI,
                wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
                localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
                internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
                bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
                singleNetworkVerified = false,
                androidApiLevel = input.sdkInt
            )
            ConnectionSupplicantPhase.TRANSITIONAL -> ConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                defaultRoute = DefaultRouteContext.WIFI,
                wifiAssociation = WifiAssociationStatus.NOT_COMPLETED,
                localAddress = LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
                internetValidation = InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
                bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
                singleNetworkVerified = false,
                androidApiLevel = input.sdkInt
            )
            ConnectionSupplicantPhase.UNKNOWN -> ConnectionHealthSnapshot(
                checkedAtElapsedMs = checkedAtElapsedMs,
                checkedAtWallMs = checkedAtWallMs,
                defaultRoute = DefaultRouteContext.WIFI,
                wifiAssociation = WifiAssociationStatus.REDACTED_OR_UNAVAILABLE,
                localAddress = LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
                internetValidation = InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
                bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
                singleNetworkVerified = false,
                androidApiLevel = input.sdkInt
            )
            ConnectionSupplicantPhase.COMPLETED -> {
                if (transportBssidBefore == null) {
                    val legacyCompletedWithBssid =
                        input.legacySupplicantPhaseBefore == ConnectionSupplicantPhase.COMPLETED &&
                            legacyBssidBefore != null
                    val onlyBssidRedacted = stableNetworkHandle &&
                        isRedactedOrOmittedBssid(input.transportBssidBefore) &&
                        isRedactedOrOmittedBssid(input.transportBssidAfter)
                    if (onlyBssidRedacted) {
                        ConnectionHealthSnapshot(
                            checkedAtElapsedMs = checkedAtElapsedMs,
                            checkedAtWallMs = checkedAtWallMs,
                            defaultRoute = DefaultRouteContext.WIFI,
                            wifiAssociation = if (legacyCompletedWithBssid) {
                                WifiAssociationStatus.ASSOCIATED
                            } else {
                                WifiAssociationStatus.REDACTED_OR_UNAVAILABLE
                            },
                            localAddress = evaluateLocalAddress(input.hasLinkProperties, input.addressSummary),
                            internetValidation = evaluateInternetValidation(
                                hasInternet = input.hasInternetCapability,
                                hasValidated = input.hasValidatedCapability,
                                hasCaptivePortal = input.hasCaptivePortalCapability
                            ),
                            bindingStatus = NetworkBindingStatus.NETWORK_SCOPED_REDACTED,
                            singleNetworkVerified = false,
                            androidApiLevel = input.sdkInt
                        )
                    } else {
                        ConnectionHealthSnapshot(
                            checkedAtElapsedMs = checkedAtElapsedMs,
                            checkedAtWallMs = checkedAtWallMs,
                            defaultRoute = DefaultRouteContext.WIFI,
                            wifiAssociation = if (legacyCompletedWithBssid) {
                                WifiAssociationStatus.ASSOCIATED
                            } else {
                                WifiAssociationStatus.REDACTED_OR_UNAVAILABLE
                            },
                            localAddress = LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                            internetValidation = InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                            bindingStatus = NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED,
                            singleNetworkVerified = false,
                            androidApiLevel = input.sdkInt
                        )
                    }
                } else if (!stableNetworkHandle) {
                    ConnectionHealthSnapshot(
                        checkedAtElapsedMs = checkedAtElapsedMs,
                        checkedAtWallMs = checkedAtWallMs,
                        defaultRoute = DefaultRouteContext.WIFI,
                        wifiAssociation = WifiAssociationStatus.ASSOCIATED,
                        localAddress = LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                        internetValidation = InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                        bindingStatus = NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED,
                        singleNetworkVerified = false,
                        androidApiLevel = input.sdkInt
                    )
                } else {
                    ConnectionHealthSnapshot(
                        checkedAtElapsedMs = checkedAtElapsedMs,
                        checkedAtWallMs = checkedAtWallMs,
                        defaultRoute = DefaultRouteContext.WIFI,
                        wifiAssociation = WifiAssociationStatus.ASSOCIATED,
                        localAddress = evaluateLocalAddress(input.hasLinkProperties, input.addressSummary),
                        internetValidation = evaluateInternetValidation(
                            hasInternet = input.hasInternetCapability,
                            hasValidated = input.hasValidatedCapability,
                            hasCaptivePortal = input.hasCaptivePortalCapability
                        ),
                        bindingStatus = NetworkBindingStatus.VERIFIED_NETWORK_SCOPED,
                        singleNetworkVerified = true,
                        androidApiLevel = input.sdkInt
                    )
                }
            }
        }
    }

    // Legacy WifiManager fallback: cannot prove association refers to the same concurrent Wi-Fi Network.
    val fallbackBinding = if (!supportsTransportInfo) {
        NetworkBindingStatus.LEGACY_FALLBACK_UNAVAILABLE
    } else {
        NetworkBindingStatus.NETWORK_SCOPED_MISSING
    }
    return when (input.legacySupplicantPhaseBefore) {
        ConnectionSupplicantPhase.DISCONNECTED -> ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.WIFI,
            wifiAssociation = WifiAssociationStatus.CONTRADICTORY_EVIDENCE,
            localAddress = LocalAddressStatus.CONTRADICTORY_EVIDENCE,
            internetValidation = InternetValidationStatus.CONTRADICTORY_EVIDENCE,
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
        ConnectionSupplicantPhase.TRANSITIONAL -> ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.WIFI,
            wifiAssociation = WifiAssociationStatus.NOT_COMPLETED,
            localAddress = LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
            internetValidation = InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
            bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
        ConnectionSupplicantPhase.UNKNOWN -> ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.WIFI,
            wifiAssociation = WifiAssociationStatus.REDACTED_OR_UNAVAILABLE,
            localAddress = LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
            internetValidation = InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK,
            bindingStatus = fallbackBinding,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
        ConnectionSupplicantPhase.COMPLETED -> ConnectionHealthSnapshot(
            checkedAtElapsedMs = checkedAtElapsedMs,
            checkedAtWallMs = checkedAtWallMs,
            defaultRoute = DefaultRouteContext.WIFI,
            wifiAssociation = if (legacyBssidBefore != null) {
                WifiAssociationStatus.ASSOCIATED
            } else {
                WifiAssociationStatus.REDACTED_OR_UNAVAILABLE
            },
            localAddress = LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
            internetValidation = InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
            bindingStatus = fallbackBinding,
            singleNetworkVerified = false,
            androidApiLevel = input.sdkInt
        )
    }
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
    bindingStatus = NetworkBindingStatus.NOT_APPLICABLE,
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
    val defaultWifiScope = usesDefaultWifiScopeLabel(snapshot)
    val addressLabel = if (defaultWifiScope) labels.labelLocalAddressesDefaultWifi else labels.labelLocalAddresses
    val validationLabel = if (defaultWifiScope) labels.labelInternetValidationDefaultWifi else labels.labelInternetValidation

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
            appendLine("$addressLabel: ${labels.localAddressLabel(snapshot.localAddress)}")
            appendLine("$validationLabel: ${labels.validationLabel(snapshot.internetValidation)}")
            appendLine("${labels.labelSingleNetwork}: ${if (snapshot.singleNetworkVerified) labels.valueYes else labels.valueNo}")
            appendLine(labels.bindingExplanation(snapshot.bindingStatus))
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
    WifiAssociationStatus.NOT_COMPLETED -> "Not completed (connecting or dormant)"
    WifiAssociationStatus.DISCONNECTED -> "Disconnected"
    WifiAssociationStatus.WIFI_OFF -> "Wi-Fi is off"
    WifiAssociationStatus.PERMISSION_MISSING -> "Precise location permission missing"
    WifiAssociationStatus.REDACTED_OR_UNAVAILABLE -> "Unavailable or redacted"
    WifiAssociationStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (check again)"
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
    LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED -> "Not inspected (same Wi-Fi network not verified)"
    LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> "Not inspected (no single Wi-Fi network)"
    LocalAddressStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (check again)"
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
    InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED -> "Not inspected (same Wi-Fi network not verified)"
    InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> "Not inspected (no single Wi-Fi network)"
    InternetValidationStatus.NETWORK_CHANGED_MID_READ -> "Changed during read (check again)"
    InternetValidationStatus.CONTRADICTORY_EVIDENCE -> "Contradictory system state"
    InternetValidationStatus.UNSUPPORTED_API -> "Unavailable on this Android version"
    InternetValidationStatus.UNAVAILABLE -> "Unavailable"
}

private fun bindingExplanationEnglish(status: NetworkBindingStatus): String = when (status) {
    NetworkBindingStatus.VERIFIED_NETWORK_SCOPED ->
        "All three observations matched the same default Wi-Fi network via NetworkCapabilities transport info."
    NetworkBindingStatus.LEGACY_FALLBACK_UNAVAILABLE ->
        "This Android version lacks network-scoped WifiInfo in NetworkCapabilities, so legacy WifiManager cannot prove all three observations share one Wi-Fi network."
    NetworkBindingStatus.NETWORK_SCOPED_MISSING ->
        "NetworkCapabilities did not include Wi-Fi transport info, so legacy WifiManager cannot prove all three observations share one Wi-Fi network."
    NetworkBindingStatus.NETWORK_SCOPED_REDACTED ->
        "Android redacted the network-scoped BSSID on this synchronous query, so access point identity remains unconfirmed. Address and validation readings reflect the stable default Wi-Fi network only."
    NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED ->
        "Android did not provide a valid network handle or network-scoped BSSID, so all three observations could not be tied to one verified Wi-Fi network."
    NetworkBindingStatus.MISMATCHED_EVIDENCE ->
        "Network-scoped Wi-Fi info and WifiManager disagreed, so all three observations could not be tied to one verified Wi-Fi network."
    NetworkBindingStatus.NOT_APPLICABLE ->
        "Not bound to a single default Wi-Fi network, so cellular or VPN validation is not attributed to Wi-Fi."
}

private fun checklistEnglishLabel(item: RouterReviewItem): String = when (item) {
    RouterReviewItem.WPS_DISABLED -> "WPS disabled in router settings"
    RouterReviewItem.WPA2_OR_WPA3_ENFORCED -> "WPA2/WPA3 (AES/SAE) selected"
    RouterReviewItem.ADMIN_PASSWORD_CHANGED -> "Default router admin password changed"
    RouterReviewItem.FIRMWARE_UPDATED -> "Router firmware checked or updated"
    RouterReviewItem.GUEST_NETWORK_REVIEWED -> "Guest or IoT network isolation reviewed"
    RouterReviewItem.CHANNEL_WIDTH_REVIEWED -> "Channel and channel width reviewed"
}
