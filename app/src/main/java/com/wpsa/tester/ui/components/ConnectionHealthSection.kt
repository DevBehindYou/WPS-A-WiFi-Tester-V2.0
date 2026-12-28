package com.wpsa.tester.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.wifi.ConnectionHealthPreviewLabels
import com.wpsa.tester.wifi.ConnectionHealthSnapshot
import com.wpsa.tester.wifi.DefaultRouteContext
import com.wpsa.tester.wifi.InternetValidationStatus
import com.wpsa.tester.wifi.LocalAddressStatus
import com.wpsa.tester.wifi.NetworkBindingStatus
import com.wpsa.tester.wifi.RouterReviewItem
import com.wpsa.tester.wifi.WifiAssociationStatus
import com.wpsa.tester.wifi.usesDefaultWifiScopeLabel
import java.text.DateFormat
import java.util.Date

@Composable
internal fun rememberConnectionHealthLabels(): ConnectionHealthPreviewLabels {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = configuration.locales[0]
    return remember(context, locale) {
        buildConnectionHealthLabels(context::getString)
    }
}

internal fun buildConnectionHealthLabels(
    getString: (Int) -> String
): ConnectionHealthPreviewLabels = ConnectionHealthPreviewLabels(
    title = getString(R.string.review_preview_title),
    privacyNotice = getString(R.string.review_preview_privacy_notice),
    sectionAndroid = getString(R.string.review_preview_section_android),
    sectionUserConfirmed = getString(R.string.review_preview_section_user_confirmed),
    labelCheckedAt = getString(R.string.health_label_checked_at),
    valueNotChecked = getString(R.string.health_not_checked),
    labelDefaultRoute = getString(R.string.health_label_default_route),
    labelWifiAssociation = getString(R.string.health_label_association),
    labelLocalAddresses = getString(R.string.health_label_local_addresses),
    labelLocalAddressesDefaultWifi = getString(R.string.health_label_local_addresses_default_wifi),
    labelInternetValidation = getString(R.string.health_label_internet_validation),
    labelInternetValidationDefaultWifi = getString(R.string.health_label_internet_validation_default_wifi),
    labelSingleNetwork = getString(R.string.health_label_single_network),
    labelAndroidApi = getString(R.string.health_label_android_api),
    valueYes = getString(R.string.health_value_yes),
    valueNo = getString(R.string.health_value_no),
    valueConfirmed = getString(R.string.review_value_confirmed),
    valueNotConfirmed = getString(R.string.review_value_not_confirmed),
    valueUnknown = getString(R.string.unknown),
    defaultRouteLabel = { route ->
        getString(
            when (route) {
                DefaultRouteContext.WIFI -> R.string.health_route_wifi
                DefaultRouteContext.CELLULAR -> R.string.health_route_cellular
                DefaultRouteContext.VPN -> R.string.health_route_vpn
                DefaultRouteContext.OTHER -> R.string.health_route_other
                DefaultRouteContext.NONE -> R.string.health_route_none
                DefaultRouteContext.UNAVAILABLE -> R.string.health_status_unavailable
            }
        )
    },
    associationLabel = { status ->
        getString(
            when (status) {
                WifiAssociationStatus.ASSOCIATED -> R.string.health_assoc_associated
                WifiAssociationStatus.NOT_COMPLETED -> R.string.health_assoc_not_completed
                WifiAssociationStatus.DISCONNECTED -> R.string.health_assoc_disconnected
                WifiAssociationStatus.WIFI_OFF -> R.string.health_assoc_wifi_off
                WifiAssociationStatus.PERMISSION_MISSING -> R.string.health_status_permission_missing
                WifiAssociationStatus.REDACTED_OR_UNAVAILABLE -> R.string.health_assoc_redacted
                WifiAssociationStatus.NETWORK_CHANGED_MID_READ -> R.string.health_status_changed_mid_read
                WifiAssociationStatus.CONTRADICTORY_EVIDENCE -> R.string.health_status_contradictory
                WifiAssociationStatus.UNSUPPORTED_API -> R.string.health_status_unsupported_api
                WifiAssociationStatus.UNAVAILABLE -> R.string.health_status_unavailable
            }
        )
    },
    localAddressLabel = { status ->
        getString(
            when (status) {
                LocalAddressStatus.IPV4_ONLY -> R.string.health_addr_ipv4_only
                LocalAddressStatus.IPV6_ONLY -> R.string.health_addr_ipv6_only
                LocalAddressStatus.IPV4_AND_IPV6 -> R.string.health_addr_dual_stack
                LocalAddressStatus.NONE -> R.string.health_addr_none
                LocalAddressStatus.ONLY_NON_USABLE -> R.string.health_addr_only_non_usable
                LocalAddressStatus.NOT_INSPECTED_NOT_WIFI_DEFAULT -> R.string.health_addr_not_wifi_default
                LocalAddressStatus.NOT_INSPECTED_VPN_DEFAULT -> R.string.health_addr_vpn_default
                LocalAddressStatus.NOT_INSPECTED_PERMISSION_MISSING -> R.string.health_status_not_inspected_permission
                LocalAddressStatus.NOT_INSPECTED_BINDING_UNVERIFIED -> R.string.health_status_not_inspected_binding
                LocalAddressStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> R.string.health_status_not_inspected_no_wifi
                LocalAddressStatus.NETWORK_CHANGED_MID_READ -> R.string.health_status_changed_mid_read
                LocalAddressStatus.CONTRADICTORY_EVIDENCE -> R.string.health_status_contradictory
                LocalAddressStatus.UNSUPPORTED_API -> R.string.health_status_unsupported_api
                LocalAddressStatus.UNAVAILABLE -> R.string.health_status_unavailable
            }
        )
    },
    validationLabel = { status ->
        getString(
            when (status) {
                InternetValidationStatus.VALIDATED -> R.string.health_val_validated
                InternetValidationStatus.NOT_VALIDATED -> R.string.health_val_not_validated
                InternetValidationStatus.CAPTIVE_PORTAL -> R.string.health_val_captive_portal
                InternetValidationStatus.NO_INTERNET_CAPABILITY -> R.string.health_val_local_only
                InternetValidationStatus.NOT_ATTRIBUTED_CELLULAR_DEFAULT -> R.string.health_val_cellular_default
                InternetValidationStatus.NOT_ATTRIBUTED_VPN_DEFAULT -> R.string.health_val_vpn_default
                InternetValidationStatus.NOT_ATTRIBUTED_OTHER_DEFAULT -> R.string.health_val_other_default
                InternetValidationStatus.NOT_INSPECTED_NO_DEFAULT -> R.string.health_val_no_default
                InternetValidationStatus.NOT_INSPECTED_PERMISSION_MISSING -> R.string.health_status_not_inspected_permission
                InternetValidationStatus.NOT_INSPECTED_BINDING_UNVERIFIED -> R.string.health_status_not_inspected_binding
                InternetValidationStatus.NOT_INSPECTED_NO_SINGLE_WIFI_NETWORK -> R.string.health_status_not_inspected_no_wifi
                InternetValidationStatus.NETWORK_CHANGED_MID_READ -> R.string.health_status_changed_mid_read
                InternetValidationStatus.CONTRADICTORY_EVIDENCE -> R.string.health_status_contradictory
                InternetValidationStatus.UNSUPPORTED_API -> R.string.health_status_unsupported_api
                InternetValidationStatus.UNAVAILABLE -> R.string.health_status_unavailable
            }
        )
    },
    bindingExplanation = { status ->
        getString(
            when (status) {
                NetworkBindingStatus.VERIFIED_NETWORK_SCOPED -> R.string.health_single_network_verified
                NetworkBindingStatus.LEGACY_FALLBACK_UNAVAILABLE -> R.string.health_binding_legacy_unavailable
                NetworkBindingStatus.NETWORK_SCOPED_MISSING -> R.string.health_binding_transport_missing
                NetworkBindingStatus.NETWORK_SCOPED_REDACTED -> R.string.health_binding_transport_redacted
                NetworkBindingStatus.NETWORK_SCOPED_UNVERIFIED -> R.string.health_binding_transport_unverified
                NetworkBindingStatus.MISMATCHED_EVIDENCE -> R.string.health_binding_mismatched
                NetworkBindingStatus.NOT_APPLICABLE -> R.string.health_single_network_not_verified
            }
        )
    },
    checklistLabel = { item ->
        getString(
            when (item) {
                RouterReviewItem.WPS_DISABLED -> R.string.review_item_wps_disabled
                RouterReviewItem.WPA2_OR_WPA3_ENFORCED -> R.string.review_item_wpa_enforced
                RouterReviewItem.ADMIN_PASSWORD_CHANGED -> R.string.review_item_admin_password
                RouterReviewItem.FIRMWARE_UPDATED -> R.string.review_item_firmware_updated
                RouterReviewItem.GUEST_NETWORK_REVIEWED -> R.string.review_item_guest_network
                RouterReviewItem.CHANNEL_WIDTH_REVIEWED -> R.string.review_item_channel_width
            }
        )
    }
)

