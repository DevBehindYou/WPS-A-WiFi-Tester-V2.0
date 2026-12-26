package com.wpsa.tester.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.ui.theme.MonospaceSmall
import com.wpsa.tester.wifi.BaselineSaveIssue
import com.wpsa.tester.wifi.ConnectedSecurityComparison
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.ScanBaseline
import com.wpsa.tester.wifi.ScanComparisonResult
import com.wpsa.tester.wifi.SignalHistoryStartIssue
import com.wpsa.tester.wifi.SignalHistoryState
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.WpsAdvertisementStatus
import com.wpsa.tester.wifi.WpsDeviceEvidence
import com.wpsa.tester.wifi.WpsDeviceSupportStatus
import com.wpsa.tester.wifi.buildPrivateDiagnosticSummaryInput
import com.wpsa.tester.wifi.channelWidthLabel
import com.wpsa.tester.wifi.compareConnectionSecurity
import com.wpsa.tester.wifi.compareWithBaseline
import com.wpsa.tester.wifi.formatObservationTime
import com.wpsa.tester.wifi.formatPrivateDiagnosticSummary
import com.wpsa.tester.wifi.isValidRssi
import com.wpsa.tester.wifi.resolveObservationStatus
import com.wpsa.tester.wifi.resolveWpsCompatibility

