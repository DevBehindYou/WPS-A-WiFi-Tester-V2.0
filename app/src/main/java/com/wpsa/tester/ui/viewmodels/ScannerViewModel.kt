package com.wpsa.tester.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.*
import com.wpsa.tester.wifi.BaselineSaveIssue
import com.wpsa.tester.wifi.ConnectedSecurityComparison
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ConnectivityVerifier
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.OuiManufacturerLookup
import com.wpsa.tester.wifi.SaveBaselineResult
import com.wpsa.tester.wifi.ScanBaseline
import com.wpsa.tester.wifi.SignalHistoryEvent
import com.wpsa.tester.wifi.SignalHistoryStartIssue
import com.wpsa.tester.wifi.SignalHistoryStartResult
import com.wpsa.tester.wifi.SignalHistoryState
import com.wpsa.tester.wifi.WifiConnectionReader
import com.wpsa.tester.wifi.createScanBaseline
import com.wpsa.tester.wifi.normalizeValidBssid
import com.wpsa.tester.wifi.recordSignalHistoryScan
import com.wpsa.tester.wifi.scanIdentityKey
import com.wpsa.tester.wifi.startOrResumeSignalHistory
import com.wpsa.tester.wifi.WpsDeviceEvidence
import com.wpsa.tester.wps.WpaSupplicantDetector
import com.wpsa.tester.wps.WpsCapabilities
import com.wpsa.tester.core.logging.AppLogger
import com.wpsa.tester.core.logging.LogLevel
import com.wpsa.tester.data.SettingsRepository
import com.wpsa.tester.root.RootManager
import com.wpsa.tester.root.RootState
import com.wpsa.tester.wifi.WifiInterfaceDetector
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.WifiScanner
import com.wpsa.tester.wps.SupplicantAdapter
import com.wpsa.tester.wps.WpsPinManager
import com.wpsa.tester.wps.WpsState
import javax.inject.Inject

private const val NOT_SEEN_IN_LATEST_SCAN = "Not seen in the latest scan. Showing cached observation."

data class AccessPointDetailsState(
    val network: WifiNetwork,
    val fresh: Boolean,
    val statusMessage: String?,
    val connection: ConnectionSnapshot = ConnectionSnapshot(ConnectionSecurityState.UnavailableOrRedacted),
    val deviceEvidence: WpsDeviceEvidence = WpsDeviceEvidence(),
    val manufacturer: ManufacturerLookupResult = ManufacturerLookupResult.Unknown,
    val duplicateCount: Int = 1,
    val missingInLatestScan: Boolean = false
)

data class ChannelOverlapState(
    val networks: List<WifiNetwork>,
    val fresh: Boolean,
    val statusMessage: String?,
    val capturedAtMs: Long
)

data class MultiBandComparisonState(
    val networks: List<WifiNetwork>,
    val duplicateCounts: Map<String, Int>,
    val fresh: Boolean,
    val statusMessage: String?,
    val capturedAtMs: Long,
    val firstRowNumber: Int? = null,
    val secondRowNumber: Int? = null
)

