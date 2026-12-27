package com.wpsa.tester.wifi

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress

class ConnectionHealthTest {

    private fun baseInput(
        sdkInt: Int = 34,
        wifiEnabled: Boolean = true,
        hasFineLocationPermission: Boolean = true,
        hasWifiInfo: Boolean = true,
        supplicantDisconnected: Boolean = false,
        rawBssidBefore: String? = "AA:BB:CC:DD:EE:01",
        activeNetworkPresent: Boolean = true,
        activeNetworkIdBefore: String? = "net-100",
        hasCapabilities: Boolean = true,
        transportWifi: Boolean = true,
        transportCellular: Boolean = false,
        transportVpn: Boolean = false,
        hasInternetCapability: Boolean = true,
        hasValidatedCapability: Boolean = true,
        hasCaptivePortalCapability: Boolean = false,
        hasLinkProperties: Boolean = true,
        addressSummary: AddressSummary? = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = false, sawAnyAddress = true),
        wifiEnabledAfter: Boolean = wifiEnabled,
        hasFineLocationPermissionAfter: Boolean = hasFineLocationPermission,
        activeNetworkIdAfter: String? = activeNetworkIdBefore,
        rawBssidAfter: String? = rawBssidBefore
    ) = ConnectionEvidenceInput(
        sdkInt = sdkInt,
        wifiEnabled = wifiEnabled,
        hasFineLocationPermission = hasFineLocationPermission,
        hasWifiInfo = hasWifiInfo,
        supplicantDisconnected = supplicantDisconnected,
        rawBssidBefore = rawBssidBefore,
        activeNetworkPresent = activeNetworkPresent,
        activeNetworkIdBefore = activeNetworkIdBefore,
        hasCapabilities = hasCapabilities,
        transportWifi = transportWifi,
        transportCellular = transportCellular,
        transportVpn = transportVpn,
        hasInternetCapability = hasInternetCapability,
        hasValidatedCapability = hasValidatedCapability,
        hasCaptivePortalCapability = hasCaptivePortalCapability,
        hasLinkProperties = hasLinkProperties,
        addressSummary = addressSummary,
        wifiEnabledAfter = wifiEnabledAfter,
        hasFineLocationPermissionAfter = hasFineLocationPermissionAfter,
        activeNetworkIdAfter = activeNetworkIdAfter,
        rawBssidAfter = rawBssidAfter
    )

    private fun evaluate(input: ConnectionEvidenceInput) = evaluateConnectionHealth(
        input = input,
        checkedAtElapsedMs = 50_000L,
        checkedAtWallMs = 1_767_000_000_000L
    )

    @Test
    fun classifyInetAddressesDistinguishesIpv4Ipv6DualStackAndExcludesNonUsable() {
        val v4Only = classifyInetAddresses(listOf(InetAddress.getByName("192.168.1.42")))
        assertEquals(AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = false, sawAnyAddress = true), v4Only)

        val v6Only = classifyInetAddresses(
            listOf(
                InetAddress.getByName("2001:db8::42"),
                InetAddress.getByName("fe80::1")
            )
        )
        assertEquals(AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = true, sawAnyAddress = true), v6Only)

        val v6UlaOnly = classifyInetAddresses(listOf(InetAddress.getByName("fd00::1234")))
        assertEquals(AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = true, sawAnyAddress = true), v6UlaOnly)

        val dualStack = classifyInetAddresses(
            listOf(
                InetAddress.getByName("10.0.0.15"),
                InetAddress.getByName("2001:db8::15")
            )
        )
        assertEquals(AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = true, sawAnyAddress = true), dualStack)

        val nonUsableOnly = classifyInetAddresses(
            listOf(
                InetAddress.getByName("127.0.0.1"),
                InetAddress.getByName("::1"),
                InetAddress.getByName("169.254.1.2"),
                InetAddress.getByName("fe80::abcd"),
                InetAddress.getByName("0.0.0.0"),
                InetAddress.getByName("::"),
                InetAddress.getByName("224.0.0.1"),
                InetAddress.getByName("ff02::1")
            )
        )
        assertEquals(AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = false, sawAnyAddress = true), nonUsableOnly)

        val empty = classifyInetAddresses(emptyList())
        assertEquals(AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = false, sawAnyAddress = false), empty)
    }

    @Test
    fun evaluatesSingleVerifiedWifiNetworkForIpv4Ipv6DualStackLocalOnlyAndCaptivePortal() {
        val v4 = evaluate(baseInput())
        assertTrue(v4.singleNetworkVerified)
        assertEquals(DefaultRouteContext.WIFI, v4.defaultRoute)
        assertEquals(WifiAssociationStatus.ASSOCIATED, v4.wifiAssociation)
        assertEquals(LocalAddressStatus.IPV4_ONLY, v4.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, v4.internetValidation)

        val v6 = evaluate(
            baseInput(
                addressSummary = AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = true, sawAnyAddress = true)
            )
        )
        assertEquals(LocalAddressStatus.IPV6_ONLY, v6.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, v6.internetValidation)

        val dual = evaluate(
            baseInput(
                addressSummary = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = true, sawAnyAddress = true)
            )
        )
        assertEquals(LocalAddressStatus.IPV4_AND_IPV6, dual.localAddress)

        val localOnly = evaluate(
            baseInput(
                hasInternetCapability = false,
                hasValidatedCapability = false,
                hasCaptivePortalCapability = false
            )
        )
        assertTrue(localOnly.singleNetworkVerified)
        assertEquals(LocalAddressStatus.IPV4_ONLY, localOnly.localAddress)
        assertEquals(InternetValidationStatus.NO_INTERNET_CAPABILITY, localOnly.internetValidation)

        val unvalidated = evaluate(
            baseInput(
                hasInternetCapability = true,
                hasValidatedCapability = false,
                hasCaptivePortalCapability = false
            )
        )
        assertEquals(InternetValidationStatus.NOT_VALIDATED, unvalidated.internetValidation)

        val captive = evaluate(
            baseInput(
                hasInternetCapability = true,
                hasValidatedCapability = false,
                hasCaptivePortalCapability = true
            )
        )
        assertEquals(InternetValidationStatus.CAPTIVE_PORTAL, captive.internetValidation)
    }

    @Test
    fun handlesNonUsableNoAddressAndMissingLinkPropertiesIndependently() {
        val nonUsable = evaluate(
            baseInput(addressSummary = AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = false, sawAnyAddress = true))
        )
        assertTrue(nonUsable.singleNetworkVerified)
        assertEquals(LocalAddressStatus.ONLY_NON_USABLE, nonUsable.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, nonUsable.internetValidation)

        val none = evaluate(
            baseInput(addressSummary = AddressSummary(hasUsableIpv4 = false, hasUsableIpv6 = false, sawAnyAddress = false))
        )
        assertEquals(LocalAddressStatus.NONE, none.localAddress)

        val missingLink = evaluate(baseInput(hasLinkProperties = false, addressSummary = null))
        assertTrue(missingLink.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.ASSOCIATED, missingLink.wifiAssociation)
        assertEquals(LocalAddressStatus.UNAVAILABLE, missingLink.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, missingLink.internetValidation)
    }

    @Test
    fun doesNotAttributeCellularVpnOrOtherDefaultValidationToWifi() {
        val cellular = evaluate(
            baseInput(
                transportWifi = false,
                transportCellular = true,
                transportVpn = false,
                hasInternetCapability = true,
                hasValidatedCapability = true
            )
        )
        assertFalse(cellular.singleNetworkVerified)
        assertEquals(DefaultRouteContext.CELLULAR, cellular.defaultRoute)
        assertEquals(WifiAssociationStatus.ASSOCIATED, cellular.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT, cellular.localAddress)
        assertEquals(InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT, cellular.internetValidation)

        val vpnOverWifi = evaluate(
            baseInput(
                transportWifi = true,
                transportCellular = false,
                transportVpn = true,
                hasInternetCapability = true,
                hasValidatedCapability = true
            )
        )
        assertFalse(vpnOverWifi.singleNetworkVerified)
        assertEquals(DefaultRouteContext.VPN, vpnOverWifi.defaultRoute)
        assertEquals(WifiAssociationStatus.ASSOCIATED, vpnOverWifi.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_VPN_DEFAULT, vpnOverWifi.localAddress)
        assertEquals(InternetValidationStatus.NOT_ATTRIBUTED_VPN_DEFAULT, vpnOverWifi.internetValidation)

        val other = evaluate(
            baseInput(
                transportWifi = false,
                transportCellular = false,
                transportVpn = false,
                hasInternetCapability = true,
                hasValidatedCapability = true
            )
        )
        assertFalse(other.singleNetworkVerified)
        assertEquals(DefaultRouteContext.OTHER, other.defaultRoute)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT, other.localAddress)
        assertEquals(InternetValidationStatus.NOT_ATTRIBUTED_OTHER_DEFAULT, other.internetValidation)
    }

    @Test
    fun handlesWifiOffDisconnectedNoDefaultRedactedAndMissingCapabilities() {
        val wifiOff = evaluate(
            baseInput(wifiEnabled = false, activeNetworkPresent = false, hasCapabilities = false)
        )
        assertFalse(wifiOff.singleNetworkVerified)
        assertEquals(DefaultRouteContext.NONE, wifiOff.defaultRoute)
        assertEquals(WifiAssociationStatus.WIFI_OFF, wifiOff.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, wifiOff.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT, wifiOff.internetValidation)

        val wifiOffOnCellular = evaluate(
            baseInput(wifiEnabled = false, transportWifi = false, transportCellular = true)
        )
        assertEquals(WifiAssociationStatus.WIFI_OFF, wifiOffOnCellular.wifiAssociation)
        assertEquals(InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT, wifiOffOnCellular.internetValidation)

        val disconnected = evaluate(
            baseInput(supplicantDisconnected = true, activeNetworkPresent = false, hasCapabilities = false)
        )
        assertEquals(WifiAssociationStatus.DISCONNECTED, disconnected.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, disconnected.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT, disconnected.internetValidation)

        val redacted = evaluate(
            baseInput(rawBssidBefore = "02:00:00:00:00:00", rawBssidAfter = "02:00:00:00:00:00")
        )
        assertFalse(redacted.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.REDACTED_OR_UNAVAILABLE, redacted.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, redacted.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, redacted.internetValidation)

        val nullWifiInfo = evaluate(baseInput(hasWifiInfo = false, rawBssidBefore = null, rawBssidAfter = null))
        assertEquals(WifiAssociationStatus.REDACTED_OR_UNAVAILABLE, nullWifiInfo.wifiAssociation)

        val missingCaps = evaluate(baseInput(hasCapabilities = false))
        assertFalse(missingCaps.singleNetworkVerified)
        assertEquals(DefaultRouteContext.UNAVAILABLE, missingCaps.defaultRoute)
        assertEquals(WifiAssociationStatus.ASSOCIATED, missingCaps.wifiAssociation)
        assertEquals(LocalAddressStatus.UNAVAILABLE, missingCaps.localAddress)
        assertEquals(InternetValidationStatus.UNAVAILABLE, missingCaps.internetValidation)
    }

    @Test
    fun detectsMidReadNetworkBssidWifiAndPermissionChanges() {
        val networkChanged = evaluate(baseInput(activeNetworkIdAfter = "net-200"))
        assertFalse(networkChanged.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, networkChanged.wifiAssociation)
        assertEquals(LocalAddressStatus.NETWORK_CHANGED_MID_READ, networkChanged.localAddress)
        assertEquals(InternetValidationStatus.NETWORK_CHANGED_MID_READ, networkChanged.internetValidation)

        val disconnectedMidRead = evaluate(baseInput(activeNetworkIdAfter = null))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, disconnectedMidRead.wifiAssociation)

        val bssidChanged = evaluate(baseInput(rawBssidAfter = "AA:BB:CC:DD:EE:02"))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, bssidChanged.wifiAssociation)

        val bssidCaseOnlyEqual = evaluate(baseInput(rawBssidAfter = "aa:bb:cc:dd:ee:01"))
        assertTrue(bssidCaseOnlyEqual.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.ASSOCIATED, bssidCaseOnlyEqual.wifiAssociation)

        val wifiTurnedOffMidRead = evaluate(baseInput(wifiEnabledAfter = false))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, wifiTurnedOffMidRead.wifiAssociation)

        val permissionLostMidRead = evaluate(baseInput(hasFineLocationPermissionAfter = false))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, permissionLostMidRead.wifiAssociation)
    }

    @Test
    fun detectsContradictoryEvidenceAndPermissionAndApiLimits() {
        val wifiOffButWifiDefault = evaluate(baseInput(wifiEnabled = false, transportWifi = true))
        assertFalse(wifiOffButWifiDefault.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.wifiAssociation)
        assertEquals(LocalAddressStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.localAddress)
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.internetValidation)

        val disconnectedButWifiDefault = evaluate(baseInput(supplicantDisconnected = true, transportWifi = true))
        assertEquals(WifiAssociationStatus.CONTRADICTORY_EVIDENCE, disconnectedButWifiDefault.wifiAssociation)

        val dualTransport = evaluate(baseInput(transportWifi = true, transportCellular = true, transportVpn = false))
        assertEquals(DefaultRouteContext.UNAVAILABLE, dualTransport.defaultRoute)
        assertEquals(WifiAssociationStatus.CONTRADICTORY_EVIDENCE, dualTransport.wifiAssociation)

        val captiveAndValidated = evaluate(
            baseInput(hasInternetCapability = true, hasValidatedCapability = true, hasCaptivePortalCapability = true)
        )
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, captiveAndValidated.internetValidation)

        val validatedWithoutInternet = evaluate(
            baseInput(hasInternetCapability = false, hasValidatedCapability = true, hasCaptivePortalCapability = false)
        )
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, validatedWithoutInternet.internetValidation)

        val captiveWithoutInternet = evaluate(
            baseInput(hasInternetCapability = false, hasValidatedCapability = false, hasCaptivePortalCapability = true)
        )
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, captiveWithoutInternet.internetValidation)

        val missingPermission = evaluate(baseInput(hasFineLocationPermission = false))
        assertFalse(missingPermission.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.PERMISSION_MISSING, missingPermission.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_PERMISSION_MISSING, missingPermission.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_PERMISSION_MISSING, missingPermission.internetValidation)

        val unsupportedApi = evaluate(baseInput(sdkInt = 22))
        assertFalse(unsupportedApi.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.UNSUPPORTED_API, unsupportedApi.wifiAssociation)
        assertEquals(LocalAddressStatus.UNSUPPORTED_API, unsupportedApi.localAddress)
        assertEquals(InternetValidationStatus.UNSUPPORTED_API, unsupportedApi.internetValidation)

        val securityExceptionFallback = unavailableConnectionHealthSnapshot(10L, 20L, permissionDenied = true, sdkInt = 34)
        assertEquals(WifiAssociationStatus.PERMISSION_MISSING, securityExceptionFallback.wifiAssociation)
        val runtimeExceptionFallback = unavailableConnectionHealthSnapshot(10L, 20L, permissionDenied = false, sdkInt = 34)
        assertEquals(WifiAssociationStatus.UNAVAILABLE, runtimeExceptionFallback.wifiAssociation)
    }

    @Test
    fun reviewPreviewSeparatesObservationsFromConfirmationsAndHasNoStringAllowlistFields() {
        // Structural privacy guarantee: no arbitrary String fields exist on the preview input or snapshot.
        val inputStringFields = ConnectionHealthReviewInput::class.java.declaredFields.filter {
            it.type == String::class.java
        }
        val snapshotStringFields = ConnectionHealthSnapshot::class.java.declaredFields.filter {
            it.type == String::class.java
        }
        assertTrue(inputStringFields.isEmpty())
        assertTrue(snapshotStringFields.isEmpty())

        val snapshot = evaluate(
            baseInput(
                rawBssidBefore = "DE:AD:BE:EF:12:34",
                rawBssidAfter = "DE:AD:BE:EF:12:34",
                activeNetworkIdBefore = "secret-handle-999",
                activeNetworkIdAfter = "secret-handle-999"
            )
        )
        val formatted = formatConnectionHealthReview(
            input = ConnectionHealthReviewInput(
                snapshot = snapshot,
                confirmedItems = setOf(RouterReviewItem.WPS_DISABLED, RouterReviewItem.ADMIN_PASSWORD_CHANGED),
                androidApiLevel = 34
            ),
            timeFormatter = { "12:34:56" }
        )

        assertTrue(formatted.contains("## Android observations (on-demand)"))
        assertTrue(formatted.contains("## User-confirmed router changes (manual — not verified by Android)"))
        assertTrue(formatted.contains("Checked at: 12:34:56"))
        assertTrue(formatted.contains("Default route: Wi-Fi"))
        assertTrue(formatted.contains("Wi-Fi association: Associated"))
        assertTrue(formatted.contains("Local addresses: IPv4 only"))
        assertTrue(formatted.contains("Internet validation: Validated by Android"))
        assertTrue(formatted.contains("Single Wi-Fi network verified: Yes"))
        assertTrue(formatted.contains("- WPS disabled in router settings: Confirmed"))
        assertTrue(formatted.contains("- Default router admin password changed: Confirmed"))
        assertTrue(formatted.contains("- WPA2/WPA3 (AES/SAE) selected: Not confirmed"))

        // No raw identifier or address leakage.
        assertFalse(formatted.contains("DE:AD:BE:EF:12:34", ignoreCase = true))
        assertFalse(formatted.contains("secret-handle-999"))
        assertFalse(formatted.contains("192.168."))
        assertFalse(formatted.contains("2001:db8"))

        val uncheckedPreview = formatConnectionHealthReview(
            input = ConnectionHealthReviewInput(
                snapshot = null,
                confirmedItems = emptySet(),
                androidApiLevel = 34
            ),
            timeFormatter = { "12:34:56" }
        )
        assertTrue(uncheckedPreview.contains("Checked at: Not checked"))
        assertTrue(uncheckedPreview.contains("Single Wi-Fi network verified: No"))
        assertFalse(uncheckedPreview.contains(": Confirmed"))
    }
}
