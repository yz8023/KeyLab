package com.slimenull.customsidebuttonfunctions

import android.os.Build
import com.slimenull.customsidebuttonfunctions.gesture.CameraAxisEvidenceGate
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** User-started passive evdev evidence with bounded key and narrowly-scoped axis filters. */
internal object RawDiagnosticLog {
    data class Snapshot(val status: String, val text: String, val truncated: Boolean,
        val cameraAxisStatus: String = "off", val cameraAxisText: String = "", val cameraAxisCount: Int = 0,
        val cameraAxisTruncated: Boolean = false)
    private const val LIMIT = 200_000
    private val lock = Any()
    private val data = StringBuilder()
    private val cameraAxisData = StringBuilder()
    private var cameraAxisStatus = "off"
    private var cameraAxisCount = 0
    private var cameraAxisTruncated = false
    private var generation = 0L
    private var running = false
    private var child: Process? = null
    private var status = "off"
    private var truncated = false

    // Numeric EV_KEY only here. Camera axes, if enabled, use a separate, device-
    // name and range constrained filter; no arbitrary text, MSC, SYN or multitouch.
    // Absence is not proof a hardware gesture does not exist.
    private val eventPattern = Regex("^\\s*\\[\\s*(\\d+\\.\\d+)\\]\\s+(/dev/input/event\\d+):\\s+([0-9a-fA-F]{4})\\s+([0-9a-fA-F]{4})\\s+([0-9a-fA-F]{8})\\s*$")
    internal fun filterLine(line: String): String? {
        val match = eventPattern.matchEntire(line) ?: return null
        val type = match.groupValues[3].toIntOrNull(16) ?: return null
        val code = match.groupValues[4].toIntOrNull(16) ?: return null
        val value = match.groupValues[5].toLongOrNull(16) ?: return null
        val allowed = code in setOf(114, 115, 116, 143, 148, 149, 167, 212, 528, 583) ||
            code in 0x2c0..0x2e7 // BTN_TRIGGER_HAPPY family observed on target
        if (type != 1 || !allowed || value !in 0..2) return null
        return "[${match.groupValues[1]}] ${match.groupValues[2]}: 0001 ${match.groupValues[4].lowercase()} ${match.groupValues[5].lowercase()}"
    }

    data class RawSummary(val power: Int, val volumeUp: Int, val volumeDown: Int, val vendorCandidate: Int)
    /** Counts retained DOWN/UP edges, never attributes a vendor code to a physical gesture. */
    fun summarize(text: String): RawSummary {
        var power = 0; var up = 0; var down = 0; var vendor = 0
        for (line in text.lineSequence()) {
            val m = eventPattern.matchEntire(filterLine(line) ?: continue) ?: continue
            val value = m.groupValues[5].toLongOrNull(16) ?: continue
            if (value != 0L && value != 1L) continue
            when (m.groupValues[4].toIntOrNull(16)) {
                116 -> power++
                115 -> up++
                114 -> down++
                in 0x2c0..0x2e7 -> vendor++
            }
        }
        return RawSummary(power, up, down, vendor)
    }

    fun start(allowCameraAxes: Boolean = Build.MODEL == "PLG110" && Build.VERSION.SDK_INT == 36,
        factory: () -> Process = {
        ProcessBuilder("su", "-c", "exec /system/bin/getevent -t").redirectErrorStream(true).start()
    }) {
        val id: Long
        synchronized(lock) {
            if (running) return
            id = ++generation
            running = true; child = null; data.setLength(0); status = "starting"; truncated = false
            cameraAxisData.setLength(0); cameraAxisCount = 0; cameraAxisTruncated = false
            cameraAxisStatus = if (allowCameraAxes) "not_identified" else "not_supported"
        }
        thread(name = "keylab-raw-key-diagnostic", isDaemon = true) {
            val axisGate = if (allowCameraAxes) CameraAxisEvidenceGate() else null
            var process: Process? = null
            try {
                val p = factory(); process = p
                val accepted = synchronized(lock) {
                    if (running && generation == id) { child = p; status = "streaming"; true } else false
                }
                if (!accepted) { p.destroyForcibly(); return@thread }
                p.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (true) {
                        val line = reader.readLine() ?: break
                        // Feed metadata and every event to the session-local gate,
                        // never retain device banners or rejected input lines.
                        val axis = axisGate?.accept(line)
                        val filtered = filterLine(line)
                        synchronized(lock) {
                            if (!running || generation != id) return@thread
                            if (axisGate != null) {
                                cameraAxisStatus = axisGate.status()
                                if (cameraAxisStatus == "ambiguous") {
                                    cameraAxisData.setLength(0); cameraAxisCount = 0
                                } else if (axis != null) {
                                    cameraAxisCount = axisGate.acceptedCount()
                                    cameraAxisData.append(axis).append('\n')
                                    if (cameraAxisData.length > LIMIT) {
                                        val cut = cameraAxisData.indexOf("\n", cameraAxisData.length - LIMIT).let { if (it < 0) cameraAxisData.length else it + 1 }
                                        cameraAxisData.delete(0, cut); cameraAxisTruncated = true
                                    }
                                }
                            }
                            if (filtered != null) {
                                data.append(filtered).append('\n')
                                if (data.length > LIMIT) {
                                    val cut = data.indexOf("\n", data.length - LIMIT).let { if (it < 0) data.length else it + 1 }
                                    data.delete(0, cut); truncated = true
                                }
                            }
                        }
                    }
                }
                val code = p.waitFor()
                synchronized(lock) {
                    if (running && generation == id) { status = if (code == 0) "ended" else "root_or_getevent_failed"; child = null }
                }
            } catch (_: Exception) {
                synchronized(lock) { if (running && generation == id) { status = "unavailable"; child = null } }
            } finally { process?.destroy() }
        }
    }
    private fun currentSnapshot() = Snapshot(status, data.toString(), truncated,
        cameraAxisStatus, cameraAxisData.toString(), cameraAxisCount, cameraAxisTruncated)
    fun snapshot(): Snapshot = synchronized(lock) { currentSnapshot() }
    fun stop(): Snapshot {
        val old: Process?
        val result: Snapshot
        synchronized(lock) {
            result = currentSnapshot()
            running = false; generation++; old = child; child = null; status = "off"
        }
        old?.destroyForcibly()
        return result
    }

    /** Static input device capabilities, not a recording of key presses or coordinates. */
    fun capabilities(): Snapshot {
        var p: Process? = null
        return try {
            val process = ProcessBuilder("su", "-c", "/system/bin/getevent -p").redirectErrorStream(true).start()
            p = process
            val buffer = StringBuilder()
            var clipped = false
            val reader = thread(name = "keylab-input-capabilities", isDaemon = true) {
                process.inputStream.bufferedReader(Charsets.UTF_8).use { input ->
                    val chars = CharArray(4096)
                    while (true) {
                        val n = input.read(chars); if (n < 0) break
                        synchronized(buffer) {
                            val available = LIMIT - buffer.length
                            if (available > 0) buffer.append(chars, 0, minOf(n, available))
                            if (n > available) clipped = true
                        }
                    }
                }
            }
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly(); reader.join(1000); Snapshot("timeout", "", true)
            } else {
                reader.join(3000)
                val text = synchronized(buffer) { buffer.toString() }
                Snapshot(if (reader.isAlive) "reader_incomplete" else if (process.exitValue() == 0) "ok" else "failed", text,
                    synchronized(buffer) { clipped } || reader.isAlive)
            }
        } catch (_: Exception) { p?.destroyForcibly(); Snapshot("unavailable", "", false) }
    }
}
