package com.wpsa.tester.wifi

import android.net.wifi.SupplicantState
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
        activeNetworkPresent: Boolean = true,
        activeNetworkIdBefore: String? = "net-100",
        hasCapabilities: Boolean = true,
        transportWifi: Boolean = true,
        transportCellular: Boolean = false,
        transportVpn: Boolean = false,
        hasInternetCapability: Boolean = true,
        hasValidatedCapability: Boolean = true,
        hasCaptivePortalCapability: Boolean = false,
        hasTransportWifiInfoBefore: Boolean = true,
        transportSupplicantPhaseBefore: ConnectionSupplicantPhase = ConnectionSupplicantPhase.COMPLETED,
        transportBssidBefore: String? = "AA:BB:CC:DD:EE:01",
        hasLegacyWifiInfoBefore: Boolean = true,
        legacySupplicantPhaseBefore: ConnectionSupplicantPhase = ConnectionSupplicantPhase.COMPLETED,
        legacyBssidBefore: String? = "AA:BB:CC:DD:EE:01",
        hasLinkProperties: Boolean = true,
        addressSummary: AddressSummary? = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = false, sawAnyAddress = true),
        wifiEnabledAfter: Boolean = wifiEnabled,
        hasFineLocationPermissionAfter: Boolean = hasFineLocationPermission,
        activeNetworkIdAfter: String? = activeNetworkIdBefore,
        hasCapabilitiesAfter: Boolean = hasCapabilities,
        transportWifiAfter: Boolean = transportWifi,
        transportCellularAfter: Boolean = transportCellular,
        transportVpnAfter: Boolean = transportVpn,
        hasInternetCapabilityAfter: Boolean = hasInternetCapability,
        hasValidatedCapabilityAfter: Boolean = hasValidatedCapability,
        hasCaptivePortalCapabilityAfter: Boolean = hasCaptivePortalCapability,
        hasTransportWifiInfoAfter: Boolean = hasTransportWifiInfoBefore,
        transportSupplicantPhaseAfter: ConnectionSupplicantPhase = transportSupplicantPhaseBefore,
        transportBssidAfter: String? = transportBssidBefore,
        hasLegacyWifiInfoAfter: Boolean = hasLegacyWifiInfoBefore,
        legacySupplicantPhaseAfter: ConnectionSupplicantPhase = legacySupplicantPhaseBefore,
        legacyBssidAfter: String? = legacyBssidBefore
    ) = ConnectionEvidenceInput(
        sdkInt = sdkInt,
        wifiEnabled = wifiEnabled,
        hasFineLocationPermission = hasFineLocationPermission,
        activeNetworkPresent = activeNetworkPresent,
        activeNetworkIdBefore = activeNetworkIdBefore,
        hasCapabilities = hasCapabilities,
        transportWifi = transportWifi,
        transportCellular = transportCellular,
        transportVpn = transportVpn,
        hasInternetCapability = hasInternetCapability,
        hasValidatedCapability = hasValidatedCapability,
        hasCaptivePortalCapability = hasCaptivePortalCapability,
        hasTransportWifiInfoBefore = hasTransportWifiInfoBefore,
        transportSupplicantPhaseBefore = transportSupplicantPhaseBefore,
        transportBssidBefore = transportBssidBefore,
        hasLegacyWifiInfoBefore = hasLegacyWifiInfoBefore,
        legacySupplicantPhaseBefore = legacySupplicantPhaseBefore,
        legacyBssidBefore = legacyBssidBefore,
        hasLinkProperties = hasLinkProperties,
        addressSummary = addressSummary,
        wifiEnabledAfter = wifiEnabledAfter,
        hasFineLocationPermissionAfter = hasFineLocationPermissionAfter,
        activeNetworkIdAfter = activeNetworkIdAfter,
        hasCapabilitiesAfter = hasCapabilitiesAfter,
        transportWifiAfter = transportWifiAfter,
        transportCellularAfter = transportCellularAfter,
        transportVpnAfter = transportVpnAfter,
        hasInternetCapabilityAfter = hasInternetCapabilityAfter,
        hasValidatedCapabilityAfter = hasValidatedCapabilityAfter,
        hasCaptivePortalCapabilityAfter = hasCaptivePortalCapabilityAfter,
        hasTransportWifiInfoAfter = hasTransportWifiInfoAfter,
        transportSupplicantPhaseAfter = transportSupplicantPhaseAfter,
        transportBssidAfter = transportBssidAfter,
        hasLegacyWifiInfoAfter = hasLegacyWifiInfoAfter,
        legacySupplicantPhaseAfter = legacySupplicantPhaseAfter,
        legacyBssidAfter = legacyBssidAfter
    )

    private fun evaluate(input: ConnectionEvidenceInput) = evaluateConnectionHealth(
        input = input,
        checkedAtElapsedMs = 50_000L,
        checkedAtWallMs = 1_767_000_000_000L
    )

    @Test
    fun mapSupplicantPhaseRequiresPositiveCompletedState() {
        assertEquals(ConnectionSupplicantPhase.COMPLETED, mapSupplicantPhase(SupplicantState.COMPLETED))
        assertEquals(ConnectionSupplicantPhase.DISCONNECTED, mapSupplicantPhase(SupplicantState.DISCONNECTED))
        listOf(
            SupplicantState.SCANNING,
            SupplicantState.ASSOCIATING,
            SupplicantState.ASSOCIATED,
            SupplicantState.AUTHENTICATING,
            SupplicantState.FOUR_WAY_HANDSHAKE,
            SupplicantState.GROUP_HANDSHAKE,
            SupplicantState.DORMANT,
            SupplicantState.INACTIVE,
            SupplicantState.INTERFACE_DISABLED
        ).forEach { state ->
            assertEquals("Expected TRANSITIONAL for $state", ConnectionSupplicantPhase.TRANSITIONAL, mapSupplicantPhase(state))
        }
        assertEquals(ConnectionSupplicantPhase.UNKNOWN, mapSupplicantPhase(SupplicantState.UNINITIALIZED))
        assertEquals(ConnectionSupplicantPhase.UNKNOWN, mapSupplicantPhase(SupplicantState.INVALID))
        assertEquals(ConnectionSupplicantPhase.UNKNOWN, mapSupplicantPhase(null))
    }

    @Test
    fun transitionalAndMissingSupplicantStatesNeverYieldVerifiedAssociation() {
        listOf(
            SupplicantState.SCANNING,
            SupplicantState.ASSOCIATING,
            SupplicantState.DORMANT
        ).forEach { state ->
            val phase = mapSupplicantPhase(state)
            val snap = evaluate(
                baseInput(
                    transportSupplicantPhaseBefore = phase,
                    transportSupplicantPhaseAfter = phase,
                    legacySupplicantPhaseBefore = phase,
                    legacySupplicantPhaseAfter = phase
                )
            )
            assertFalse("Expected unverified for $state", snap.singleNetworkVerified)
            assertEquals(WifiAssociationStatus.NOT_COMPLETED, snap.wifiAssociation)
            assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, snap.localAddress)
            assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, snap.internetValidation)
        }

        val missingState = evaluate(
            baseInput(
                transportSupplicantPhaseBefore = ConnectionSupplicantPhase.UNKNOWN,
                transportSupplicantPhaseAfter = ConnectionSupplicantPhase.UNKNOWN,
                legacySupplicantPhaseBefore = ConnectionSupplicantPhase.UNKNOWN,
                legacySupplicantPhaseAfter = ConnectionSupplicantPhase.UNKNOWN
            )
        )
        assertFalse(missingState.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.REDACTED_OR_UNAVAILABLE, missingState.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, missingState.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, missingState.internetValidation)
    }

    @Test
    fun completedToDisconnectedWithUnchangedBssidAndHandleIsRejected() {
        val transportDrop = evaluate(
            baseInput(
                transportSupplicantPhaseBefore = ConnectionSupplicantPhase.COMPLETED,
                transportSupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED,
                transportBssidBefore = "AA:BB:CC:DD:EE:01",
                transportBssidAfter = "AA:BB:CC:DD:EE:01",
                activeNetworkIdBefore = "net-100",
                activeNetworkIdAfter = "net-100"
            )
        )
        assertFalse(transportDrop.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, transportDrop.wifiAssociation)
        assertEquals(LocalAddressStatus.NETWORK_CHANGED_MID_READ, transportDrop.localAddress)
        assertEquals(InternetValidationStatus.NETWORK_CHANGED_MID_READ, transportDrop.internetValidation)

        val legacyDrop = evaluate(
            baseInput(
                hasTransportWifiInfoBefore = false,
                hasTransportWifiInfoAfter = false,
                legacySupplicantPhaseBefore = ConnectionSupplicantPhase.COMPLETED,
                legacySupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED,
                legacyBssidBefore = "AA:BB:CC:DD:EE:01",
                legacyBssidAfter = "AA:BB:CC:DD:EE:01",
                activeNetworkIdBefore = "net-100",
                activeNetworkIdAfter = "net-100"
            )
        )
        assertFalse(legacyDrop.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, legacyDrop.wifiAssociation)
        assertEquals(LocalAddressStatus.NETWORK_CHANGED_MID_READ, legacyDrop.localAddress)
        assertEquals(InternetValidationStatus.NETWORK_CHANGED_MID_READ, legacyDrop.internetValidation)
    }

    @Test
    fun redactedDefaultWifiPreservesDualStackMissingLinksAndCaptivePortalWhileRejectingRouteChanges() {
        val dualStack = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = true, sawAnyAddress = true)

        // Typical Android 12-14 synchronous query: transport BSSID redacted, stable pure Wi-Fi handle & dual-stack.
        val redactedDualStack = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                addressSummary = dualStack
            )
        )
        assertFalse(redactedDualStack.singleNetworkVerified)
        assertTrue(usesDefaultWifiScopeLabel(redactedDualStack))
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_REDACTED, redactedDualStack.bindingStatus)
        assertEquals(DefaultRouteContext.WIFI, redactedDualStack.defaultRoute)
        assertEquals(WifiAssociationStatus.ASSOCIATED, redactedDualStack.wifiAssociation)
        assertEquals(LocalAddressStatus.IPV4_AND_IPV6, redactedDualStack.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, redactedDualStack.internetValidation)

        // Missing/omitted transport BSSID with stable handle behaves the same way.
        val omittedBssid = evaluate(
            baseInput(
                transportBssidBefore = null,
                transportBssidAfter = null,
                addressSummary = dualStack
            )
        )
        assertFalse(omittedBssid.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_REDACTED, omittedBssid.bindingStatus)
        assertEquals(LocalAddressStatus.IPV4_AND_IPV6, omittedBssid.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, omittedBssid.internetValidation)

        // Missing link properties keeps validation independent and reports addresses UNAVAILABLE.
        val missingLinks = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                hasLinkProperties = false,
                addressSummary = null
            )
        )
        assertFalse(missingLinks.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_REDACTED, missingLinks.bindingStatus)
        assertEquals(LocalAddressStatus.UNAVAILABLE, missingLinks.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, missingLinks.internetValidation)

        // Captive portal on redacted default Wi-Fi is surfaced honestly.
        val captivePortal = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                addressSummary = dualStack,
                hasInternetCapability = true,
                hasValidatedCapability = false,
                hasCaptivePortalCapability = true
            )
        )
        assertFalse(captivePortal.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_REDACTED, captivePortal.bindingStatus)
        assertEquals(LocalAddressStatus.IPV4_AND_IPV6, captivePortal.localAddress)
        assertEquals(InternetValidationStatus.CAPTIVE_PORTAL, captivePortal.internetValidation)

        // Contradictory flags remain CONTRADICTORY_EVIDENCE even under redaction.
        val contradictoryFlags = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                addressSummary = dualStack,
                hasInternetCapability = true,
                hasValidatedCapability = true,
                hasCaptivePortalCapability = true
            )
        )
        assertFalse(contradictoryFlags.singleNetworkVerified)
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, contradictoryFlags.internetValidation)

        // Route change mid-read (handle swap, cellular switch, VPN attached, caps dropped, validation flipped).
        listOf(
            baseInput(transportBssidBefore = "02:00:00:00:00:00", activeNetworkIdAfter = "net-200"),
            baseInput(transportBssidBefore = "02:00:00:00:00:00", transportWifiAfter = false, transportCellularAfter = true),
            baseInput(transportBssidBefore = "02:00:00:00:00:00", transportVpnAfter = true),
            baseInput(transportBssidBefore = "02:00:00:00:00:00", hasCapabilitiesAfter = false),
            baseInput(transportBssidBefore = "02:00:00:00:00:00", hasValidatedCapabilityAfter = false)
        ).forEach { changed ->
            val snap = evaluate(changed)
            assertFalse(snap.singleNetworkVerified)
            assertFalse(usesDefaultWifiScopeLabel(snap))
            assertEquals(NetworkBindingStatus.NOT_APPLICABLE, snap.bindingStatus)
            assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, snap.wifiAssociation)
            assertEquals(LocalAddressStatus.NETWORK_CHANGED_MID_READ, snap.localAddress)
            assertEquals(InternetValidationStatus.NETWORK_CHANGED_MID_READ, snap.internetValidation)
        }

        // Missing network handle or malformed non-redacted BSSID stays uninspected.
        val missingHandle = evaluate(
            baseInput(
                activeNetworkIdBefore = null,
                activeNetworkIdAfter = null,
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00"
            )
        )
        assertFalse(missingHandle.singleNetworkVerified)
        assertFalse(usesDefaultWifiScopeLabel(missingHandle))
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED, missingHandle.bindingStatus)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, missingHandle.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED, missingHandle.internetValidation)

        val malformedBssid = evaluate(
            baseInput(
                transportBssidBefore = "not-a-mac",
                transportBssidAfter = "not-a-mac"
            )
        )
        assertFalse(malformedBssid.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED, malformedBssid.bindingStatus)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, malformedBssid.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED, malformedBssid.internetValidation)
    }

    @Test
    fun handlesNetworkScopedBindingMismatchMissingLegacyFallbackAndVerifiedMatch() {
        val mismatchedBssid = evaluate(
            baseInput(
                transportBssidBefore = "AA:BB:CC:DD:EE:01",
                transportBssidAfter = "AA:BB:CC:DD:EE:01",
                legacyBssidBefore = "AA:BB:CC:DD:EE:02",
                legacyBssidAfter = "AA:BB:CC:DD:EE:02"
            )
        )
        assertFalse(mismatchedBssid.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.MISMATCHED_EVIDENCE, mismatchedBssid.bindingStatus)
        assertEquals(WifiAssociationStatus.CONTRADICTORY_EVIDENCE, mismatchedBssid.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, mismatchedBssid.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED, mismatchedBssid.internetValidation)

        val mismatchedPhase = evaluate(
            baseInput(
                transportSupplicantPhaseBefore = ConnectionSupplicantPhase.COMPLETED,
                transportSupplicantPhaseAfter = ConnectionSupplicantPhase.COMPLETED,
                legacySupplicantPhaseBefore = ConnectionSupplicantPhase.DISCONNECTED,
                legacySupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED
            )
        )
        assertFalse(mismatchedPhase.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.MISMATCHED_EVIDENCE, mismatchedPhase.bindingStatus)

        val missingTransportInfo = evaluate(
            baseInput(hasTransportWifiInfoBefore = false, hasTransportWifiInfoAfter = false)
        )
        assertFalse(missingTransportInfo.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_MISSING, missingTransportInfo.bindingStatus)
        assertEquals(WifiAssociationStatus.ASSOCIATED, missingTransportInfo.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, missingTransportInfo.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED, missingTransportInfo.internetValidation)

        val legacyApi28 = evaluate(
            baseInput(
                sdkInt = 28,
                hasTransportWifiInfoBefore = false,
                hasTransportWifiInfoAfter = false
            )
        )
        assertFalse(legacyApi28.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.LEGACY_FALLBACK_UNAVAILABLE, legacyApi28.bindingStatus)
        assertEquals(WifiAssociationStatus.ASSOCIATED, legacyApi28.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, legacyApi28.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED, legacyApi28.internetValidation)

        val missingHandleVerifiedBssid = evaluate(
            baseInput(
                activeNetworkIdBefore = null,
                activeNetworkIdAfter = null
            )
        )
        assertFalse(missingHandleVerifiedBssid.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED, missingHandleVerifiedBssid.bindingStatus)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED, missingHandleVerifiedBssid.localAddress)

        val verifiedTransportOnly = evaluate(
            baseInput(
                hasLegacyWifiInfoBefore = false,
                hasLegacyWifiInfoAfter = false,
                legacyBssidBefore = null,
                legacyBssidAfter = null
            )
        )
        assertTrue(verifiedTransportOnly.singleNetworkVerified)
        assertFalse(usesDefaultWifiScopeLabel(verifiedTransportOnly))
        assertEquals(NetworkBindingStatus.VERIFIED_NETWORK_SCOPED, verifiedTransportOnly.bindingStatus)
        assertEquals(WifiAssociationStatus.ASSOCIATED, verifiedTransportOnly.wifiAssociation)
        assertEquals(LocalAddressStatus.IPV4_ONLY, verifiedTransportOnly.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, verifiedTransportOnly.internetValidation)
    }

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
            baseInput(
                activeNetworkPresent = false,
                hasCapabilities = false,
                hasTransportWifiInfoBefore = false,
                hasTransportWifiInfoAfter = false,
                legacySupplicantPhaseBefore = ConnectionSupplicantPhase.DISCONNECTED,
                legacySupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED
            )
        )
        assertEquals(WifiAssociationStatus.DISCONNECTED, disconnected.wifiAssociation)
        assertEquals(LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK, disconnected.localAddress)
        assertEquals(InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT, disconnected.internetValidation)

        val redactedBoth = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                legacyBssidBefore = "02:00:00:00:00:00",
                legacyBssidAfter = "02:00:00:00:00:00",
                addressSummary = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = true, sawAnyAddress = true)
            )
        )
        assertFalse(redactedBoth.singleNetworkVerified)
        assertEquals(NetworkBindingStatus.NETWORK_SCOPED_REDACTED, redactedBoth.bindingStatus)
        assertEquals(WifiAssociationStatus.REDACTED_OR_UNAVAILABLE, redactedBoth.wifiAssociation)
        assertEquals(LocalAddressStatus.IPV4_AND_IPV6, redactedBoth.localAddress)
        assertEquals(InternetValidationStatus.VALIDATED, redactedBoth.internetValidation)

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

        val bssidChanged = evaluate(
            baseInput(
                transportBssidAfter = "AA:BB:CC:DD:EE:02",
                legacyBssidAfter = "AA:BB:CC:DD:EE:02"
            )
        )
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, bssidChanged.wifiAssociation)

        val bssidCaseOnlyEqual = evaluate(
            baseInput(
                transportBssidAfter = "aa:bb:cc:dd:ee:01",
                legacyBssidAfter = "aa:bb:cc:dd:ee:01"
            )
        )
        assertTrue(bssidCaseOnlyEqual.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.ASSOCIATED, bssidCaseOnlyEqual.wifiAssociation)

        val wifiTurnedOffMidRead = evaluate(baseInput(wifiEnabledAfter = false))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, wifiTurnedOffMidRead.wifiAssociation)

        val permissionLostMidRead = evaluate(baseInput(hasFineLocationPermissionAfter = false))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, permissionLostMidRead.wifiAssociation)

        val transportInfoDisappeared = evaluate(baseInput(hasTransportWifiInfoAfter = false))
        assertEquals(WifiAssociationStatus.NETWORK_CHANGED_MID_READ, transportInfoDisappeared.wifiAssociation)
    }

    @Test
    fun detectsContradictoryEvidenceAndPermissionAndApiLimits() {
        val wifiOffButWifiDefault = evaluate(baseInput(wifiEnabled = false, transportWifi = true))
        assertFalse(wifiOffButWifiDefault.singleNetworkVerified)
        assertEquals(WifiAssociationStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.wifiAssociation)
        assertEquals(LocalAddressStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.localAddress)
        assertEquals(InternetValidationStatus.CONTRADICTORY_EVIDENCE, wifiOffButWifiDefault.internetValidation)

        val disconnectedButWifiDefault = evaluate(
            baseInput(
                transportSupplicantPhaseBefore = ConnectionSupplicantPhase.DISCONNECTED,
                transportSupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED,
                legacySupplicantPhaseBefore = ConnectionSupplicantPhase.DISCONNECTED,
                legacySupplicantPhaseAfter = ConnectionSupplicantPhase.DISCONNECTED,
                transportWifi = true
            )
        )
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
    fun reviewPreviewMatchesPanelDefaultWifiLabelsAndHasNoStringAllowlistFields() {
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
                transportBssidBefore = "DE:AD:BE:EF:12:34",
                transportBssidAfter = "DE:AD:BE:EF:12:34",
                legacyBssidBefore = "DE:AD:BE:EF:12:34",
                legacyBssidAfter = "DE:AD:BE:EF:12:34",
                activeNetworkIdBefore = "secret-handle-999",
                activeNetworkIdAfter = "secret-handle-999"
            )
        )
        val defaultLabels = ConnectionHealthPreviewLabels()
        val formatted = formatConnectionHealthReview(
            input = ConnectionHealthReviewInput(
                snapshot = snapshot,
                confirmedItems = setOf(RouterReviewItem.WPS_DISABLED, RouterReviewItem.ADMIN_PASSWORD_CHANGED),
                androidApiLevel = 34
            ),
            labels = defaultLabels,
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
        assertTrue(formatted.contains(defaultLabels.bindingExplanation(NetworkBindingStatus.VERIFIED_NETWORK_SCOPED)))
        assertTrue(formatted.contains("- WPS disabled in router settings: Confirmed"))
        assertTrue(formatted.contains("- Default router admin password changed: Confirmed"))
        assertTrue(formatted.contains("- WPA2/WPA3 (AES/SAE) selected: Not confirmed"))
        assertFalse(formatted.contains("DE:AD:BE:EF:12:34", ignoreCase = true))
        assertFalse(formatted.contains("secret-handle-999"))
        assertFalse(formatted.contains("192.168."))
        assertFalse(formatted.contains("2001:db8"))

        val redactedDual = evaluate(
            baseInput(
                transportBssidBefore = "02:00:00:00:00:00",
                transportBssidAfter = "02:00:00:00:00:00",
                legacyBssidBefore = "DE:AD:BE:EF:12:34",
                legacyBssidAfter = "DE:AD:BE:EF:12:34",
                activeNetworkIdBefore = "secret-handle-999",
                activeNetworkIdAfter = "secret-handle-999",
                addressSummary = AddressSummary(hasUsableIpv4 = true, hasUsableIpv6 = true, sawAnyAddress = true)
            )
        )
        val redactedPreview = formatConnectionHealthReview(
            input = ConnectionHealthReviewInput(
                snapshot = redactedDual,
                confirmedItems = emptySet(),
                androidApiLevel = 34
            ),
            labels = defaultLabels,
            timeFormatter = { "12:34:56" }
        )
        assertTrue(redactedPreview.contains("Local addresses (default Wi-Fi): IPv4 and IPv6"))
        assertTrue(redactedPreview.contains("Internet validation (default Wi-Fi): Validated by Android"))
        assertTrue(redactedPreview.contains("Single Wi-Fi network verified: No"))
        assertTrue(redactedPreview.contains(defaultLabels.bindingExplanation(NetworkBindingStatus.NETWORK_SCOPED_REDACTED)))
        assertFalse(redactedPreview.contains("DE:AD:BE:EF:12:34", ignoreCase = true))
        assertFalse(redactedPreview.contains("secret-handle-999"))
        assertFalse(redactedPreview.contains("192.168."))
        assertFalse(redactedPreview.contains("2001:db8"))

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
