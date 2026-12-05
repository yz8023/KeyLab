package com.slimenull.customsidebuttonfunctions

import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class RawDiagnosticLogTest {
    @After fun cleanup() { RawDiagnosticLog.stop() }
    private fun line(type: String, code: String, value: String = "00000001") = "[  123.456789] /dev/input/event2: $type $code $value"
    private fun await(condition: () -> Boolean) {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(8)
        while (!condition() && System.nanoTime() < end) Thread.sleep(15)
        assertTrue("timed out", condition())
    }
    private fun python(source: String): Process = ProcessBuilder("python3", "-u", "-c", source).redirectErrorStream(true).start()
    @Test fun acceptsOnlyExplicitNonTextKeys() {
        for (code in listOf("0072", "0073", "0074", "00d4", "0210", "02d2", "02e7"))
            assertNotNull(code, RawDiagnosticLog.filterLine(line("0001", code)))
        // Keyboard A, braille, numpad, touch and mouse buttons are discarded.
        for (code in listOf("001e", "01f1", "0200", "014a", "0110", "02e8"))
            assertNull(code, RawDiagnosticLog.filterLine(line("0001", code)))
    }
    @Test fun rawCountsOnlyAllowedEdgesAndDoNotGuessDirection() {
        val text = listOf(line("0001", "0074"), line("0001", "0073", "00000000"),
            line("0001", "0072"), line("0001", "02d2"), line("0001", "02d2", "00000002")).joinToString("\n")
        assertEquals(RawDiagnosticLog.RawSummary(1, 1, 1, 1), RawDiagnosticLog.summarize(text))
    }
    @Test fun rejectsCoordinatesScanCodesAndBadValues() {
        assertNull(RawDiagnosticLog.filterLine(line("0003", "02d2")))
        assertNull(RawDiagnosticLog.filterLine(line("0004", "02d2")))
        assertNull(RawDiagnosticLog.filterLine(line("0001", "02d2", "ffffffff")))
        assertNull(RawDiagnosticLog.filterLine("random secret data"))
        assertNull(RawDiagnosticLog.filterLine("[ 123.0] /dev/input/evil: 0001 0074 00000001"))
    }
    @Test fun recordsFilteredEventsAndTerminates() {
        lateinit var p: Process
        val a = line("0001", "0074")
        val secret = line("0001", "001e")
        val axis = line("0003", "0035")
        RawDiagnosticLog.start(allowCameraAxes = false) { python("import time; print('$a'); print('$secret'); print('$axis'); time.sleep(30)").also { p = it } }
        await { RawDiagnosticLog.snapshot().text.contains("0074") }
        val snap = RawDiagnosticLog.stop()
        assertFalse(snap.text.contains("001e")); assertFalse(snap.text.contains("0035"))
        assertTrue(p.waitFor(5, TimeUnit.SECONDS))
    }
    @Test fun oldFactoryCannotPublishIntoNewSession() {
        val entered = CountDownLatch(1); val release = CountDownLatch(1)
        RawDiagnosticLog.start(allowCameraAxes = false) { entered.countDown(); release.await(5, TimeUnit.SECONDS); python("print('${line("0001", "0072")}')") }
        assertTrue(entered.await(5, TimeUnit.SECONDS)); RawDiagnosticLog.stop()
        RawDiagnosticLog.start(allowCameraAxes = false) { python("print('${line("0001", "0073")}')") }
        await { RawDiagnosticLog.snapshot().text.contains("0073") }
        release.countDown(); Thread.sleep(200)
        assertFalse(RawDiagnosticLog.snapshot().text.contains("0072"))
    }
    @Test fun candidateAxesRequireNamedDeviceAndAreKeptSeparate() {
        val values = listOf("add device 1: /dev/input/event3", "name: \"touchscreen\"",
            line("0003", "0000", "00000032").replace("event2", "event3"), "add device 2: /dev/input/event2", "name: \"cs_press\"",
            line("0003", "0000", "00000032"), line("0003", "0019", "ffffffec"),
            line("0003", "0035", "00000032"), line("0001", "0074"))
        val script = "import time; " + values.joinToString("; ") { "print('" + it + "')" } + "; time.sleep(30)"
        RawDiagnosticLog.start(allowCameraAxes = true) { python(script) }
        await { RawDiagnosticLog.snapshot().let { it.cameraAxisCount == 2 && it.text.contains("0074") } }
        val snap = RawDiagnosticLog.stop()
        assertEquals("identified", snap.cameraAxisStatus)
        assertEquals(2, snap.cameraAxisText.lineSequence().count { it.isNotEmpty() })
        assertFalse(snap.cameraAxisText.contains("0035"))
        assertFalse(snap.text.contains("0003"))
        assertTrue(snap.text.contains("0074"))
    }
    @Test fun duplicateDeviceIdentityPurgesRetainedAxisSamples() {
        val script = "import time; print('add device 1: /dev/input/event2'); print('name: \"cs_press\"'); " +
            "print('${line("0003", "0000", "00000032")}'); print('add device 2: /dev/input/event3'); " +
            "print('name: \"cs_press\"'); time.sleep(30)"
        RawDiagnosticLog.start(allowCameraAxes = true) { python(script) }
        await { RawDiagnosticLog.snapshot().cameraAxisStatus == "ambiguous" }
        val snap = RawDiagnosticLog.stop()
        assertTrue(snap.cameraAxisText.isEmpty()); assertEquals(0, snap.cameraAxisCount)
    }
    @Test fun reportedStatusDistinguishesFailure() {
        RawDiagnosticLog.start(allowCameraAxes = false) { throw java.io.IOException("root unavailable") }
        await { RawDiagnosticLog.snapshot().status == "unavailable" }
    }
}
