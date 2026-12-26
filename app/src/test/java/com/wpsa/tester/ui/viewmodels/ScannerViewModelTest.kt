package com.wpsa.tester.ui.viewmodels

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceTimeBy
import com.wpsa.tester.wifi.ScanSnapshot
import com.wpsa.tester.wps.WpaSupplicantDetector
import com.wpsa.tester.wps.WpsCapabilities
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import com.wpsa.tester.core.logging.AppLogger
import com.wpsa.tester.data.AppSettings
import com.wpsa.tester.data.SettingsRepository
import com.wpsa.tester.root.RootManager
import com.wpsa.tester.root.RootState
import com.wpsa.tester.root.SuCommandExecutor
import com.wpsa.tester.wifi.ConnectedSecurityComparison
import com.wpsa.tester.wifi.ConnectionSecurityState
import com.wpsa.tester.wifi.ConnectionSnapshot
import com.wpsa.tester.wifi.ManufacturerLookupResult
import com.wpsa.tester.wifi.OuiManufacturerLookup
import com.wpsa.tester.wifi.WIFI_SECURITY_PSK
import com.wpsa.tester.wifi.WIFI_SECURITY_SAE
import com.wpsa.tester.wifi.WifiConnectionReader
import com.wpsa.tester.wifi.compareConnectionSecurity
import com.wpsa.tester.wifi.WifiInterface
import com.wpsa.tester.wifi.WifiInterfaceDetector
import com.wpsa.tester.wifi.WifiNetwork
import com.wpsa.tester.wifi.WifiScanner
import com.wpsa.tester.wps.SupplicantAdapter
import com.wpsa.tester.wps.WpsPinManager
import com.wpsa.tester.wps.WpsState

@OptIn(ExperimentalCoroutinesApi::class)
class ScannerViewModelTest {

    private val detector = mock(WpaSupplicantDetector::class.java)
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var rootManager: RootManager
    private lateinit var wifiScanner: WifiScanner
    private lateinit var wifiInterfaceDetector: WifiInterfaceDetector
    private lateinit var supplicantAdapter: SupplicantAdapter
    private lateinit var pinManager: WpsPinManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var connectionReader: WifiConnectionReader
    private lateinit var manufacturerLookup: OuiManufacturerLookup
    private lateinit var logger: AppLogger
    private lateinit var viewModel: ScannerViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        rootManager = mock(RootManager::class.java)
        wifiScanner = mock(WifiScanner::class.java)
        wifiInterfaceDetector = mock(WifiInterfaceDetector::class.java)
        supplicantAdapter = mock(SupplicantAdapter::class.java)
        val executor = mock(SuCommandExecutor::class.java)
        logger = AppLogger()
        pinManager = WpsPinManager(executor, logger)
        settingsRepository = mock(SettingsRepository::class.java)
        connectionReader = mock(WifiConnectionReader::class.java)
        manufacturerLookup = mock(OuiManufacturerLookup::class.java)

        `when`(rootManager.rootState).thenReturn(MutableStateFlow(RootState.GRANTED))
        `when`(wifiScanner.isWifiEnabled()).thenReturn(true)
        `when`(wifiScanner.isLocationEnabled()).thenReturn(true)
        `when`(settingsRepository.settings).thenReturn(MutableStateFlow(AppSettings()))
        `when`(connectionReader.observe()).thenReturn(
            ConnectionSnapshot(ConnectionSecurityState.Disconnected, checkedAtMs = 1_000L)
        )
        kotlinx.coroutines.runBlocking {
            `when`(manufacturerLookup.lookup(org.mockito.ArgumentMatchers.any()))
                .thenReturn(ManufacturerLookupResult.Unknown)
        }

