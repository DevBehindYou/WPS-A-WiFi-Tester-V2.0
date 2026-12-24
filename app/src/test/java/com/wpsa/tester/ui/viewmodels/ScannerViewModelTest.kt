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

        `when`(rootManager.rootState).thenReturn(MutableStateFlow(RootState.GRANTED))
        `when`(wifiScanner.isWifiEnabled()).thenReturn(true)
        `when`(wifiScanner.isLocationEnabled()).thenReturn(true)
        `when`(settingsRepository.settings).thenReturn(MutableStateFlow(AppSettings()))

        viewModel = ScannerViewModel(
            rootManager = rootManager,
            wifiScanner = wifiScanner,
            wifiInterfaceDetector = wifiInterfaceDetector,
            supplicantAdapter = supplicantAdapter,
            pinManager = pinManager,
            settingsRepository = settingsRepository,
            detector = detector,
            verifier = mock(com.wpsa.tester.wifi.ConnectivityVerifier::class.java),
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
        assertEquals(cached, opened.selectedNetworkForDetails)
        assertFalse(opened.fresh)
        assertEquals(staleMessage, opened.statusMessage)
        org.mockito.Mockito.verifyNoInteractions(rootManager, wifiScanner, supplicantAdapter)

        viewModel.dismissDetails()
        assertNull(viewModel.uiState.value.selectedNetworkForDetails)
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
        assertEquals(network, viewModel.uiState.value.selectedNetworkForDetails)

        viewModel.onResume()
        assertNull(viewModel.uiState.value.selectedNetworkForDetails)
        assertTrue(viewModel.uiState.value.networks.isEmpty())
    }
}
