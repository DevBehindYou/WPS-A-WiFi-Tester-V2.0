package com.wpsa.tester

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import com.wpsa.tester.ui.components.ConnectionHealthCard
import com.wpsa.tester.ui.components.GuidedRouterReviewCard
import com.wpsa.tester.ui.components.ReportPreview
import com.wpsa.tester.ui.components.buildConnectionHealthLabels
import com.wpsa.tester.wifi.ConnectionHealthReviewInput
import com.wpsa.tester.wifi.ConnectionHealthSnapshot
import com.wpsa.tester.wifi.DefaultRouteContext
import com.wpsa.tester.wifi.InternetValidationStatus
import com.wpsa.tester.wifi.LocalAddressStatus
import com.wpsa.tester.wifi.NetworkBindingStatus
import com.wpsa.tester.wifi.RouterReviewItem
import com.wpsa.tester.wifi.WifiAssociationStatus
import com.wpsa.tester.wifi.formatConnectionHealthReview
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.util.Locale

class ConnectionHealthUiTest {

    @get:Rule
    val ui = createComposeRule()

    private fun sampleSnapshot(
        route: DefaultRouteContext = DefaultRouteContext.WIFI,
        association: WifiAssociationStatus = WifiAssociationStatus.ASSOCIATED,
        localAddress: LocalAddressStatus = LocalAddressStatus.IPV4_AND_IPV6,
        validation: InternetValidationStatus = InternetValidationStatus.VALIDATED,
        binding: NetworkBindingStatus = NetworkBindingStatus.VERIFIED_NETWORK_SCOPED,
        verified: Boolean = true
    ) = ConnectionHealthSnapshot(
        checkedAtElapsedMs = 42_000L,
        checkedAtWallMs = 1_767_000_000_000L,
        defaultRoute = route,
        wifiAssociation = association,
        localAddress = localAddress,
        internetValidation = validation,
        bindingStatus = binding,
        singleNetworkVerified = verified,
        androidApiLevel = 34
    )

    @Test
    fun displaysSeparateHealthRowsVpnAttributionWarningAndPermissionLossNotice() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var snapshot by mutableStateOf<ConnectionHealthSnapshot?>(null)
        var permissionLost by mutableStateOf(false)

