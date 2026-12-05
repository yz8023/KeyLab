package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import rikka.shizuku.Shizuku

/** Interim legacy UI; backend can be reused when the UI is migrated to ZeroUI. */
@Composable
internal fun ShellTestPanel(command: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backend by remember { mutableStateOf(ShellTestExecutor.Backend.SHIZUKU) }
    var pending by remember { mutableStateOf<Pair<ShellTestExecutor.Backend, String>?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    var output by remember { mutableStateOf<ShellTestExecutor.TestResult?>(null) }
    var showOutput by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val maxCommandBytes = 8192
    val running = job != null
    val shizukuUnavailable = stringResource(R.string.shell_test_shizuku_unavailable)
    val shizukuRequestFailed = stringResource(R.string.shell_test_request_failed)
    val cancelled = stringResource(R.string.shell_test_cancelled)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.shell_test_warning), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !running, onClick = { backend = ShellTestExecutor.Backend.SHIZUKU }) {
                Text(if (backend == ShellTestExecutor.Backend.SHIZUKU) "✓ Shizuku" else "Shizuku")
            }
            OutlinedButton(enabled = !running, onClick = { backend = ShellTestExecutor.Backend.SU }) {
                Text(if (backend == ShellTestExecutor.Backend.SU) "✓ su" else "su")
            }
        }
        if (backend == ShellTestExecutor.Backend.SHIZUKU) {
            Text(stringResource(R.string.shell_test_shizuku_note), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(enabled = !running, onClick = {
                notice = if (!ShellTestExecutor.shizukuAvailable()) shizukuUnavailable
                else if (ShellTestExecutor.shizukuAuthorized()) "Shizuku ✓"
                else runCatching { Shizuku.requestPermission(736); "" }.getOrElse { shizukuRequestFailed }
            }) { Text(stringResource(R.string.shell_test_request_shizuku)) }
        } else {
            Text(stringResource(R.string.shell_test_su_note), style = MaterialTheme.typography.bodySmall)
        }
        if (command.toByteArray(Charsets.UTF_8).size > maxCommandBytes) {
            Text(stringResource(R.string.shell_test_too_long), color = MaterialTheme.colorScheme.error)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !running && command.isNotBlank() && command.toByteArray(Charsets.UTF_8).size <= maxCommandBytes,
                onClick = { pending = backend to command; notice = "" }) {
                Text(stringResource(R.string.shell_test_run))
            }
            if (running) OutlinedButton(onClick = { job?.cancel() }) { Text(stringResource(R.string.shell_test_cancel)) }
        }
        if (notice.isNotEmpty()) Text(notice, style = MaterialTheme.typography.bodySmall)
        if (output != null) OutlinedButton(onClick = { showOutput = true }) {
            Text(stringResource(R.string.shell_test_view_result))
        }
    }
    pending?.let { request ->
        AlertDialog(onDismissRequest = { pending = null },
            title = { Text(stringResource(R.string.shell_test_confirm_title)) },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.shell_test_confirm_body, request.first.name))
                    SelectionContainer { Text(request.second, fontFamily = FontFamily.Monospace) }
                }
            },
            confirmButton = { TextButton(onClick = {
                pending = null
                output = null
                job = scope.launch {
                    try {
                        output = runInterruptible(Dispatchers.IO) { ShellTestExecutor.run(context, request.first, request.second) }
                        showOutput = true
                    } catch (e: CancellationException) {
                        notice = cancelled
                        throw e
                    } catch (e: Exception) {
                        notice = "${e.javaClass.simpleName}: ${e.message ?: ""}"
                    } finally {
                        job = null
                    }
                }
            }) { Text(stringResource(R.string.shell_test_confirm)) } },
            dismissButton = { TextButton(onClick = { pending = null }) { Text(stringResource(R.string.btn_cancel)) } })
    }
    if (showOutput && output != null) {
        val result = output!!
        val process = result.process
        AlertDialog(onDismissRequest = { showOutput = false },
            title = { Text(stringResource(R.string.shell_test_result_title)) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.shell_test_backend_value, result.backend.name, result.uid?.toString() ?: "?"))
                    Text(stringResource(R.string.shell_test_exit_value, process.exitCode?.toString() ?: "—"))
                    if (process.timedOut) Text(stringResource(R.string.shell_test_timed_out), color = MaterialTheme.colorScheme.error)
                    if (process.error.isNotBlank()) Text(process.error, color = MaterialTheme.colorScheme.error)
                    Text(if (process.stdoutTruncated) "stdout (≤ 8192 bytes; …)" else "stdout")
                    SelectionContainer { Text(process.stdout.ifEmpty { "—" }, fontFamily = FontFamily.Monospace) }
                    Text(if (process.stderrTruncated) "stderr (≤ 8192 bytes; …)" else "stderr")
                    SelectionContainer { Text(process.stderr.ifEmpty { "—" }, fontFamily = FontFamily.Monospace) }
                }
            },
            confirmButton = { TextButton(onClick = { showOutput = false }) { Text(stringResource(R.string.shell_test_close)) } })
    }
}