@Composable
internal fun ConnectionHealthCard(
    snapshot: ConnectionHealthSnapshot?,
    permissionLost: Boolean,
    onCheckConnectionHealth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = rememberConnectionHealthLabels()
    val fontScale = LocalDensity.current.fontScale

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            val stackRows = maxWidth < 300.dp || fontScale >= 1.2f
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.health_heading),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.health_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (permissionLost) {
                    Text(
                        text = stringResource(R.string.health_permission_lost_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Button(
                    onClick = onCheckConnectionHealth,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_check_connection_health))
                }

                if (snapshot == null) {
                    Text(
                        text = stringResource(R.string.health_not_checked_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val checkedTime = snapshot.checkedAtWallMs
                        .takeIf { it > 0L }
                        ?.let { DateFormat.getTimeInstance().format(Date(it)) }
                        ?: labels.valueNotChecked

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.health_checked_at_format, checkedTime),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HealthObservationRow(
                        label = labels.labelDefaultRoute,
                        value = labels.defaultRouteLabel(snapshot.defaultRoute),
                        stackVertically = stackRows
                    )
                    HealthObservationRow(
                        label = labels.labelWifiAssociation,
                        value = labels.associationLabel(snapshot.wifiAssociation),
                        stackVertically = stackRows
                    )
                    val defaultWifiScope = usesDefaultWifiScopeLabel(snapshot)
                    HealthObservationRow(
                        label = if (defaultWifiScope) labels.labelLocalAddressesDefaultWifi else labels.labelLocalAddresses,
                        value = labels.localAddressLabel(snapshot.localAddress),
                        stackVertically = stackRows
                    )
                    HealthObservationRow(
                        label = if (defaultWifiScope) labels.labelInternetValidationDefaultWifi else labels.labelInternetValidation,
                        value = labels.validationLabel(snapshot.internetValidation),
                        stackVertically = stackRows
                    )
                    Text(
                        text = labels.bindingExplanation(snapshot.bindingStatus),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HealthObservationRow(
    label: String,
    value: String,
    stackVertically: Boolean
) {
    if (stackVertically) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .semantics(mergeDescendants = true) {},
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    } else {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.45f).padding(end = 8.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(0.55f)
            )
        }
    }
}

@Composable
internal fun GuidedRouterReviewCard(
    confirmedItems: Set<RouterReviewItem>,
    onToggleItem: (RouterReviewItem, Boolean) -> Unit,
    onPreviewReview: () -> Unit,
    onResetReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labels = rememberConnectionHealthLabels()
    val fontScale = LocalDensity.current.fontScale

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            val stackButtons = maxWidth < 300.dp || fontScale >= 1.2f
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.review_heading),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.review_disclaimer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                RouterReviewItem.entries.forEach { item ->
                    val checked = item in confirmedItems
                    val itemText = labels.checklistLabel(item)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .toggleable(
                                value = checked,
                                role = Role.Checkbox,
                                onValueChange = { next -> onToggleItem(item, next) }
                            )
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null
                        )
                        Text(
                            text = itemText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (stackButtons) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onPreviewReview,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_preview_review))
                        }
                        OutlinedButton(
                            onClick = onResetReview,
                            enabled = confirmedItems.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_reset_review))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onPreviewReview,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_preview_review))
                        }
                        OutlinedButton(
                            onClick = onResetReview,
                            enabled = confirmedItems.isNotEmpty(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.action_reset_review))
                        }
                    }
                }
            }
        }
    }
}
