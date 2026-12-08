package com.slimenull.customsidebuttonfunctions

import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.data.XposedServiceManager
import com.slimenull.customsidebuttonfunctions.gesture.AutoKeyAnalyzer
import com.slimenull.customsidebuttonfunctions.gesture.RawKeyPairAnalyzer
import com.slimenull.customsidebuttonfunctions.gesture.VolumeStatusLog
import com.slimenull.customsidebuttonfunctions.gesture.ActionRouteStatusLog
import com.slimenull.customsidebuttonfunctions.gesture.KeyPairAudit
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun liveStatusRes(status: String): Int = when (status) {
    "starting" -> R.string.auto_diag_status_starting
    "streaming" -> R.string.auto_diag_status_streaming
    "ended" -> R.string.auto_diag_status_ended
    "root_or_logcat_failed", "unavailable" -> R.string.auto_diag_status_failed
    "app_window_only" -> R.string.auto_diag_status_app_window
    else -> R.string.auto_diag_status_off
}

/** Passive, user-triggered log analysis. It never sets a binding or consumes a key. */
@Composable
internal fun AutoDiagnosticDialog(settings: AppSettings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var start by rememberSaveable { mutableLongStateOf(0L) }
    var enabledForSession by rememberSaveable { mutableStateOf(false) }
    var systemLogsRequested by rememberSaveable { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    var busy by remember { mutableStateOf(false) }
    // Large raw evidence must not be put into Android saved-instance-state Binder transactions.
    var report by remember { mutableStateOf("") }
    var markers by rememberSaveable { mutableStateOf("") }
    var rawStatus by remember { mutableStateOf("off") }
    var relayStatus by remember { mutableStateOf("off") }
    var relayCount by remember { mutableStateOf(0) }
    var rawCount by remember { mutableStateOf(0) }
    var cameraAxisCount by remember { mutableStateOf(0) }
    var cameraAxisStatus by remember { mutableStateOf("off") }
    var rawSummary by remember { mutableStateOf(RawDiagnosticLog.RawSummary(0, 0, 0, 0)) }
    var message by rememberSaveable { mutableStateOf("") }
    var live by remember { mutableStateOf<AutoKeyAnalyzer.Report?>(null) }
    var liveStatus by remember { mutableStateOf("off") }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && report.isNotBlank()) scope.launch {
            message = runCatching {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri) ?: error("Cannot open document")
                    stream.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                }
            }.fold({ resources.getString(R.string.auto_diag_export_ok) },
                { resources.getString(R.string.auto_diag_export_error, it.message ?: it.javaClass.simpleName) })
        }
    }
    fun restore(): String {
        if (!systemLogsRequested) return resources.getString(R.string.auto_diag_app_only)
        if (!enabledForSession) return resources.getString(R.string.auto_diag_manual_off)
        enabledForSession = false
        val current = ZeroKeySettings.value ?: settings
        val result = ZeroKeySettings.applyImported(current.copy(diagnosticEnabled = false))
        return resources.getString(if (result.localSaved && result.remoteSynced) R.string.auto_diag_auto_off else R.string.auto_diag_restore_failed)
    }
    LaunchedEffect(start) {
        if (start == 0L) { live = null; liveStatus = "off"; return@LaunchedEffect }
        // After process death the saved timestamp cannot resurrect the RAM-only
        // buffers or the logcat child. Stop rather than showing fabricated results.
        if (!InAppDiagnosticBuffer.isRecording()) {
            LiveDiagnosticLog.stop()
            RawDiagnosticLog.stop()
            SystemDiagnosticBuffer.stop()
            start = 0L
            message = resources.getString(R.string.auto_diag_session_interrupted) + "\n" + restore()
            return@LaunchedEffect
        }
        val began = start
        while (true) {
            val now = SystemClock.uptimeMillis()
            val app = InAppDiagnosticBuffer.snapshot()
            val stream = LiveDiagnosticLog.snapshot()
            liveStatus = stream.status
            val raw = RawDiagnosticLog.snapshot()
            val relay = SystemDiagnosticBuffer.snapshot()
            relayStatus = relay.status
            relayCount = if (relay.text.isEmpty()) 0 else relay.text.count { it == '\n' } + 1
            rawStatus = raw.status
            rawCount = raw.text.count { it == '\n' }
            cameraAxisCount = raw.cameraAxisCount
            cameraAxisStatus = raw.cameraAxisStatus
            rawSummary = withContext(Dispatchers.Default) { RawDiagnosticLog.summarize(raw.text) }
            live = withContext(Dispatchers.Default) {
                AutoKeyAnalyzer.analyze(stream.text + "\n" + app.text + "\n" + relay.text, began, now)
            }
            delay(1000)
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy && start == 0L) onDismiss() },
        title = { Text(stringResource(R.string.auto_diag_title)) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 500.dp)
                .onPreviewKeyEvent { InAppDiagnosticBuffer.record(it.nativeKeyEvent); false }
                .focusRequester(focusRequester).focusable().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LaunchedEffect(start) { if (start != 0L) runCatching { focusRequester.requestFocus() } }
                if (start == 0L) {
                    Text(stringResource(R.string.auto_diag_instructions), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_scope), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_raw_scope), style = MaterialTheme.typography.bodySmall)
                    if (settings.enabled) Text(stringResource(R.string.auto_diag_master_on), color = MaterialTheme.colorScheme.error)
                    if (!XposedServiceManager.isModuleActive) Text(stringResource(R.string.auto_diag_service_off), style = MaterialTheme.typography.bodySmall)
                    Button(enabled = !busy && !settings.enabled, modifier = Modifier.fillMaxWidth(), onClick = {
                        report = ""; message = ""; markers = ""
                        systemLogsRequested = XposedServiceManager.isModuleActive
                        if (systemLogsRequested) {
                            val wasEnabled = settings.diagnosticEnabled
                            // Republish disabled master state. A successful write is not a
                            // runtime acknowledgement by system_server.
                            val result = ZeroKeySettings.applyImported(settings.copy(diagnosticEnabled = true))
                            if (!(result.localSaved && result.remoteSynced)) {
                                message = resources.getString(R.string.auto_diag_save_failed)
                                if (!wasEnabled) {
                                    val rollback = ZeroKeySettings.applyImported(settings.copy(diagnosticEnabled = false))
                                    message += "\n" + if (rollback.localSaved && rollback.remoteSynced) resources.getString(R.string.auto_diag_auto_off)
                                        else resources.getString(R.string.auto_diag_restore_failed)
                                }
                                return@Button
                            }
                            enabledForSession = !wasEnabled
                        } else enabledForSession = false
                        InAppDiagnosticBuffer.begin()
                        SystemDiagnosticBuffer.begin(context)
                        start = SystemClock.uptimeMillis().coerceAtLeast(1)
                        LiveDiagnosticLog.start()
                        RawDiagnosticLog.start()
                    }) { Text(stringResource(R.string.auto_diag_start)) }
                } else {
                    Text(stringResource(R.string.auto_diag_running))
                    Text(stringResource(R.string.auto_diag_live_status, stringResource(liveStatusRes(liveStatus))), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_live_instruction), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_relay_status, relayStatus, relayCount), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_raw_live, rawStatus, rawCount), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_raw_groups, rawSummary.power, rawSummary.volumeUp, rawSummary.volumeDown, rawSummary.vendorCandidate), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_camera_axis, cameraAxisStatus, cameraAxisCount), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.auto_diag_marker_help), style = MaterialTheme.typography.bodySmall)
                    listOf(
                        "right-press" to R.string.auto_diag_marker_press,
                        "right-slide-up" to R.string.auto_diag_marker_up,
                        "right-slide-down" to R.string.auto_diag_marker_down,
                        "other" to R.string.auto_diag_marker_other
                    ).forEach { (label, textRes) ->
                        OutlinedButton(enabled = !busy && markers.count { it == '\n' } < 80, onClick = {
                            markers += "marker=$label uptimeMs=${SystemClock.uptimeMillis()} elapsedMs=${SystemClock.elapsedRealtime()}\n"
                        }) { Text(stringResource(textRes)) }
                    }
                    if (markers.isNotEmpty()) Text(stringResource(R.string.auto_diag_marker_count, markers.count { it == '\n' }), style = MaterialTheme.typography.bodySmall)
                    val labelIds = mapOf(
                        AutoKeyAnalyzer.Category.POWER to R.string.auto_diag_power,
                        AutoKeyAnalyzer.Category.VOLUME_UP to R.string.auto_diag_vup,
                        AutoKeyAnalyzer.Category.VOLUME_DOWN to R.string.auto_diag_vdown,
                        AutoKeyAnalyzer.Category.LEFT_CANDIDATE to R.string.auto_diag_left,
                        AutoKeyAnalyzer.Category.CAMERA_CANDIDATE to R.string.auto_diag_camera,
                        AutoKeyAnalyzer.Category.OTHER_OR_CONFLICT to R.string.auto_diag_other
                    )
                    labelIds.forEach { (category, label) ->
                        val group = live?.groups?.get(category)
                        val count = group?.total() ?: 0
                        Text(if (count == 0) stringResource(R.string.auto_diag_live_wait, stringResource(label))
                            else stringResource(R.string.auto_diag_live_seen, stringResource(label), group?.down ?: 0, group?.up ?: 0),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    live?.events?.lastOrNull()?.let { event ->
                        val label = labelIds.getValue(AutoKeyAnalyzer.classify(event))
                        val edge = if (event.action == 0) R.string.auto_diag_edge_down else R.string.auto_diag_edge_up
                        Text(stringResource(R.string.auto_diag_latest, stringResource(label), stringResource(edge), event.time),
                            style = MaterialTheme.typography.bodySmall)
                    }
                    Button(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = {
                        val began = start
                        val ended = SystemClock.uptimeMillis()
                        if (ended < began) {
                            InAppDiagnosticBuffer.finish()
                            LiveDiagnosticLog.stop()
                            RawDiagnosticLog.stop()
                            SystemDiagnosticBuffer.stop()
                            start = 0L
                            message = resources.getString(R.string.auto_diag_during_reboot) + "\n" + restore()
                            return@Button
                        }
                        busy = true
                        val appEvents = InAppDiagnosticBuffer.finish()
                        val streaming = LiveDiagnosticLog.stop()
                        val raw = RawDiagnosticLog.stop()
                        val relay = SystemDiagnosticBuffer.stop()
                        val sessionMarkers = markers
                        message = resources.getString(R.string.auto_diag_loading)
                        scope.launch {
                            try {
                                delay(350) // let pending passive log writes reach logcat
                                val read = withContext(Dispatchers.IO) { DiagnosticLogReader.read() }
                                val combined = read.copy(output = read.output + "\n" + streaming.text + "\n" + appEvents.text + "\n" + relay.text,
                                    truncated = read.truncated || streaming.truncated || appEvents.truncated || relay.truncated)
                                val capabilities = withContext(Dispatchers.IO) { RawDiagnosticLog.capabilities() }
                                val rawPairs = withContext(Dispatchers.Default) { RawKeyPairAnalyzer.analyze(raw.text) }
                                val volumeMessages = withContext(Dispatchers.Default) {
                                    VolumeStatusLog.events(read.output + "\n" + streaming.text, began, ended)
                                }
                                val actionMessages = withContext(Dispatchers.Default) {
                                    ActionRouteStatusLog.events(read.output + "\n" + streaming.text, began, ended)
                                }
                                val status = streaming.status
                                report = resources.getString(R.string.auto_diag_live_status, resources.getString(liveStatusRes(status))) + "\n" +
                                    buildAutoReport(context, combined, began, ended) + buildString {
                                        appendLine(); appendLine("system_relay_status=${relay.status} system_relay_truncated=${relay.truncated}")
                                        appendLine("=== Volume route status (logcat is unauthenticated; not proof of operation) ===")
                                        if (volumeMessages.isEmpty()) appendLine("(no retained status messages)")
                                        else volumeMessages.forEach { appendLine(it) }
                                        appendLine("=== Action dispatch and window result (unauthenticated logcat; dispatch is not success) ===")
                                        if (actionMessages.isEmpty()) appendLine("(no retained action status messages)")
                                        else actionMessages.forEach { appendLine(it) }
                                        appendLine("=== Optional user markers (labels are user claims, not proof) ===")
                                        append(sessionMarkers.ifEmpty { "(none)\n" })
                                        appendLine("=== Raw EV_KEY pairs (same device and code; not a physical or gesture identification) ===")
                                        appendLine("pairs=${rawPairs.pairs.size} unmatched=${rawPairs.unmatched} invalidated=${rawPairs.invalidated} limited=${rawPairs.limited} source_truncated=${raw.truncated}")
                                        rawPairs.pairs.take(100).forEach { pair ->
                                            appendLine("device=${pair.device} linuxCode=${pair.code} downMs=${pair.downMs} upMs=${pair.upMs} durationMs=${pair.upMs - pair.downMs}")
                                        }
                                        if (rawPairs.pairs.size > 100) appendLine("(first 100 pairs only)")
                                        appendLine("Kernel clock correspondence with Android uptime has not been verified; do not use these pairs for action routing.")
                                        appendLine("=== Filtered raw EV_KEY events (kernel timestamps; clock correspondence unverified) ===")
                                        appendLine("status=${raw.status} truncated=${raw.truncated}")
                                        append(raw.text.ifEmpty { "(no retained raw events)\n" })
                                        appendLine("=== Candidate cs_press ABS samples (not verified as gesture or direction) ===")
                                        appendLine("status=${raw.cameraAxisStatus} accepted=${raw.cameraAxisCount} truncated=${raw.cameraAxisTruncated}")
                                        appendLine("Only reported cs_press: ABS 0000 (0..100) / 0019 (-20..20); device name is not proof of physical identity. Kernel clock correspondence is unverified.")
                                        append(raw.cameraAxisText.ifEmpty { "(no retained axis samples)\n" })
                                        appendLine("=== Input device capabilities (device names and paths) ===")
                                        appendLine("status=${capabilities.status} truncated=${capabilities.truncated}")
                                        append(capabilities.text)
                                    }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                report = resources.getString(R.string.auto_diag_analysis_error, e.javaClass.simpleName)
                            } finally {
                                start = 0L
                                message = restore()
                                busy = false
                            }
                        }
                    }) { Text(stringResource(R.string.auto_diag_stop)) }
                    TextButton(enabled = !busy, onClick = {
                        InAppDiagnosticBuffer.finish()
                        LiveDiagnosticLog.stop()
                        RawDiagnosticLog.stop()
                        SystemDiagnosticBuffer.stop()
                        start = 0L
                        message = resources.getString(R.string.auto_diag_cancelled) + "\n" + restore()
                    }) { Text(stringResource(R.string.auto_diag_cancel)) }
                }
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
                if (start == 0L) Text(if (report.length > 6000) report.take(6000) + "\n…\n" + stringResource(R.string.auto_diag_preview_shortened) else report.ifBlank { stringResource(R.string.auto_diag_report_empty) }, style = MaterialTheme.typography.bodySmall)
                OutlinedButton(enabled = !busy && start == 0L && report.isNotBlank(), onClick = { exporter.launch("KeyLab-auto-diagnostic.txt") }) {
                    Text(stringResource(R.string.auto_diag_export))
                }
            }
        },
        confirmButton = { TextButton(enabled = !busy && start == 0L, onClick = onDismiss) { Text(stringResource(R.string.diag_close)) } }
    )
}

