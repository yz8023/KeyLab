package com.slimenull.customsidebuttonfunctions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.slimenull.customsidebuttonfunctions.gesture.SystemDiagnosticProtocol as Protocol

/** Session-only receiver. Requires the sender to hold signature-level android.permission.DUMP. */
internal object SystemDiagnosticBuffer {
    data class Snapshot(val status: String, val text: String, val truncated: Boolean)
    private const val MAX_EVENTS = 2000
    private val lock = Any()
    private val lines = ArrayDeque<String>()
    private var receiver: BroadcastReceiver? = null
    private var owner: Context? = null
    private var status = "off"
    private var truncated = false

    fun begin(context: Context) {
        stop()
        val app = context.applicationContext
        val r = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Protocol.ACTION) return
                try {
                    val names = arrayOf("source", "key", "scan", "action", "repeat", "time", "downTime", "deviceId", "inputSource", "flags")
                    if (names.any { !intent.hasExtra(it) }) return
                    val event = Protocol.Event(intent.getStringExtra("source") ?: return,
                        intent.getIntExtra("key", -1), intent.getIntExtra("scan", -1),
                        intent.getIntExtra("action", -1), intent.getIntExtra("repeat", -1),
                        intent.getLongExtra("time", -1), intent.getLongExtra("downTime", -1),
                        intent.getIntExtra("deviceId", 0), intent.getIntExtra("inputSource", 0), intent.getIntExtra("flags", 0))
                    if (!event.valid(SystemClock.uptimeMillis())) return
                    synchronized(lock) {
                        if (receiver !== this) return
                        if (lines.size == MAX_EVENTS) { lines.removeFirst(); truncated = true }
                        lines.addLast(event.line())
                    }
                } catch (_: RuntimeException) { /* malformed broadcast; never alter input */ }
            }
        }
        synchronized(lock) { lines.clear(); truncated = false; receiver = r; owner = app; status = "registering" }
        try {
            ContextCompat.registerReceiver(app, r, IntentFilter(Protocol.ACTION), Protocol.SENDER_PERMISSION,
                null, ContextCompat.RECEIVER_EXPORTED)
            synchronized(lock) { if (receiver === r) status = "listening" }
        } catch (_: RuntimeException) {
            synchronized(lock) { if (receiver === r) { receiver = null; owner = null; status = "unavailable" } }
        }
    }
    fun snapshot(): Snapshot = synchronized(lock) { Snapshot(status, lines.joinToString("\n"), truncated) }
    fun stop(): Snapshot {
        val old: BroadcastReceiver?
        val ctx: Context?
        val result: Snapshot
        synchronized(lock) {
            result = Snapshot(status, lines.joinToString("\n"), truncated)
            old = receiver; ctx = owner; receiver = null; owner = null; status = "off"; lines.clear(); truncated = false
        }
        if (old != null && ctx != null) runCatching { ctx.unregisterReceiver(old) }
        return result
    }
}
