package com.wpsa.tester.ui.screens

import android.content.Intent
import android.provider.Settings
import com.wpsa.tester.R
import com.wpsa.tester.ui.components.ReportPreview
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wpsa.tester.wifi.GuidanceKind
import com.wpsa.tester.wifi.resolveDiagnosticsGuidance
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import com.wpsa.tester.diagnostics.DeviceDiagnostics
import com.wpsa.tester.diagnostics.DeviceDiagnosticsData
import com.wpsa.tester.ui.components.ConnectionHealthCard
import com.wpsa.tester.ui.components.GuidedRouterReviewCard
import com.wpsa.tester.ui.components.rememberConnectionHealthLabels
import com.wpsa.tester.wifi.ConnectionHealthReader
import com.wpsa.tester.wifi.ConnectionHealthReviewInput
import com.wpsa.tester.wifi.ConnectionHealthSnapshot
import com.wpsa.tester.wifi.RouterReviewItem
import com.wpsa.tester.wifi.formatConnectionHealthReview

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(
    diagnostics: DeviceDiagnostics,
    connectionHealthReader: ConnectionHealthReader? = null,
    onCopyPreview: ((String) -> Unit)? = null
) {
    var preview by remember { mutableStateOf<String?>(null) }
    var previewIsConnectionReview by remember { mutableStateOf(false) }
    preview?.let {
        ReportPreview(
            report = it,
            onCopy = onCopyPreview,
            onDismiss = {
                preview = null
                previewIsConnectionReview = false
            }
        )
    }
    val coroutineScope = rememberCoroutineScope()
    val reviewLabels = rememberConnectionHealthLabels()
    var data by remember { mutableStateOf<DeviceDiagnosticsData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var healthSnapshot by remember { mutableStateOf<ConnectionHealthSnapshot?>(null) }
    var healthPermissionLost by remember { mutableStateOf(false) }
    var confirmedReviewItems by remember { mutableStateOf(emptySet<RouterReviewItem>()) }

    fun checkConnectionHealth() {
        val reader = connectionHealthReader ?: return
        val next = reader.observe()
        healthSnapshot = next
        healthPermissionLost = false
    }

    fun loadDiagnostics() {
        coroutineScope.launch {
            isLoading = true
            try {
                data = diagnostics.gatherDiagnostics()
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                data = null
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(Unit) {
        loadDiagnostics()
    }

    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        if (!isLoading) {
            data?.let { current ->
                data = diagnostics.refreshSystemFlags(current)
            }
        }
        connectionHealthReader?.let { reader ->
            if (!reader.hasFineLocationPermission()) {
                if (healthSnapshot != null) {
                    healthSnapshot = null
                    healthPermissionLost = true
                    if (previewIsConnectionReview) {
                        preview = null
                        previewIsConnectionReview = false
                    }
                }
            } else {
                healthPermissionLost = false
            }
        }
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Device Diagnostics", fontWeight = FontWeight.SemiBold) },
                actions = {
                    IconButton(
                        onClick = {
                            data?.let {
                                previewIsConnectionReview = false
                                preview = it.toMarkdown()
                            }
                        },
                        enabled = data != null
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy all diagnostics")
                    }
                    IconButton(onClick = { loadDiagnostics() }, enabled = !isLoading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh diagnostics")
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading && data == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val state = data
            if (state == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Failed to gather diagnostics. Tap refresh to retry.")
                }
            } else {
                DiagnosticsDetailsContent(
                    state = state,
                    showConnectionHealth = connectionHealthReader != null,
                    healthSnapshot = healthSnapshot,
                    healthPermissionLost = healthPermissionLost,
                    onCheckConnectionHealth = ::checkConnectionHealth,
                    confirmedReviewItems = confirmedReviewItems,
                    onToggleReviewItem = { item, checked ->
                        confirmedReviewItems = if (checked) {
                            confirmedReviewItems + item
                        } else {
                            confirmedReviewItems - item
                        }
                    },
                    onPreviewReview = {
                        previewIsConnectionReview = true
                        preview = formatConnectionHealthReview(
                            input = ConnectionHealthReviewInput(
                                snapshot = healthSnapshot,
                                confirmedItems = confirmedReviewItems,
                                androidApiLevel = state.apiLevel
                            ),
                            labels = reviewLabels
                        )
                    },
                    onResetReview = {
                        confirmedReviewItems = emptySet()
                    },
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize()
                )
            }
        }
    }
}

@Composable
internal fun DiagnosticsDetailsContent(
    state: DeviceDiagnosticsData,
    modifier: Modifier = Modifier,
    showConnectionHealth: Boolean = false,
    healthSnapshot: ConnectionHealthSnapshot? = null,
    healthPermissionLost: Boolean = false,
    onCheckConnectionHealth: () -> Unit = {},
    confirmedReviewItems: Set<RouterReviewItem> = emptySet(),
    onToggleReviewItem: (RouterReviewItem, Boolean) -> Unit = { _, _ -> },
    onPreviewReview: () -> Unit = {},
    onResetReview: () -> Unit = {}
) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val guidanceItems = resolveDiagnosticsGuidance(
            isWifiEnabled = state.isWifiEnabled,
            isLocationEnabled = state.isLocationEnabled,
            isRootGranted = state.isRootGranted,
            activeInterface = state.activeInterface,
            wpaCliPath = state.wpaCliPath,
            pbcSupported = state.pbcSupported,
            pinSupported = state.pinSupported,
            apiLevel = state.apiLevel
        )
        if (guidanceItems.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.compatibility_guidance_heading),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    guidanceItems.forEach { kind ->
                        val body = when (kind) {
                            GuidanceKind.WIFI_OFF -> stringResource(R.string.guidance_wifi_off)
                            GuidanceKind.LOCATION_OFF -> stringResource(R.string.enable_location_for_wifi)
                            GuidanceKind.ANDROID_API_UNAVAILABLE -> stringResource(R.string.guidance_android_api_short)
                            GuidanceKind.DEVICE_EVIDENCE_MISSING -> stringResource(R.string.guidance_device_evidence_missing)
                            else -> null
                        }
                        if (body != null) {
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    if (GuidanceKind.WIFI_OFF in guidanceItems || GuidanceKind.LOCATION_OFF in guidanceItems) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (GuidanceKind.WIFI_OFF in guidanceItems) {
                                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }) {
                                    Text(stringResource(R.string.enable_wifi))
                                }
                            }
                            if (GuidanceKind.LOCATION_OFF in guidanceItems) {
                                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }) {
                                    Text(stringResource(R.string.open_location_settings))
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showConnectionHealth) {
            ConnectionHealthCard(
                snapshot = healthSnapshot,
                permissionLost = healthPermissionLost,
                onCheckConnectionHealth = onCheckConnectionHealth
            )
            GuidedRouterReviewCard(
                confirmedItems = confirmedReviewItems,
                onToggleItem = onToggleReviewItem,
                onPreviewReview = onPreviewReview,
                onResetReview = onResetReview
            )
        }

        ExpandableCard(
            title = "📱 Device & Android OS",
            subtitle = "${state.manufacturer} ${state.model} (Android ${state.osVersion})",
            defaultExpanded = true,
            items = listOf(
                "Manufacturer" to state.manufacturer,
                "Model" to state.model,
                "Brand / Board" to "${state.brand} / ${state.board}",
                "Android Version" to "${state.osVersion} (API ${state.apiLevel})",
                "Security Patch" to state.securityPatch
            )
        )

        ExpandableCard(
            title = "🛡️ Root & SELinux",
            subtitle = if (state.isRootGranted) "Granted (${state.rootVersion ?: "Unknown"})" else "Denied / Unavailable",
            defaultExpanded = true,
            items = listOf(
                "Root Granted" to (if (state.isRootGranted) "Yes (libsu active)" else "No"),
                "Root Provider / Version" to (state.rootVersion ?: "Standard / Auto"),
                "SELinux Mode" to state.seLinuxMode
            )
        )

        ExpandableCard(
            title = "📶 Wi-Fi Subsystem",
            subtitle = "Interface: ${state.activeInterface ?: "Not detected"}",
            defaultExpanded = true,
            items = listOf(
                "Active Interface" to (state.activeInterface ?: "Not detected"),
                "MAC Address" to (state.macAddress ?: "Unknown"),
                "Wi-Fi Hardware Active" to (if (state.isWifiEnabled) "Enabled" else "Disabled"),
                "Location Services" to (if (state.isLocationEnabled) "Active" else "Disabled (Required)")
            )
        )

        ExpandableCard(
            title = "⚙️ Supplicant & Sockets",
            subtitle = "wpa_cli: ${if (!state.isRootGranted) "Unchecked" else if (state.wpaCliPath != null) "Available" else "Missing"}",
            defaultExpanded = true,
            items = listOf(
                "wpa_cli Binary" to (state.wpaCliPath ?: if (state.isRootGranted) "Not found" else "Unchecked"),
                "PBC command listed" to (state.pbcSupported?.toString() ?: "Unknown"),
                "PIN command listed" to (state.pinSupported?.toString() ?: "Unknown"),
                "Candidate directories" to if (state.discoveredSockets.isEmpty()) "None observed" else state.discoveredSockets.joinToString("\n")
            )
        )

        ExpandableCard(
            title = "🛠️ System Shell Commands",
            subtitle = "${state.availableCommands.values.count { it }}/${state.availableCommands.size} available",
            defaultExpanded = false,
            items = state.availableCommands.map { it.key to if (it.value) "Available" else "Not found" }
        )
    }
}

@Composable
fun ExpandableCard(
    title: String,
    subtitle: String,
    defaultExpanded: Boolean = true,
    items: List<Pair<String, String>>
) {
    var expanded by remember { mutableStateOf(defaultExpanded) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(
                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand"
                    )
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(8.dp))

                items.forEach { (label, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(0.45f)
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.55f)
                        )
                    }
                }
            }
        }
    }
}
