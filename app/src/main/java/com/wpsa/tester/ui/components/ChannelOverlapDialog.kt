package com.wpsa.tester.ui.components

import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.wifi.BandOverlapGroup
import com.wpsa.tester.wifi.ChannelOverlapEntry
import com.wpsa.tester.wifi.ChannelSegment
import com.wpsa.tester.wifi.UnknownIntervalReason
import com.wpsa.tester.wifi.WifiBand
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.analyzeChannelOverlap

@Composable
fun ChannelOverlapDialog(
    networks: List<WifiNetwork>,
    fresh: Boolean,
    statusMessage: String?,
    onDismiss: () -> Unit,
    nowElapsedMs: Long = SystemClock.elapsedRealtime(),
    sdkInt: Int = Build.VERSION.SDK_INT
) {
    val snapshot = remember(networks, fresh, statusMessage, nowElapsedMs, sdkInt) {
        analyzeChannelOverlap(
            networks = networks,
            fresh = fresh,
            statusMessage = statusMessage,
            nowElapsedMs = nowElapsedMs,
            sdkInt = sdkInt
        )
    }
    val unknown = stringResource(R.string.unknown)
    val snapshotAgeText = when {
        snapshot.oldestAgeSeconds == null || snapshot.newestAgeSeconds == null -> null
        snapshot.oldestAgeSeconds == snapshot.newestAgeSeconds ->
            stringResource(R.string.overlap_snapshot_age_single, formatAge(snapshot.oldestAgeSeconds))
        else ->
            stringResource(
                R.string.overlap_snapshot_age_range,
                formatAge(snapshot.newestAgeSeconds),
                formatAge(snapshot.oldestAgeSeconds)
            )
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
            Text(
                text = stringResource(R.string.overlap_title),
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
                        text = stringResource(R.string.overlap_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (snapshot.totalCount == 0) {
                    Text(
                        text = stringResource(R.string.overlap_empty_state),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!fresh && !statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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
                                text = snapshot.statusMessage
                                    ?: stringResource(R.string.fresh_scan_result),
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

                    Text(
                        text = stringResource(R.string.overlap_read_only_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    snapshot.bandGroups.forEach { group ->
                        BandOverlapSection(group = group, unknown = unknown)
                    }

                    if (snapshot.unknownEntries.isNotEmpty()) {
                        UnknownMetadataSection(entries = snapshot.unknownEntries, unknown = unknown)
                    }
                }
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
private fun BandOverlapSection(
    group: BandOverlapGroup,
    unknown: String
) {
    val bandLabel = bandDisplayLabel(group.band, unknown)
    val overlappingInBand = group.entries.count { it.overlappingIndices.isNotEmpty() }
    val summaryText = if (overlappingInBand == 0) {
        stringResource(R.string.overlap_band_summary_none, group.entries.size)
    } else {
        stringResource(R.string.overlap_band_summary_some, group.entries.size, overlappingInBand)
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = bandLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            group.entries.forEachIndexed { i, entry ->
                if (i > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
                OverlapEntryRow(
                    entry = entry,
                    bandLabel = bandLabel,
                    chartMinMhz = group.chartMinMhz,
                    chartMaxMhz = group.chartMaxMhz,
                    unknown = unknown
                )
            }

            val midMhz = (group.chartMinMhz + group.chartMaxMhz) / 2
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.overlap_axis_mhz, group.chartMinMhz),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.overlap_axis_mhz, midMhz),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.overlap_axis_mhz, group.chartMaxMhz),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun OverlapEntryRow(
    entry: ChannelOverlapEntry,
    bandLabel: String,
    chartMinMhz: Int,
    chartMaxMhz: Int,
    unknown: String
) {
    val channelText = entry.channel?.toString() ?: unknown
    val widthText = entry.widthLabel ?: unknown
    val rangeText = formatSegmentsText(entry.segments)
    val overlapCount = entry.overlappingIndices.size
    val overlapText = when (overlapCount) {
        0 -> stringResource(R.string.overlap_status_clear)
        1 -> stringResource(R.string.overlap_status_one)
        else -> stringResource(R.string.overlap_status_many, overlapCount)
    }
    val ageText = entry.observationAgeSeconds?.let { formatAge(it) } ?: unknown
    val freshnessText = if (entry.isFresh) {
        stringResource(R.string.overlap_fresh_label)
    } else {
        stringResource(R.string.overlap_cached_label)
    }
    val accessibleChartLabel = stringResource(
        R.string.overlap_chart_bar_accessibility,
        bandLabel,
        channelText,
        widthText,
        rangeText,
        overlapText,
        ageText,
        freshnessText
    )
    val displayTitle = entry.network.ssid.ifBlank { "<Hidden SSID>" }

    val primaryColor = if (overlapCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val secondaryFillColor = primaryColor.copy(alpha = 0.4f)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val borderColor = primaryColor

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = displayTitle,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .semantics { contentDescription = accessibleChartLabel }
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val trackRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                drawRoundRect(
                    color = trackColor,
                    cornerRadius = trackRadius,
                    size = size
                )
                val gridFractions = listOf(0.25f, 0.5f, 0.75f)
                gridFractions.forEach { frac ->
                    val x = size.width * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val totalSpan = (chartMaxMhz - chartMinMhz).coerceAtLeast(1).toFloat()
                val minWidthPx = 4.dp.toPx()
                val strokeWidthPx = 1.5.dp.toPx()
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f), 0f)
                val verticalInset = 3.dp.toPx()
                val barHeight = (size.height - verticalInset * 2).coerceAtLeast(6f)

                entry.segments.forEach { seg ->
                    val rawStart = ((seg.startMhz - chartMinMhz) / totalSpan) * size.width
                    val rawEnd = ((seg.endMhz - chartMinMhz) / totalSpan) * size.width
                    val widthPx = maxOf(rawEnd - rawStart, minWidthPx)
                    val startPx = rawStart.coerceIn(0f, (size.width - widthPx).coerceAtLeast(0f))
                    val fillColor = if (seg.isPrimarySegment) primaryColor.copy(alpha = 0.85f) else secondaryFillColor
                    val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(startPx, verticalInset),
                        size = Size(widthPx, barHeight),
                        cornerRadius = radius
                    )
                    drawRoundRect(
                        color = borderColor,
                        topLeft = Offset(startPx, verticalInset),
                        size = Size(widthPx, barHeight),
                        cornerRadius = radius,
                        style = Stroke(
                            width = strokeWidthPx,
                            pathEffect = if (seg.isPrimarySegment) null else dashEffect
                        )
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.overlap_entry_meta_format, channelText, widthText, rangeText),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = stringResource(R.string.overlap_entry_status_format, overlapText, ageText, freshnessText),
            style = MaterialTheme.typography.bodySmall,
            color = if (overlapCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (entry.segments.size == 2) {
            Text(
                text = stringResource(R.string.overlap_split_segment_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnknownMetadataSection(
    entries: List<ChannelOverlapEntry>,
    unknown: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.overlap_unknown_heading, entries.size),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            entries.forEachIndexed { i, entry ->
                if (i > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }
                val bandLabel = bandDisplayLabel(entry.band, unknown)
                val channelText = entry.channel?.toString() ?: unknown
                val widthText = entry.widthLabel ?: unknown
                val reasonText = unknownReasonText(entry.unknownReason, unknown)
                val ageText = entry.observationAgeSeconds?.let { formatAge(it) } ?: unknown
                val freshnessText = if (entry.isFresh) {
                    stringResource(R.string.overlap_fresh_label)
                } else {
                    stringResource(R.string.overlap_cached_label)
                }
                val accessibleText = stringResource(
                    R.string.overlap_unknown_accessibility,
                    bandLabel,
                    channelText,
                    widthText,
                    reasonText,
                    ageText,
                    freshnessText
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = accessibleText },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = entry.network.ssid.ifBlank { "<Hidden SSID>" },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.overlap_unknown_meta_format, bandLabel, channelText, widthText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = reasonText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = stringResource(R.string.overlap_unknown_age_format, ageText, freshnessText),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun bandDisplayLabel(band: WifiBand, unknown: String): String = when (band) {
    WifiBand.GHZ_2_4 -> stringResource(R.string.band_2_4_ghz)
    WifiBand.GHZ_5 -> stringResource(R.string.band_5_ghz)
    WifiBand.GHZ_6 -> stringResource(R.string.band_6_ghz)
    WifiBand.UNKNOWN -> unknown
}

@Composable
private fun unknownReasonText(reason: UnknownIntervalReason?, unknown: String): String = when (reason) {
    UnknownIntervalReason.UNKNOWN_BAND -> stringResource(R.string.overlap_reason_unknown_band)
    UnknownIntervalReason.UNKNOWN_CHANNEL -> stringResource(R.string.overlap_reason_unknown_channel)
    UnknownIntervalReason.UNKNOWN_WIDTH -> stringResource(R.string.overlap_reason_unknown_width)
    UnknownIntervalReason.MISSING_CENTER -> stringResource(R.string.overlap_reason_missing_center)
    UnknownIntervalReason.INCONSISTENT_METADATA -> stringResource(R.string.overlap_reason_inconsistent)
    null -> unknown
}

@Composable
private fun formatSegmentsText(segments: List<ChannelSegment>): String {
    if (segments.isEmpty()) return stringResource(R.string.unknown)
    val parts = segments.map { stringResource(R.string.overlap_segment_mhz_range, it.startMhz, it.endMhz) }
    return if (parts.size == 2) {
        stringResource(R.string.overlap_two_segments_format, parts[0], parts[1])
    } else {
        parts.first()
    }
}

@Composable
private fun formatAge(ageSeconds: Long): String = when {
    ageSeconds < 60L -> stringResource(R.string.overlap_age_seconds, ageSeconds)
    ageSeconds < 3600L -> stringResource(R.string.overlap_age_minutes, ageSeconds / 60L)
    else -> stringResource(R.string.overlap_age_hours, ageSeconds / 3600L)
}
