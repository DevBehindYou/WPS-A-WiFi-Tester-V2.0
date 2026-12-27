package com.wpsa.tester.ui.components

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.wifi.MultiBandCandidate
import com.wpsa.tester.wifi.MultiBandComparisonData
import com.wpsa.tester.wifi.MultiBandComparisonResult
import com.wpsa.tester.wifi.MultiBandIssue
import com.wpsa.tester.wifi.WifiBand
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.buildMultiBandSnapshot
import com.wpsa.tester.wifi.compareMultiBandSelection

@Composable
fun MultiBandComparisonDialog(
    networks: List<WifiNetwork>,
    duplicateCounts: Map<String, Int>,
    fresh: Boolean,
    statusMessage: String?,
    firstRowNumber: Int?,
    secondRowNumber: Int?,
    onSelectFirst: (Int?) -> Unit,
    onSelectSecond: (Int?) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    sdkInt: Int = Build.VERSION.SDK_INT
) {
    val snapshot = remember(networks, duplicateCounts, fresh, statusMessage, nowElapsedMs, sdkInt) {
        buildMultiBandSnapshot(
            networks = networks,
            scanDuplicateCounts = duplicateCounts,
            fresh = fresh,
            statusMessage = statusMessage,
            nowElapsedMs = nowElapsedMs,
            sdkInt = sdkInt
        )
    }
    val comparisonResult = remember(snapshot.candidates, firstRowNumber, secondRowNumber) {
        compareMultiBandSelection(
            candidates = snapshot.candidates,
            firstRowNumber = firstRowNumber,
            secondRowNumber = secondRowNumber
        )
    }
    val unknown = stringResource(R.string.unknown)
    val snapshotAgeText = when {
        snapshot.oldestAgeSeconds == null || snapshot.newestAgeSeconds == null -> null
        snapshot.oldestAgeSeconds == snapshot.newestAgeSeconds ->
            stringResource(R.string.overlap_snapshot_age_single, formatMultiBandAge(snapshot.oldestAgeSeconds))
        else ->
            stringResource(
                R.string.overlap_snapshot_age_range,
                formatMultiBandAge(snapshot.newestAgeSeconds),
                formatMultiBandAge(snapshot.oldestAgeSeconds)
            )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.CompareArrows,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.multiband_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.multiband_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (snapshot.candidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.multiband_empty_state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    if (!snapshot.snapshotFresh) {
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
                                        text = snapshot.statusMessage
                                            ?: stringResource(R.string.cached_or_unverified_result),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    if (snapshotAgeText != null) {
                                        Text(
                                            text = snapshotAgeText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = snapshot.statusMessage ?: stringResource(R.string.fresh_scan_result),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (snapshotAgeText != null) {
                                Text(
                                    text = snapshotAgeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    CandidateSelectorSection(
                        title = stringResource(R.string.multiband_slot_a),
                        candidates = snapshot.candidates,
                        selectedRowNumber = firstRowNumber,
                        onSelect = { row ->
                            onSelectFirst(if (firstRowNumber == row) null else row)
                        },
                        unknown = unknown
                    )

                    CandidateSelectorSection(
                        title = stringResource(R.string.multiband_slot_b),
                        candidates = snapshot.candidates,
                        selectedRowNumber = secondRowNumber,
                        onSelect = { row ->
                            onSelectSecond(if (secondRowNumber == row) null else row)
                        },
                        unknown = unknown
                    )

                    when (comparisonResult) {
                        is MultiBandComparisonResult.Invalid -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = issueText(comparisonResult.issue),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        is MultiBandComparisonResult.Ready -> {
                            MultiBandResultCard(data = comparisonResult.data, unknown = unknown)
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onReset, enabled = firstRowNumber != null || secondRowNumber != null) {
                Text(stringResource(R.string.action_reset_selection))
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
private fun CandidateSelectorSection(
    title: String,
    candidates: List<MultiBandCandidate>,
    selectedRowNumber: Int?,
    onSelect: (Int) -> Unit,
    unknown: String
) {
    Column(
        modifier = Modifier.selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        candidates.forEach { candidate ->
            val selected = candidate.rowNumber == selectedRowNumber
            val name = candidate.network.ssid.ifBlank { "<Hidden SSID>" }
            val bandLabel = multiBandLabel(candidate.band, unknown)
            val channelText = candidate.channel?.toString() ?: unknown
            val freshnessLabel = if (candidate.isFresh) {
                stringResource(R.string.overlap_fresh_label)
            } else {
                stringResource(R.string.overlap_cached_label)
            }
            val summaryLine = stringResource(
                R.string.multiband_candidate_meta,
                candidate.rowNumber,
                bandLabel,
                channelText,
                freshnessLabel
            )
            val issueCaption = candidate.eligibilityIssue?.let { issueText(it) }
            val accessibleLabel = stringResource(
                R.string.multiband_candidate_accessibility,
                title,
                candidate.rowNumber,
                name,
                bandLabel,
                channelText,
                freshnessLabel
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = if (selected) {
                    BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        onClick = { onSelect(candidate.rowNumber) }
                    )
                    .semantics { contentDescription = accessibleLabel }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    Text(
                        text = summaryLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                    if (issueCaption != null) {
                        Text(
                            text = issueCaption,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiBandResultCard(
    data: MultiBandComparisonData,
    unknown: String
) {
    val first = data.first
    val second = data.second
    val stackRows = LocalDensity.current.fontScale >= 1.2f
    val labelA = stringResource(
        R.string.multiband_column_header,
        first.rowNumber,
        multiBandLabel(first.band, unknown)
    )
    val labelB = stringResource(
        R.string.multiband_column_header,
        second.rowNumber,
        multiBandLabel(second.band, unknown)
    )

    val securityA = first.network.security.ifBlank { unknown }
    val securityB = second.network.security.ifBlank { unknown }
    val wpsA = stringResource(
        if (first.network.isWpsAvailable) R.string.compare_wps_observed else R.string.compare_wps_not_observed
    )
    val wpsB = stringResource(
        if (second.network.isWpsAvailable) R.string.compare_wps_observed else R.string.compare_wps_not_observed
    )
    val channelA = first.channel?.toString() ?: unknown
    val channelB = second.channel?.toString() ?: unknown
    val freqA = first.validFrequencyMhz?.let { stringResource(R.string.overlap_axis_mhz, it) } ?: unknown
    val freqB = second.validFrequencyMhz?.let { stringResource(R.string.overlap_axis_mhz, it) } ?: unknown
    val widthA = first.widthLabel ?: unknown
    val widthB = second.widthLabel ?: unknown
    val rssiA = first.rssiDbm?.let { stringResource(R.string.signal_dbm_format, it) } ?: unknown
    val rssiB = second.rssiDbm?.let { stringResource(R.string.signal_dbm_format, it) } ?: unknown
    val ageA = stringResource(
        R.string.multiband_age_and_freshness,
        first.observationAgeSeconds?.let { formatMultiBandAge(it) } ?: unknown,
        stringResource(if (first.isFresh) R.string.overlap_fresh_label else R.string.overlap_cached_label)
    )
    val ageB = stringResource(
        R.string.multiband_age_and_freshness,
        second.observationAgeSeconds?.let { formatMultiBandAge(it) } ?: unknown,
        stringResource(if (second.isFresh) R.string.overlap_fresh_label else R.string.overlap_cached_label)
    )
    val deltaText = data.rssiDeltaDb?.let { delta ->
        val signed = if (delta > 0) "+$delta" else delta.toString()
        stringResource(R.string.compare_signal_delta_format, signed)
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.multiband_result_heading),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            if (data.sameSsidNotice) {
                Text(
                    text = stringResource(R.string.multiband_same_name_notice),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stacked = stackRows || maxWidth < 300.dp
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MultiBandRow(
                        label = stringResource(R.string.label_advertised_security),
                        headerA = labelA,
                        valueA = securityA,
                        headerB = labelB,
                        valueB = securityB,
                        differs = data.securityDiffers,
                        stacked = stacked
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.label_wps_advertisement),
                        headerA = labelA,
                        valueA = wpsA,
                        headerB = labelB,
                        valueB = wpsB,
                        differs = data.wpsDiffers,
                        stacked = stacked
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.label_channel),
                        headerA = labelA,
                        valueA = channelA,
                        headerB = labelB,
                        valueB = channelB,
                        differs = data.channelDiffers,
                        stacked = stacked
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.multiband_label_frequency),
                        headerA = labelA,
                        valueA = freqA,
                        headerB = labelB,
                        valueB = freqB,
                        differs = data.frequencyDiffers,
                        stacked = stacked
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.label_channel_width),
                        headerA = labelA,
                        valueA = widthA,
                        headerB = labelB,
                        valueB = widthB,
                        differs = data.widthDiffers,
                        stacked = stacked
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.label_signal),
                        headerA = labelA,
                        valueA = rssiA,
                        headerB = labelB,
                        valueB = rssiB,
                        differs = data.rssiDiffers,
                        stacked = stacked,
                        extra = deltaText
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    MultiBandRow(
                        label = stringResource(R.string.multiband_label_observation_age),
                        headerA = labelA,
                        valueA = ageA,
                        headerB = labelB,
                        valueB = ageB,
                        differs = data.ageDiffers,
                        stacked = stacked
                    )
                }
            }

            Text(
                text = stringResource(R.string.multiband_read_only_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MultiBandRow(
    label: String,
    headerA: String,
    valueA: String,
    headerB: String,
    valueB: String,
    differs: Boolean,
    stacked: Boolean,
    extra: String? = null
) {
    val diffLabel = stringResource(R.string.multiband_different_badge)
    val accessibleText = if (differs) {
        stringResource(
            R.string.multiband_row_accessibility_different,
            label, headerA, valueA, headerB, valueB, diffLabel
        )
    } else {
        stringResource(
            R.string.multiband_row_accessibility_same,
            label, headerA, valueA, headerB, valueB
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = accessibleText },
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            if (differs) {
                Text(
                    text = diffLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
        if (stacked) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.multiband_value_with_header, headerA, valueA),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.multiband_value_with_header, headerB, valueB),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerA,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = valueA,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (differs) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headerB,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = valueB,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (differs) FontWeight.SemiBold else FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
        if (extra != null) {
            Text(
                text = extra,
                style = MaterialTheme.typography.labelSmall,
                color = if (differs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun multiBandLabel(band: WifiBand, unknown: String): String = when (band) {
    WifiBand.GHZ_2_4 -> stringResource(R.string.band_2_4_ghz)
    WifiBand.GHZ_5 -> stringResource(R.string.band_5_ghz)
    WifiBand.GHZ_6 -> stringResource(R.string.band_6_ghz)
    WifiBand.UNKNOWN -> unknown
}

@Composable
private fun issueText(issue: MultiBandIssue): String = when (issue) {
    MultiBandIssue.INSUFFICIENT_CANDIDATES -> stringResource(R.string.multiband_issue_insufficient)
    MultiBandIssue.MISSING_SELECTION -> stringResource(R.string.multiband_issue_select_two)
    MultiBandIssue.SAME_ACCESS_POINT -> stringResource(R.string.multiband_issue_same_ap)
    MultiBandIssue.AMBIGUOUS_IDENTITY -> stringResource(R.string.multiband_issue_ambiguous)
    MultiBandIssue.DUPLICATE_IDENTITY -> stringResource(R.string.multiband_issue_duplicate)
    MultiBandIssue.UNKNOWN_BAND -> stringResource(R.string.multiband_issue_unknown_band)
    MultiBandIssue.SAME_BAND -> stringResource(R.string.multiband_issue_same_band)
}

@Composable
private fun formatMultiBandAge(ageSeconds: Long): String = when {
    ageSeconds < 60L -> stringResource(R.string.overlap_age_seconds, ageSeconds)
    ageSeconds < 3600L -> stringResource(R.string.overlap_age_minutes, ageSeconds / 60L)
    else -> stringResource(R.string.overlap_age_hours, ageSeconds / 3600L)
}