private fun buildAutoReport(context: android.content.Context, read: DiagnosticLogReader.Result, start: Long, end: Long): String {
    val labels = mapOf(
        AutoKeyAnalyzer.Category.VOLUME_UP to R.string.auto_diag_vup,
        AutoKeyAnalyzer.Category.VOLUME_DOWN to R.string.auto_diag_vdown,
        AutoKeyAnalyzer.Category.POWER to R.string.auto_diag_power,
        AutoKeyAnalyzer.Category.LEFT_CANDIDATE to R.string.auto_diag_left,
        AutoKeyAnalyzer.Category.CAMERA_CANDIDATE to R.string.auto_diag_camera,
        AutoKeyAnalyzer.Category.OTHER_OR_CONFLICT to R.string.auto_diag_other
    )
    val result = AutoKeyAnalyzer.analyze(read.output, start, end)
    return buildString {
        appendLine(context.getString(R.string.auto_diag_title))
        appendLine("manufacturer=${Build.MANUFACTURER} model=${Build.MODEL} device=${Build.DEVICE} android=${Build.VERSION.RELEASE} sdk=${Build.VERSION.SDK_INT} build=${Build.VERSION.INCREMENTAL}")
        appendLine(context.getString(R.string.auto_diag_begin_time, start, end))
        appendLine(context.getString(R.string.auto_diag_status, read.status))
        if (read.truncated) appendLine(context.getString(R.string.auto_diag_clip))
        appendLine(context.getString(R.string.auto_diag_log_warning))
        appendLine(context.getString(R.string.auto_diag_warning))
        if (read.status != "ok" && read.status != "app_window_only") appendLine(read.output.take(1200))
        if (result.events.isEmpty()) appendLine(context.getString(R.string.auto_diag_no_events))
        appendLine()
        AutoKeyAnalyzer.Category.entries.forEach { category ->
            val group = result.groups.getValue(category)
            appendLine("【${context.getString(labels.getValue(category))}】${context.getString(R.string.auto_diag_total, group.down, group.up)}")
            if ((group.down == 0) != (group.up == 0)) appendLine(context.getString(R.string.auto_diag_unpaired))
        }
        appendLine()
        appendLine("=== KeyEvent pair audit by source (evidence only; not physical identity) ===")
        val audit = KeyPairAudit.analyze(result.events)
        if (audit.summaries.isEmpty()) appendLine("(no auditable events)")
        audit.summaries.take(100).forEach { group ->
            appendLine("source=${group.source} keyCode=${group.key} scanCode=${group.scan} paired=${group.paired} canceled=${group.canceled} repeats=${group.repeats} orphan_up=${group.orphanUps} pending_down=${group.pendingDowns} invalid=${group.invalid} missing_metadata=${group.unknownMetadata}")
        }
        if (audit.limited || audit.summaries.size > 100) appendLine("(audit limited; counts may be incomplete)")
        appendLine("A canceled event is not a release; source differences or missing edges do not prove a physical gesture.")
        appendLine()
        result.events.take(300).forEach { event ->
            val category = context.getString(labels.getValue(AutoKeyAnalyzer.classify(event)))
            val hintRes = when (AutoKeyAnalyzer.cameraCodeHint(event)) {
                AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_SHORT -> R.string.auto_diag_vendor_short_hint
                AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_LONG -> R.string.auto_diag_vendor_long_hint
                AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_DOUBLE -> R.string.auto_diag_vendor_double_hint
                AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_UP -> R.string.auto_diag_vendor_up_hint
                AutoKeyAnalyzer.CameraCodeHint.VENDOR_NAMED_DOWN -> R.string.auto_diag_vendor_down_hint
                else -> null
            }
            append(category)
            if (hintRes != null) append(" (${context.getString(hintRes)})")
            append(" | keyCode=${event.keyCode} scanCode=${event.scanCode} action=${event.action} time=${event.time} sources=${event.sources}")
            if (event.deviceId != null) append(" downTime=${event.downTime} deviceId=${event.deviceId} inputSource=${event.inputSource} flags=${event.flags}")
            appendLine()
        }
        if (result.events.size > 300) appendLine(context.getString(R.string.auto_diag_event_limit))
    }
}
