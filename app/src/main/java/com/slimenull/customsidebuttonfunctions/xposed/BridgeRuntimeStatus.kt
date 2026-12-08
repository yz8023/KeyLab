package com.slimenull.customsidebuttonfunctions.xposed

import android.app.BroadcastOptions
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalKeyConfigurationPolicy
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as Protocol

/** Process-local observations; querying never starts, resets, or resumes an input bridge. */
internal object BridgeRuntimeStatus {
    private val lock = Any()
    private var installed = false
    private var state = Protocol.State.UNKNOWN
    private var reason = Protocol.Reason.NONE
    private val sources = Protocol.Source.entries.associateWith { Protocol.SourceState.UNKNOWN }.toMutableMap()

    /** Call once a system Context is available. Failed registration may be retried. */
    fun install(context: Context): Boolean = synchronized(lock) {
        if (Process.myUid() != Process.SYSTEM_UID) return false
        if (installed) return true
        val worker = HandlerThread("keylab-runtime-status").apply { start() }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                try {
                    val nonce = Protocol.requestNonce(intent) ?: return
                    val settings = SettingsReader.loadFreshOrNull()
                    val snapshot = synchronized(lock) {
                        Protocol.Snapshot(state, reason, sources.toMap(), settings != null,
                            settings?.enabled == true, settings?.multiKeyActionsEnabled == true,
                            settings?.let { PhysicalKeyConfigurationPolicy.activeBlockers(it).map { conflict ->
                                Protocol.Conflict.valueOf(conflict.name)
                            }.toSet() } ?: emptySet(), Build.MODEL == "PLG110" && Build.VERSION.SDK_INT == 36,
                            settings?.let { PhysicalKeyConfigurationPolicy.requiredSources(it).map { source ->
                                Protocol.Source.valueOf(source.name)
                            }.toSet() } ?: emptySet())
                    }
                    val reply = Protocol.reply(nonce, snapshot)
                    if (Build.VERSION.SDK_INT >= 34) {
                        context.sendBroadcast(reply, Protocol.PERMISSION,
                            BroadcastOptions.makeBasic().setShareIdentityEnabled(true).toBundle())
                    } else {
                        context.sendBroadcast(reply, Protocol.PERMISSION)
                    }
                } catch (_: Throwable) { /* Status transport must never affect system policy. */ }
            }
        }
        try {
            // API 26-32 dynamic receivers are exported; sender permission still applies.
            val receiverFlags = if (Build.VERSION.SDK_INT >= 33) Context.RECEIVER_EXPORTED else 0
            context.registerReceiver(receiver, IntentFilter(Protocol.REQUEST), Protocol.PERMISSION,
                Handler(worker.looper), receiverFlags)
            installed = true
            true
        } catch (_: Throwable) {
            worker.quitSafely()
            false
        }
    }

    /** STOPPED is terminal for this system_server process; retain the first stop reason. */
    fun update(state: Protocol.State, reason: Protocol.Reason = Protocol.Reason.NONE) {
        synchronized(lock) {
            if (this.state == Protocol.State.STOPPED) return
            this.state = state
            this.reason = if (state == Protocol.State.STOPPED) {
                reason.takeUnless { it == Protocol.Reason.NONE } ?: Protocol.Reason.UNKNOWN
            } else Protocol.Reason.NONE
        }
    }

    fun source(name: Protocol.Source, state: Protocol.SourceState) {
        synchronized(lock) { sources[name] = state }
    }

    /** Device names are accepted only from the fixed protocol allowlist. */
    fun source(name: String, state: Protocol.SourceState) {
        val knownSource = Protocol.Source.entries.firstOrNull { it.wireName == name } ?: return
        source(knownSource, state)
    }
}
