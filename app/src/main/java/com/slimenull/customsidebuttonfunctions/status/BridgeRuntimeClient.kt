package com.slimenull.customsidebuttonfunctions.status

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Process
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as Protocol

/** One receiver and nonce per request, disposed on reply, timeout, or caller cancellation. */
internal object BridgeRuntimeClient {
    enum class Status { AVAILABLE, TIMEOUT, UNAVAILABLE }
    data class Result(val status: Status, val snapshot: Protocol.Snapshot? = null)

    suspend fun query(context: Context): Result = withContext(Dispatchers.Main.immediate) {
        val app = context.applicationContext
        var registered: BroadcastReceiver? = null
        try {
            withTimeoutOrNull(Protocol.TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    val nonce = UUID.randomUUID().toString().replace("-", "")
                    val deadline = SystemClock.elapsedRealtime() + Protocol.TIMEOUT_MS
                    val receiver = object : BroadcastReceiver() {
                        override fun onReceive(context: Context, intent: Intent) {
                            if (!continuation.isActive || SystemClock.elapsedRealtime() >= deadline) return
                            if (Build.VERSION.SDK_INT >= 34 && sentFromUid != Process.SYSTEM_UID) return
                            val snapshot = try { Protocol.parseReply(intent, nonce) }
                                catch (_: RuntimeException) { null } ?: return
                            continuation.resume(Result(Status.AVAILABLE, snapshot))
                        }
                    }
                    try {
                        ContextCompat.registerReceiver(app, receiver, IntentFilter(Protocol.REPLY),
                            Protocol.PERMISSION, null, ContextCompat.RECEIVER_EXPORTED)
                        registered = receiver
                        app.sendBroadcast(Protocol.request(nonce), Protocol.PERMISSION)
                    } catch (_: RuntimeException) {
                        if (continuation.isActive) continuation.resume(Result(Status.UNAVAILABLE))
                    }
                }
            } ?: Result(Status.TIMEOUT)
        } finally {
            registered?.let { runCatching { app.unregisterReceiver(it) } }
        }
    }
}
