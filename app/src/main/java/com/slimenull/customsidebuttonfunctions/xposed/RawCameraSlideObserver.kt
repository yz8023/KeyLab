package com.slimenull.customsidebuttonfunctions.xposed

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import com.slimenull.customsidebuttonfunctions.gesture.CameraRawSlideGate
import com.slimenull.customsidebuttonfunctions.gesture.RightSlidePlanner
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** Opt-in passive raw reader: strict model, unique device name and kernel clock validation. */
internal object RawCameraSlideObserver {
    private val started = AtomicBoolean(false)
    private val generation = AtomicLong(0)
    private val gate = CameraRawSlideGate()
    private val worker by lazy { Handler(HandlerThread("keylab-raw-slide-actions").apply { start() }.looper) }
    fun cancelOnPower() { generation.incrementAndGet(); gate.reset() }
    fun start(side: SideKeyController) {
        if (Build.MODEL != "PLG110" || Build.VERSION.SDK_INT != 36 || Process.myUid() != Process.SYSTEM_UID || !started.compareAndSet(false,true)) return
        Thread({
            var lastDiscoveryLog = -1L
            while (true) {
                try {
                    val settings = SettingsReader.loadFreshOrNull()
                    if (settings == null || !settings.enabled || !settings.cameraSlideActionsEnabled) { Thread.sleep(1500); continue }
                    val discovery = RawInputDiscovery.resolve("cs_press")
                    val event = discovery.event
                    if (event == null) {
                        val now = SystemClock.uptimeMillis()
                        if (lastDiscoveryLog < 0 || now - lastDiscoveryLog >= 60_000) {
                            lastDiscoveryLog = now
                            XposedBridge.log("KeyLab camera input discovery: ${discovery.detail}")
                        }
                        Thread.sleep(5000)
                        continue
                    }
                    val input = File("/dev/input", event)
                    FileInputStream(input).use { stream ->
                        val bytes = ByteArray(if (Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) 24 else 16)
                        gate.reset(); generation.incrementAndGet()
                        var contactSettings: AppSettings? = null
                        var lastTime = -1L
                        while (true) {
                            var offset=0
                            while (offset<bytes.size) { val n=stream.read(bytes,offset,bytes.size-offset); if(n<=0) throw java.io.EOFException(); offset+=n }
                            val buffer=ByteBuffer.wrap(bytes).order(ByteOrder.nativeOrder())
                            val seconds=if(bytes.size==24) buffer.long else buffer.int.toLong()
                            val micros=if(bytes.size==24) buffer.long else buffer.int.toLong()
                            val type=buffer.short.toInt() and 0xffff
                            val code=buffer.short.toInt() and 0xffff
                            val value=buffer.int
                            val converted=InputEventTime.toUptimeMillis(seconds,micros,SystemClock.uptimeMillis(),System.currentTimeMillis())
                            val time=InputEventTime.acceptOrderedMillis(converted,lastTime)
                            if(time==InputEventTime.INVALID) {
                                gate.reset(); contactSettings=null; generation.incrementAndGet(); continue
                            }
                            lastTime=time
                            if(type==1 && value==1 && code in listOf(720,722,724,727)) generation.incrementAndGet()
                            if (type==1 && code==727 && value==1) {
                                contactSettings=SettingsReader.loadFreshOrNull()
                                if (contactSettings?.enabled != true || contactSettings?.cameraSlideActionsEnabled != true) {
                                    gate.reset(); break
                                }
                            }
                            val result=gate.observe(type,code,value,time)
                            if(result==CameraRawSlideGate.Result.CANCELLED) generation.incrementAndGet()
                            val direction=when(result) {
                                CameraRawSlideGate.Result.UP -> RightSlidePlanner.Direction.UP
                                CameraRawSlideGate.Result.DOWN -> RightSlidePlanner.Direction.DOWN
                                else -> continue
                            }
                            val startSettings=contactSettings ?: continue
                            contactSettings=null
                            val captured=generation.get(); val received=SystemClock.uptimeMillis()
                            worker.postDelayed({ dispatch(side,direction,captured,received,startSettings) },160)
                        }
                    }
                } catch (_: InterruptedException) { Thread.currentThread().interrupt(); return@Thread }
                catch (e: Throwable) { gate.reset(); generation.incrementAndGet(); XposedBridge.log("KeyLab raw camera observer unavailable: ${e.javaClass.simpleName}"); try { Thread.sleep(5000) } catch (_: InterruptedException) { return@Thread } }
            }
        },"keylab-raw-camera").apply { isDaemon=true; start() }
    }
    private fun dispatch(side: SideKeyController, direction: RightSlidePlanner.Direction, captured: Long, received: Long, startSettings: AppSettings) {
        try {
            if(captured!=generation.get() || side.isPowerHeld() || SystemClock.uptimeMillis()-received !in 150..650L) return
            val settings=SettingsReader.loadFreshOrNull() ?: return
            if(!settings.enabled || !settings.cameraSlideActionsEnabled || settings != startSettings) return
            val type=Class.forName("android.app.ActivityThread")
            val thread=type.getMethod("currentActivityThread").invoke(null) ?: return
            val context=type.getMethod("getSystemContext").invoke(thread) as? Context ?: return
            val keyguard=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return
            if(keyguard.isKeyguardLocked) return
            val executor=ActionExecutor().also { it.updateContext(context) }
            if(!executor.isInteractive()) return
            val plan = when (val intent = RightSlidePlanner.plan(settings,direction,true,true)) {
                is RightSlidePlanner.Intent.Action -> intent
                is RightSlidePlanner.Intent.Zoom -> {
                    XposedBridge.log("KeyLab camera zoom blocked: verified preview and touch monitor unavailable")
                    return
                }
                null -> return
            }
            if(captured!=generation.get() || side.isPowerHeld() || !CameraSlideOnce.acquire()) return
            executor.execute(plan.binding.action,plan.binding.custom,settings.copy(wakeScreenWhenOff=false),
                interactive=true,wakeScreen=false,vibrationEnabled=plan.binding.vibrate,route=ActionDispatchRoute.camera)
        } catch(e: Throwable) { XposedBridge.log("KeyLab raw slide action unavailable: ${e.javaClass.simpleName}") }
    }
}

/** Prevent duplicate dispatch when policy and raw streams both report one contact. */
internal object CameraSlideOnce {
    private var last = -1L
    @Synchronized fun acquire(): Boolean {
        val now=SystemClock.uptimeMillis()
        if(last>=0 && (now<last || now-last<350)) return false
        last=now; return true
    }
}