@Composable
fun AccessPointDetailsDialog(
    network: WifiNetwork,
    fresh: Boolean,
    statusMessage: String?,
    connection: ConnectionSnapshot,
    deviceEvidence: WpsDeviceEvidence = WpsDeviceEvidence(),
    manufacturer: ManufacturerLookupResult = ManufacturerLookupResult.Unknown,
    baseline: ScanBaseline? = null,
    selectedDuplicateCount: Int = 1,
    missingInLatestScan: Boolean = false,
    baselineSaveIssue: BaselineSaveIssue? = null,
    onSaveBaseline: () -> Unit = {},
    onClearBaseline: () -> Unit = {},
    signalHistory: SignalHistoryState? = null,
    signalHistoryStartIssue: SignalHistoryStartIssue? = null,
    onStartSignalHistory: () -> Unit = {},
    onStopSignalHistory: () -> Unit = {},
    onClearSignalHistory: () -> Unit = {},
    onRefreshConnection: () -> Unit,
    onDismiss: () -> Unit,
    onCopySummary: ((String) -> Unit)? = null
) {
    val unknown = stringResource(R.string.unknown)
    var previewReport by remember { mutableStateOf<String?>(null) }
    var showComparison by remember { mutableStateOf(false) }
    previewReport?.let { reportSnapshot ->
        ReportPreview(
            report = reportSnapshot,
            onDismiss = { previewReport = null },
            onCopy = onCopySummary
        )
    }
    val bandText = remember(network.frequency, unknown) {
        network.band.takeUnless { it == "Unknown Band" } ?: unknown
    }
    val channelText = when {
        network.channel != null && network.frequency > 0 ->
            stringResource(R.string.channel_frequency_format, network.channel, network.frequency)
        network.channel != null -> network.channel.toString()
        network.frequency > 0 ->
            stringResource(R.string.unknown_channel_frequency_format, unknown, network.frequency)
        else -> unknown
    }
    val widthText = channelWidthLabel(network.channelWidth) ?: unknown
    val signalText = if (isValidRssi(network.rssi)) {
        stringResource(R.string.signal_strength_format, network.rssi, network.signalStrength)
    } else {
        unknown
    }
    val observedText = remember(network.seenAtMs, unknown) {
        formatObservationTime(network.seenAtMs) ?: unknown
    }
    val observationStatus = remember(fresh, statusMessage, network.seenAtMs) {
        resolveObservationStatus(fresh = fresh, statusMessage = statusMessage, seenAtMs = network.seenAtMs)
    }
    val statusText = observationStatus.message ?: if (observationStatus.isFresh) {
        stringResource(R.string.fresh_scan_result)
    } else {
        stringResource(R.string.cached_or_unverified_result)
    }

    val advertisedSecurityText = network.security.ifBlank { unknown }
    val connectedComparison = remember(network.bssid, connection.state) {
        compareConnectionSecurity(network.bssid, connection.state)
    }
    val connectedSecurityText = when (connectedComparison) {
        is ConnectedSecurityComparison.Matched -> connectedComparison.securityLabel
        ConnectedSecurityComparison.DifferentAccessPoint ->
            stringResource(R.string.connected_security_different_ap)
        ConnectedSecurityComparison.Disconnected ->
            stringResource(R.string.connected_security_disconnected)
        ConnectedSecurityComparison.UnsupportedApi ->
            stringResource(R.string.connected_security_unsupported_api)
        ConnectedSecurityComparison.UnavailableOrRedacted ->
            stringResource(R.string.connected_security_unavailable)
    }
    val checkedAtText = remember(connection.checkedAtMs, unknown) {
        formatObservationTime(connection.checkedAtMs)
    }
    val checkedCaption = if (checkedAtText != null) {
        stringResource(R.string.connected_security_checked_format, checkedAtText)
    } else {
        stringResource(R.string.connected_security_not_checked)
    }
    val wpsCompatibility = remember(network.isWpsAvailable, deviceEvidence) {
        resolveWpsCompatibility(network.isWpsAvailable, deviceEvidence)
    }
    val manufacturerText = when (manufacturer) {
        is ManufacturerLookupResult.Known -> manufacturer.name
        ManufacturerLookupResult.LocallyAdministered ->
            stringResource(R.string.manufacturer_locally_administered)
        ManufacturerLookupResult.Unknown -> unknown
    }
    val wpsAdText = when (wpsCompatibility.advertisement) {
        WpsAdvertisementStatus.Observed -> stringResource(R.string.wps_ad_observed)
        WpsAdvertisementStatus.NotObserved -> stringResource(R.string.wps_ad_not_observed)
    }
    val wpsSupportText = when (wpsCompatibility.deviceSupport) {
        WpsDeviceSupportStatus.UnknownNotChecked -> stringResource(R.string.wps_support_unknown_unchecked)
        WpsDeviceSupportStatus.UnknownRootUnavailable -> stringResource(R.string.wps_support_unknown_root_unavailable)
        WpsDeviceSupportStatus.UnknownInterfaceMissing -> stringResource(R.string.wps_support_unknown_interface_missing)
        WpsDeviceSupportStatus.ListedBoth -> stringResource(R.string.wps_support_listed_both)
        WpsDeviceSupportStatus.ListedPbcOnly -> stringResource(R.string.wps_support_listed_pbc)
        WpsDeviceSupportStatus.ListedPinOnly -> stringResource(R.string.wps_support_listed_pin)
        WpsDeviceSupportStatus.NotListed -> stringResource(R.string.wps_support_not_listed)
    }
    val missingExplanation = when {
        connectedComparison == ConnectedSecurityComparison.UnsupportedApi ->
            stringResource(R.string.guidance_android_api_short)
        connectedComparison == ConnectedSecurityComparison.UnavailableOrRedacted ->
            stringResource(R.string.guidance_connected_unavailable_short)
        network.channelWidth == null || network.channel == null ->
            stringResource(R.string.guidance_metadata_missing_short)
        else -> null
    }

    val comparisonResult = remember(
        baseline, network, fresh, statusMessage, selectedDuplicateCount, missingInLatestScan
    ) {
        compareWithBaseline(
            baseline = baseline,
            network = network,
            fresh = fresh,
            statusMessage = statusMessage,
            duplicateCount = selectedDuplicateCount,
            missingInLatestScan = missingInLatestScan
        )
    }
    val baselineTimeText = remember(baseline?.seenAtMs) {
        baseline?.let { formatObservationTime(it.seenAtMs) }
    }
    val baselineStatusText = if (baseline != null) {
        if (baselineTimeText != null) {
            stringResource(R.string.baseline_saved_format, baselineTimeText)
        } else {
            stringResource(R.string.baseline_saved_unknown_time)
        }
    } else {
        null
    }
    val saveIssueText = when (baselineSaveIssue) {
        BaselineSaveIssue.AMBIGUOUS_IDENTITY -> stringResource(R.string.baseline_save_ambiguous)
        BaselineSaveIssue.NOT_FRESH -> stringResource(R.string.baseline_save_not_fresh)
        BaselineSaveIssue.MISSING_IN_LATEST_SCAN -> stringResource(R.string.baseline_save_missing)
        BaselineSaveIssue.DUPLICATE_OBSERVATION -> stringResource(R.string.baseline_save_duplicate)
        null -> null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = network.ssid.ifBlank { "<Hidden SSID>" },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = network.bssid,
                    style = MonospaceSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!observationStatus.isFresh) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.cached_result_heading),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                DetailRow(label = stringResource(R.string.label_band), value = bandText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(label = stringResource(R.string.label_channel), value = channelText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(label = stringResource(R.string.label_channel_width), value = widthText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(label = stringResource(R.string.label_signal), value = signalText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(label = stringResource(R.string.label_last_observation), value = observedText)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(
                    label = stringResource(R.string.label_likely_manufacturer),
                    value = manufacturerText
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(
                    label = stringResource(R.string.label_advertised_security),
                    value = advertisedSecurityText
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(
                    label = stringResource(R.string.label_connected_security),
                    value = connectedSecurityText,
                    supportingText = checkedCaption
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = stringResource(R.string.wps_compatibility_heading),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                DetailRow(
                    label = stringResource(R.string.label_wps_advertisement),
                    value = wpsAdText
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(
                    label = stringResource(R.string.label_device_wps_support),
                    value = wpsSupportText
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(
                    label = stringResource(R.string.label_session_outcome),
                    value = stringResource(R.string.wps_session_outcome_unavailable)
                )

                if (missingExplanation != null) {
                    Text(
                        text = missingExplanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Text(
                    text = stringResource(R.string.comparison_heading),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (baselineStatusText != null) {
                    Text(
                        text = baselineStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (saveIssueText != null) {
                    Text(
                        text = saveIssueText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                val stackBaselineButtons = LocalDensity.current.fontScale >= 1.2f
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (stackBaselineButtons || maxWidth < 260.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveBaseline,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.action_save_baseline))
                            }
                            OutlinedButton(
                                onClick = { showComparison = !showComparison },
                                enabled = baseline != null,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.action_compare))
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSaveBaseline,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(stringResource(R.string.action_save_baseline))
                            }
                            OutlinedButton(
                                onClick = { showComparison = !showComparison },
                                enabled = baseline != null,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(stringResource(R.string.action_compare))
                            }
                        }
                    }
                }
                if (baseline != null) {
                    TextButton(
                        onClick = {
                            showComparison = false
                            onClearBaseline()
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(R.string.action_clear_baseline))
                    }
                }
                if (showComparison) {
                    ComparisonCard(result = comparisonResult, unknown = unknown)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                SignalHistorySection(
                    selectedBssid = network.bssid,
                    history = signalHistory,
                    startIssue = signalHistoryStartIssue,
                    onStart = onStartSignalHistory,
                    onStop = onStopSignalHistory,
                    onClear = onClearSignalHistory
                )

                OutlinedButton(
                    onClick = {
                        previewReport = formatPrivateDiagnosticSummary(
                            buildPrivateDiagnosticSummaryInput(
                                network = network,
                                fresh = fresh,
                                statusMessage = statusMessage,
                                connection = connection,
                                deviceEvidence = deviceEvidence
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.action_preview_summary))
                }

                Text(
                    text = stringResource(R.string.ap_details_read_only_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onRefreshConnection) {
                Icon(
                    Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_refresh_connection))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    supportingText: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(0.95f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (supportingText != null) {
                Text(
                    text = supportingText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.05f)
        )
    }
}

@Composable
private fun ComparisonCard(
    result: ScanComparisonResult,
    unknown: String
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (result) {
                ScanComparisonResult.NoBaseline ->
                    Text(stringResource(R.string.compare_no_baseline), style = MaterialTheme.typography.bodySmall)
                ScanComparisonResult.AmbiguousCandidate ->
                    Text(stringResource(R.string.compare_ambiguous), style = MaterialTheme.typography.bodySmall)
                is ScanComparisonResult.DifferentAccessPoint ->
                    Text(
                        stringResource(
                            if (result.sameSsid) R.string.compare_different_ap_same_ssid
                            else R.string.compare_different_ap
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                ScanComparisonResult.MissingInLatestScan ->
                    Text(stringResource(R.string.compare_missing_in_scan), style = MaterialTheme.typography.bodySmall)
                is ScanComparisonResult.DuplicateObservation ->
                    Text(stringResource(R.string.compare_duplicate), style = MaterialTheme.typography.bodySmall)
                ScanComparisonResult.CachedOrUnverified ->
                    Text(stringResource(R.string.compare_cached), style = MaterialTheme.typography.bodySmall)
                ScanComparisonResult.NotNewerObservation ->
                    Text(stringResource(R.string.compare_not_newer), style = MaterialTheme.typography.bodySmall)
                is ScanComparisonResult.Compared -> {
                    val beforeTime = formatObservationTime(result.baselineSeenAtMs) ?: unknown
                    val afterTime = formatObservationTime(result.currentSeenAtMs) ?: unknown
                    Text(
                        text = stringResource(R.string.compare_times_format, beforeTime, afterTime),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val diff = result.diff
                    ComparisonRow(
                        label = stringResource(R.string.label_advertised_security),
                        before = diff.beforeSecurity.ifBlank { unknown },
                        after = diff.afterSecurity.ifBlank { unknown },
                        changed = diff.securityChanged
                    )
                    ComparisonRow(
                        label = stringResource(R.string.label_wps_advertisement),
                        before = stringResource(
                            if (diff.beforeWpsObserved) R.string.compare_wps_observed
                            else R.string.compare_wps_not_observed
                        ),
                        after = stringResource(
                            if (diff.afterWpsObserved) R.string.compare_wps_observed
                            else R.string.compare_wps_not_observed
                        ),
                        changed = diff.wpsChanged
                    )
                    ComparisonRow(
                        label = stringResource(R.string.label_channel),
                        before = formatComparisonChannel(diff.beforeChannel, diff.beforeFrequencyMhz, unknown),
                        after = formatComparisonChannel(diff.afterChannel, diff.afterFrequencyMhz, unknown),
                        changed = diff.channelChanged
                    )
                    ComparisonRow(
                        label = stringResource(R.string.label_channel_width),
                        before = channelWidthLabel(diff.beforeWidth) ?: unknown,
                        after = channelWidthLabel(diff.afterWidth) ?: unknown,
                        changed = diff.widthChanged
                    )
                    val deltaText = diff.rssiDeltaDb?.let { delta ->
                        val signed = if (delta > 0) "+$delta" else delta.toString()
                        stringResource(R.string.compare_signal_delta_format, signed)
                    }
                    ComparisonRow(
                        label = stringResource(R.string.label_signal),
                        before = diff.beforeRssiDbm?.let { stringResource(R.string.signal_dbm_format, it) } ?: unknown,
                        after = diff.afterRssiDbm?.let { stringResource(R.string.signal_dbm_format, it) } ?: unknown,
                        changed = diff.rssiChanged,
                        extra = deltaText
                    )
                    Text(
                        text = stringResource(R.string.compare_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun formatComparisonChannel(channel: Int?, frequencyMhz: Int?, unknown: String): String = when {
    channel != null && frequencyMhz != null ->
        stringResource(R.string.channel_frequency_format, channel, frequencyMhz)
    channel != null -> channel.toString()
    frequencyMhz != null ->
        stringResource(R.string.unknown_channel_frequency_format, unknown, frequencyMhz)
    else -> unknown
}

@Composable
private fun ComparisonRow(
    label: String,
    before: String,
    after: String,
    changed: Boolean,
    extra: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (changed) {
                Text(
                    text = stringResource(R.string.compare_changed_badge),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        Text(
            text = stringResource(R.string.compare_value_pair_format, before, after),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
            color = if (changed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (extra != null) {
            Text(
                text = extra,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (changed) FontWeight.SemiBold else FontWeight.Normal,
                color = if (changed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
