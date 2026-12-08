package com.slimenull.customsidebuttonfunctions.xposed

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.gesture.CameraSlideActionGate
import com.slimenull.customsidebuttonfunctions.gesture.RightSlidePlanner
import com.slimenull.customsidebuttonfunctions.model.AppSettings

/** Experimental observer. It never consumes or replays stock camera-button input. */
internal class CameraSlideActionBridge(private val side: SideKeyController) {
    private val gate = CameraSlideActionGate()
    private val handler = Handler(HandlerThread("keylab-slide-actions").apply { start() }.looper)
    private var lastSettings: AppSettings? = null
    private var generation = 0L
    private var executor: ActionExecutor? = null
    @Synchronized
    fun cancelOnPower() { gate.cancel(); generation++ }
    @Synchronized
    fun observe(context: Context?, event: KeyEvent, settings: AppSettings, interactive: Boolean) {
        if (settings != lastSettings) { gate.cancel(); generation++; lastSettings = settings }
        if (!settings.enabled || !settings.cameraSlideActionsEnabled || Process.myUid() != Process.SYSTEM_UID ||
            Build.MODEL != "PLG110" || Build.VERSION.SDK_INT != 36 || !interactive || side.isPowerHeld()) {
            gate.cancel(); generation++; return
        }
        // Any mechanical camera or power down cancels a queued action. This does not
        // prove no later press can arrive and is not a replacement for device testing.
        if (event.action == KeyEvent.ACTION_DOWN && (event.keyCode == KeyEvent.KEYCODE_POWER || event.scanCode in setOf(720,722,724))) {
            gate.cancel(); generation++; return
        }
        if (event.keyCode !in 770..772) return
        val safeContext = context ?: run { gate.cancel(); generation++; return }
        val deviceName = try { InputDevice.getDevice(event.deviceId)?.name } catch (_: Throwable) { null }
        val lock = safeContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        if (event.deviceId < 0 || deviceName != "cs_press" || lock == null || lock.isKeyguardLocked ||
            SystemClock.uptimeMillis() - event.eventTime !in 0..400L) {
            gate.cancel(); generation++; return
        }
        // A new contact invalidates any queued previous contact.
        if (event.keyCode == 772 && event.action == KeyEvent.ACTION_DOWN) generation++
        val direction = gate.observe(true, Build.MODEL, Build.VERSION.SDK_INT, event.keyCode, event.scanCode,
            event.action, event.deviceId, event.source, event.flags, event.eventTime, event.downTime)
        val mapped = when (direction) {
            CameraSlideActionGate.Decision.UP -> RightSlidePlanner.Direction.UP
            CameraSlideActionGate.Decision.DOWN -> RightSlidePlanner.Direction.DOWN
            else -> return
        }
        val planned = when (val intent = RightSlidePlanner.plan(settings, mapped, true, true)) {
            is RightSlidePlanner.Intent.Action -> intent
            is RightSlidePlanner.Intent.Zoom -> {
                XposedBridge.log("KeyLab camera zoom blocked: verified preview and touch monitor unavailable")
                return
            }
            null -> return
        }
        val token = generation
        val enqueuedAt = SystemClock.uptimeMillis()
        if (!handler.postDelayed({
            try {
                val fresh = SettingsReader.loadFreshOrNull() ?: return@postDelayed
                val stillCurrent = synchronized(this) { token == generation }
                if (!stillCurrent || fresh != settings || !fresh.enabled || !fresh.cameraSlideActionsEnabled ||
                    side.isPowerHeld() || SystemClock.uptimeMillis() - enqueuedAt !in 150..650L) return@postDelayed
                val keyguard = safeContext.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@postDelayed
                if (keyguard.isKeyguardLocked) return@postDelayed
                val actionExecutor = executor ?: ActionExecutor().also { executor = it }
                actionExecutor.updateContext(safeContext)
                if (!actionExecutor.isInteractive()) return@postDelayed
                val binding = planned.binding
                if (!CameraSlideOnce.acquire()) return@postDelayed
                actionExecutor.execute(binding.action, binding.custom, fresh.copy(wakeScreenWhenOff = false),
                    interactive = true, wakeScreen = false, vibrationEnabled = binding.vibrate, route = ActionDispatchRoute.camera)
            } catch (error: Throwable) {
                XposedBridge.log("KeyLab slide observer failed: ${error.javaClass.simpleName}")
            }
        }, 160L)) { gate.cancel(); generation++ }
    }
}
