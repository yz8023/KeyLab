package com.slimenull.customsidebuttonfunctions

import android.view.KeyEvent

/** RAM-only, opt-in window observation. Does not consume events or record printable keys. */
internal object InAppDiagnosticBuffer {
    data class Snapshot(val text: String, val truncated: Boolean)
    private const val MAX_EVENTS = 2000
    private val lines = ArrayDeque<String>()
    private var recording = false
    private var truncated = false
    @Synchronized fun begin() { lines.clear(); truncated = false; recording = true }
    @Synchronized fun record(event: KeyEvent) {
        if (!recording || event.repeatCount != 0 || (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP)) return
        if (runCatching { event.isPrintingKey }.getOrDefault(true)) return
        val line = "KeyLabDiag: source=app-window keyCode=${event.keyCode} scanCode=${event.scanCode} " +
            "action=${event.action} repeat=${event.repeatCount} time=${event.eventTime} downTime=${event.downTime} " +
            "deviceId=${event.deviceId} inputSource=${event.source} flags=${event.flags}"
        if (lines.size == MAX_EVENTS) { lines.removeFirst(); truncated = true }
        lines.addLast(line)
    }
    @Synchronized fun snapshot(): Snapshot = Snapshot(lines.joinToString("\n"), truncated)
    @Synchronized fun isRecording(): Boolean = recording
    @Synchronized fun finish(): Snapshot {
        recording = false
        val result = Snapshot(lines.joinToString("\n"), truncated)
        lines.clear(); truncated = false
        return result
    }
}
