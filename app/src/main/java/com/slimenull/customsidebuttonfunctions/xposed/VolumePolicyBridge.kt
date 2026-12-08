package com.slimenull.customsidebuttonfunctions.xposed

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalInputRuntime
import com.slimenull.customsidebuttonfunctions.gesture.PowerSafetyFence
import com.slimenull.customsidebuttonfunctions.gesture.VolumeInputRouter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Passive opt-in policy observer for the evidenced PLG110 / Android 16 volume
 * input only. No event is consumed or injected. Queues are bounded; ambiguity,
 * invalid context, changed input device or failures disable the route. The
 * source name and codes narrow identity but do not prove physical origin.
 * System combinations and real-device behavior remain unverified.
 */
internal class VolumePolicyBridge {
    private val worker = Handler(HandlerThread("keylab-volume-actions").apply { start() }.looper)
    private val stopped = AtomicBoolean(false)
    private val activated = AtomicBoolean(false)
    private val stoppedReported = AtomicBoolean(false)
    private val pending = AtomicInteger(0)
    private val executor = ActionExecutor()
    private val powerFence = PowerSafetyFence()
    @Volatile private var powerBlocked = false
    private val cancellingActions = AtomicInteger(0)
    private val scheduler = object : PhysicalInputRuntime.Scheduler {
        override fun postAt(uptime: Long, callback: () -> Unit): Any {
            val r = Runnable {
                if (!stopped.get()) try { callback() } catch (_: Throwable) { disable("timer_or_worker_failure") }
            }
            check(worker.postAtTime(r, uptime))
            return r
        }
        override fun cancel(token: Any) { worker.removeCallbacks(token as Runnable) }
    }
    private val router = VolumeInputRouter(SystemClock::uptimeMillis, executor::isInteractive,
        SettingsReader::loadFreshOrNull, scheduler, { action, settings, interactive ->
            // Any queued input or simultaneous power down is reason to drop, not
            // retry, an action. This narrows but cannot eliminate a policy race.
            if (!stopped.get() && cancellingActions.get() == 0 && !powerBlocked && pending.get() == 0 && unlocked() &&
                !stopped.get() && cancellingActions.get() == 0 && !powerBlocked && pending.get() == 0) {
                val binding = action.binding
                executor.execute(binding.action, binding.custom, settings.copy(wakeScreenWhenOff = false),
                    interactive = interactive, wakeScreen = false, vibrationEnabled = binding.vibrate, route = ActionDispatchRoute.volume)
            }
        }, { disable("router_invalid") })

    fun observe(event: KeyEvent, policyFlags: Int, optIn: Boolean) {
        if (Process.myUid() != Process.SYSTEM_UID || Build.MODEL != "PLG110" ||
            Build.VERSION.SDK_INT != 36 || event.keyCode !in 24..26) return
        if (stopped.get()) {
            if (optIn && stoppedReported.compareAndSet(false, true)) logStatus("blocked", "already_stopped")
            return
        }
        if (optIn && activated.compareAndSet(false, true)) logStatus("armed", "opt_in")
        if (event.keyCode != 26 && !activated.get()) return
        val edge = VolumeInputRouter.Edge(event.keyCode, event.scanCode, event.deviceId, event.source,
            event.action, event.repeatCount, event.flags, policyFlags, event.eventTime, event.downTime)
        if (edge.key == 26) updatePowerFence(edge)
        if (stopped.get()) return
        if (pending.incrementAndGet() > 128) { pending.decrementAndGet(); disable("queue_overflow"); return }
        val posted = try {
            worker.post {
                try {
                    if (!stopped.get()) {
                        if (edge.key != 26 && !matchesEvidencedDevice(edge.device)) disable("device_unverified")
                        else router.observe(edge)
                    }
                } catch (_: Throwable) { disable("timer_or_worker_failure") }
                finally { pending.decrementAndGet() }
            }
        } catch (_: Throwable) { false }
        if (!posted) { pending.decrementAndGet(); disable("queue_rejected") }
    }
    fun cancelActions() {
        cancellingActions.incrementAndGet()
        if (!worker.post {
            try { router.cancelActions() }
            catch (_: Throwable) { disable("timer_or_worker_failure") }
            finally { cancellingActions.decrementAndGet() }
        }) { cancellingActions.decrementAndGet(); disable("queue_rejected") }
    }

    fun invalidRoute() { disable("router_invalid") }

    @Synchronized
    private fun updatePowerFence(e: VolumeInputRouter.Edge) {
        if (!powerFence.observe(e.action, e.repeat, e.eventFlags, e.device, e.eventTime, e.downTime)) {
            powerBlocked = true
            disable("power_unpaired")
        } else powerBlocked = powerFence.isBlocked
    }
    private fun matchesEvidencedDevice(id: Int): Boolean = try {
        id >= 0 && InputDevice.getDevice(id)?.name == "mtk-pmic-keys"
    } catch (_: Throwable) { false }
    private fun unlocked(): Boolean = try {
        val type = Class.forName("android.app.ActivityThread")
        val thread = type.getMethod("currentActivityThread").invoke(null) ?: return false
        val context = type.getMethod("getSystemContext").invoke(thread) as? Context ?: return false
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        executor.isInteractive() && !keyguard.isKeyguardLocked
    } catch (_: Throwable) { false }
    private fun disable(reason: String) {
        powerBlocked = true
        if (stopped.compareAndSet(false, true)) {
            logStatus("blocked", reason)
            worker.post { runCatching { router.cancel() } }
        }
    }
    private fun logStatus(status: String, reason: String) {
        // Fixed identifiers only: no app names, key history, paths or text.
        runCatching { Log.i("KeyLabDiag", "volume_route status=$status reason=$reason uptime=${SystemClock.uptimeMillis()}") }
    }
}
