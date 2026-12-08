package com.slimenull.customsidebuttonfunctions.diagnostic

import java.util.UUID

internal enum class DiagnosticMode { INPUT, ACTION }
internal enum class DiagnosticPhase { RECORDING, FINISHED, INTERRUPTED, CAPACITY }
internal enum class DiagnosticResult { RUNNING, COMPLETED, FAILED, SWITCHED, INTERRUPTED }
internal enum class DiagnosticGesture { SINGLE, DOUBLE, LONG, SLIDE_UP, SLIDE_DOWN, CHORD }

internal data class DiagnosticItem(
    val target: String = "LEFT",
    val gesture: DiagnosticGesture = DiagnosticGesture.SINGLE,
    val action: String = "NONE",
) {
    val identity: String get() = "$target/${gesture.name}/$action"
    fun valid(): Boolean = target in targets && when {
        target == "POWER" -> gesture == DiagnosticGesture.SINGLE
        target.contains('+') -> gesture == DiagnosticGesture.CHORD
        gesture == DiagnosticGesture.CHORD -> false
        gesture == DiagnosticGesture.SLIDE_UP || gesture == DiagnosticGesture.SLIDE_DOWN -> target == "RIGHT"
        else -> true
    }

    companion object {
        val targets = listOf("LEFT", "RIGHT", "VOLUME_UP", "VOLUME_DOWN", "POWER",
            "LEFT+RIGHT", "LEFT+VOLUME_UP", "LEFT+VOLUME_DOWN", "RIGHT+VOLUME_UP",
            "RIGHT+VOLUME_DOWN", "VOLUME_UP+VOLUME_DOWN")
        fun gestures(target: String): List<DiagnosticGesture> = DiagnosticGesture.entries.filter {
            DiagnosticItem(target, it).valid()
        }
    }
}

internal data class DiagnosticAttempt(
    val id: String = UUID.randomUUID().toString(),
    val item: DiagnosticItem,
    val startWallMs: Long,
    val startUptimeMs: Long,
    val configuration: String,
    val endWallMs: Long = 0,
    val endUptimeMs: Long = 0,
    val result: DiagnosticResult = DiagnosticResult.RUNNING,
    val note: String = "",
)

internal data class DiagnosticEvidence(
    val attemptId: String,
    val receivedWallMs: Long,
    val receivedUptimeMs: Long,
    val source: String,
    val status: String,
    val gapPossible: Boolean,
    val text: String,
)

