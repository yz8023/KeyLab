package com.slimenull.customsidebuttonfunctions.gesture

import org.junit.Assert.*
import org.junit.Test

class DiagnosticRateLimiterTest {
    @Test fun capsBurstsAndResetsAfterWindow() {
        val l = DiagnosticRateLimiter(2, 1000)
        assertTrue(l.allow(100)); assertTrue(l.allow(101)); assertFalse(l.allow(999)); assertFalse(l.allow(1099))
        assertTrue(l.allow(1100)); assertTrue(l.allow(1100)); assertFalse(l.allow(1100))
    }
    @Test fun handlesInvalidAndBackwardsClock() {
        val l = DiagnosticRateLimiter(1, 1000)
        assertFalse(l.allow(-1)); assertTrue(l.allow(50)); assertFalse(l.allow(51)); assertTrue(l.allow(20))
    }
}
