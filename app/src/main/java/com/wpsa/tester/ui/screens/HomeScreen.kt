package com.wpsa.tester.ui.screens

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import com.wpsa.tester.R
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.wpsa.tester.root.RootState
import com.wpsa.tester.ui.components.AccessPointDetailsDialog
import com.wpsa.tester.ui.components.ChannelOverlapDialog
import com.wpsa.tester.ui.components.MultiBandComparisonDialog
import com.wpsa.tester.ui.components.TrackedHistoryMissingBanner
import com.wpsa.tester.ui.components.WpsDialog
import com.wpsa.tester.ui.components.WpsMethodSheet
import com.wpsa.tester.ui.components.WpsPinDialog
import com.wpsa.tester.ui.theme.Dimensions
import com.wpsa.tester.ui.theme.MonospaceSmall
import com.wpsa.tester.ui.theme.StatusError
import com.wpsa.tester.ui.theme.StatusSuccess
import com.wpsa.tester.ui.theme.StatusWarning
import com.wpsa.tester.ui.viewmodels.ScannerViewModel
import com.wpsa.tester.wifi.GuidanceKind
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.formatObservationTime
import com.wpsa.tester.wifi.isValidRssi
import com.wpsa.tester.wifi.resolveScannerGuidance

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: ScannerViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val requestLocation = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
    ) { viewModel.onResume() }

    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        viewModel.onResume()
        onPauseOrDispose { }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.WifiTethering,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.scanNetworks() },
                        enabled = !uiState.isScanning
                    ) {
                        if (uiState.isScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh Scan")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Device Readiness Summary Card (§21)
            DeviceReadinessCard(
                rootStatus = uiState.rootStatus,
                isWifiEnabled = uiState.isWifiEnabled,
                activeInterface = uiState.activeInterface,
                methodsChecked = uiState.methods?.checked == true,
                onCheck = viewModel::refreshSystemState
            )

            // Warning: Wi-Fi Disabled Banner
            val scannerGuidance = resolveScannerGuidance(
                isWifiEnabled = uiState.isWifiEnabled,
                needsPermission = uiState.needsPermission,
                isLocationEnabled = uiState.isLocationEnabled,
                isScanning = uiState.isScanning,
                fresh = uiState.fresh,
                hasNetworks = uiState.networks.isNotEmpty()
            )
            AnimatedVisibility(visible = scannerGuidance.primary == GuidanceKind.WIFI_OFF) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimensions.screenPadding, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.WifiOff, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Column {
                                Text("Wi-Fi is turned off", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.guidance_wifi_off), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("Turn On")
                        }
                    }
                }
            }

            // Warning: Location Disabled Banner (Required for Android 10-14 scan results)
            AnimatedVisibility(visible = scannerGuidance.primary == GuidanceKind.LOCATION_OFF) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Dimensions.screenPadding, vertical = 6.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .padding(12.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.LocationOff, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Column {
                                Text(stringResource(R.string.location_services_disabled), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(stringResource(R.string.enable_location_for_wifi), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                            }
                        ) {
                            Text("Enable")
                        }
                    }
                }
            }

            val rawMessage = uiState.statusMessage.orEmpty()
            val message = if (!uiState.fresh && rawMessage.equals("Scan complete.", ignoreCase = true)) {
                stringResource(R.string.cached_or_unverified_result)
            } else {
                rawMessage
            }
            Column(Modifier.padding(horizontal = Dimensions.screenPadding, vertical = 6.dp)) {
                val stackActionButtons = LocalDensity.current.fontScale >= 1.2f
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (stackActionButtons || maxWidth < 340.dp) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("Nearby networks (${uiState.networks.size})", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { viewModel.openChannelOverlap() },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(stringResource(R.string.action_channel_overlap))
                                }
                                TextButton(
                                    onClick = { viewModel.openMultiBandComparison() },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                                ) {
                                    Text(stringResource(R.string.action_compare_bands))
                                }
                            }
                        }
                    } else {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text("Nearby networks (${uiState.networks.size})", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { viewModel.openChannelOverlap() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(stringResource(R.string.action_channel_overlap))
                                }
                                TextButton(
                                    onClick = { viewModel.openMultiBandComparison() },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(stringResource(R.string.action_compare_bands))
                                }
                            }
                        }
                    }
                }
                Text(if (uiState.isScanning) stringResource(R.string.scanning) else message, style = MaterialTheme.typography.bodySmall)
                if (scannerGuidance.primary == GuidanceKind.PERMISSION_MISSING) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.guidance_permission_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = stringResource(R.string.guidance_permission_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Row(Modifier.fillMaxWidth()) {
                                TextButton(modifier = Modifier.weight(1f), onClick = {
                                    requestLocation.launch(arrayOf(
                                        android.Manifest.permission.ACCESS_COARSE_LOCATION,
                                        android.Manifest.permission.ACCESS_FINE_LOCATION
                                    ))
                                }) { Text(stringResource(R.string.grant_permissions)) }
                                TextButton(modifier = Modifier.weight(1f), onClick = {
                                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        android.net.Uri.fromParts("package", context.packageName, null)))
                                }) { Text(stringResource(R.string.open_app_settings)) }
                            }
                        }
                    }
                } else if (scannerGuidance.primary == GuidanceKind.CACHED_RESULTS) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.cached_result_heading),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = stringResource(R.string.guidance_cached_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                if (uiState.scanBaseline != null && uiState.baselineMissingInLatestScan) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = stringResource(R.string.baseline_missing_banner_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = stringResource(R.string.baseline_missing_banner_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            TextButton(onClick = { viewModel.clearBaseline() }) {
                                Text(stringResource(R.string.action_clear_baseline))
                            }
                        }
                    }
                }
                uiState.signalHistory?.let { tracked ->
                    if (uiState.historyTargetMissingInLatestScan) {
                        TrackedHistoryMissingBanner(
                            isTracking = tracked.isTracking,
                            onStop = { viewModel.stopSignalHistory() },
                            onClear = { viewModel.clearSignalHistory() },
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
                if (GuidanceKind.ANDROID_API_UNAVAILABLE in scannerGuidance.notes) {
                    Text(
                        text = stringResource(R.string.guidance_android_api_short),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(horizontal = Dimensions.screenPadding, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(Dimensions.listSpacing)
            ) {
                items(uiState.networks, key = { it.bssid }) { network ->
                    NetworkCard(
                        network = network,
                        onCardClick = { viewModel.openMethodSheet(network) },
                        onDetailsClick = { viewModel.openDetails(network) }
                    )
                }
            }
        }
    }

    // Modal Bottom Sheet for WPS Connection Method Selection
    uiState.selectedNetworkForSheet?.let { network ->
        val enabled = uiState.fresh && network.isWpsAvailable && uiState.methods?.checked == true &&
            uiState.activeInterface != null && uiState.rootStatus == RootState.GRANTED
        WpsMethodSheet(
            allowPbc = enabled && uiState.methods?.isPbcSupported == true,
            allowPin = enabled && uiState.methods?.isPinSupported == true,
            network = network,
            onDismiss = { viewModel.dismissMethodSheet() },
            onSelectPbc = { viewModel.selectNetworkForPbc(it) },
            onSelectPin = { viewModel.openPinDialog(it) }
        )
    }

    // Read-only Access Point Details Dialog (observation and freshness stay tied to the same scan snapshot)
    uiState.selectedDetails?.let { details ->
        AccessPointDetailsDialog(
            network = details.network,
            fresh = details.fresh,
            statusMessage = details.statusMessage,
            connection = details.connection,
            deviceEvidence = details.deviceEvidence,
            manufacturer = details.manufacturer,
            baseline = uiState.scanBaseline,
            selectedDuplicateCount = details.duplicateCount,
            missingInLatestScan = details.missingInLatestScan,
            baselineSaveIssue = uiState.baselineSaveIssue,
            onSaveBaseline = { viewModel.saveDetailsBaseline() },
            onClearBaseline = { viewModel.clearBaseline() },
            signalHistory = uiState.signalHistory,
            signalHistoryStartIssue = uiState.signalHistoryStartIssue,
            onStartSignalHistory = { viewModel.startSignalHistory() },
            onStopSignalHistory = { viewModel.stopSignalHistory() },
            onClearSignalHistory = { viewModel.clearSignalHistory() },
            onRefreshConnection = { viewModel.refreshDetailsConnection() },
            onDismiss = { viewModel.dismissDetails() }
        )
    }

    // Read-only Channel Overlap Dialog (captures one coherent snapshot on open; dismissed on resume)
    uiState.selectedOverlap?.let { overlap ->
        ChannelOverlapDialog(
            networks = overlap.networks,
            fresh = overlap.fresh,
            statusMessage = overlap.statusMessage,
            nowElapsedMs = overlap.capturedAtMs,
            onDismiss = { viewModel.dismissChannelOverlap() }
        )
    }

    // Read-only Multi-band Comparison Dialog (captures one coherent snapshot on open; dismissed on resume)
    uiState.selectedMultiBand?.let { multiBand ->
        MultiBandComparisonDialog(
            networks = multiBand.networks,
            duplicateCounts = multiBand.duplicateCounts,
            fresh = multiBand.fresh,
            statusMessage = multiBand.statusMessage,
            firstRowNumber = multiBand.firstRowNumber,
            secondRowNumber = multiBand.secondRowNumber,
            onSelectFirst = { viewModel.selectMultiBandFirst(it) },
            onSelectSecond = { viewModel.selectMultiBandSecond(it) },
            onReset = { viewModel.resetMultiBandSelection() },
            onDismiss = { viewModel.dismissMultiBandComparison() },
            nowElapsedMs = multiBand.capturedAtMs
        )
    }

    // Active WPS Progression Dialog
    if (uiState.showWpsProgressDialog && uiState.targetNetwork != null) {
        WpsDialog(
            state = uiState.wpsState,
            keepAwake = uiState.keepAwake,
            validated = uiState.internetValidated,
            networkName = uiState.targetNetwork!!.ssid.ifBlank { uiState.targetNetwork!!.bssid },
            onCancel = { viewModel.cancelActiveWps() },
            onDismiss = { viewModel.dismissWpsProgressDialog() }
        )
    }

    // WPS PIN Entry Dialog
    if (uiState.showPinDialog && uiState.targetNetwork != null) {
        WpsPinDialog(
            network = uiState.targetNetwork!!,
            onConnectPin = { pin -> viewModel.confirmPinConnection(pin) },
            onDismiss = { viewModel.dismissPinDialog() },
            validatePin = { viewModel.validatePin(it) },
            validateChecksum = { viewModel.isChecksumValid(it) }
        )
    }
}

@Composable
fun DeviceReadinessCard(
    rootStatus: RootState,
    isWifiEnabled: Boolean,
    activeInterface: String?,
    methodsChecked: Boolean,
    onCheck: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(Dimensions.cardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimensions.screenPadding, vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Device Readiness",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = activeInterface ?: "Interface unknown",
                    style = MonospaceSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Root Status
                val (rootColor, rootText) = when (rootStatus) {
                    RootState.GRANTED -> Pair(StatusSuccess, "Root Granted")
                    RootState.UNKNOWN -> Pair(StatusWarning, "Unchecked")
                    RootState.DENIED -> Pair(StatusError, "Root Denied")
                    RootState.CHECKING -> Pair(StatusWarning, "Checking Root")
                    else -> Pair(MaterialTheme.colorScheme.outline, "Unavailable")
                }
                StatusIndicatorItem(label = "Root", value = rootText, color = rootColor)

                // Wi-Fi Status
                val (wifiColor, wifiText) = if (isWifiEnabled) {
                    Pair(StatusSuccess, "Wi-Fi Active")
                } else {
                    Pair(StatusError, "Wi-Fi Off")
                }
                StatusIndicatorItem(label = "Wi-Fi", value = wifiText, color = wifiColor)

                TextButton(onClick = onCheck, enabled = rootStatus != RootState.CHECKING) {
                    Text(if (methodsChecked) "Recheck WPS" else "Check root")
                }
            }
        }
    }
}