data class ScannerUiState(
    val isScanning: Boolean = false,
    val networks: List<WifiNetwork> = emptyList(),
    val scanDuplicateCounts: Map<String, Int> = emptyMap(),
    val rootStatus: RootState = RootState.UNKNOWN,
    val activeInterface: String? = null,
    val isWifiEnabled: Boolean = true,
    val isLocationEnabled: Boolean = true,
    val wpsState: WpsState = WpsState.IDLE,
    val targetNetwork: WifiNetwork? = null,
    val selectedNetworkForSheet: WifiNetwork? = null,
    val selectedDetails: AccessPointDetailsState? = null,
    val selectedOverlap: ChannelOverlapState? = null,
    val selectedMultiBand: MultiBandComparisonState? = null,
    val scanBaseline: ScanBaseline? = null,
    val baselineMissingInLatestScan: Boolean = false,
    val baselineSaveIssue: BaselineSaveIssue? = null,
    val signalHistory: SignalHistoryState? = null,
    val signalHistoryStartIssue: SignalHistoryStartIssue? = null,
    val historyTargetMissingInLatestScan: Boolean = false,
    val showPinDialog: Boolean = false,
    val showWpsProgressDialog: Boolean = false,
    val methods: WpsCapabilities? = null,
    val internetValidated: Boolean = false,
    val keepAwake: Boolean = false,
    val fresh: Boolean = false,
    val needsPermission: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class ScannerViewModel @Inject constructor(
    private val rootManager: RootManager,
    private val wifiScanner: WifiScanner,
    private val wifiInterfaceDetector: WifiInterfaceDetector,
    private val supplicantAdapter: SupplicantAdapter,
    private val pinManager: WpsPinManager,
    private val settingsRepository: SettingsRepository,
    private val detector: WpaSupplicantDetector,
    private val verifier: ConnectivityVerifier,
    private val connectionReader: WifiConnectionReader,
    private val manufacturerLookup: OuiManufacturerLookup,
    private val logger: AppLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScannerUiState())
    val uiState: StateFlow<ScannerUiState> = _uiState.asStateFlow()

    private var session: Job? = null
    private var scanning: Job? = null
    private var checking: Job? = null
    private var manufacturerJob: Job? = null
    internal var elapsedRealtimeProvider: () -> Long = { android.os.SystemClock.elapsedRealtime() }

    fun refreshSystemState() {
        if (checking?.isActive == true || session?.isCompleted == false) return
        checking = viewModelScope.launch {
            _uiState.update { it.copy(rootStatus = RootState.CHECKING, methods = null, activeInterface = null) }
            rootManager.checkRoot()
            val root = rootManager.rootState.value
            val methods = if (root == RootState.GRANTED) {
                withTimeoutOrNull(20_000) {
                    refreshInterface()
                    detector.detectWpsCapabilities()
                }
            } else null
            _uiState.update { it.copy(rootStatus = root, methods = methods) }
        }
    }

    fun onResume() {
        manufacturerJob?.cancel()
        val hasPermission = wifiScanner.permitted()
        val blocker = wifiScanner.blocker()
        _uiState.update {
            it.copy(
                isWifiEnabled = wifiScanner.isWifiEnabled(),
                isLocationEnabled = wifiScanner.isLocationEnabled(),
                networks = if (blocker == null) it.networks else emptyList(),
                scanDuplicateCounts = if (blocker == null) it.scanDuplicateCounts else emptyMap(),
                statusMessage = blocker ?: it.statusMessage,
                needsPermission = !hasPermission,
                fresh = false,
                methods = null,
                rootStatus = RootState.UNKNOWN,
                activeInterface = null,
                selectedNetworkForSheet = null,
                selectedDetails = null,
                selectedOverlap = null,
                selectedMultiBand = null,
                scanBaseline = if (hasPermission) it.scanBaseline else null,
                baselineMissingInLatestScan = if (hasPermission) it.baselineMissingInLatestScan else false,
                baselineSaveIssue = if (hasPermission) it.baselineSaveIssue else null,
                signalHistory = if (hasPermission) it.signalHistory else null,
                signalHistoryStartIssue = if (hasPermission) it.signalHistoryStartIssue else null,
                historyTargetMissingInLatestScan = if (hasPermission) it.historyTargetMissingInLatestScan else false,
                showPinDialog = false
            )
        }
        if (blocker == null && session?.isCompleted != false) scanNetworks()
    }

    private suspend fun refreshInterface() {
        val settings = settingsRepository.settings.value
        val iface = if (settings.autoDetectInterface) {
            wifiInterfaceDetector.detectActiveInterface()?.name
        } else {
            settings.manualInterface
        }
        _uiState.update { it.copy(activeInterface = iface) }
    }

    fun scanNetworks() {
        if (scanning?.isActive == true || session?.isCompleted == false) return
        scanning = viewModelScope.launch {
            _uiState.update {
                it.copy(isScanning = true, fresh = false, statusMessage = null,
                    isWifiEnabled = wifiScanner.isWifiEnabled(), isLocationEnabled = wifiScanner.isLocationEnabled())
            }
            val scan = wifiScanner.scan()
            _uiState.update {
                val nextBaseline = if (scan.needsPermission) null else it.scanBaseline
                val baselineMissing = nextBaseline != null && scan.networks.none { candidate ->
                    normalizeValidBssid(candidate.bssid) == nextBaseline.normalizedBssid
                }
                val nextHistory = if (scan.needsPermission) {
                    null
                } else {
                    it.signalHistory?.let { history ->
                        recordSignalHistoryScan(
                            state = history,
                            networks = scan.networks,
                            scanDuplicateCounts = scan.duplicateCounts,
                            fresh = scan.fresh,
                            statusMessage = scan.message,
                            nowElapsedMs = elapsedRealtimeProvider()
                        )
                    }
                }
                val historyMissing = nextHistory != null && scan.networks.none { candidate ->
                    normalizeValidBssid(candidate.bssid) == nextHistory.normalizedBssid
                }
                it.copy(
                    networks = scan.networks,
                    scanDuplicateCounts = if (scan.needsPermission) emptyMap() else scan.duplicateCounts,
                    statusMessage = scan.message,
                    isScanning = false,
                    fresh = scan.fresh,
                    needsPermission = scan.needsPermission,
                    selectedNetworkForSheet = if (scan.needsPermission) null else it.selectedNetworkForSheet,
                    selectedDetails = if (scan.needsPermission) {
                        null
                    } else {
                        updateSelectedDetails(
                            it.selectedDetails, scan.networks, scan.duplicateCounts, scan.fresh, scan.message
                        )
                    },
                    selectedOverlap = if (scan.needsPermission) null else it.selectedOverlap,
                    selectedMultiBand = if (scan.needsPermission) null else it.selectedMultiBand,
                    scanBaseline = nextBaseline,
                    baselineMissingInLatestScan = baselineMissing,
                    baselineSaveIssue = if (scan.needsPermission) null else it.baselineSaveIssue,
                    signalHistory = nextHistory,
                    historyTargetMissingInLatestScan = historyMissing,
                    signalHistoryStartIssue = if (scan.needsPermission) null else it.signalHistoryStartIssue
                )
            }
            logger.log("Scanner", "scan", scan.message)
        }
    }

    private fun matchingNetworks(networks: List<WifiNetwork>, bssid: String): List<WifiNetwork> {
        val normalized = normalizeValidBssid(bssid)
        return if (normalized != null) {
            networks.filter { normalizeValidBssid(it.bssid) == normalized }
        } else {
            networks.filter { it.bssid == bssid }
        }
    }

    private fun duplicateCountFor(
        bssid: String,
        matches: List<WifiNetwork>,
        scanDuplicateCounts: Map<String, Int>
    ): Int {
        if (matches.isEmpty()) return 0
        val recorded = scanDuplicateCounts[scanIdentityKey(bssid)] ?: 1
        return maxOf(matches.size, recorded)
    }

    private fun updateSelectedDetails(
        current: AccessPointDetailsState?,
        networks: List<WifiNetwork>,
        scanDuplicateCounts: Map<String, Int>,
        fresh: Boolean,
        message: String
    ): AccessPointDetailsState? {
        current ?: return null
        val matches = matchingNetworks(networks, current.network.bssid)
        val updated = matches.firstOrNull()
        return if (updated != null) {
            current.copy(
                network = updated,
                fresh = fresh,
                statusMessage = message,
                duplicateCount = duplicateCountFor(updated.bssid, matches, scanDuplicateCounts),
                missingInLatestScan = false
            )
        } else {
            val priorMessage = current.statusMessage
                ?.trim()
                ?.takeIf { it.isNotEmpty() && !it.equals("Scan complete.", ignoreCase = true) }
            current.copy(
                fresh = false,
                statusMessage = priorMessage ?: NOT_SEEN_IN_LATEST_SCAN,
                duplicateCount = 0,
                missingInLatestScan = true
            )
        }
    }

    fun selectNetworkForPbc(network: WifiNetwork) = start(network, null)

    fun openMethodSheet(network: WifiNetwork) {
        _uiState.update { it.copy(selectedNetworkForSheet = network) }
    }

    fun dismissMethodSheet() {
        _uiState.update { it.copy(selectedNetworkForSheet = null) }
    }

    fun openDetails(network: WifiNetwork) {
        manufacturerJob?.cancel()
        val connection = connectionReader.observe()
        val initialMatches = matchingNetworks(_uiState.value.networks, network.bssid)
        val resolvedBssid = initialMatches.firstOrNull()?.bssid ?: network.bssid
        _uiState.update { state ->
            val matches = matchingNetworks(state.networks, network.bssid)
            val current = matches.firstOrNull()
            val evidence = WpsDeviceEvidence(
                rootStatus = state.rootStatus,
                activeInterface = state.activeInterface,
                methodsChecked = state.methods?.checked == true,
                pbcListed = state.methods?.isPbcSupported == true,
                pinListed = state.methods?.isPinSupported == true
            )
            val details = if (current != null) {
                AccessPointDetailsState(
                    network = current,
                    fresh = state.fresh,
                    statusMessage = state.statusMessage,
                    connection = connection,
                    deviceEvidence = evidence,
                    duplicateCount = duplicateCountFor(current.bssid, matches, state.scanDuplicateCounts),
                    missingInLatestScan = false
                )
            } else {
                AccessPointDetailsState(
                    network = network,
                    fresh = false,
                    statusMessage = NOT_SEEN_IN_LATEST_SCAN,
                    connection = connection,
                    deviceEvidence = evidence,
                    duplicateCount = 0,
                    missingInLatestScan = true
                )
            }
            state.copy(
                selectedDetails = details,
                baselineSaveIssue = null,
                signalHistoryStartIssue = null
            )
        }
        manufacturerJob = viewModelScope.launch {
            val resolved = manufacturerLookup.lookup(resolvedBssid)
            _uiState.update { state ->
                val active = state.selectedDetails ?: return@update state
                if (active.network.bssid != resolvedBssid) return@update state
                state.copy(selectedDetails = active.copy(manufacturer = resolved))
            }
        }
    }

    fun saveDetailsBaseline() {
        val details = _uiState.value.selectedDetails ?: return
        when (
            val result = createScanBaseline(
                network = details.network,
                fresh = details.fresh,
                statusMessage = details.statusMessage,
                duplicateCount = details.duplicateCount,
                missingInLatestScan = details.missingInLatestScan,
                nowElapsedMs = elapsedRealtimeProvider()
            )
        ) {
            is SaveBaselineResult.Saved -> {
                _uiState.update {
                    it.copy(
                        scanBaseline = result.baseline,
                        baselineMissingInLatestScan = false,
                        baselineSaveIssue = null
                    )
                }
            }
            is SaveBaselineResult.Rejected -> {
                _uiState.update { it.copy(baselineSaveIssue = result.issue) }
            }
        }
    }

    fun clearBaseline() {
        _uiState.update {
            it.copy(
                scanBaseline = null,
                baselineMissingInLatestScan = false,
                baselineSaveIssue = null
            )
        }
    }

    fun startSignalHistory() {
        val state = _uiState.value
        if (!wifiScanner.permitted() || state.needsPermission) {
            _uiState.update {
                it.copy(
                    selectedDetails = null,
                    selectedNetworkForSheet = null,
                    signalHistory = null,
                    signalHistoryStartIssue = null,
                    historyTargetMissingInLatestScan = false
                )
            }
            return
        }
        val details = state.selectedDetails ?: return
        when (
            val result = startOrResumeSignalHistory(
                existing = state.signalHistory,
                network = details.network,
                fresh = details.fresh,
                statusMessage = details.statusMessage,
                duplicateCount = details.duplicateCount,
                missingInLatestScan = details.missingInLatestScan,
                nowElapsedMs = elapsedRealtimeProvider()
            )
        ) {
            is SignalHistoryStartResult.Started -> {
                val targetMissing = state.networks.none { candidate ->
                    normalizeValidBssid(candidate.bssid) == result.state.normalizedBssid
                }
                _uiState.update {
                    it.copy(
                        signalHistory = result.state,
                        historyTargetMissingInLatestScan = targetMissing,
                        signalHistoryStartIssue = null
                    )
                }
            }
            is SignalHistoryStartResult.Rejected -> {
                _uiState.update { it.copy(signalHistoryStartIssue = result.issue) }
            }
        }
    }

    fun stopSignalHistory() {
        _uiState.update { state ->
            val current = state.signalHistory ?: return@update state
            state.copy(
                signalHistory = current.copy(
                    isTracking = false,
                    lastEvent = SignalHistoryEvent.STOPPED
                ),
                signalHistoryStartIssue = null
            )
        }
    }

    fun clearSignalHistory() {
        _uiState.update {
            it.copy(
                signalHistory = null,
                historyTargetMissingInLatestScan = false,
                signalHistoryStartIssue = null
            )
        }
    }

    fun refreshDetailsConnection() {
        if (_uiState.value.selectedDetails == null) return
        val snapshot = connectionReader.observe()
        _uiState.update { state ->
            val current = state.selectedDetails ?: return@update state
            state.copy(selectedDetails = current.copy(connection = snapshot))
        }
    }

    fun dismissDetails() {
        manufacturerJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDetails = null,
                baselineSaveIssue = null,
                signalHistoryStartIssue = null
            )
        }
    }

    fun openChannelOverlap() {
        val capturedAtMs = elapsedRealtimeProvider()
        _uiState.update { state ->
            state.copy(
                selectedOverlap = ChannelOverlapState(
                    networks = state.networks,
                    fresh = state.fresh,
                    statusMessage = state.statusMessage,
                    capturedAtMs = capturedAtMs
                )
            )
        }
    }

    fun dismissChannelOverlap() {
        _uiState.update { it.copy(selectedOverlap = null) }
    }

    fun openMultiBandComparison() {
        val capturedAtMs = elapsedRealtimeProvider()
        _uiState.update { state ->
            state.copy(
                selectedMultiBand = MultiBandComparisonState(
                    networks = state.networks,
                    duplicateCounts = state.scanDuplicateCounts,
                    fresh = state.fresh,
                    statusMessage = state.statusMessage,
                    capturedAtMs = capturedAtMs
                )
            )
        }
    }

    fun selectMultiBandFirst(rowNumber: Int?) {
        _uiState.update { state ->
            val current = state.selectedMultiBand ?: return@update state
            state.copy(selectedMultiBand = current.copy(firstRowNumber = rowNumber))
        }
    }

    fun selectMultiBandSecond(rowNumber: Int?) {
        _uiState.update { state ->
            val current = state.selectedMultiBand ?: return@update state
            state.copy(selectedMultiBand = current.copy(secondRowNumber = rowNumber))
        }
    }

    fun resetMultiBandSelection() {
        _uiState.update { state ->
            val current = state.selectedMultiBand ?: return@update state
            state.copy(selectedMultiBand = current.copy(firstRowNumber = null, secondRowNumber = null))
        }
    }

    fun dismissMultiBandComparison() {
        _uiState.update { it.copy(selectedMultiBand = null) }
    }

    fun openPinDialog(network: WifiNetwork) {
        _uiState.update {
            it.copy(
                targetNetwork = network,
                showPinDialog = true,
                errorMessage = null
            )
        }
    }

    fun dismissPinDialog() {
        _uiState.update { it.copy(showPinDialog = false) }
    }

    fun confirmPinConnection(pin: String) {
        val network = _uiState.value.targetNetwork ?: return
        if (!pinManager.isValidPin(pin)) {
            _uiState.update { it.copy(errorMessage = "Invalid PIN: Enter a valid 4-digit or 8-digit WPS PIN with correct checksum.") }
            return
        }

        start(network, pin)
    }

    private fun start(network: WifiNetwork, pin: String?) {
        if (session?.isCompleted == false || uiState.value.showWpsProgressDialog) return
        val state = uiState.value
        val settings = settingsRepository.settings.value
        val iface = state.activeInterface
        val capable = if (pin == null) state.methods?.isPbcSupported else state.methods?.isPinSupported
        val allowed = state.rootStatus == RootState.GRANTED && state.methods?.checked == true &&
            capable == true && state.fresh && network in state.networks && network.isWpsAvailable &&
            wifiScanner.blocker() == null && android.os.SystemClock.elapsedRealtime() - network.seenAtMs in 0..60_000L
        _uiState.update {
            it.copy(targetNetwork = network, showPinDialog = false, showWpsProgressDialog = true,
                keepAwake = settings.keepScreenAwake, internetValidated = false, wpsState = WpsState.PREPARING)
        }
        if (!allowed || iface.isNullOrBlank()) {
            _uiState.update { it.copy(wpsState = WpsState.UNSUPPORTED) }
            return
        }

        session = viewModelScope.launch {
            var outcome = WpsState.FAILED
            var submitted = false
            try {
                val previous = verifier.observe()
                val result = withTimeoutOrNull(settings.wpsTimeoutSec.coerceIn(30, 180) * 1000L) {
                    submitted = true
                    val progress = if (pin == null) supplicantAdapter.startPbc(iface, network.bssid)
                        else supplicantAdapter.startPin(iface, network.bssid, pin)
                    var last = WpsState.FAILED
                    progress.collect { event ->
                        ensureActive()
                        last = event
                        if (event !in listOf(WpsState.CONNECTED, WpsState.FAILED, WpsState.CANCELLED,
                                WpsState.UNSUPPORTED, WpsState.TIMED_OUT, WpsState.UNCONFIRMED)) {
                            _uiState.update { it.copy(wpsState = event) }
                        }
                    }
                    if (last != WpsState.OBTAINING_IP && last != WpsState.CONNECTED) return@withTimeoutOrNull last
                    repeat(10) {
                        val link = verifier.observe()
                        if (link?.confirmsNewLink(previous, network.bssid) == true) {
                            _uiState.update { it.copy(internetValidated = link.validated) }
                            return@withTimeoutOrNull WpsState.CONNECTED
                        }
                        delay(500)
                    }
                    WpsState.UNCONFIRMED
                }
                outcome = result ?: WpsState.TIMED_OUT
            } catch (cancelled: CancellationException) {
                outcome = WpsState.CANCELLED
                throw cancelled
            } catch (_: Exception) {
                outcome = WpsState.FAILED
            } finally {
                _uiState.update {
                    it.copy(wpsState = outcome, fresh = false, statusMessage = "Refresh before starting a new session.")
                }
                if (submitted && outcome in listOf(WpsState.CANCELLED, WpsState.TIMED_OUT, WpsState.FAILED)) {
                    withContext(NonCancellable) {
                        withTimeoutOrNull(3000) {
                            try {
                                supplicantAdapter.cancel(iface)
                            } catch (_: Exception) {
                                logger.log("Session", "cancel", "Cleanup unconfirmed", level = LogLevel.WARN)
                            }
                        }
                    }
                }
            }
        }
    }

    fun cancelActiveWps() {
        session?.cancel()
    }

    fun dismissWpsProgressDialog() {
        _uiState.update {
            it.copy(
                showWpsProgressDialog = false,
                targetNetwork = null,
                wpsState = WpsState.IDLE
            )
        }
    }

    fun validatePin(pin: String): Boolean {
        return pinManager.isValidPin(pin)
    }

    fun isChecksumValid(pin: String): Boolean {
        return pinManager.validateChecksum(pin)
    }
}
