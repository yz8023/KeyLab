package com.slimenull.customsidebuttonfunctions.xposed

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.gesture.SystemDiagnosticProtocol as Protocol
import com.slimenull.customsidebuttonfunctions.gesture.DiagnosticRateLimiter
import java.util.concurrent.atomic.AtomicInteger

/** Passive, bounded system_server-to-app diagnostics; never consumes or reinjects keys. */
internal object SystemDiagnosticRelay {
    private const val MAX_PENDING = 128
    private val pending = AtomicInteger(0)
    private val rate = DiagnosticRateLimiter()
    private val handler: Handler by lazy { Handler(HandlerThread("keylab-diag-relay").apply { start() }.looper) }

    fun observe(context: Context?, source: String, event: KeyEvent, enabled: Boolean) {
        if (!enabled || context == null || Process.myUid() != Process.SYSTEM_UID ||
            !Protocol.permittedKey(event.keyCode) || event.repeatCount != 0 ||
            (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) ||
            runCatching { event.isPrintingKey }.getOrDefault(true)) return
        val record = Protocol.Event(source, event.keyCode, event.scanCode, event.action, event.repeatCount,
            event.eventTime, event.downTime, event.deviceId, event.source, event.flags)
        val now = SystemClock.uptimeMillis()
        if (!record.valid(now) || !rate.allow(now)) return
        if (pending.incrementAndGet() > MAX_PENDING) { pending.decrementAndGet(); return }
        try {
            val posted = handler.post {
                try {
                    val intent = Intent(Protocol.ACTION).setPackage(Protocol.PACKAGE)
                        .putExtra("source", record.source).putExtra("key", record.key).putExtra("scan", record.scan)
                        .putExtra("action", record.action).putExtra("repeat", record.repeat).putExtra("time", record.time)
                        .putExtra("downTime", record.downTime).putExtra("deviceId", record.deviceId)
                        .putExtra("inputSource", record.inputSource).putExtra("flags", record.flags)
                    context.sendBroadcast(intent)
                } catch (_: Throwable) { /* Diagnostics must never affect policy. */ }
                finally { pending.decrementAndGet() }
            }
            if (!posted) pending.decrementAndGet()
        } catch (_: Throwable) { pending.decrementAndGet() }
    }
}
