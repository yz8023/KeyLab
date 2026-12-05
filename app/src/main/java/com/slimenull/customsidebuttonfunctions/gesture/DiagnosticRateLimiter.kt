package com.slimenull.customsidebuttonfunctions.gesture

/** Hard diagnostic event-rate bound; intentionally drops excess rather than delaying system input. */
internal class DiagnosticRateLimiter(private val maximum: Int = 48, private val intervalMs: Long = 1000L) {
    private var start = -1L
    private var count = 0
    init { require(maximum > 0 && intervalMs > 0) }
    @Synchronized fun allow(now: Long): Boolean {
        if (now < 0) return false
        if (start < 0 || now < start || now - start >= intervalMs) { start = now; count = 0 }
        if (count >= maximum) return false
        count++
        return true
    }
}
