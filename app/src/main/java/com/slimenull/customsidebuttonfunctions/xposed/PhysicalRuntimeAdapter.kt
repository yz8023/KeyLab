package com.slimenull.customsidebuttonfunctions.xposed

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalChordCoordinator
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalInputRuntime
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey

/**
 * Prepared Android scheduler and executor bridge. Deliberately NOT instantiated by
 * any Hook: source identity, old Hook ownership, event scheduling, protected chords,
 * and an independent recovery path must be resolved and verified first. In particular,
 * 767/722 cannot be assumed to be a physical press or swipe direction.
 */
internal class PhysicalRuntimeAdapter(private val executor: ActionExecutor) {
    private val handler = Handler(Looper.getMainLooper())
    private val scheduler = object : PhysicalInputRuntime.Scheduler {
        override fun postAt(uptime: Long, callback: () -> Unit): Any {
            val runnable = Runnable {
                try { callback() } catch (failure: Throwable) {
                    XposedBridge.log("Physical timer failed: ${failure.javaClass.simpleName}")
                }
            }
            check(handler.postAtTime(runnable, uptime)) { "handler rejected timer" }
            return runnable
        }
        override fun cancel(token: Any) { handler.removeCallbacks(token as Runnable) }
    }
    private val runtime = PhysicalInputRuntime(
        now = SystemClock::uptimeMillis,
        interactive = executor::isInteractive,
        // Unlike the legacy Hook, refuse to plan actions on a cached stale snapshot.
        // Even a successful read does not make the remote write atomic.
        settings = SettingsReader::loadFreshOrNull,
        scheduler = scheduler,
        sink = { action: PhysicalChordCoordinator.Action, settings, interactive ->
            val binding = action.binding
            executor.execute(binding.action, binding.custom, settings.copy(wakeScreenWhenOff = false),
                interactive = interactive, wakeScreen = binding.wakeScreen, vibrationEnabled = binding.vibrate, route = ActionDispatchRoute.physical)
        },
        error = { XposedBridge.log("Physical runtime unavailable: ${it.javaClass.simpleName}") }
    )

    // Posting preserves handler serialization but does not prove event-source identity,
    // same-time ordering, or delivery while system_server is busy.
    fun onVerifiedPhysical(key: PhysicalKey, down: Boolean) = postSafe { runtime.physical(key, down) }
    fun onPower(down: Boolean) = postSafe { runtime.power(down) }
    fun cancel() = postSafe { runtime.stop() }
    private fun postSafe(block: () -> Unit) {
        val posted = handler.post {
            try { block() } catch (failure: Throwable) {
                XposedBridge.log("Physical input failed: ${failure.javaClass.simpleName}")
                runCatching { runtime.stop() }
            }
        }
        if (!posted) XposedBridge.log("Physical input handler rejected callback")
    }
}
