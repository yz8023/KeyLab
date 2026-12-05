package com.slimenull.customsidebuttonfunctions

import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class LiveDiagnosticLogTest {
    @After fun cleanup() { LiveDiagnosticLog.stop() }
    private fun await(condition: () -> Boolean) {
        val end=System.nanoTime()+TimeUnit.SECONDS.toNanos(8)
        while (!condition() && System.nanoTime()<end) Thread.sleep(15)
        assertTrue("timed out",condition())
    }
    private fun python(source: String): Process = ProcessBuilder("python3", "-u", "-c", source).redirectErrorStream(true).start()
    @Test fun streamIsCapturedAndStopTerminatesChild() {
        lateinit var p: Process
        LiveDiagnosticLog.start { python("import time;print('hello');time.sleep(30)").also { p=it } }
        await { LiveDiagnosticLog.snapshot().text.contains("hello") }
        val snap=LiveDiagnosticLog.stop()
        assertTrue(snap.text.contains("hello"));assertTrue(p.waitFor(5,TimeUnit.SECONDS))
    }
    @Test fun factoryFailureIsReported() {
        LiveDiagnosticLog.start { throw java.io.IOException("no root") }
        await { LiveDiagnosticLog.snapshot().status=="unavailable" }
    }
    @Test fun outputIsBounded() {
        LiveDiagnosticLog.start { python("import sys;sys.stdout.write('x'*220000);sys.stdout.flush()") }
        await { LiveDiagnosticLog.snapshot().truncated }
        val snap=LiveDiagnosticLog.snapshot();assertEquals(200000,snap.text.length)
    }
    @Test fun lateOldProcessCannotOverwriteNewSession() {
        val entered=CountDownLatch(1);val release=CountDownLatch(1)
        LiveDiagnosticLog.start {
            entered.countDown();release.await(5,TimeUnit.SECONDS)
            python("print('OLD')")
        }
        assertTrue(entered.await(5,TimeUnit.SECONDS)); LiveDiagnosticLog.stop()
        LiveDiagnosticLog.start { python("print('NEW')") }
        await { LiveDiagnosticLog.snapshot().text.contains("NEW") }
        release.countDown();Thread.sleep(200)
        assertFalse(LiveDiagnosticLog.snapshot().text.contains("OLD"))
    }
}
