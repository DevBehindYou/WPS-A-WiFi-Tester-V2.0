package com.wpsa.tester.wifi

import com.wpsa.tester.core.logging.AppLogger
import com.wpsa.tester.core.logging.LogLevel
import org.junit.Assert.*
import org.junit.Test

class ReleaseRegressionTest {
    @Test fun modernModesAndUnknownAreDistinct() {
        assertEquals("WPA3", securityLabel("[RSN-SAE-CCMP][ESS]"))
        assertEquals("Enhanced Open", securityLabel("[RSN-OWE-CCMP][ESS]"))
        assertEquals("WPA2 Enterprise", securityLabel("[WPA2-EAP-CCMP][ESS]"))
        assertEquals("Open", securityLabel("[ESS]"))
        assertEquals("Unknown", securityLabel(""))
        assertEquals("Unknown", securityLabel("[RSN-UNRECOGNIZED][ESS]"))
        val modes = securityLabel("[WPA2-PSK-CCMP][RSN-SAE-CCMP][ESS]")
        assertTrue("WPA3" in modes && "WPA2" in modes)
    }

    @Test fun bothPinLengthsAndAddressesArePrivate() {
        val logger = AppLogger()
        logger.log("unit", "one", "sample 1234 12345678 AA:BB:CC:DD:EE:FF psk=private word", error = "1234")
        logger.log("unit", "two", "excluded row")
        val first = logger.logs.value.first()
        val report = logger.exportLogsText(listOf(first))
        for (token in listOf("1234", "AA:BB", "private", "word", "excluded row")) {
            assertFalse(first.toString().contains(token))
            assertFalse(report.contains(token))
        }
    }

    @Test fun verboseIsOptInAndLogIsBounded() {
        val logger = AppLogger()
        logger.log("unit", "quiet", "hidden", level = LogLevel.DEBUG)
        assertTrue(logger.logs.value.isEmpty())
        logger.verbose = true
        repeat(505) { logger.log("unit", "debug", "row $it", level = LogLevel.DEBUG) }
        assertEquals(500, logger.logs.value.size)
        assertEquals("row 5", logger.logs.value.first().result)
    }

    @Test fun requireNewTargetAndLocalAddressEvenWithoutInternet() {
        val old = LinkObservation("old", true, true)
        val target = LinkObservation("new", true, false)
        assertTrue(target.confirmsNewLink(old, "NEW"))
        assertFalse(target.confirmsNewLink(target, "new"))
        assertFalse(target.confirmsNewLink(null, "new"))
        assertFalse(target.confirmsNewLink(old, "another"))
        assertFalse(target.copy(localAddress = false).confirmsNewLink(old, "new"))
    }
}
