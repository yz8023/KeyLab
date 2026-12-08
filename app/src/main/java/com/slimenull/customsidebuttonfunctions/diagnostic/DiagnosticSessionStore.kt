package com.slimenull.customsidebuttonfunctions.diagnostic

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/** Private versioned checkpoints. A failed replacement leaves the previous checkpoint readable. */
internal class DiagnosticSessionStore(private val directory: File) {
    // Process-local receipts: after restart the user must export again before clearing.
    private val exported = mutableMapOf<String, ByteArray>()
    val exportedCount: Int get() = exported.size

    companion object {
        const val SESSION_BYTES = 2 * 1024 * 1024
        const val FILE_BYTES = 4 * 1024 * 1024
        const val TOTAL_BYTES = 16L * 1024 * 1024
        const val MAX_ATTEMPTS = 100
        private const val MAGIC = 0x4b4c4401
    }

    private fun files(): List<File> = directory.listFiles()?.filter { it.name.matches(Regex("session-[a-zA-Z0-9-]+\\.bin")) }.orEmpty()
    fun canStart(): Boolean = files().sumOf { it.length() } + FILE_BYTES * 2L <= TOTAL_BYTES
    fun sessions(): List<DiagnosticSession> = files().sortedByDescending { it.lastModified() }.map(::load)
    fun latest(): DiagnosticSession? {
        val files = files().sortedByDescending { it.lastModified() }
        if (files.isEmpty()) return null
        // Surface corruption rather than silently replacing the most recent record.
        return load(files.first())
    }

    fun save(session: DiagnosticSession) {
        require(session.id.matches(Regex("[a-zA-Z0-9-]+")))
        val bytes = encode(session)
        check(directory.isDirectory || directory.mkdirs()) { "Cannot create diagnostic storage" }
        val target = File(directory, "session-${session.id}.bin")
        val temporary = File(directory, "checkpoint.tmp")
        check(files().filter { it != target }.sumOf { it.length() } + bytes.size * 2L <= TOTAL_BYTES) { "Diagnostic storage capacity" }
        FileOutputStream(temporary).use { out -> out.write(bytes); out.fd.sync() }
        check(temporary.renameTo(target)) { "Cannot replace diagnostic checkpoint" }
        if (exported[session.id]?.contentEquals(fingerprint(bytes)) == false) exported.remove(session.id)
    }

    private fun fingerprint(bytes: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(bytes)

    /** Called only after the complete export stream has closed successfully. */
    fun markExported(sessions: List<DiagnosticSession>) {
        sessions.filter { !it.recording && !it.restoreDiagnostic }.forEach {
            require(it.id.matches(Regex("[a-zA-Z0-9-]+")))
            exported[it.id] = fingerprint(encode(it))
        }
    }

    /** Runtime business deletion, invoked exclusively after explicit UI confirmation. */
    fun clearExported(): Set<String> {
        val removed = mutableSetOf<String>()
        for ((id, receipt) in exported.toMap()) {
            val file = File(directory, "session-$id.bin")
            if (file.isFile && file.length() in 1..FILE_BYTES.toLong() &&
                fingerprint(file.readBytes()).contentEquals(receipt)) {
                check(file.delete()) { "Cannot clear exported diagnostic archive: $id" }
                removed.add(id)
            }
            exported.remove(id)
        }
        return removed
    }

    private fun load(file: File): DiagnosticSession {
        require(file.length() in 1..FILE_BYTES.toLong()) { "Invalid checkpoint size" }
        return decode(file.readBytes())
    }

    internal fun encode(s: DiagnosticSession): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            fun text(value: String) { val utf = value.toByteArray(Charsets.UTF_8); require(utf.size <= FILE_BYTES); out.writeInt(utf.size); out.write(utf) }
            out.writeInt(MAGIC)
            text(s.id); text(s.mode.name); out.writeLong(s.startWallMs); out.writeLong(s.startUptimeMs)
            text(s.device); text(s.initialConfiguration); text(s.phase.name)
            out.writeLong(s.endWallMs); out.writeLong(s.endUptimeMs); text(s.warning); out.writeBoolean(s.restoreDiagnostic)
            out.writeInt(s.attempts.size)
            s.attempts.forEach { a ->
                text(a.id); text(a.item.target); text(a.item.gesture.name); text(a.item.action)
                out.writeLong(a.startWallMs); out.writeLong(a.startUptimeMs); text(a.configuration)
                out.writeLong(a.endWallMs); out.writeLong(a.endUptimeMs); text(a.result.name); text(a.note)
            }
            out.writeInt(s.evidence.size)
            s.evidence.forEach { e ->
                text(e.attemptId); out.writeLong(e.receivedWallMs); out.writeLong(e.receivedUptimeMs)
                text(e.source); text(e.status); out.writeBoolean(e.gapPossible); text(e.text)
            }
        }
        require(bytes.size() <= FILE_BYTES) { "Diagnostic checkpoint capacity" }
        return bytes.toByteArray()
    }

    internal fun decode(bytes: ByteArray): DiagnosticSession {
        require(bytes.size <= FILE_BYTES)
        DataInputStream(ByteArrayInputStream(bytes)).use { input ->
            fun text(): String {
                val size = input.readInt()
                require(size in 0..input.available())
                val value = ByteArray(size)
                input.readFully(value)
                return value.toString(Charsets.UTF_8)
            }
            require(input.readInt() == MAGIC) { "Unsupported diagnostic checkpoint" }
            val id = text(); val mode = DiagnosticMode.valueOf(text()); val wall = input.readLong(); val uptime = input.readLong()
            val device = text(); val configuration = text(); val phase = DiagnosticPhase.valueOf(text())
            val endWall = input.readLong(); val endUp = input.readLong(); val warning = text(); val restore = input.readBoolean()
            val attempts = List(input.readInt().also { require(it in 0..MAX_ATTEMPTS) }) {
                val aid = text(); val item = DiagnosticItem(text(), DiagnosticGesture.valueOf(text()), text())
                require(item.valid())
                DiagnosticAttempt(aid, item, input.readLong(), input.readLong(), text(), input.readLong(), input.readLong(), DiagnosticResult.valueOf(text()), text())
            }
            val evidence = List(input.readInt().also { require(it in 0..20000) }) {
                DiagnosticEvidence(text(), input.readLong(), input.readLong(), text(), text(), input.readBoolean(), text())
            }
            require(input.available() == 0)
            return DiagnosticSession(id, mode, wall, uptime, device, configuration, phase, endWall, endUp, attempts, evidence, warning, restore)
        }
    }
}
