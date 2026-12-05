package com.slimenull.customsidebuttonfunctions.xposed

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalInputRuntime
import com.slimenull.customsidebuttonfunctions.gesture.PowerSafetyFence
import com.slimenull.customsidebuttonfunctions.gesture.VolumeKeyPairFilter
import com.slimenull.customsidebuttonfunctions.model.*
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/** Passive opt-in coordinator: never consumes OS keys, power is never assignable. */
internal class MultiKeyPolicyBridge(private val side: SideKeyController) {
    private val handler=Handler(HandlerThread("keylab-multikey").apply { start() }.looper)
    private val stopped=AtomicBoolean(false)
    private val active=AtomicBoolean(false)
    private val pending=AtomicInteger(0)
    private val generation=AtomicLong(0)
    private val fence=PowerSafetyFence()
    private val volume=VolumeKeyPairFilter()
    private val executor=ActionExecutor()
    @Volatile private var powerBlocked=false
    private val scheduler=object: PhysicalInputRuntime.Scheduler {
        override fun postAt(uptime:Long, callback:()->Unit):Any {
            val r=Runnable { if(!stopped.get()) try { callback() } catch (_:Throwable){ fail() } }
            check(handler.postAtTime(r,uptime)); return r
        }
        override fun cancel(token:Any) { handler.removeCallbacks(token as Runnable) }
    }
    private val runtime=PhysicalInputRuntime(SystemClock::uptimeMillis,executor::isInteractive,{
        SettingsReader.loadFreshOrNull()?.let { s ->
            if(!s.multiKeyActionsEnabled || s.combinationEnabled || s.cursorControlMode!=CursorControlMode.DISABLED ||
                s.operationMode==OperationMode.MORSE || s.singleAction!=ActionType.NONE || s.doubleAction!=ActionType.NONE || s.longAction!=ActionType.NONE)
                s.copy(enabled=false) else s
        }
    },scheduler,{ action, settings, _ ->
        val ticket=generation.get(); val at=SystemClock.uptimeMillis()
        handler.postDelayed({
            try {
                if(stopped.get() || powerBlocked || side.isPowerHeld() || pending.get()!=0 || generation.get()!=ticket || SystemClock.uptimeMillis()-at !in 400..900L) return@postDelayed
                val fresh=SettingsReader.loadFreshOrNull() ?: return@postDelayed
                if(!fresh.enabled || !fresh.multiKeyActionsEnabled || fresh.copy(wakeScreenWhenOff=false)!=settings) return@postDelayed
                val type=Class.forName("android.app.ActivityThread")
                val thread=type.getMethod("currentActivityThread").invoke(null) ?: return@postDelayed
                val context=type.getMethod("getSystemContext").invoke(thread) as? Context ?: return@postDelayed
                val lock=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@postDelayed
                executor.updateContext(context)
                if(lock.isKeyguardLocked || !executor.isInteractive() || powerBlocked || side.isPowerHeld() || generation.get()!=ticket) return@postDelayed
                val binding=action.binding
                executor.execute(binding.action,binding.custom,fresh.copy(wakeScreenWhenOff=false),interactive=true,wakeScreen=false,
                    vibrationEnabled=binding.vibrate,route=ActionDispatchRoute.physical)
            } catch (_:Throwable) { fail() }
        },400)
    },{ fail() })

    /** Called synchronously from the phone policy hook, before settings I/O. */
    fun power(event: KeyEvent) {
        if(stopped.get()) return
        if(!fence.observe(event.action,event.repeatCount,event.flags,event.deviceId,event.eventTime,event.downTime)) { powerBlocked=true; fail(); return }
        powerBlocked=fence.isBlocked
        if(event.action==KeyEvent.ACTION_DOWN) generation.incrementAndGet()
        if(active.get()) post { runtime.power(powerBlocked) }
    }
    fun volume(event:KeyEvent, flags:Int, enabled:Boolean) {
        if(!enabled || stopped.get() || Build.MODEL != "PLG110" || Build.VERSION.SDK_INT != 36) return
        if(powerBlocked || side.isPowerHeld()) { fail(); return }
        active.set(true)
        val sourceName=try { InputDevice.getDevice(event.deviceId)?.name } catch (_:Throwable) { null }
        if(event.deviceId<0 || sourceName!="mtk-pmic-keys" || SystemClock.uptimeMillis()-event.eventTime !in 0L..400L) { fail(); return }
        val key=event.keyCode; val scan=event.scanCode; val device=event.deviceId; val source=event.source; val act=event.action
        val repeat=event.repeatCount; val eventFlags=event.flags; val eventTime=event.eventTime; val down=event.downTime
        if(act==KeyEvent.ACTION_DOWN && repeat==0) generation.incrementAndGet()
        post {
            when(volume.observe(key,scan,device,source,act,repeat,eventFlags,flags,eventTime,down)) {
                VolumeKeyPairFilter.Result.VOLUME_UP_PRESS -> runtime.physical(PhysicalKey.VOLUME_UP,true)
                VolumeKeyPairFilter.Result.VOLUME_UP_RELEASE -> runtime.physical(PhysicalKey.VOLUME_UP,false)
                VolumeKeyPairFilter.Result.VOLUME_DOWN_PRESS -> runtime.physical(PhysicalKey.VOLUME_DOWN,true)
                VolumeKeyPairFilter.Result.VOLUME_DOWN_RELEASE -> runtime.physical(PhysicalKey.VOLUME_DOWN,false)
                VolumeKeyPairFilter.Result.CANCEL_ALL -> fail()
                else -> Unit
            }
        }
    }
    fun raw(key:PhysicalKey, down:Boolean) {
        if(stopped.get()) return
        if(powerBlocked || side.isPowerHeld()) { fail(); return }
        active.set(true)
        if(down) generation.incrementAndGet()
        post { runtime.physical(key,down) }
    }
    fun fail() { if(stopped.compareAndSet(false,true)) { generation.incrementAndGet(); powerBlocked=true; handler.post { runCatching { runtime.stop() } }; XposedBridge.log("KeyLab multikey observer stopped due to ambiguous input") } }
    private fun post(block:()->Unit) {
        if(stopped.get()) return
        if(pending.incrementAndGet()>128) { pending.decrementAndGet(); fail(); return }
        if(!handler.post { try { if(!stopped.get()) block() } catch (_:Throwable){ fail() } finally { pending.decrementAndGet() } }) { pending.decrementAndGet(); fail() }
    }
}
