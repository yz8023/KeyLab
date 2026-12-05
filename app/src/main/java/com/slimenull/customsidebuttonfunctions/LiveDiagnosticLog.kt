package com.slimenull.customsidebuttonfunctions

import kotlin.concurrent.thread

/**
 * Fixed, passive logcat stream for a user-started diagnostic session. No injection,
 * capture or interception of keys. Bounded in-memory buffer, never persisted here.
 * A dump at stop supplements this stream because delivery can be delayed or lost.
 */
internal object LiveDiagnosticLog {
    data class Snapshot(val status: String, val text: String, val truncated: Boolean)
    private const val LIMIT = 200_000
    private val lock = Any()
    private val data = StringBuilder()
    private var generation = 0L
    private var running = false
    private var child: Process? = null
    private var status = "off"
    private var truncated = false

    fun start(factory: () -> Process = {
        ProcessBuilder("su", "-c", "exec /system/bin/logcat -v time -s KeyLabDiag:I")
            .redirectErrorStream(true).start()
    }) {
        val id: Long
        synchronized(lock) {
            if (running) return
            generation++
            id = generation
            running = true
            child = null
            data.setLength(0)
            truncated = false
            status = "starting"
        }
        thread(name = "keylab-live-diagnostic", isDaemon = true) {
            var process: Process? = null
            try {
                val p = factory()
                process = p
                val accepted = synchronized(lock) {
                    if (running && id == generation) { child = p; status = "streaming"; true } else false
                }
                if (!accepted) { p.destroyForcibly(); return@thread }
                p.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    val chars = CharArray(4096)
                    while (true) {
                        val n = reader.read(chars)
                        if (n < 0) break
                        synchronized(lock) {
                            if (!running || id != generation) return@thread
                            data.append(chars, 0, n)
                            if (data.length > LIMIT) {
                                data.delete(0, data.length - LIMIT)
                                truncated = true
                            }
                        }
                    }
                }
                val code = p.waitFor()
                synchronized(lock) {
                    if (id == generation && running) { status = if (code == 0) "ended" else "root_or_logcat_failed"; child = null }
                }
            } catch (_: Exception) {
                synchronized(lock) { if (id == generation && running) { status = "unavailable"; child = null } }
            } finally {
                process?.destroy()
            }
        }
    }
    fun snapshot(): Snapshot = synchronized(lock) { Snapshot(status, data.toString(), truncated) }
    fun stop(): Snapshot {
        val old: Process?
        val snapshot: Snapshot
        synchronized(lock) {
            snapshot = Snapshot(status, data.toString(), truncated)
            running = false
            generation++
            old = child
            child = null
            status = "off"
        }
        old?.destroyForcibly()
        return snapshot
    }
}
