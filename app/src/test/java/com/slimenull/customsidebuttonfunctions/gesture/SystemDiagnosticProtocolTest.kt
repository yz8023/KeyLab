package com.slimenull.customsidebuttonfunctions.gesture

import org.junit.Assert.*
import org.junit.Test

class SystemDiagnosticProtocolTest {
    private val event = SystemDiagnosticProtocol.Event("policy-relay", 26, 116, 0, 0, 1000, 1000, 3, 257, 8)
    @Test fun powerAndVendorCandidatesAreValidButTextIsNot() {
        assertTrue(event.valid(1000))
        assertTrue(event.copy(source = "vendor-strategy", key = 770, scan = 722).valid(1000))
        for (k in listOf(0, 7, 29, 67, 134, 764, 784, 100000)) assertFalse(event.copy(key = k).valid(1000))
    }
    @Test fun rejectsUntrustedSourcesInvalidEdgesTimesAndRepeats() {
        assertFalse(event.copy(source = "policy").valid(1000))
        assertFalse(event.copy(source = "spoof\nline").valid(1000))
        assertFalse(event.copy(action = 2).valid(1000))
        assertFalse(event.copy(repeat = 1).valid(1000))
        assertFalse(event.copy(downTime = 1001).valid(1000))
        assertFalse(event.copy(time = 7000).valid(1000))
        assertFalse(event.copy(scan = -1).valid(1000))
    }
    @Test fun formatsIntoExistingParserWithoutLosingMetadata() {
        val parsed = GuidedLogParser.events(event.line(), 0, 2000).single()
        assertEquals(26, parsed.keyCode); assertEquals(116, parsed.scanCode)
        assertEquals("policy-relay", parsed.sources); assertEquals(3, parsed.deviceId)
        assertEquals(1000L, parsed.downTime)
    }
}