internal data class DiagnosticSession(
    val id: String = UUID.randomUUID().toString(),
    val mode: DiagnosticMode,
    val startWallMs: Long,
    val startUptimeMs: Long,
    val device: String,
    val initialConfiguration: String,
    val phase: DiagnosticPhase = DiagnosticPhase.RECORDING,
    val endWallMs: Long = 0,
    val endUptimeMs: Long = 0,
    val attempts: List<DiagnosticAttempt> = emptyList(),
    val evidence: List<DiagnosticEvidence> = emptyList(),
    val warning: String = "",
    val restoreDiagnostic: Boolean = false,
) {
    val active: DiagnosticAttempt? get() = attempts.lastOrNull()?.takeIf { it.result == DiagnosticResult.RUNNING }
    val recording: Boolean get() = phase == DiagnosticPhase.RECORDING
    val retainedBytes: Int get() = initialConfiguration.toByteArray(Charsets.UTF_8).size +
        attempts.sumOf { it.configuration.toByteArray(Charsets.UTF_8).size + it.note.toByteArray(Charsets.UTF_8).size + 512 } +
        evidence.sumOf { it.text.toByteArray(Charsets.UTF_8).size + 256 }

    fun beginAttempt(item: DiagnosticItem, configuration: String, wall: Long, uptime: Long): DiagnosticSession {
        check(recording)
        check(attempts.size < DiagnosticSessionStore.MAX_ATTEMPTS)
        require(item.valid())
        require(mode != DiagnosticMode.ACTION || item.target != "POWER")
        val closed = closeAttempt(DiagnosticResult.SWITCHED, active?.note.orEmpty(), wall, uptime)
        return closed.copy(endWallMs = wall, endUptimeMs = uptime, attempts = closed.attempts + DiagnosticAttempt(item = item,
            startWallMs = wall, startUptimeMs = uptime, configuration = configuration))
    }

    fun closeAttempt(result: DiagnosticResult, note: String, wall: Long, uptime: Long,
        attemptId: String = active?.id.orEmpty()): DiagnosticSession {
        require(result != DiagnosticResult.RUNNING)
        val current = active ?: return this
        if (current.id != attemptId) return this
        return copy(endWallMs = wall, endUptimeMs = uptime,
            attempts = attempts.dropLast(1) + current.copy(result = result, note = note.take(2000),
            endWallMs = wall, endUptimeMs = uptime))
    }

    fun resume(item: DiagnosticItem, configuration: String, wall: Long, uptime: Long): DiagnosticSession {
        check(phase == DiagnosticPhase.INTERRUPTED || phase == DiagnosticPhase.FINISHED)
        check(attempts.size < DiagnosticSessionStore.MAX_ATTEMPTS)
        return copy(phase = DiagnosticPhase.RECORDING, endWallMs = wall, endUptimeMs = uptime,
            warning = "$warning\nrecording_resumed wallMs=$wall uptimeMs=$uptime; uptime belongs to each recording segment",
            evidence = evidence + DiagnosticEvidence("", wall, uptime, "session-boundary", "resumed", true,
                "Capture restarted; there is an unrecorded gap. Uptime values across device boots are independent."))
            .beginAttempt(item, configuration, wall, uptime)
    }

    fun interrupted(wall: Long): DiagnosticSession = if (!recording) this else
        closeAttempt(DiagnosticResult.INTERRUPTED, active?.note.orEmpty(), wall, endUptimeMs)
            .copy(phase = DiagnosticPhase.INTERRUPTED, endWallMs = wall,
                warning = "$warning\nprocess_interrupted; evidence after last checkpoint may be lost".trim())

    fun report(): String = buildString {
        appendLine("KeyLab test session / 测试会话 · schema=1")
        appendLine("sessionId=$id mode=$mode phase=$phase")
        appendLine("device=$device")
        appendLine("wallMs=$startWallMs..$endWallMs uptimeMs=$startUptimeMs..$endUptimeMs")
        appendLine("warning=$warning restoreDiagnosticPending=$restoreDiagnostic")
        appendLine("Results are user observations. Log dispatch/candidates do not establish action success or physical identity.")
        appendLine("项目身份由用户选择；日志按接收边界关联。原始内核时钟、logcat 历史/延迟输出可能跨项目。")
        appendLine("=== Initial configuration (may contain private commands/URLs; review before sharing) ===")
        appendLine(initialConfiguration)
        appendLine("=== Attempts (${attempts.size}) ===")
        attempts.forEach { a ->
            appendLine("attemptId=${a.id} itemId=${a.item.identity} result=${a.result}")
            appendLine("wallMs=${a.startWallMs}..${a.endWallMs} uptimeMs=${a.startUptimeMs}..${a.endUptimeMs}")
            appendLine("note=${a.note}")
            appendLine("configuration=${a.configuration}")
        }
        appendLine("=== Continuous evidence (${evidence.size}; receipt attribution only) ===")
        evidence.forEach { e ->
            appendLine("attemptId=${e.attemptId.ifEmpty { "SESSION" }} source=${e.source} status=${e.status} gapPossible=${e.gapPossible} receivedWallMs=${e.receivedWallMs} receivedUptimeMs=${e.receivedUptimeMs}")
            appendLine(e.text)
        }
    }
}

/** Extracts append-only deltas from the existing bounded collectors in linear time. */
internal class DiagnosticStreamCursor {
    private var previous = ""
    fun delta(current: String): Pair<String, Boolean> {
        if (current.startsWith(previous)) return (current.substring(previous.length) to false).also { previous = current }
        // Longest suffix(previous) equal to prefix(current); the collector may have rolled over.
        val prefix = IntArray(current.length)
        for (i in 1 until current.length) {
            var j = prefix[i - 1]
            while (j > 0 && current[i] != current[j]) j = prefix[j - 1]
            if (current[i] == current[j]) j++
            prefix[i] = j
        }
        var overlap = 0
        if (current.isNotEmpty()) previous.forEach { ch ->
            while (overlap > 0 && (overlap == current.length || ch != current[overlap])) overlap = prefix[overlap - 1]
            if (ch == current[overlap]) overlap++
        }
        previous = current
        return current.substring(overlap) to true
    }
}
