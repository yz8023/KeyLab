package com.slimenull.customsidebuttonfunctions

import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/** Only executes a fixed diagnostic command; no user-provided shell input. */
internal object DiagnosticLogReader {
    data class Result(val status: String, val output: String, val truncated: Boolean = false)
    private const val LIMIT = 200_000

    fun read(): Result {
        var process: Process? = null
        return try {
            val child = ProcessBuilder(
                "su", "-c", "/system/bin/logcat -d -v time -s KeyLabDiag:I"
            ).redirectErrorStream(true).start()
            process = child
            val buffer = StringBuilder()
            var truncated = false
            var readFailed = false
            val reader = thread(name = "keylab-log-reader", isDaemon = true) {
                runCatching {
                    child.inputStream.bufferedReader(Charsets.UTF_8).use { input ->
                        val chars = CharArray(4096)
                        while (true) {
                            val n = input.read(chars)
                            if (n < 0) break
                            synchronized(buffer) {
                                buffer.append(chars, 0, n)
                                if (buffer.length > LIMIT) {
                                    truncated = true
                                    buffer.delete(0, buffer.length - LIMIT)
                                }
                            }
                        }
                    }
                }.onFailure { synchronized(buffer) { readFailed = true } }
            }
            if (!child.waitFor(30, TimeUnit.SECONDS)) {
                child.destroyForcibly()
                reader.join(1000)
                Result("root_timeout", "Root 授权或日志读取超时。请检查 SukiSU 是否弹出了授权请求。")
            } else {
                reader.join(3000)
                val (text, clipped, failed) = synchronized(buffer) { Triple(buffer.toString(), truncated, readFailed) }
                if (reader.isAlive) Result("reader_incomplete", text, true)
                else if (failed) Result("reader_failed", text, true)
                else if (child.exitValue() == 0) Result("ok", text, clipped)
                else Result("root_or_logcat_failed (${child.exitValue()})", text, clipped)
            }
        } catch (e: Exception) {
            process?.destroyForcibly()
            Result("error: ${e.javaClass.simpleName}", e.message.orEmpty())
        }
    }
}