        viewModel = ScannerViewModel(
            rootManager = rootManager,
            wifiScanner = wifiScanner,
            wifiInterfaceDetector = wifiInterfaceDetector,
            supplicantAdapter = supplicantAdapter,
            pinManager = pinManager,
            settingsRepository = settingsRepository,
            detector = detector,
            verifier = mock(com.wpsa.tester.wifi.ConnectivityVerifier::class.java),
            connectionReader = connectionReader,
            manufacturerLookup = manufacturerLookup,
            logger = logger
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun testInitialState() {
        val state = viewModel.uiState.value
        assertNotNull(state)
        assertEquals(WpsState.IDLE, state.wpsState)
        assertFalse(state.isScanning)
        assertNull(state.targetNetwork)
    }

    @Test
    fun testSelectNetworkForPbc() = runTest(testDispatcher) {
        val network = WifiNetwork(
            ssid = "TestRouter",
            bssid = "00:11:22:33:44:55",
            capabilities = "[WPS]",
            rssi = -50,
            frequency = 2412,
            isWpsAvailable = true
        )

        viewModel.selectNetworkForPbc(network)

        val state = viewModel.uiState.value
        assertEquals(network, state.targetNetwork)
        assertTrue(state.showWpsProgressDialog)
        assertEquals(WpsState.UNSUPPORTED, state.wpsState)
        org.mockito.Mockito.verifyNoInteractions(supplicantAdapter)
    }

    @Test
    fun testPinValidation() {
        assertTrue(viewModel.validatePin("12345670"))
        assertTrue(viewModel.validatePin("1234"))
        assertFalse(viewModel.validatePin("12345"))
        assertFalse(viewModel.validatePin("12345678"))
    }
    private suspend fun simulateSession() {
        val network = WifiNetwork("Fixture", "00:11:22:33:44:55", "[WPS]", -50, 2412, true)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(network), "Fixture", true))
        `when`(wifiInterfaceDetector.detectActiveInterface()).thenReturn(WifiInterface("mock"))
        `when`(detector.detectWpsCapabilities()).thenReturn(WpsCapabilities(true, false, checked = true))
        `when`(supplicantAdapter.startPbc("mock", network.bssid)).thenReturn(flow {
            emit(WpsState.WAITING_FOR_ROUTER)
            delay(200_000)
            emit(WpsState.CONNECTED)
        })
        viewModel.refreshSystemState()
        viewModel.scanNetworks()
        testDispatcher.scheduler.runCurrent()
        viewModel.selectNetworkForPbc(network)
        testDispatcher.scheduler.runCurrent()
        assertEquals(WpsState.WAITING_FOR_ROUTER, viewModel.uiState.value.wpsState)
    }

    @Test fun cancellationIgnoresLateResults() = runTest(testDispatcher) {
        simulateSession()
        viewModel.cancelActiveWps()
        runCurrent()
        assertEquals(WpsState.CANCELLED, viewModel.uiState.value.wpsState)
        viewModel.dismissWpsProgressDialog()
        advanceTimeBy(250_000)
        assertEquals(WpsState.IDLE, viewModel.uiState.value.wpsState)
        org.mockito.Mockito.verify(supplicantAdapter).cancel("mock")
    }

    @Test fun settingsDeadlineStopsObservation() = runTest(testDispatcher) {
        `when`(settingsRepository.settings).thenReturn(MutableStateFlow(AppSettings(wpsTimeoutSec = 30)))
        simulateSession()
        advanceTimeBy(30_001)
        assertEquals(WpsState.TIMED_OUT, viewModel.uiState.value.wpsState)
        org.mockito.Mockito.verify(supplicantAdapter).cancel("mock")
    }

    @Test fun openDetailsReusesCachedScanWithoutRootOrNewScan() = runTest(testDispatcher) {
        val cached = WifiNetwork(
            ssid = "CachedRouter",
            bssid = "02:00:00:00:00:10",
            capabilities = "[RSN-SAE-CCMP][ESS]",
            rssi = -62,
            frequency = 5955,
            isWpsAvailable = false,
            seenAtMs = 1_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_160MHZ
        )
        val staleMessage = "Scan declined or throttled. Showing cached results."
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(cached), staleMessage, fresh = false))

        viewModel.scanNetworks()
        runCurrent()
        org.mockito.Mockito.clearInvocations(rootManager, wifiScanner, supplicantAdapter)

        viewModel.openDetails(cached)
        val opened = viewModel.uiState.value
        assertEquals(cached, opened.selectedDetails?.network)
        assertFalse(opened.selectedDetails?.fresh ?: true)
        assertEquals(staleMessage, opened.selectedDetails?.statusMessage)
        org.mockito.Mockito.verifyNoInteractions(rootManager, wifiScanner, supplicantAdapter)

        viewModel.dismissDetails()
        assertNull(viewModel.uiState.value.selectedDetails)
    }

    @Test fun scanOmittingSelectedCachedApKeepsDetailsMarkedCached() = runTest(testDispatcher) {
        val selected = WifiNetwork(
            ssid = "EarlierAP",
            bssid = "02:00:00:00:00:20",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -65,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 1_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        val other = selected.copy(ssid = "OtherAP", bssid = "02:00:00:00:00:21", rssi = -52, seenAtMs = 5_000L)
        val cachedMessage = "Scan declined or throttled. Showing cached results."
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(selected), cachedMessage, fresh = false))
            .thenReturn(ScanSnapshot(listOf(other), "Scan complete.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(selected)

        viewModel.scanNetworks()
        runCurrent()

        val details = viewModel.uiState.value.selectedDetails
        assertNotNull(details)
        assertEquals(selected, details?.network)
        assertFalse(details?.fresh ?: true)
        assertEquals(cachedMessage, details?.statusMessage)
        assertTrue(viewModel.uiState.value.fresh)
    }

    @Test fun scanOmittingPreviouslyFreshApMarksDetailsCached() = runTest(testDispatcher) {
        val selected = WifiNetwork(
            ssid = "VanishedAP",
            bssid = "02:00:00:00:00:22",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -58,
            frequency = 2412,
            isWpsAvailable = false,
            seenAtMs = 2_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(selected), "Scan complete.", fresh = true))
            .thenReturn(ScanSnapshot(emptyList(), "Scan complete. No nearby networks found.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(selected)
        assertTrue(viewModel.uiState.value.selectedDetails?.fresh == true)

        viewModel.scanNetworks()
        runCurrent()

        val details = viewModel.uiState.value.selectedDetails
        assertNotNull(details)
        assertEquals(selected, details?.network)
        assertFalse(details?.fresh ?: true)
        assertEquals("Not seen in the latest scan. Showing cached observation.", details?.statusMessage)
    }

    @Test fun scanUpdatingSelectedApUpdatesObservationAndFreshnessTogether() = runTest(testDispatcher) {
        val earlier = WifiNetwork(
            ssid = "LabAP",
            bssid = "02:00:00:00:00:23",
            capabilities = "[RSN-SAE-CCMP][ESS]",
            rssi = -70,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 1_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_40MHZ
        )
        val refreshed = earlier.copy(
            rssi = -51,
            seenAtMs = 9_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(earlier), "Scan includes cached results.", fresh = false))
            .thenReturn(ScanSnapshot(listOf(refreshed), "Scan complete.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(earlier)

        viewModel.scanNetworks()
        runCurrent()

        val details = viewModel.uiState.value.selectedDetails
        assertEquals(refreshed, details?.network)
        assertTrue(details?.fresh == true)
        assertEquals("Scan complete.", details?.statusMessage)
    }

    @Test fun openDetailsFromOlderCardAbsentInNewerScanMarksDetailsCached() = runTest(testDispatcher) {
        val older = WifiNetwork(
            ssid = "OldCardAP",
            bssid = "02:00:00:00:00:30",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -68,
            frequency = 2412,
            isWpsAvailable = false,
            seenAtMs = 1_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val other = older.copy(ssid = "NewScanAP", bssid = "02:00:00:00:00:31", rssi = -50, seenAtMs = 8_000L)
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(older), "Scan includes cached results.", fresh = false))
            .thenReturn(ScanSnapshot(listOf(other), "Scan complete.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.scanNetworks()
        runCurrent()

        viewModel.openDetails(older)
        val details = viewModel.uiState.value.selectedDetails
        assertNotNull(details)
        assertEquals(older, details?.network)
        assertFalse(details?.fresh ?: true)
        assertEquals("Not seen in the latest scan. Showing cached observation.", details?.statusMessage)
        assertTrue(viewModel.uiState.value.fresh)
    }

    @Test fun openDetailsFromOlderCardResolvesLatestObservationByBssid() = runTest(testDispatcher) {
        val older = WifiNetwork(
            ssid = "SameBssidAP",
            bssid = "02:00:00:00:00:32",
            capabilities = "[RSN-SAE-CCMP][ESS]",
            rssi = -68,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 1_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_40MHZ
        )
        val refreshed = older.copy(
            rssi = -50,
            seenAtMs = 8_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(older), "Scan includes cached results.", fresh = false))
            .thenReturn(ScanSnapshot(listOf(refreshed), "Scan complete.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.scanNetworks()
        runCurrent()

        viewModel.openDetails(older)
        val details = viewModel.uiState.value.selectedDetails
        assertEquals(refreshed, details?.network)
        assertTrue(details?.fresh == true)
        assertEquals("Scan complete.", details?.statusMessage)
    }

    @Test fun refreshDetailsConnectionAfterSwitchFromApAToApBClearsMatchedMode() = runTest(testDispatcher) {
        val apA = WifiNetwork(
            ssid = "MixedAP",
            bssid = "AA:BB:CC:DD:EE:01",
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]",
            rssi = -56,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 4_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        val apB = apA.copy(bssid = "AA:BB:CC:DD:EE:02", rssi = -60)
        val onApA = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_SAE),
            checkedAtMs = 4_100L
        )
        val onApB = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:02", WIFI_SECURITY_PSK),
            checkedAtMs = 5_500L
        )
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA, apB), "Scan includes cached results.", fresh = false))
        `when`(connectionReader.observe()).thenReturn(onApA, onApB)

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apA)
        val initial = viewModel.uiState.value.selectedDetails!!
        assertEquals(onApA, initial.connection)
        assertEquals(
            ConnectedSecurityComparison.Matched("WPA3 (SAE)"),
            compareConnectionSecurity(initial.network.bssid, initial.connection.state, sdkInt = 34)
        )

        org.mockito.Mockito.clearInvocations(rootManager, wifiScanner, supplicantAdapter)
        viewModel.refreshDetailsConnection()

        val refreshed = viewModel.uiState.value.selectedDetails!!
        assertEquals(onApB, refreshed.connection)
        assertEquals(5_500L, refreshed.connection.checkedAtMs)
        assertEquals(
            ConnectedSecurityComparison.DifferentAccessPoint,
            compareConnectionSecurity(refreshed.network.bssid, refreshed.connection.state, sdkInt = 34)
        )
        assertEquals(apA, refreshed.network)
        assertFalse(refreshed.fresh)
        assertEquals("Scan includes cached results.", refreshed.statusMessage)
        org.mockito.Mockito.verifyNoInteractions(rootManager, wifiScanner, supplicantAdapter)

        viewModel.dismissDetails()
        assertNull(viewModel.uiState.value.selectedDetails)
    }

    @Test fun refreshDetailsConnectionAfterDisconnectClearsMatchedMode() = runTest(testDispatcher) {
        val apA = WifiNetwork(
            ssid = "MixedAP",
            bssid = "AA:BB:CC:DD:EE:01",
            capabilities = "[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]",
            rssi = -56,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 4_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        val onApA = ConnectionSnapshot(
            state = ConnectionSecurityState.Connected("aa:bb:cc:dd:ee:01", WIFI_SECURITY_SAE),
            checkedAtMs = 4_100L
        )
        val disconnected = ConnectionSnapshot(ConnectionSecurityState.Disconnected, checkedAtMs = 6_000L)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA), "Scan complete.", fresh = true))
        `when`(connectionReader.observe()).thenReturn(onApA, disconnected)

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apA)
        assertEquals(
            ConnectedSecurityComparison.Matched("WPA3 (SAE)"),
            compareConnectionSecurity(apA.bssid, viewModel.uiState.value.selectedDetails!!.connection.state, sdkInt = 34)
        )

        viewModel.refreshDetailsConnection()
        val refreshed = viewModel.uiState.value.selectedDetails!!
        assertEquals(disconnected, refreshed.connection)
        assertEquals(
            ConnectedSecurityComparison.Disconnected,
            compareConnectionSecurity(apA.bssid, refreshed.connection.state, sdkInt = 34)
        )
        assertEquals(apA, refreshed.network)
        assertTrue(refreshed.fresh)
    }

    @Test fun onResumeClearsSelectedDetailsWhenBlocked() {
        val network = WifiNetwork(
            ssid = "BlockedRouter",
            bssid = "02:00:00:00:00:11",
            capabilities = "[ESS]",
            rssi = -70,
            frequency = 2437,
            isWpsAvailable = false
        )
        `when`(wifiScanner.blocker()).thenReturn("Allow precise location in App settings to scan for Wi-Fi.")
        `when`(wifiScanner.permitted()).thenReturn(false)

        viewModel.openDetails(network)
        assertEquals(network, viewModel.uiState.value.selectedDetails?.network)

        viewModel.onResume()
        assertNull(viewModel.uiState.value.selectedDetails)
        assertTrue(viewModel.uiState.value.networks.isEmpty())
    }

    @Test fun revokedPermissionOnResumeClearsCachedDataAndSetsPermissionGuidance() = runTest(testDispatcher) {
        val network = WifiNetwork(
            ssid = "OfficeAP",
            bssid = "02:00:00:00:00:44",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -55,
            frequency = 5180,
            isWpsAvailable = true,
            seenAtMs = 5_000L
        )
        `when`(wifiScanner.blocker()).thenReturn(null)
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(network), "Scan complete.", fresh = true))

        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(network)
        assertTrue(viewModel.uiState.value.fresh)
        assertNotNull(viewModel.uiState.value.selectedDetails)

        // Simulate user revoking precise location in Settings and returning to app.
        val blockerMsg = "Allow precise location in App settings to scan for Wi-Fi."
        `when`(wifiScanner.blocker()).thenReturn(blockerMsg)
        `when`(wifiScanner.permitted()).thenReturn(false)

        viewModel.onResume()
        val state = viewModel.uiState.value
        assertTrue(state.needsPermission)
        assertFalse(state.fresh)
        assertTrue(state.networks.isEmpty())
        assertNull(state.selectedDetails)
        assertEquals(blockerMsg, state.statusMessage)
    }

    @Test fun returningFromSettingsWithCachedScanNeverUpgradesCachedToFresh() = runTest(testDispatcher) {
        val cached = WifiNetwork(
            ssid = "CachedAP",
            bssid = "02:00:00:00:00:45",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -64,
            frequency = 2412,
            isWpsAvailable = true,
            seenAtMs = 1_000L
        )
        `when`(wifiScanner.blocker()).thenReturn(null)
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.isWifiEnabled()).thenReturn(true)
        `when`(wifiScanner.isLocationEnabled()).thenReturn(true)
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(cached), "Scan complete.", fresh = true))
            .thenReturn(ScanSnapshot(listOf(cached), "Scan declined or throttled. Showing cached results.", fresh = false))

        viewModel.scanNetworks()
        runCurrent()
        assertTrue(viewModel.uiState.value.fresh)

        // Return from Settings before next scan finishes: fresh drops to false immediately.
        viewModel.onResume()
        assertFalse(viewModel.uiState.value.fresh)
        assertEquals(listOf(cached), viewModel.uiState.value.networks)

        runCurrent()
        val afterReturn = viewModel.uiState.value
        assertFalse(afterReturn.fresh)
        assertEquals("Scan declined or throttled. Showing cached results.", afterReturn.statusMessage)
        assertEquals(listOf(cached), afterReturn.networks)
    }

    @Test fun openDetailsCapturesPassiveDeviceEvidenceWithoutCallingRoot() = runTest(testDispatcher) {
        val network = WifiNetwork(
            ssid = "EvidenceAP",
            bssid = "02:00:00:00:00:46",
            capabilities = "[WPA2-PSK-CCMP][WPS][ESS]",
            rssi = -59,
            frequency = 5180,
            isWpsAvailable = true,
            seenAtMs = 3_000L
        )
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(network), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        org.mockito.Mockito.clearInvocations(rootManager)

        viewModel.openDetails(network)
        val evidence = viewModel.uiState.value.selectedDetails?.deviceEvidence
        assertEquals(com.wpsa.tester.root.RootState.UNKNOWN, evidence?.rootStatus)
        assertFalse(evidence?.methodsChecked ?: true)
        org.mockito.Mockito.verifyNoInteractions(rootManager)
    }

    @Test fun openDetailsResolvesManufacturerAndIgnoresStaleLookup() = runTest(testDispatcher) {
        val apA = WifiNetwork(
            ssid = "FirstAP",
            bssid = "00:1A:2B:00:00:01",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -55,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 2_000L
        )
        val apB = apA.copy(ssid = "SecondAP", bssid = "00:1A:2B:30:00:02")
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA, apB), "Scan complete.", fresh = true))
        `when`(manufacturerLookup.lookup(apA.bssid)).thenAnswer {
            kotlinx.coroutines.runBlocking {
                delay(500)
                ManufacturerLookupResult.Known("StaleCorp")
            }
        }
        `when`(manufacturerLookup.lookup(apB.bssid)).thenReturn(ManufacturerLookupResult.Known("CurrentCorp"))

        viewModel.scanNetworks()
        runCurrent()

        viewModel.openDetails(apA)
        viewModel.openDetails(apB)
        runCurrent()

        assertEquals(apB.bssid, viewModel.uiState.value.selectedDetails?.network?.bssid)
        assertEquals(
            ManufacturerLookupResult.Known("CurrentCorp"),
            viewModel.uiState.value.selectedDetails?.manufacturer
        )
    }

    @Test fun baselineSurvivesCloseRefreshReopenTracksMissingAndClearsOnPermissionLoss() = runTest(testDispatcher) {
        viewModel.elapsedRealtimeProvider = { 10_000L }
        val baseAp = WifiNetwork(
            ssid = "CompareAP",
            bssid = "AA:BB:CC:DD:EE:30",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -65,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 1_000L
        )
        val newerAp = baseAp.copy(rssi = -57, seenAtMs = 2_000L, isWpsAvailable = true)
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)
        `when`(wifiScanner.scan())
            .thenReturn(ScanSnapshot(listOf(baseAp), "Scan complete.", fresh = true))
            .thenReturn(ScanSnapshot(listOf(newerAp), "Scan complete.", fresh = true))
            .thenReturn(ScanSnapshot(emptyList(), "Scan complete.", fresh = true))
            .thenReturn(ScanSnapshot(emptyList(), "Allow precise location.", fresh = false, needsPermission = true))

        // Initial fresh scan -> open Details -> save baseline -> close Details
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(baseAp)
        runCurrent()
        viewModel.saveDetailsBaseline()
        val saved = viewModel.uiState.value.scanBaseline
        assertNotNull(saved)
        assertEquals("aa:bb:cc:dd:ee:30", saved?.normalizedBssid)
        viewModel.dismissDetails()
        assertEquals(saved, viewModel.uiState.value.scanBaseline)

        // Refresh Networks with newer scan -> reopen Details -> baseline still present and matches newer observation
        viewModel.scanNetworks()
        runCurrent()
        assertFalse(viewModel.uiState.value.baselineMissingInLatestScan)
        viewModel.openDetails(newerAp)
        runCurrent()
        assertEquals(saved, viewModel.uiState.value.scanBaseline)
        assertEquals(2_000L, viewModel.uiState.value.selectedDetails?.network?.seenAtMs)

        // Subsequent fresh scan omits the AP -> baseline stays saved and is marked missing
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(saved, viewModel.uiState.value.scanBaseline)
        assertTrue(viewModel.uiState.value.baselineMissingInLatestScan)
        assertTrue(viewModel.uiState.value.selectedDetails?.missingInLatestScan == true)

        // In-flight scan reports needsPermission -> baseline cleared
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.scanBaseline)
        assertFalse(viewModel.uiState.value.baselineMissingInLatestScan)

        // Re-save baseline on fresh scan, then lose permission on onResume -> baseline cleared
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(baseAp), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(baseAp)
        runCurrent()
        viewModel.saveDetailsBaseline()
        assertNotNull(viewModel.uiState.value.scanBaseline)

        `when`(wifiScanner.permitted()).thenReturn(false)
        `when`(wifiScanner.blocker()).thenReturn("Allow precise location.")
        viewModel.onResume()
        assertNull(viewModel.uiState.value.scanBaseline)
        assertFalse(viewModel.uiState.value.baselineMissingInLatestScan)
    }

    @Test fun duplicateBssidCannotBeSavedAsBaselineAndClearResetsWithoutScan() = runTest(testDispatcher) {
        val dupA = WifiNetwork(
            ssid = "DupNet",
            bssid = "AA:BB:CC:DD:EE:40",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -60,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 1_000L
        )
        val dupB = dupA.copy(bssid = "aa:bb:cc:dd:ee:40", rssi = -68)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(dupA, dupB), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(dupA)
        runCurrent()
        assertEquals(2, viewModel.uiState.value.selectedDetails?.duplicateCount)

        viewModel.saveDetailsBaseline()
        assertNull(viewModel.uiState.value.scanBaseline)
        assertEquals(
            com.wpsa.tester.wifi.BaselineSaveIssue.DUPLICATE_OBSERVATION,
            viewModel.uiState.value.baselineSaveIssue
        )

        // Explicit clear does not trigger a scan or call root
        org.mockito.Mockito.clearInvocations(wifiScanner, rootManager)
        viewModel.clearBaseline()
        assertNull(viewModel.uiState.value.scanBaseline)
        assertNull(viewModel.uiState.value.baselineSaveIssue)
        org.mockito.Mockito.verifyNoInteractions(wifiScanner, rootManager)
    }

    @Test fun deduplicatedSnapshotWithPreservedDuplicateCountRejectsBaselineSave() = runTest(testDispatcher) {
        viewModel.elapsedRealtimeProvider = { 10_000L }
        val singleVisible = WifiNetwork(
            ssid = "MixedDupAP",
            bssid = "AA:BB:CC:DD:EE:45",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -59,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 2_000L
        )
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(
                networks = listOf(singleVisible),
                message = "Scan complete.",
                fresh = true,
                duplicateCounts = mapOf("aa:bb:cc:dd:ee:45" to 2)
            )
        )
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.networks.size)

        viewModel.openDetails(singleVisible)
        runCurrent()
        assertEquals(2, viewModel.uiState.value.selectedDetails?.duplicateCount)

        viewModel.saveDetailsBaseline()
        assertNull(viewModel.uiState.value.scanBaseline)
        assertEquals(
            com.wpsa.tester.wifi.BaselineSaveIssue.DUPLICATE_OBSERVATION,
            viewModel.uiState.value.baselineSaveIssue
        )
    }

    @Test fun channelOverlapCapturesCoherentSnapshotReopensWithFreshAgeAndClearsOnPermissionLoss() = runTest(testDispatcher) {
        val older = WifiNetwork(
            ssid = "OldAP",
            bssid = "AA:BB:CC:DD:EE:71",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -65,
            frequency = 2412,
            isWpsAvailable = false,
            seenAtMs = 4_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val newer = WifiNetwork(
            ssid = "NewAP",
            bssid = "AA:BB:CC:DD:EE:72",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -55,
            frequency = 5180,
            isWpsAvailable = false,
            seenAtMs = 11_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )

        var nowMs = 9_000L
        viewModel.elapsedRealtimeProvider = { nowMs }
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(older), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()

        // During an in-flight scan at 10,000 ms, open Channel overlap and verify snapshot stays coherent when the scan completes at 11,000 ms.
        var openedDuringScan: ChannelOverlapState? = null
        `when`(wifiScanner.scan()).thenAnswer {
            assertTrue(viewModel.uiState.value.isScanning)
            assertFalse(viewModel.uiState.value.fresh)
            assertEquals(listOf(older), viewModel.uiState.value.networks)
            nowMs = 10_000L
            viewModel.openChannelOverlap()
            openedDuringScan = viewModel.uiState.value.selectedOverlap
            nowMs = 11_000L
            ScanSnapshot(listOf(newer), "Scan complete.", fresh = true)
        }
        viewModel.scanNetworks()
        runCurrent()

        val opened = openedDuringScan!!
        assertEquals(10_000L, opened.capturedAtMs)
        assertFalse(opened.fresh)
        assertNull(opened.statusMessage)
        assertEquals(listOf(older), opened.networks)
        assertEquals(opened, viewModel.uiState.value.selectedOverlap)
        assertEquals(listOf(newer), viewModel.uiState.value.networks)

        // Dismiss and reopen at 12,000 ms -> newer observation is fresh with age 1 second.
        viewModel.dismissChannelOverlap()
        assertNull(viewModel.uiState.value.selectedOverlap)
        nowMs = 12_000L
        viewModel.openChannelOverlap()
        val reopened = viewModel.uiState.value.selectedOverlap!!
        assertEquals(12_000L, reopened.capturedAtMs)
        assertTrue(reopened.fresh)
        val analyzed = com.wpsa.tester.wifi.analyzeChannelOverlap(
            networks = reopened.networks,
            fresh = reopened.fresh,
            statusMessage = reopened.statusMessage,
            nowElapsedMs = reopened.capturedAtMs,
            sdkInt = 34
        )
        assertTrue(analyzed.snapshotFresh)
        val entry = analyzed.bandGroups.single().entries.single()
        assertTrue(entry.isFresh)
        assertEquals(1L, entry.observationAgeSeconds)

        // Permission loss on resume dismisses Channel overlap and clears old results before refreshing.
        `when`(wifiScanner.permitted()).thenReturn(false)
        `when`(wifiScanner.blocker()).thenReturn("Allow precise location in App settings to scan for Wi-Fi.")
        viewModel.onResume()
        assertNull(viewModel.uiState.value.selectedOverlap)
        assertTrue(viewModel.uiState.value.networks.isEmpty())
        assertTrue(viewModel.uiState.value.needsPermission)

        // Reopening after permission loss shows empty state with zero old data.
        viewModel.openChannelOverlap()
        assertTrue(viewModel.uiState.value.selectedOverlap!!.networks.isEmpty())

        // Also verify in-flight scan returning needsPermission clears an open overlap dialog.
        org.mockito.Mockito.doReturn(
            ScanSnapshot(emptyList(), "Permission denied.", fresh = false, needsPermission = true)
        ).`when`(wifiScanner).scan()
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.selectedOverlap)
        assertTrue(viewModel.uiState.value.networks.isEmpty())
    }

    @Test fun signalHistoryTracksExistingScansSurvivesReopenClearsOnTargetChangeAndPermissionLoss() = runTest(testDispatcher) {
        var nowMs = 10_000L
        viewModel.elapsedRealtimeProvider = { nowMs }
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)

        val apA = WifiNetwork(
            ssid = "SharedName",
            bssid = "AA:BB:CC:DD:EE:81",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -60,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 9_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val apASameNameImpostor = apA.copy(bssid = "AA:BB:CC:DD:EE:82", rssi = -42, seenAtMs = 19_000L)
        val apAWeak = apA.copy(bssid = "aa:bb:cc:dd:ee:81", rssi = -96, seenAtMs = 29_000L)

        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()

        viewModel.openDetails(apA)
        runCurrent()
        // Starting history checks permission only — no scan or root calls.
        org.mockito.Mockito.clearInvocations(wifiScanner, rootManager)
        viewModel.startSignalHistory()
        org.mockito.Mockito.verify(wifiScanner).permitted()
        org.mockito.Mockito.verifyNoMoreInteractions(wifiScanner)
        org.mockito.Mockito.verifyNoInteractions(rootManager)
        assertEquals("aa:bb:cc:dd:ee:81", viewModel.uiState.value.signalHistory?.normalizedBssid)
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)

        // Closing Details preserves tracking.
        viewModel.dismissDetails()
        assertNotNull(viewModel.uiState.value.signalHistory)

        // Fresh scan with only same-name different BSSID records a Missing gap (not the impostor's RSSI).
        nowMs = 20_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apASameNameImpostor), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        assertEquals(listOf(20_000L), viewModel.uiState.value.signalHistory?.missingTimestampsMs)

        // Fresh scan with weak mixed-case reading records it distinctly from Missing.
        nowMs = 30_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apAWeak), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(2, viewModel.uiState.value.signalHistory?.readings?.size)
        assertEquals(-96, viewModel.uiState.value.signalHistory?.readings?.last()?.rssiDbm)

        // Reopening AP A shows preserved history; peeking at same-name AP B does not clear AP A.
        viewModel.openDetails(apAWeak)
        runCurrent()
        assertEquals(2, viewModel.uiState.value.signalHistory?.readings?.size)
        viewModel.openDetails(apASameNameImpostor)
        runCurrent()
        assertEquals("aa:bb:cc:dd:ee:81", viewModel.uiState.value.signalHistory?.normalizedBssid)

        // Starting history on AP B (absent in latest scan at 30_000 ms) clears AP A and records no stale reading.
        viewModel.startSignalHistory()
        assertEquals("aa:bb:cc:dd:ee:82", viewModel.uiState.value.signalHistory?.normalizedBssid)
        assertEquals(0, viewModel.uiState.value.signalHistory?.readings?.size)
        assertEquals(com.wpsa.tester.wifi.SignalHistoryEvent.CACHED, viewModel.uiState.value.signalHistory?.lastEvent)

        // Fresh scan containing AP B records AP B's first reading.
        nowMs = 35_000L
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(listOf(apASameNameImpostor.copy(rssi = -52, seenAtMs = 34_000L)), "Scan complete.", fresh = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        assertEquals(-52, viewModel.uiState.value.signalHistory?.readings?.last()?.rssiDbm)

        // Stop freezes history across subsequent scans; Clear wipes it.
        viewModel.stopSignalHistory()
        nowMs = 40_000L
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(listOf(apASameNameImpostor.copy(rssi = -50, seenAtMs = 39_000L)), "Scan complete.", fresh = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)

        // Permission loss on resume clears signal history.
        `when`(wifiScanner.permitted()).thenReturn(false)
        `when`(wifiScanner.blocker()).thenReturn("Allow precise location in App settings to scan for Wi-Fi.")
        viewModel.onResume()
        assertNull(viewModel.uiState.value.signalHistory)

        // Re-grant -> start -> in-flight needsPermission clears signal history.
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)
        nowMs = 50_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA.copy(seenAtMs = 49_000L)), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apA.copy(seenAtMs = 49_000L))
        runCurrent()
        viewModel.startSignalHistory()
        assertNotNull(viewModel.uiState.value.signalHistory)

        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(emptyList(), "Permission denied.", fresh = false, needsPermission = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.signalHistory)
        assertNull(viewModel.uiState.value.selectedDetails)
        assertFalse(viewModel.uiState.value.historyTargetMissingInLatestScan)

        // Verify logs never contain RSSI/history/dBm data.
        val allLogs = logger.logs.value.joinToString("\n") { "${it.component}:${it.operation}:${it.result}" }
        listOf("dBm", "rssi", "history", "-96", "aa:bb:cc:dd:ee").forEach { forbidden ->
            assertFalse("Logger leaked '$forbidden': $allLogs", allLogs.contains(forbidden, ignoreCase = true))
        }
    }

    @Test fun missingTrackedApBannerControlsNeedsPermissionGuardAndResumePauseFlow() = runTest(testDispatcher) {
        var nowMs = 10_000L
        viewModel.elapsedRealtimeProvider = { nowMs }
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)

        val apA = WifiNetwork(
            ssid = "TrackedNet",
            bssid = "AA:BB:CC:DD:EE:61",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -60,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 10_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val apB = apA.copy(ssid = "OtherNet", bssid = "AA:BB:CC:DD:EE:62", rssi = -55, seenAtMs = 15_000L)

        // 1. Start at 10 s -> records initial reading immediately.
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apA)
        runCurrent()
        viewModel.startSignalHistory()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        assertFalse(viewModel.uiState.value.historyTargetMissingInLatestScan)
        viewModel.dismissDetails()

        // 2. Empty scan marks target missing so Stop/Clear stay reachable from Networks.
        nowMs = 12_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(emptyList(), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        assertTrue(viewModel.uiState.value.historyTargetMissingInLatestScan)
        assertEquals(listOf(12_000L), viewModel.uiState.value.signalHistory?.missingTimestampsMs)

        // Opening another AP preserves the tracked target and missing flag.
        nowMs = 15_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apB), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apB)
        runCurrent()
        assertEquals("aa:bb:cc:dd:ee:61", viewModel.uiState.value.signalHistory?.normalizedBssid)
        assertTrue(viewModel.uiState.value.historyTargetMissingInLatestScan)
        viewModel.dismissDetails()

        // Stop freezes history (ignores subsequent scans); Clear removes it completely.
        viewModel.stopSignalHistory()
        assertFalse(viewModel.uiState.value.signalHistory!!.isTracking)
        nowMs = 18_000L
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(listOf(apA.copy(rssi = -48, seenAtMs = 18_000L)), "Scan complete.", fresh = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        assertFalse(viewModel.uiState.value.historyTargetMissingInLatestScan)
        viewModel.clearSignalHistory()
        assertNull(viewModel.uiState.value.signalHistory)
        assertFalse(viewModel.uiState.value.historyTargetMissingInLatestScan)

        // 3. Resume flow: 10 s reading -> Stop -> 20 s scan -> Resume at 21 s -> fresh 30 s reading.
        nowMs = 10_000L
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(apA), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        viewModel.openDetails(apA)
        runCurrent()
        viewModel.startSignalHistory()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        viewModel.stopSignalHistory()

        nowMs = 20_000L
        val at20 = apA.copy(rssi = -44, seenAtMs = 20_000L)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(at20), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)

        nowMs = 21_000L
        viewModel.startSignalHistory() // Resume on same target at 21 s; must NOT backfill 20 s reading.
        assertEquals(1, viewModel.uiState.value.signalHistory?.readings?.size)
        assertEquals(listOf(21_000L), viewModel.uiState.value.signalHistory?.pauseTimestampsMs)
        assertEquals(com.wpsa.tester.wifi.SignalHistoryEvent.WAITING, viewModel.uiState.value.signalHistory?.lastEvent)

        nowMs = 30_000L
        val at30 = apA.copy(rssi = -66, seenAtMs = 30_000L)
        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(at30), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()
        assertEquals(listOf(10_000L, 30_000L), viewModel.uiState.value.signalHistory?.readings?.map { it.seenAtMs })

        // 4. Scan returning needsPermission dismisses stale Details, clears history, and blocks stale Start.
        `when`(wifiScanner.permitted()).thenReturn(false)
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(emptyList(), "Permission denied.", fresh = false, needsPermission = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.selectedDetails)
        assertNull(viewModel.uiState.value.signalHistory)
        assertTrue(viewModel.uiState.value.needsPermission)

        // Stale Start callback while denied keeps everything cleared.
        viewModel.startSignalHistory()
        assertNull(viewModel.uiState.value.signalHistory)
        assertNull(viewModel.uiState.value.selectedDetails)

        // Permission returns and a fresh scan completes -> history stays empty until user opts in again.
        `when`(wifiScanner.permitted()).thenReturn(true)
        nowMs = 40_000L
        `when`(wifiScanner.scan()).thenReturn(
            ScanSnapshot(listOf(apA.copy(rssi = -62, seenAtMs = 40_000L)), "Scan complete.", fresh = true)
        )
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.signalHistory)
        // Stale Start callback without open Details still keeps history empty.
        viewModel.startSignalHistory()
        assertNull(viewModel.uiState.value.signalHistory)
    }

    @Test fun multiBandComparisonKeepsSnapshotStableAcrossScansAndClearsOnResumeAndPermissionLoss() = runTest(testDispatcher) {
        var nowMs = 9_000L
        viewModel.elapsedRealtimeProvider = { nowMs }
        `when`(wifiScanner.permitted()).thenReturn(true)
        `when`(wifiScanner.blocker()).thenReturn(null)

        val ap24 = WifiNetwork(
            ssid = "DualNet",
            bssid = "AA:BB:CC:DD:EE:A1",
            capabilities = "[WPA2-PSK-CCMP][ESS]",
            rssi = -65,
            frequency = 2437,
            isWpsAvailable = false,
            seenAtMs = 5_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_20MHZ
        )
        val ap5 = ap24.copy(
            bssid = "AA:BB:CC:DD:EE:A2",
            frequency = 5180,
            rssi = -55,
            seenAtMs = 6_000L,
            channelWidth = android.net.wifi.ScanResult.CHANNEL_WIDTH_80MHZ
        )
        val replacement = ap24.copy(
            ssid = "ReplacementNet",
            bssid = "AA:BB:CC:DD:EE:B1",
            frequency = 5955,
            seenAtMs = 11_000L
        )

        `when`(wifiScanner.scan()).thenReturn(ScanSnapshot(listOf(ap24, ap5), "Scan complete.", fresh = true))
        viewModel.scanNetworks()
        runCurrent()

        // Open during in-flight scan at 10,000 ms; scan finishes at 11,000 ms leaving snapshot untouched.
        var openedSnapshot: MultiBandComparisonState? = null
        org.mockito.Mockito.doAnswer {
            assertTrue(viewModel.uiState.value.isScanning)
            nowMs = 10_000L
            viewModel.openMultiBandComparison()
            openedSnapshot = viewModel.uiState.value.selectedMultiBand
            nowMs = 11_000L
            ScanSnapshot(listOf(replacement), "Scan complete.", fresh = true)
        }.`when`(wifiScanner).scan()
        viewModel.scanNetworks()
        runCurrent()

        val opened = openedSnapshot!!
        assertEquals(10_000L, opened.capturedAtMs)
        assertEquals(listOf(ap24, ap5), opened.networks)
        assertEquals(opened, viewModel.uiState.value.selectedMultiBand)

        // Selection and reset use no extra scans or root calls.
        org.mockito.Mockito.clearInvocations(wifiScanner, rootManager)
        viewModel.selectMultiBandFirst(1)
        viewModel.selectMultiBandSecond(2)
        assertEquals(1, viewModel.uiState.value.selectedMultiBand?.firstRowNumber)
        assertEquals(2, viewModel.uiState.value.selectedMultiBand?.secondRowNumber)
        viewModel.resetMultiBandSelection()
        assertNull(viewModel.uiState.value.selectedMultiBand?.firstRowNumber)
        assertNull(viewModel.uiState.value.selectedMultiBand?.secondRowNumber)
        org.mockito.Mockito.verifyNoInteractions(wifiScanner, rootManager)

        // Dismiss and reopen at 12,000 ms -> sees replacement snapshot with fresh age 1 s.
        viewModel.dismissMultiBandComparison()
        nowMs = 12_000L
        viewModel.openMultiBandComparison()
        val reopened = viewModel.uiState.value.selectedMultiBand!!
        assertEquals(listOf(replacement), reopened.networks)
        assertTrue(reopened.fresh)
        assertEquals(12_000L, reopened.capturedAtMs)

        // onResume dismisses dialog before refreshing scan state.
        `when`(wifiScanner.permitted()).thenReturn(false)
        `when`(wifiScanner.blocker()).thenReturn("Allow precise location in App settings to scan for Wi-Fi.")
        viewModel.onResume()
        assertNull(viewModel.uiState.value.selectedMultiBand)
        assertTrue(viewModel.uiState.value.networks.isEmpty())

        // In-flight needsPermission clears an open multi-band dialog.
        viewModel.openMultiBandComparison()
        assertNotNull(viewModel.uiState.value.selectedMultiBand)
        org.mockito.Mockito.doReturn(
            ScanSnapshot(emptyList(), "Permission denied.", fresh = false, needsPermission = true)
        ).`when`(wifiScanner).scan()
        viewModel.scanNetworks()
        runCurrent()
        assertNull(viewModel.uiState.value.selectedMultiBand)

        // Logs stay clean of multi-band selections and identifiers.
        val allLogs = logger.logs.value.joinToString("\n") { "${it.component}:${it.operation}:${it.result}" }
        listOf("multiband", "multi-band", "aa:bb:cc:dd:ee", "DualNet").forEach { forbidden ->
            assertFalse("Logger leaked '$forbidden': $allLogs", allLogs.contains(forbidden, ignoreCase = true))
        }
    }
}
