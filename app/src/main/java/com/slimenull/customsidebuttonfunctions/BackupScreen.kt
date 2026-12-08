package com.slimenull.customsidebuttonfunctions

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.data.SettingsBackup
import com.slimenull.customsidebuttonfunctions.data.ShellCommandPreview
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.zeroui.kit.components.ArrowPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.ZeroPageFrame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun BackupScreen(settings: AppSettings, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<AppSettings?>(null) }
    var showExportWarning by remember { mutableStateOf(false) }
    var messageRes by remember { mutableStateOf<Int?>(null) }

    val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = context.contentResolver.openInputStream(uri) ?: error("No stream")
                    SettingsBackup.decode(stream.use(SettingsBackup::readBounded))
                }
            }
            busy = false
            pendingImport = parsed.getOrNull()
            if (pendingImport == null) messageRes = R.string.backup_import_error
        }
    }
    val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            busy = true
            // Capture a snapshot at selection time; the document provider is only used after explicit confirmation.
            val snapshot = settings
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = SettingsBackup.encode(snapshot)
                    val stream = context.contentResolver.openOutputStream(uri, "wt") ?: error("No stream")
                    stream.use { it.write(bytes); it.flush() }
                }
            }
            busy = false
            messageRes = if (result.isSuccess) R.string.backup_export_success else R.string.backup_export_error
        }
    }

    ZeroPageFrame(title = stringResource(R.string.backup_title), onBack = onBack) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { SectionTitle(stringResource(R.string.backup_section)) }
            item {
                ListCard(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    ListRow(title = stringResource(R.string.backup_description))
                    ArrowPreference(title = stringResource(R.string.backup_export), enabled = !busy,
                        onClick = { showExportWarning = true })
                    ArrowPreference(title = stringResource(R.string.backup_import), enabled = !busy,
                        onClick = { importFile.launch(arrayOf("application/json", "text/plain")) })
                }
            }
            if (busy) item { ListRow(title = stringResource(R.string.backup_loading)) }
        }
    }
    if (showExportWarning) {
        AlertDialog(onDismissRequest = { showExportWarning = false },
            title = { Text(stringResource(R.string.backup_export)) },
            text = { Text(stringResource(R.string.backup_export_confirm)) },
            confirmButton = { TextButton(onClick = {
                showExportWarning = false
                exportFile.launch("keylab-settings.json")
            }) { Text(stringResource(R.string.backup_continue)) } },
            dismissButton = { TextButton(onClick = { showExportWarning = false }) { Text(stringResource(R.string.backup_cancel)) } })
    }
    if (pendingImport != null) {
        AlertDialog(onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.backup_confirm_title)) },
            text = {
                val preview = remember(pendingImport) { ShellCommandPreview.build(pendingImport!!) }
                Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.backup_confirm_text))
                    if (com.slimenull.customsidebuttonfunctions.gesture.MultiKeySettingsPolicy.normalize(pendingImport!!) != pendingImport) {
                        Text(stringResource(R.string.keylab_import_normalized), modifier = Modifier.padding(top = 12.dp))
                    }
                    Text(stringResource(R.string.backup_command_count, preview.total), modifier = Modifier.padding(top = 12.dp))
                    if (preview.total > 0) {
                        Text(stringResource(R.string.backup_command_preview_note), modifier = Modifier.padding(top = 6.dp))
                        Text(preview.text, modifier = Modifier.padding(top = 6.dp))
                        if (preview.truncated) Text(stringResource(R.string.backup_command_truncated), modifier = Modifier.padding(top = 6.dp))
                    }
                }
            },
            confirmButton = { TextButton(onClick = {
                val next = pendingImport
                pendingImport = null
                if (next != null) {
                    val result = ZeroKeySettings.applyImported(next)
                    messageRes = when {
                        !result.localSaved -> R.string.backup_local_failed
                        !result.remoteSynced -> R.string.backup_local_only
                        else -> R.string.backup_success
                    }
                }
            }) { Text(stringResource(R.string.backup_apply)) } },
            dismissButton = { TextButton(onClick = { pendingImport = null }) { Text(stringResource(R.string.backup_cancel)) } })
    }
    messageRes?.let { message ->
        AlertDialog(onDismissRequest = { messageRes = null }, text = { Text(stringResource(message)) },
            confirmButton = { TextButton(onClick = { messageRes = null }) { Text(stringResource(android.R.string.ok)) } })
    }
}
