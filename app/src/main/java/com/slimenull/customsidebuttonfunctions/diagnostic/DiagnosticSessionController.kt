package com.slimenull.customsidebuttonfunctions.diagnostic

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.slimenull.customsidebuttonfunctions.*
import com.slimenull.customsidebuttonfunctions.data.SettingsStore
import com.slimenull.customsidebuttonfunctions.data.XposedServiceManager
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

internal data class DiagnosticUiState(
    val session: DiagnosticSession? = null,
    val busy: Boolean = true,
    val message: String = "",
    val sources: String = "",
    val exportedCount: Int = 0,
)

/** Application-owned scope survives pager disposal. Never executes an action or changes a binding. */
internal class DiagnosticSessionController private constructor(context: Context) {
    companion object {
        @Volatile private var instance: DiagnosticSessionController? = null
        fun get(context: Context): DiagnosticSessionController = instance ?: synchronized(this) {
            instance ?: DiagnosticSessionController(context.applicationContext).also { instance = it }
        }
    }
    private val app = context.applicationContext
    private val store = DiagnosticSessionStore(File(app.filesDir, "diagnostic-sessions"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutex = Mutex()
    private val mutable = MutableStateFlow(DiagnosticUiState())
    val state = mutable.asStateFlow()
    private val cursors = mutableMapOf<String, DiagnosticStreamCursor>()
    private val statuses = mutableMapOf<String, String>()
    private var sampler: Job? = null
    private var noteCheckpoint: Job? = null
    private var ownsCollectors = false

    init {
        command {
            val saved = withContext(Dispatchers.IO) { store.latest() }
            if (saved != null) {
                val recovered = saved.interrupted(saved.endWallMs.takeIf { it > 0 } ?: saved.startWallMs)
                mutable.value = mutable.value.copy(session = recovered)
                persist(recovered)
                restoreDiagnostic()
            }
        }
    }

    private fun command(showBusy: Boolean = true, block: suspend () -> Unit): Job = scope.launch {
            mutex.withLock {
                if (showBusy) mutable.value = mutable.value.copy(busy = true, message = "")
                try { block() }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) {
                    stopCollectors()
                    val s = mutable.value.session
                    if (s?.recording == true) {
                        val interrupted = s.interrupted(s.endWallMs).copy(warning = s.warning + "\nstorage_or_capture_error: ${e.javaClass.simpleName}")
                        mutable.value = mutable.value.copy(session = interrupted)
                        runCatching { persist(interrupted) }
                    }
                    runCatching { restoreDiagnostic() }
                    mutable.value = mutable.value.copy(message = "${e.javaClass.simpleName}: ${e.message.orEmpty()}")
                } finally { if (showBusy) mutable.value = mutable.value.copy(busy = false) }
            }
    }

    private fun settings(): AppSettings = ZeroKeySettings.load(app)
    private fun configuration(): String = SettingsStore.toJson(settings()).toString()
    private suspend fun persist(s: DiagnosticSession) {
        // Session writes, including notes, are serialized by command's mutex.
        mutable.value = mutable.value.copy(session = s)
        withContext(Dispatchers.IO) { store.save(s) }
        mutable.value = mutable.value.copy(exportedCount = store.exportedCount)
    }

    fun start(mode: DiagnosticMode, item: DiagnosticItem) = command {
        if (mutable.value.session?.recording == true) return@command
        check(mutable.value.session?.restoreDiagnostic != true) { "Restore diagnostic setting before starting" }
        require(item.valid())
        check(!InAppDiagnosticBuffer.isRecording()) { "Another diagnostic recorder is active" }
        check(withContext(Dispatchers.IO) { store.canStart() }) { "Diagnostic archive capacity reached; export existing records" }
        val original = settings()
        check(if (mode == DiagnosticMode.INPUT) !original.enabled else original.enabled) { "Check master switch on configuration page" }
        check(mode != DiagnosticMode.ACTION || item.target != "POWER") { "Power is input-only" }
        val wall = System.currentTimeMillis(); val uptime = SystemClock.uptimeMillis()
        val s = DiagnosticSession(mode = mode, startWallMs = wall, startUptimeMs = uptime,
            device = "${Build.MANUFACTURER}/${Build.MODEL} sdk=${Build.VERSION.SDK_INT} build=${Build.VERSION.INCREMENTAL} app=${BuildConfig.VERSION_NAME}",
            initialConfiguration = configuration(), restoreDiagnostic = !original.diagnosticEnabled,
            endWallMs = wall, endUptimeMs = uptime)
        persist(s)
        // Checkpoint ownership before enabling, so process death can recover the temporary setting.
        val sync = ZeroKeySettings.applyImported(original.copy(diagnosticEnabled = true))
        check(sync.localSaved) { "Cannot save diagnostic setting" }
        persist(s.copy(warning = "diagnosticSync local=${sync.localSaved} remote=${sync.remoteSynced}; runtime acknowledgement unknown"))
        openAttempt(item)
        if (mutable.value.session?.recording == true) startCollectors()
    }

    fun resume(item: DiagnosticItem) = command {
        val saved = mutable.value.session ?: return@command
        if (saved.recording) return@command
        check(!saved.restoreDiagnostic) { "Finish diagnostic restoration first" }
        check(!InAppDiagnosticBuffer.isRecording()) { "Another diagnostic recorder is active" }
        require(item.valid())
        val original = settings()
        check(if (saved.mode == DiagnosticMode.INPUT) !original.enabled else original.enabled) { "Check master switch on configuration page" }
        val resumed = saved.resume(item, configuration(), System.currentTimeMillis(), SystemClock.uptimeMillis())
            .copy(restoreDiagnostic = !original.diagnosticEnabled)
        check(resumed.retainedBytes < DiagnosticSessionStore.SESSION_BYTES && resumed.evidence.size < 12000) { "Session capacity reached; start a new session" }
        persist(resumed)
        val sync = ZeroKeySettings.applyImported(original.copy(diagnosticEnabled = true))
        check(sync.localSaved) { "Cannot save diagnostic setting" }
        persist(resumed.copy(warning = resumed.warning + "\ndiagnosticSync local=${sync.localSaved} remote=${sync.remoteSynced}; runtime acknowledgement unknown"))
        startCollectors()
    }

    private fun startCollectors() {
        cursors.clear(); statuses.clear()
        ownsCollectors = true
        InAppDiagnosticBuffer.begin(); SystemDiagnosticBuffer.begin(app)
        LiveDiagnosticLog.start(); RawDiagnosticLog.start()
        sampler = scope.launch {
            while (isActive) {
                delay(1000)
                command(showBusy = false) { if (mutable.value.session?.recording == true) capture() }.join()
            }
        }
    }

    private suspend fun openAttempt(item: DiagnosticItem) {
        require(item.valid())
        val s = mutable.value.session ?: return
        check(s.recording)
        if (s.attempts.size >= DiagnosticSessionStore.MAX_ATTEMPTS) { finishInternal(DiagnosticPhase.CAPACITY); return }
        check(s.mode != DiagnosticMode.ACTION || item.target != "POWER") { "Power is input-only" }
        val now = System.currentTimeMillis(); val up = SystemClock.uptimeMillis()
        val next = s.beginAttempt(item, configuration(), now, up)
        if (next.retainedBytes >= DiagnosticSessionStore.SESSION_BYTES) { finishInternal(DiagnosticPhase.CAPACITY); return }
        persist(next)
    }

    fun select(item: DiagnosticItem) = command {
        if (mutable.value.session?.recording == true) {
            capture()
            if (mutable.value.session?.recording == true) openAttempt(item)
        }
    }

    fun note(attemptId: String, value: String) = command(showBusy = false) {
        val s = mutable.value.session ?: return@command
        val active = s.active ?: return@command
        if (!s.recording || active.id != attemptId) return@command
        mutable.value = mutable.value.copy(session = s.copy(
            attempts = s.attempts.dropLast(1) + active.copy(note = value.take(2000))))
        // Application-owned debounce survives disposal of the home page.
        noteCheckpoint?.cancel()
        noteCheckpoint = scope.launch {
            delay(500)
            command(showBusy = false) { mutable.value.session?.let { persist(it) } }.join()
        }
    }

    fun result(attemptId: String, result: DiagnosticResult) = command {
        require(result == DiagnosticResult.COMPLETED || result == DiagnosticResult.FAILED)
        if (mutable.value.session?.active?.id != attemptId) return@command
        capture()
        val s = mutable.value.session ?: return@command
        if (s.recording) persist(s.closeAttempt(result, s.active?.note.orEmpty(),
            System.currentTimeMillis(), SystemClock.uptimeMillis(), attemptId))
    }

    fun finish() = command { finishInternal(DiagnosticPhase.FINISHED) }
    fun restore() = command { restoreDiagnostic() }

    private suspend fun capture() {
        var s = mutable.value.session ?: return
        if (!s.recording) return
        val live = LiveDiagnosticLog.snapshot(); val raw = RawDiagnosticLog.snapshot()
        val relay = SystemDiagnosticBuffer.snapshot(); val window = InAppDiagnosticBuffer.snapshot()
        val sources = listOf(
            Triple("logcat", live.status, live.text to live.truncated),
            Triple("raw-key", raw.status, raw.text to raw.truncated),
            Triple("raw-axis", raw.cameraAxisStatus, raw.cameraAxisText to raw.cameraAxisTruncated),
            Triple("system-relay", relay.status, relay.text to relay.truncated),
            Triple("app-window", "recording", window.text to window.truncated),
            Triple("framework", "connection", "connected=${XposedServiceManager.isModuleActive} generation=${XposedServiceManager.connection.value.generation}" to false),
        )
        val wall = System.currentTimeMillis(); val up = SystemClock.uptimeMillis()
        for ((source, status, snapshot) in sources) {
            val (delta, rolled) = cursors.getOrPut(source) { DiagnosticStreamCursor() }.delta(snapshot.first)
            val changed = statuses.put(source, status) != status
            if (delta.isEmpty() && !changed && !rolled) continue
            val e = DiagnosticEvidence(s.active?.id.orEmpty(), wall, up, source, status, rolled || snapshot.second, delta)
            val next = s.copy(evidence = s.evidence + e, endWallMs = wall, endUptimeMs = up)
            if (next.retainedBytes >= DiagnosticSessionStore.SESSION_BYTES || next.evidence.size >= 12000) {
                persist(s.copy(warning = s.warning + "\ncapacity_reached; final chunk omitted"))
                finishInternal(DiagnosticPhase.CAPACITY, captureFinal = false)
                return
            }
            s = next
        }
        mutable.value = mutable.value.copy(sources = sources.joinToString(" · ") { "${it.first}=${it.second}" })
        persist(s.copy(endWallMs = wall, endUptimeMs = up))
        val currentSettings = settings()
        if ((s.mode == DiagnosticMode.INPUT && currentSettings.enabled) ||
            (s.mode == DiagnosticMode.ACTION && !currentSettings.enabled)) {
            val latest = mutable.value.session ?: return
            persist(latest.copy(endWallMs = wall, endUptimeMs = up,
                warning = latest.warning + "\nmaster_switch_changed; mode_precondition_lost"))
            finishInternal(DiagnosticPhase.INTERRUPTED, captureFinal = false)
        }
    }

    private fun stopCollectors() {
        sampler?.cancel(); sampler = null
        if (!ownsCollectors) return
        ownsCollectors = false
        InAppDiagnosticBuffer.finish(); LiveDiagnosticLog.stop(); RawDiagnosticLog.stop(); SystemDiagnosticBuffer.stop()
    }

    private suspend fun finishInternal(phase: DiagnosticPhase, captureFinal: Boolean = true) {
        if (mutable.value.session?.recording != true) return
        if (captureFinal) capture()
        val s = mutable.value.session ?: return
        if (!s.recording) return
        stopCollectors()
        persist(s.closeAttempt(DiagnosticResult.INTERRUPTED, s.active?.note.orEmpty(), System.currentTimeMillis(), SystemClock.uptimeMillis())
            .copy(phase = phase, endWallMs = System.currentTimeMillis(), endUptimeMs = SystemClock.uptimeMillis()))
        restoreDiagnostic()
    }

    private suspend fun restoreDiagnostic() {
        val s = mutable.value.session ?: return
        if (!s.restoreDiagnostic) return
        val result = ZeroKeySettings.applyImported(settings().copy(diagnosticEnabled = false))
        // SettingsStore queues a locally saved snapshot for sync on framework rebind.
        persist(s.copy(restoreDiagnostic = !result.localSaved,
            warning = s.warning + "\nrestoreDiagnostic local=${result.localSaved} remote=${result.remoteSynced}"))
    }

    fun export(uri: Uri) = command {
        // SAF can return after the user has already started another session.
        if (mutable.value.session?.recording == true) {
            mutable.value = mutable.value.copy(message = app.getString(R.string.session_other_busy))
            return@command
        }
        withContext(Dispatchers.IO) {
            val reports = store.sessions()
            check(reports.isNotEmpty()) { "No diagnostic records" }
            val output = app.contentResolver.openOutputStream(uri, "wt") ?: error("Cannot open document")
            output.bufferedWriter(Charsets.UTF_8).use { writer ->
                reports.forEach { writer.write(it.report()); writer.write("\n\n") }
            }
            store.markExported(reports)
        }
        mutable.value = mutable.value.copy(message = app.getString(R.string.session_exported),
            exportedCount = store.exportedCount)
    }

    fun clearExported() = command {
        if (mutable.value.session?.recording == true || mutable.value.session?.restoreDiagnostic == true) return@command
        noteCheckpoint?.cancel()
        try {
            val removed = withContext(Dispatchers.IO) { store.clearExported() }
            mutable.value = mutable.value.copy(message = app.getString(R.string.session_archives_cleared, removed.size))
        } finally {
            // Reflect partial deletion too, so later commands cannot recreate a deleted session.
            val latest = withContext(Dispatchers.IO) { store.latest() }
            mutable.value = mutable.value.copy(session = latest, exportedCount = store.exportedCount)
        }
    }
}