@Composable
fun StatusIndicatorItem(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun NetworkCard(
    network: WifiNetwork,
    onCardClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(Dimensions.cardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onCardClick)
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth()
        ) {
            // Top Row: Signal Icon, SSID, and RSSI
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                val signalColor = when (network.signalStrength) {
                    "Excellent" -> StatusSuccess
                    "Good" -> MaterialTheme.colorScheme.primary
                    "Fair" -> StatusWarning
                    else -> MaterialTheme.colorScheme.error
                }

                Icon(
                    imageVector = Icons.Default.Wifi,
                    contentDescription = "Signal ${network.signalStrength}",
                    tint = signalColor,
                    modifier = Modifier.size(24.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = network.ssid.ifBlank { "<Hidden SSID>" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = network.bssid,
                        style = MonospaceSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = if (isValidRssi(network.rssi)) "${network.rssi} dBm" else stringResource(R.string.unknown),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))

            val unknown = stringResource(R.string.unknown)
            Text("${network.band}  ·  ${network.security}", style = MaterialTheme.typography.bodyMedium)
            val observed = remember(network.seenAtMs, unknown) {
                formatObservationTime(network.seenAtMs) ?: unknown
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${if (network.isWpsAvailable) "WPS advertised" else "WPS not observed"}  ·  Seen $observed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                )
                TextButton(
                    onClick = onDetailsClick,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.action_details))
                }
            }
        }
    }
}
