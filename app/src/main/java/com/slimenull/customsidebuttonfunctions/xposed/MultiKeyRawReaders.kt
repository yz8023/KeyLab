package com.slimenull.customsidebuttonfunctions.xposed

import android.os.Build
import android.os.Process
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import android.system.StructPollfd
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalKeyConfigurationPolicy
import com.slimenull.customsidebuttonfunctions.gesture.RawKeyDemandSession
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as Status

/** Passive readers for explicitly observed PLG110 candidates; does not grab evdev devices. */
internal object MultiKeyRawReaders {
    private val started=AtomicBoolean(false)
    fun start(bridge:MultiKeyPolicyBridge) {
        if(Process.myUid()!=Process.SYSTEM_UID || Build.MODEL!="PLG110" || Build.VERSION.SDK_INT!=36 || !started.compareAndSet(false,true)) return
        startReader(bridge,"gpio-keys",735,PhysicalKey.LEFT)
        startReader(bridge,"cs_press",722,PhysicalKey.RIGHT)
    }
    private fun startReader(bridge:MultiKeyPolicyBridge, name:String, expected:Int, key:PhysicalKey) {
        Thread({
            var lastDiscoveryLog = -1L
            try {
            while(!bridge.isStopped()) {
                var session:RawKeyDemandSession?=null
                try {
                    val settings=SettingsReader.loadFreshOrNull()
                    if(!PhysicalKeyConfigurationPolicy.observes(settings,key)) {
                        BridgeRuntimeStatus.source(name, Status.SourceState.IDLE)
                        Thread.sleep(500)
                        continue
                    }
                    BridgeRuntimeStatus.source(name, Status.SourceState.STARTING)
                    val discovery = RawInputDiscovery.resolve(name)
                    val event = discovery.event
                    if(event == null) {
                        BridgeRuntimeStatus.source(name, Status.SourceState.MISSING)
                        val now = SystemClock.uptimeMillis()
                        if (lastDiscoveryLog < 0 || now - lastDiscoveryLog >= 60_000) {
                            lastDiscoveryLog = now
                            XposedBridge.log("KeyLab input discovery: source=$name uid=${Process.myUid()} ${discovery.detail}")
                        }
                        // Recheck demand promptly even while this source is absent.
                        Thread.sleep(500)
                        continue
                    }
                    XposedBridge.log("KeyLab input resolved: source=$name event=$event via=${discovery.detail}")
                    FileInputStream(File("/dev/input",event)).use { stream ->
                        BridgeRuntimeStatus.source(name, Status.SourceState.READY)
                        val data=ByteArray(if(Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) 24 else 16)
                        val input=RawKeyDemandSession()
                        session=input
                        val poll=StructPollfd().apply { fd=stream.fd; events=OsConstants.POLLIN.toShort() }
                        var lastTime=-1L
                        while(!bridge.isStopped()) {
                            val required=PhysicalKeyConfigurationPolicy.observes(SettingsReader.loadFreshOrNull(),key)
                            if(input.update(required)) bridge.cancelActions()
                            if(!required && !input.held) {
                                bridge.cancelActions()
                                break
                            }
                            BridgeRuntimeStatus.source(name, if(required) Status.SourceState.READY else Status.SourceState.DRAINING)
                            if(Os.poll(arrayOf(poll),500)==0) continue
                            if(poll.revents.toInt() and (OsConstants.POLLERR or OsConstants.POLLHUP or OsConstants.POLLNVAL)!=0)
                                throw java.io.EOFException()
                            var n=0; while(n<data.size) { val read=stream.read(data,n,data.size-n); if(read<=0) throw java.io.EOFException(); n+=read }
                            val demandNow=PhysicalKeyConfigurationPolicy.observes(SettingsReader.loadFreshOrNull(),key)
                            if(input.update(demandNow)) bridge.cancelActions()
                            if(!demandNow && !input.held) {
                                bridge.cancelActions()
                                break
                            }
                            val buf=ByteBuffer.wrap(data).order(ByteOrder.nativeOrder())
                            val sec=if(data.size==24) buf.long else buf.int.toLong()
                            val usec=if(data.size==24) buf.long else buf.int.toLong()
                            val type=buf.short.toInt() and 65535; val code=buf.short.toInt() and 65535; val value=buf.int
                            if(type==0 && code==3) { bridge.fail(Status.Reason.STREAM_LOST); break }
                            if(type!=1 || code!=expected) continue
                            val converted=InputEventTime.toUptimeMillis(sec,usec,SystemClock.uptimeMillis(),System.currentTimeMillis())
                            val time=InputEventTime.acceptOrderedMillis(converted,lastTime)
                            if(time==InputEventTime.INVALID) { bridge.fail(Status.Reason.INVALID_EVENT); break }
                            lastTime=time
                            // Keep draining releases across settings changes; the runtime
                            // reloads settings and cancels actions without losing key ownership.
                            when(input.observe(value,demandNow)) {
                                RawKeyDemandSession.Edge.PRESS -> bridge.raw(key,true)
                                RawKeyDemandSession.Edge.RELEASE -> bridge.raw(key,false)
                                RawKeyDemandSession.Edge.IGNORE -> Unit
                                RawKeyDemandSession.Edge.INVALID -> { bridge.fail();break }
                            }
                        }
                    }
                    if(!bridge.isStopped()) BridgeRuntimeStatus.source(name, Status.SourceState.IDLE)
                } catch (_:InterruptedException) {
                    bridge.fail(Status.Reason.INTERRUPTED)
                    Thread.currentThread().interrupt()
                    return@Thread
                } catch (e:Throwable) {
                    // Losing an input stream also loses the ability to prove key release.
                    if(session?.held==true || PhysicalKeyConfigurationPolicy.observes(SettingsReader.loadFreshOrNull(),key)) {
                        bridge.fail(Status.Reason.READER_UNAVAILABLE)
                    } else {
                        bridge.cancelActions()
                        BridgeRuntimeStatus.source(name, Status.SourceState.IDLE)
                    }
                    XposedBridge.log("KeyLab physical reader unavailable: source=$name ${e.javaClass.simpleName}:${e.message}")
                    if(bridge.isStopped()) return@Thread
                }
                if(bridge.isStopped()) return@Thread
                try { Thread.sleep(500) } catch (_:InterruptedException) {
                    bridge.fail(Status.Reason.INTERRUPTED)
                    Thread.currentThread().interrupt()
                    return@Thread
                }
            }
            } finally {
                BridgeRuntimeStatus.source(name, Status.SourceState.STOPPED)
            }
        },"keylab-raw-${key.name.lowercase()}").apply { isDaemon=true; start() }
    }
}
