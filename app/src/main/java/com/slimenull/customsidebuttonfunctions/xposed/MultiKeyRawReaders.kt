package com.slimenull.customsidebuttonfunctions.xposed

import android.os.Build
import android.os.Process
import android.os.SystemClock
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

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
            while(true) {
                try {
                    val settings=SettingsReader.loadFreshOrNull()
                    if(settings?.enabled!=true || !settings.multiKeyActionsEnabled) { Thread.sleep(1500); continue }
                    val devices=File("/sys/class/input").listFiles()?.filter { it.name.matches(Regex("event[0-9]+")) &&
                        runCatching { File(it,"device/name").readText().trim()==name }.getOrDefault(false) } ?: emptyList()
                    if(devices.size!=1) { Thread.sleep(5000); continue }
                    FileInputStream(File("/dev/input",devices.single().name)).use { stream ->
                        val data=ByteArray(if(Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()) 24 else 16)
                        var held=false; var downTime=-1L
                        while(true) {
                            var n=0; while(n<data.size) { val read=stream.read(data,n,data.size-n); if(read<=0) throw java.io.EOFException(); n+=read }
                            val buf=ByteBuffer.wrap(data).order(ByteOrder.nativeOrder())
                            val sec=if(data.size==24) buf.long else buf.int.toLong()
                            val usec=if(data.size==24) buf.long else buf.int.toLong()
                            val type=buf.short.toInt() and 65535; val code=buf.short.toInt() and 65535; val value=buf.int
                            if(type==0 && code==3) { bridge.fail(); break }
                            if(type!=1 || code!=expected) continue
                            if(sec<0 || sec>Long.MAX_VALUE/1000 || usec !in 0L..999999L) { bridge.fail(); break }
                            val time=sec*1000+usec/1000
                            if(SystemClock.uptimeMillis()-time !in 0L..500L) { bridge.fail(); break }
                            val fresh=SettingsReader.loadFreshOrNull()
                            if(fresh?.enabled!=true || !fresh.multiKeyActionsEnabled) { if(held) bridge.fail(); break }
                            when(value) {
                                1 -> { if(held){bridge.fail();break}; held=true;downTime=time;bridge.raw(key,true) }
                                0 -> { if(!held || time<downTime){bridge.fail();break}; held=false;bridge.raw(key,false) }
                                2 -> if(!held){bridge.fail();break}
                                else -> { bridge.fail();break }
                            }
                        }
                    }
                } catch (_:InterruptedException) { Thread.currentThread().interrupt(); return@Thread }
                catch (e:Throwable) { XposedBridge.log("KeyLab physical reader unavailable: ${e.javaClass.simpleName}") }
                try { Thread.sleep(5000) } catch (_:InterruptedException) { return@Thread }
            }
        },"keylab-raw-${key.name.lowercase()}").apply { isDaemon=true; start() }
    }
}
