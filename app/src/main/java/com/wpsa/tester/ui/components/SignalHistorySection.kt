package com.wpsa.tester.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wpsa.tester.R
import com.wpsa.tester.wifi.MAX_SIGNAL_HISTORY_READINGS
import com.wpsa.tester.wifi.SignalHistoryEvent
import com.wpsa.tester.wifi.SignalHistoryStartIssue
import com.wpsa.tester.wifi.SignalHistoryState
import com.wpsa.tester.wifi.SignalTimelineItem
import com.wpsa.tester.wifi.normalizeValidBssid

private const val MAX_RECENT_HISTORY_ROWS = 5

@Composable
fun TrackedHistoryMissingBanner(
    isTracking: Boolean,
    onStop: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val stackButtons = LocalDensity.current.fontScale >= 1.2f
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.history_missing_banner_title),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            Text(
                text = stringResource(
                    if (isTracking) R.string.history_missing_banner_body_tracking
                    else R.string.history_missing_banner_body_stopped
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (stackButtons || maxWidth < 260.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isTracking) {
                            OutlinedButton(
                                onClick = onStop,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(stringResource(R.string.action_stop_history))
                            }
                        }
                        TextButton(
                            onClick = onClear,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isTracking) {
                            OutlinedButton(
                                onClick = onStop,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(stringResource(R.string.action_stop_history))
                            }
                        }
                        TextButton(
                            onClick = onClear,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignalHistorySection(
    selectedBssid: String,
    history: SignalHistoryState?,
    startIssue: SignalHistoryStartIssue?,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onClear: () -> Unit
) {
    val selectedNormalized = normalizeValidBssid(selectedBssid)
    val isCurrentTarget = history != null && selectedNormalized != null && history.normalizedBssid == selectedNormalized
    val isOtherTargetTracked = history != null && !isCurrentTarget

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.history_heading),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = stringResource(R.string.history_lifetime_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (isOtherTargetTracked) {
            Text(
                text = stringResource(R.string.history_other_target_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (startIssue == SignalHistoryStartIssue.AMBIGUOUS_IDENTITY) {
            Text(
                text = stringResource(R.string.history_start_ambiguous),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        val stackButtons = LocalDensity.current.fontScale >= 1.2f
        val primaryLabel = when {
            isCurrentTarget && history.isTracking -> stringResource(R.string.action_stop_history)
            isCurrentTarget && !history.isTracking -> stringResource(R.string.action_resume_history)
            else -> stringResource(R.string.action_start_history)
        }
        val primaryAction: () -> Unit = if (isCurrentTarget && history.isTracking) onStop else onStart

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            if (stackButtons || maxWidth < 260.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = primaryAction,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(primaryLabel)
                    }
                    if (isCurrentTarget) {
                        TextButton(
                            onClick = onClear,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = primaryAction,
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Text(primaryLabel)
                    }
                    if (isCurrentTarget) {
                        OutlinedButton(
                            onClick = onClear,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }
            }
        }

        if (isCurrentTarget) {
            SignalHistoryCard(history = history)
        }
    }
}

@Composable
private fun SignalHistoryCard(history: SignalHistoryState) {
    val trackingText = stringResource(
        if (history.isTracking) R.string.history_status_tracking else R.string.history_status_stopped
    )
    val eventText = when (history.lastEvent) {
        SignalHistoryEvent.WAITING -> stringResource(R.string.history_event_waiting)
        SignalHistoryEvent.RECORDED -> stringResource(R.string.history_event_recorded)
        SignalHistoryEvent.MISSING -> stringResource(R.string.history_event_missing)
        SignalHistoryEvent.CACHED -> stringResource(R.string.history_event_cached)
        SignalHistoryEvent.NOT_NEWER -> stringResource(R.string.history_event_not_newer)
        SignalHistoryEvent.DUPLICATE -> stringResource(R.string.history_event_duplicate)
        SignalHistoryEvent.INVALID_RSSI -> stringResource(R.string.history_event_invalid_rssi)
        SignalHistoryEvent.STOPPED -> stringResource(R.string.history_event_stopped)
    }

    val originMs = history.originTimeMs
    val latestMs = history.latestTimeMs
    val timeline = history.timelineAscending()
    val minRssi = history.readings.minOfOrNull { it.rssiDbm }
    val maxRssi = history.readings.maxOfOrNull { it.rssiDbm }
    val latestRssi = history.readings.lastOrNull()?.rssiDbm

    val yMinDbm = minOf(-100, minRssi ?: -100)
    val yMaxDbm = maxOf(-30, maxRssi ?: -30)
    val elapsedSpanSec = if (originMs != null && latestMs != null && latestMs >= originMs) {
        (latestMs - originMs) / 1000L
    } else {
        0L
    }

    val rangeSummary = if (minRssi != null && maxRssi != null && latestRssi != null) {
        stringResource(
            R.string.history_chart_accessibility_with_values,
            trackingText,
            history.readings.size,
            MAX_SIGNAL_HISTORY_READINGS,
            history.missingTimestampsMs.size,
            history.pauseTimestampsMs.size,
            latestRssi,
            minRssi,
            maxRssi,
            elapsedSpanSec
        )
    } else {
        stringResource(
            R.string.history_chart_accessibility_empty,
            trackingText,
            history.missingTimestampsMs.size,
            history.pauseTimestampsMs.size
        )
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (history.pauseTimestampsMs.isEmpty()) {
                    stringResource(
                        R.string.history_counts_format,
                        history.readings.size,
                        MAX_SIGNAL_HISTORY_READINGS,
                        history.missingTimestampsMs.size
                    )
                } else {
                    stringResource(
                        R.string.history_counts_with_pauses_format,
                        history.readings.size,
                        MAX_SIGNAL_HISTORY_READINGS,
                        history.missingTimestampsMs.size,
                        history.pauseTimestampsMs.size
                    )
                },
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = eventText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (timeline.isNotEmpty() && originMs != null && latestMs != null) {
                val lineColor = MaterialTheme.colorScheme.primary
                val gapColor = MaterialTheme.colorScheme.error
                val pauseColor = MaterialTheme.colorScheme.onSurfaceVariant
                val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                val dotEffect = PathEffect.dashPathEffect(floatArrayOf(3f, 6f), 0f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .semantics { contentDescription = rangeSummary }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    ) {
                        val padX = 8.dp.toPx()
                        val padTop = 14.dp.toPx()
                        val padBottom = 10.dp.toPx()
                        val plotW = (size.width - padX * 2).coerceAtLeast(1f)
                        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                        val timeSpan = (latestMs - originMs).coerceAtLeast(1L).toFloat()
                        val dbmSpan = (yMaxDbm - yMinDbm).coerceAtLeast(1).toFloat()

                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = padTop + plotH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(padX, y),
                                end = Offset(padX + plotW, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        fun xFor(ts: Long): Float = if (latestMs == originMs) {
                            padX + plotW / 2f
                        } else {
                            padX + ((ts - originMs).toFloat() / timeSpan).coerceIn(0f, 1f) * plotW
                        }

                        fun yFor(dbm: Int): Float =
                            padTop + ((yMaxDbm - dbm).toFloat() / dbmSpan).coerceIn(0f, 1f) * plotH

                        // Break connecting lines across any missing scan marker so gaps are never interpolated.
                        var prevReadingPoint: Offset? = null
                        timeline.forEach { item ->
                            when (item) {
                                is SignalTimelineItem.Reading -> {
                                    val pt = Offset(xFor(item.reading.seenAtMs), yFor(item.reading.rssiDbm))
                                    if (prevReadingPoint != null) {
                                        drawLine(
                                            color = lineColor,
                                            start = prevReadingPoint!!,
                                            end = pt,
                                            strokeWidth = 2.dp.toPx()
                                        )
                                    }
                                    drawCircle(
                                        color = lineColor,
                                        radius = 4.dp.toPx(),
                                        center = pt
                                    )
                                    prevReadingPoint = pt
                                }
                                is SignalTimelineItem.Missing -> {
                                    prevReadingPoint = null
                                    val x = xFor(item.timestampMs)
                                    drawLine(
                                        color = gapColor,
                                        start = Offset(x, padTop),
                                        end = Offset(x, padTop + plotH),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = dashEffect
                                    )
                                    val cross = 4.dp.toPx()
                                    val cy = padTop + cross
                                    drawLine(gapColor, Offset(x - cross, cy - cross), Offset(x + cross, cy + cross), 1.5.dp.toPx())
                                    drawLine(gapColor, Offset(x - cross, cy + cross), Offset(x + cross, cy - cross), 1.5.dp.toPx())
                                }
                                is SignalTimelineItem.Pause -> {
                                    prevReadingPoint = null
                                    val x = xFor(item.timestampMs)
                                    drawLine(
                                        color = pauseColor,
                                        start = Offset(x, padTop),
                                        end = Offset(x, padTop + plotH),
                                        strokeWidth = 1.5.dp.toPx(),
                                        pathEffect = dotEffect
                                    )
                                    val halfGap = 2.5.dp.toPx()
                                    val barTop = padTop + 1.dp.toPx()
                                    val barBottom = padTop + 9.dp.toPx()
                                    drawLine(pauseColor, Offset(x - halfGap, barTop), Offset(x - halfGap, barBottom), 2.dp.toPx())
                                    drawLine(pauseColor, Offset(x + halfGap, barTop), Offset(x + halfGap, barBottom), 2.dp.toPx())
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.history_axis_dbm_range, yMaxDbm, yMinDbm),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = stringResource(R.string.history_axis_elapsed_span, elapsedSpanSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                timeline.asReversed().take(MAX_RECENT_HISTORY_ROWS).forEach { item ->
                    val elapsedSec = ((item.timestampMs - originMs).coerceAtLeast(0L)) / 1000L
                    when (item) {
                        is SignalTimelineItem.Reading -> {
                            val label = stringResource(
                                R.string.history_entry_reading_format,
                                item.reading.rssiDbm,
                                elapsedSec
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.semantics {
                                    contentDescription = label
                                }
                            )
                        }
                        is SignalTimelineItem.Missing -> {
                            val label = stringResource(R.string.history_entry_missing_format, elapsedSec)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.semantics {
                                    contentDescription = label
                                }
                            )
                        }
                        is SignalTimelineItem.Pause -> {
                            val label = stringResource(R.string.history_entry_pause_format, elapsedSec)
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics {
                                    contentDescription = label
                                }
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.history_fluctuation_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