        ui.setContent {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConnectionHealthCard(
                    snapshot = snapshot,
                    permissionLost = permissionLost,
                    onCheckConnectionHealth = {
                        snapshot = sampleSnapshot(
                            route = DefaultRouteContext.VPN,
                            association = WifiAssociationStatus.ASSOCIATED,
                            localAddress = LocalAddressStatus.NOT_INSPECTED_VPN_DEFAULT,
                            validation = InternetValidationStatus.NOT_ATTRIBUTED_VPN_DEFAULT,
                            binding = NetworkBindingStatus.NOT_APPLICABLE,
                            verified = false
                        )
                        permissionLost = false
                    }
                )
            }
        }

        ui.onNodeWithText(context.getString(R.string.health_not_checked_hint)).assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.action_check_connection_health)).performClick()

        ui.onNodeWithText(context.getString(R.string.health_route_vpn)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.health_assoc_associated)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.health_addr_vpn_default)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.health_val_vpn_default)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.health_single_network_not_verified)).performScrollTo().assertIsDisplayed()

        ui.runOnIdle {
            snapshot = null
            permissionLost = true
        }
        ui.onNodeWithText(context.getString(R.string.health_permission_lost_notice)).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(context.getString(R.string.health_val_vpn_default)).assertDoesNotExist()
    }

    @Test
    fun panelAndFrozenPrivatePreviewAgreeOnRedactedDefaultWifiDualStackObservations() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val labels = buildConnectionHealthLabels(context::getString)
        val copied = mutableListOf<String>()
        var preview by mutableStateOf<String?>(null)
        var snapshot by mutableStateOf(
            sampleSnapshot(
                route = DefaultRouteContext.WIFI,
                association = WifiAssociationStatus.ASSOCIATED,
                localAddress = LocalAddressStatus.IPV4_AND_IPV6,
                validation = InternetValidationStatus.VALIDATED,
                binding = NetworkBindingStatus.NETWORK_SCOPED_REDACTED,
                verified = false
            )
        )

        ui.setContent {
            preview?.let { report ->
                ReportPreview(
                    report = report,
                    onCopy = { copied.add(it) },
                    onDismiss = { preview = null }
                )
            }
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConnectionHealthCard(
                    snapshot = snapshot,
                    permissionLost = false,
                    onCheckConnectionHealth = {}
                )
                GuidedRouterReviewCard(
                    confirmedItems = emptySet(),
                    onToggleItem = { _, _ -> },
                    onPreviewReview = {
                        preview = formatConnectionHealthReview(
                            input = ConnectionHealthReviewInput(
                                snapshot = snapshot,
                                confirmedItems = emptySet(),
                                androidApiLevel = 34
                            ),
                            labels = labels,
                            timeFormatter = { "11:22:33" }
                        )
                    },
                    onResetReview = {}
                )
            }
        }

        val addrDefaultLabel = context.getString(R.string.health_label_local_addresses_default_wifi)
        val valDefaultLabel = context.getString(R.string.health_label_internet_validation_default_wifi)
        val dualStack = context.getString(R.string.health_addr_dual_stack)
        val validated = context.getString(R.string.health_val_validated)
        val expectedBindingNote = context.getString(R.string.health_binding_transport_redacted)

        ui.onNodeWithText(addrDefaultLabel, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(dualStack, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(valDefaultLabel, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(validated, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        ui.onNodeWithText(expectedBindingNote).performScrollTo().assertIsDisplayed()

        ui.onNodeWithText(context.getString(R.string.action_preview_review)).performScrollTo().performClick()

        val expectedFrozen = preview!!
        assertTrue(expectedFrozen.contains("$addrDefaultLabel: $dualStack"))
        assertTrue(expectedFrozen.contains("$valDefaultLabel: $validated"))
        assertTrue(expectedFrozen.contains(expectedBindingNote))
        assertTrue(expectedFrozen.contains("${context.getString(R.string.health_label_single_network)}: ${context.getString(R.string.health_value_no)}"))

        // Mutating live state underneath must not change copied frozen preview.
        ui.runOnIdle {
            snapshot = sampleSnapshot(
                localAddress = LocalAddressStatus.UNAVAILABLE,
                validation = InternetValidationStatus.CAPTIVE_PORTAL,
                binding = NetworkBindingStatus.VERIFIED_NETWORK_SCOPED,
                verified = true
            )
        }
        ui.onNodeWithText(context.getString(R.string.action_copy)).performClick()
        assertEquals(listOf(expectedFrozen), copied)
    }

    @Test
    fun checklistExposesCheckboxSemanticsResetAndFrozenPreviewCancelCopy() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val labels = buildConnectionHealthLabels(context::getString)
        val hasCheckboxRole = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
        val copiedReports = mutableListOf<String>()
        var snapshot by mutableStateOf<ConnectionHealthSnapshot?>(sampleSnapshot())
        var confirmed by mutableStateOf(emptySet<RouterReviewItem>())
        var preview by mutableStateOf<String?>(null)

        ui.setContent {
            preview?.let { report ->
                ReportPreview(
                    report = report,
                    onCopy = { copiedReports.add(it) },
                    onDismiss = { preview = null }
                )
            }
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GuidedRouterReviewCard(
                    confirmedItems = confirmed,
                    onToggleItem = { item, checked ->
                        confirmed = if (checked) confirmed + item else confirmed - item
                    },
                    onPreviewReview = {
                        preview = formatConnectionHealthReview(
                            input = ConnectionHealthReviewInput(
                                snapshot = snapshot,
                                confirmedItems = confirmed,
                                androidApiLevel = 34
                            ),
                            labels = labels,
                            timeFormatter = { "10:20:30" }
                        )
                    },
                    onResetReview = { confirmed = emptySet() }
                )
            }
        }

        val wpsItem = context.getString(R.string.review_item_wps_disabled)
        val resetButton = ui.onNodeWithText(context.getString(R.string.action_reset_review))
        resetButton.performScrollTo().assertIsNotEnabled()

        ui.onNodeWithText(wpsItem).performScrollTo().assert(hasCheckboxRole).assertIsOff().performClick()
        ui.onNodeWithText(wpsItem).assertIsOn()
        resetButton.performScrollTo().assertIsEnabled()

        // Open preview, then cancel — fake clipboard must stay untouched.
        ui.onNodeWithText(context.getString(R.string.action_preview_review)).performScrollTo().performClick()
        ui.onNodeWithText(context.getString(R.string.cancel)).performClick()
        assertTrue(copiedReports.isEmpty())

        // Open preview again and mutate underlying state while open; Copy must emit frozen text.
        ui.onNodeWithText(context.getString(R.string.action_preview_review)).performScrollTo().performClick()
        val expectedFrozen = preview!!
        ui.runOnIdle {
            snapshot = sampleSnapshot(validation = InternetValidationStatus.CAPTIVE_PORTAL)
            confirmed = emptySet()
        }
        ui.onNodeWithText(context.getString(R.string.action_copy)).performClick()
        assertEquals(listOf(expectedFrozen), copiedReports)
        assertTrue(expectedFrozen.contains(context.getString(R.string.review_preview_section_android)))
        assertTrue(expectedFrozen.contains(context.getString(R.string.review_preview_section_user_confirmed)))
        assertTrue(expectedFrozen.contains(context.getString(R.string.health_val_validated)))
        assertFalse(expectedFrozen.contains(context.getString(R.string.health_val_captive_portal)))
        assertTrue(expectedFrozen.contains("- $wpsItem: ${context.getString(R.string.review_value_confirmed)}"))

        // Re-select and verify Reset clears checklist back to unchecked.
        ui.onNodeWithText(wpsItem).performScrollTo().assertIsOff().performClick()
        ui.onNodeWithText(wpsItem).assertIsOn()
        resetButton.performScrollTo().performClick()
        ui.onNodeWithText(wpsItem).assertIsOff()
        resetButton.assertIsNotEnabled()
    }

    @Test
    fun localizedSpanishAndItalianConnectionHealthStringsFormatCleanly() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        listOf(
            Locale.forLanguageTag("es") to "Confirmado",
            Locale.forLanguageTag("it") to "Confermato"
        ).forEach { (locale, expectedConfirmed) ->
            val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
            val localized = base.createConfigurationContext(config)
            val labels = buildConnectionHealthLabels(localized::getString)
            val cellularText = formatConnectionHealthReview(
                input = ConnectionHealthReviewInput(
                    snapshot = sampleSnapshot(
                        route = DefaultRouteContext.CELLULAR,
                        localAddress = LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT,
                        validation = InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT,
                        binding = NetworkBindingStatus.NOT_APPLICABLE,
                        verified = false
                    ),
                    confirmedItems = setOf(RouterReviewItem.WPS_DISABLED),
                    androidApiLevel = 34
                ),
                labels = labels,
                timeFormatter = { "09:15:00" }
            )
            assertTrue("Missing '$expectedConfirmed' for $locale", cellularText.contains(expectedConfirmed))
            assertTrue(cellularText.contains(localized.getString(R.string.health_val_cellular_default)))
            assertTrue(cellularText.contains(localized.getString(R.string.review_preview_section_android)))
            assertTrue(cellularText.contains(localized.getString(R.string.review_preview_section_user_confirmed)))
            assertTrue(localized.getString(R.string.health_checked_at_format, "09:15:00").contains("09:15:00"))

            // Redacted default Wi-Fi uses localized default-Wi-Fi labels + dual-stack + validated + explanation.
            val redactedDefaultWifi = formatConnectionHealthReview(
                input = ConnectionHealthReviewInput(
                    snapshot = sampleSnapshot(
                        route = DefaultRouteContext.WIFI,
                        localAddress = LocalAddressStatus.IPV4_AND_IPV6,
                        validation = InternetValidationStatus.VALIDATED,
                        binding = NetworkBindingStatus.NETWORK_SCOPED_REDACTED,
                        verified = false
                    ),
                    confirmedItems = emptySet(),
                    androidApiLevel = 34
                ),
                labels = labels,
                timeFormatter = { "09:15:00" }
            )
            assertTrue(
                redactedDefaultWifi.contains(
                    "${localized.getString(R.string.health_label_local_addresses_default_wifi)}: ${localized.getString(R.string.health_addr_dual_stack)}"
                )
            )
            assertTrue(
                redactedDefaultWifi.contains(
                    "${localized.getString(R.string.health_label_internet_validation_default_wifi)}: ${localized.getString(R.string.health_val_validated)}"
                )
            )
            assertTrue(redactedDefaultWifi.contains(localized.getString(R.string.health_binding_transport_redacted)))
            assertTrue(
                redactedDefaultWifi.contains(
                    "${localized.getString(R.string.health_label_single_network)}: ${localized.getString(R.string.health_value_no)}"
                )
            )

            listOf(
                NetworkBindingStatus.LEGACY_FALLBACK_UNAVAILABLE to R.string.health_binding_legacy_unavailable,
                NetworkBindingStatus.NETWORK_SCOPED_MISSING to R.string.health_binding_transport_missing,
                NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED to R.string.health_binding_transport_unverified,
                NetworkBindingStatus.MISMATCHED_EVIDENCE to R.string.health_binding_mismatched
            ).forEach { (binding, resId) ->
                val text = formatConnectionHealthReview(
                    input = ConnectionHealthReviewInput(
                        snapshot = sampleSnapshot(
                            localAddress = LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                            validation = InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED,
                            binding = binding,
                            verified = false
                        ),
                        confirmedItems = emptySet(),
                        androidApiLevel = 34
                    ),
                    labels = labels,
                    timeFormatter = { "09:15:00" }
                )
                assertTrue("Missing binding note for $binding ($locale)", text.contains(localized.getString(resId)))
                assertTrue(text.contains(localized.getString(R.string.health_status_not_inspected_binding)))
            }
        }
    }

    @Test
    fun compactLargeTextLayoutKeepsHealthAndReviewReadableWithoutOverflow() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        ui.setContent {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ConnectionHealthCard(
                    snapshot = sampleSnapshot(
                        route = DefaultRouteContext.WIFI,
                        localAddress = LocalAddressStatus.IPV4_AND_IPV6,
                        validation = InternetValidationStatus.VALIDATED,
                        binding = NetworkBindingStatus.NETWORK_SCOPED_REDACTED,
                        verified = false
                    ),
                    permissionLost = false,
                    onCheckConnectionHealth = {}
                )
                GuidedRouterReviewCard(
                    confirmedItems = setOf(RouterReviewItem.WPS_DISABLED),
                    onToggleItem = { _, _ -> },
                    onPreviewReview = {},
                    onResetReview = {}
                )
            }
        }

        val labels = listOf(
            context.getString(R.string.health_heading),
            context.getString(R.string.action_check_connection_health),
            context.getString(R.string.health_label_local_addresses_default_wifi),
            context.getString(R.string.health_addr_dual_stack),
            context.getString(R.string.health_label_internet_validation_default_wifi),
            context.getString(R.string.health_val_validated),
            context.getString(R.string.health_binding_transport_redacted),
            context.getString(R.string.review_heading),
            context.getString(R.string.review_item_wps_disabled),
            context.getString(R.string.action_preview_review),
            context.getString(R.string.action_reset_review)
        )
        labels.forEach { label ->
            ui.onNodeWithText(label, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
            val textNode = ui.onNodeWithText(label, useUnmergedTree = true)
            val layouts = mutableListOf<TextLayoutResult>()
            val got = textNode.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult]
                .action?.invoke(layouts) == true
            assertTrue("Expected layout result for '$label'", got && layouts.isNotEmpty())
            val layout = layouts.first()
            val maxLineW = (0 until layout.lineCount)
                .maxOfOrNull { layout.getLineRight(it) - layout.getLineLeft(it) } ?: 0f
            val anyEllipsized = (0 until layout.lineCount).any { layout.isLineEllipsized(it) }
            val lastLineEnd = layout.getLineEnd(layout.lineCount - 1)
            val details = "label='$label' size=${layout.size} constraints=${layout.layoutInput.constraints} " +
                "fontScale=${layout.layoutInput.density.fontScale} density=${layout.layoutInput.density.density} " +
                "lineCount=${layout.lineCount} maxLineW=$maxLineW ellipsized=$anyEllipsized " +
                "lineEnd=$lastLineEnd/${label.length} overflowH=${layout.didOverflowHeight}"
            android.util.Log.i("ConnectionHealthUiTest", details)
            assertTrue("Exceeded width constraint: $details", layout.size.width <= layout.layoutInput.constraints.maxWidth)
            assertFalse("Overflowed vertically: $details", layout.didOverflowHeight)
            assertFalse("Ellipsized text: $details", anyEllipsized)
            assertTrue("Line exceeded drawn width: $details", maxLineW <= layout.size.width + 1f)
            assertEquals("Did not render full label: $details", label.length, lastLineEnd)
        }
    }
}
