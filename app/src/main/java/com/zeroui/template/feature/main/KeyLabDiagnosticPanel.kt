package com.zeroui.template.feature.main

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slimenull.customsidebuttonfunctions.R
import com.slimenull.customsidebuttonfunctions.diagnostic.*
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import com.zeroui.kit.components.*
import com.zeroui.kit.theme.ZeroTheme
import java.text.DateFormat
import java.util.Date

@Composable
internal fun KeyLabDiagnosticPanel(settings: AppSettings) {
    val context = LocalContext.current
    val controller = remember(context.applicationContext) { DiagnosticSessionController.get(context) }
    val state by controller.state.collectAsState()
    val session = state.session
    val running = session?.recording == true
    var target by rememberSaveable { mutableStateOf("LEFT") }
    var gestureName by rememberSaveable { mutableStateOf(DiagnosticGesture.SINGLE.name) }
    var actionName by rememberSaveable { mutableStateOf(ActionType.NONE.name) }
    var modeName by rememberSaveable { mutableStateOf(DiagnosticMode.INPUT.name) }
    val gesture = DiagnosticGesture.valueOf(gestureName)
    val mode = DiagnosticMode.valueOf(modeName)
    val item = DiagnosticItem(target, gesture, actionName)
    val targets = DiagnosticItem.targets
    val targetNames = stringArrayResource(R.array.session_targets).toList()
    val gestureNames = stringArrayResource(R.array.session_gestures).toList()
    val actionLabels = ActionType.entries.associate { it.name to stringResource(it.titleRes) }
    val gestures = DiagnosticItem.gestures(target)
    val current = session?.active
    var note by remember(current?.id) { mutableStateOf(current?.note.orEmpty()) }
    var confirmClear by remember { mutableStateOf(false) }
    LaunchedEffect(session?.id, session?.attempts?.lastOrNull()?.id) {
        session?.attempts?.lastOrNull()?.item?.let {
            target = it.target; gestureName = it.gesture.name; actionName = it.action
        }
        session?.mode?.let { modeName = it.name }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(controller::export)
    }
    fun label(i: DiagnosticItem): String = "${targetNames[targets.indexOf(i.target)]} · ${gestureNames[i.gesture.ordinal]} · ${actionLabels[i.action] ?: i.action}"
    fun time(value: Long): String = if (value == 0L) "—" else DateFormat.getDateTimeInstance().format(Date(value))
    val available = !state.busy
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.session_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.session_scope), fontSize = 13.sp, color = ZeroTheme.colors.contentMuted)
                DropdownPreference(title = stringResource(R.string.session_mode),
                    items = listOf(stringResource(R.string.session_input), stringResource(R.string.session_action)),
                    selectedIndex = mode.ordinal, enabled = available && !running,
                    onSelectedIndexChange = { modeName = DiagnosticMode.entries[it].name })
                DropdownPreference(title = stringResource(R.string.session_target), items = targetNames,
                    selectedIndex = targets.indexOf(target), enabled = available,
                    onSelectedIndexChange = {
                        target = targets[it]
                        gestureName = DiagnosticItem.gestures(target).first().name
                    })
                DropdownPreference(title = stringResource(R.string.session_gesture), items = gestures.map { gestureNames[it.ordinal] },
                    selectedIndex = gestures.indexOf(gesture).coerceAtLeast(0), enabled = available,
                    onSelectedIndexChange = { gestureName = gestures[it].name })
                DropdownPreference(title = stringResource(R.string.session_expected_action),
                    items = ActionType.entries.map { stringResource(it.titleRes) },
                    selectedIndex = ActionType.entries.indexOfFirst { it.name == actionName }.coerceAtLeast(0), enabled = available,
                    onSelectedIndexChange = { actionName = ActionType.entries[it].name })
                Text(stringResource(if (mode == DiagnosticMode.INPUT) R.string.session_input_hint else R.string.session_action_hint), fontSize = 13.sp)
                Text(stringResource(R.string.session_saved_action, savedAction(settings, item)), fontSize = 13.sp, color = ZeroTheme.colors.contentMuted)
                if (!running) {
                    Text(stringResource(if (mode == DiagnosticMode.INPUT) R.string.session_input_gate else R.string.session_action_gate), fontSize = 13.sp)
                    TextButton(stringResource(R.string.session_start), onClick = { controller.start(mode, item) },
                        modifier = Modifier.fillMaxWidth(), variant = ButtonVariant.Primary,
                        enabled = available && item.valid() && session?.restoreDiagnostic != true &&
                             (if (mode == DiagnosticMode.INPUT) !settings.enabled else settings.enabled && target != "POWER"))
                    if (session != null && session.phase != DiagnosticPhase.CAPACITY) {
                        TextButton(stringResource(R.string.session_resume), onClick = { controller.resume(item) },
                            modifier = Modifier.fillMaxWidth(), enabled = available && item.valid() &&
                                !session.restoreDiagnostic && session.attempts.size < DiagnosticSessionStore.MAX_ATTEMPTS &&
                                 session.retainedBytes < DiagnosticSessionStore.SESSION_BYTES &&
                                 session.evidence.size < 12000 &&
                                (if (session.mode == DiagnosticMode.INPUT) !settings.enabled else settings.enabled && target != "POWER"))
                    }
                } else {
                    TextButton(stringResource(R.string.session_select), onClick = { controller.select(item) },
                        modifier = Modifier.fillMaxWidth(), enabled = available && item.valid() &&
                            (session?.mode != DiagnosticMode.ACTION || target != "POWER"))
                }
            }
        }
        if (session != null) {
            Card(Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${session.phase} · ${session.mode}", fontWeight = FontWeight.Bold)
                    Text("ID ${session.id}\n${time(session.startWallMs)} → ${time(session.endWallMs)}", fontSize = 12.sp)
                    Text(stringResource(R.string.session_progress,
                        session.attempts.count { it.result == DiagnosticResult.COMPLETED },
                        session.attempts.count { it.result == DiagnosticResult.FAILED },
                        session.retainedBytes / 1024), fontSize = 13.sp)
                    if (state.sources.isNotEmpty()) Text(state.sources, fontSize = 12.sp, color = ZeroTheme.colors.contentMuted)
                    if (current != null) {
                        Text(stringResource(R.string.session_current, label(current.item)), fontWeight = FontWeight.SemiBold)
                        val instruction = when (current.item.gesture) {
                            DiagnosticGesture.SINGLE -> if (current.item.target == "POWER") R.string.session_do_power else R.string.session_do_single
                            DiagnosticGesture.DOUBLE -> R.string.session_do_double
                            DiagnosticGesture.LONG -> R.string.session_do_long
                            DiagnosticGesture.SLIDE_UP -> R.string.session_do_up
                            DiagnosticGesture.SLIDE_DOWN -> R.string.session_do_down
                            DiagnosticGesture.CHORD -> R.string.session_do_chord
                        }
                        Text(stringResource(instruction), fontSize = 14.sp)
                        TextField(value = note, onValueChange = { note = it.take(2000); controller.note(current.id, note) }, label = stringResource(R.string.session_note),
                            enabled = available, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        // Stack controls so long translations and large fonts remain usable.
                        TextButton(stringResource(R.string.session_complete), onClick = { controller.result(current.id, DiagnosticResult.COMPLETED) },
                            modifier = Modifier.fillMaxWidth(), enabled = available)
                        TextButton(stringResource(R.string.session_fail), onClick = { controller.result(current.id, DiagnosticResult.FAILED) },
                            modifier = Modifier.fillMaxWidth(), enabled = available)
                    }
                    if (running) {
                        TextButton(stringResource(R.string.session_retry), onClick = {
                            session.attempts.lastOrNull()?.item?.let(controller::select)
                        }, modifier = Modifier.fillMaxWidth(), enabled = available && current == null)
                        TextButton(stringResource(R.string.session_next), onClick = {
                            val sequence = targets.flatMap { key -> DiagnosticItem.gestures(key).map { DiagnosticItem(key, it, actionName) } }
                                .filter { session.mode != DiagnosticMode.ACTION || it.target != "POWER" }
                            val last = session.attempts.lastOrNull()?.item
                            val index = sequence.indexOfFirst { it.target == last?.target && it.gesture == last?.gesture }
                            controller.select(sequence[(index + 1) % sequence.size])
                        }, modifier = Modifier.fillMaxWidth(), enabled = available && current == null)
                        TextButton(stringResource(R.string.session_finish), onClick = { controller.finish() },
                            modifier = Modifier.fillMaxWidth(), enabled = available)
                    }
                    if (session.warning.isNotBlank()) Text(session.warning, fontSize = 12.sp, color = ZeroTheme.colors.contentMuted)
                    if (!running && session.restoreDiagnostic) TextButton(stringResource(R.string.session_restore),
                        onClick = { controller.restore() }, modifier = Modifier.fillMaxWidth(), enabled = available)
                    Text(stringResource(R.string.session_export_privacy), fontSize = 12.sp, color = ZeroTheme.colors.contentMuted)
                    TextButton(stringResource(R.string.session_export), onClick = { exporter.launch("KeyLab-sessions.txt") },
                        modifier = Modifier.fillMaxWidth(), enabled = available && !running)
                    Text(stringResource(R.string.session_clear_exported_hint), fontSize = 12.sp, color = ZeroTheme.colors.contentMuted)
                    TextButton(stringResource(R.string.session_clear_exported), onClick = { confirmClear = true },
                        modifier = Modifier.fillMaxWidth(), enabled = available && !running &&
                            !session.restoreDiagnostic && state.exportedCount > 0)
                    session.attempts.asReversed().take(12).forEach { attempt ->
                        Text("${label(attempt.item)}\n${attempt.result} · ${time(attempt.startWallMs)} → ${time(attempt.endWallMs)}\n${attempt.note}", fontSize = 12.sp)
                    }
                    if (session.attempts.size > 12) Text(stringResource(R.string.session_more), fontSize = 12.sp)
                }
            }
        }
        if (state.message.isNotEmpty()) Text(state.message, modifier = Modifier.padding(8.dp), fontSize = 13.sp)
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.session_clear_exported),
            message = stringResource(R.string.session_clear_exported_confirm, state.exportedCount),
            confirmText = stringResource(R.string.session_clear_exported),
            onDismiss = { confirmClear = false },
            onConfirm = { confirmClear = false; controller.clearExported() },
        )
    }
}

private fun savedAction(settings: AppSettings, item: DiagnosticItem): String {
    if (!settings.multiKeyActionsEnabled && item.target == "LEFT") {
        val action = when (item.gesture) {
            DiagnosticGesture.DOUBLE -> settings.doubleAction
            DiagnosticGesture.LONG -> settings.longAction
            else -> settings.singleAction
        }
        return "legacy=${settings.operationMode}, action=${action.name}, keyCode=${settings.keyCode}; selected=${item.action}"
    }
    val binding = when {
        item.target.contains('+') -> PhysicalChord.entries.firstOrNull {
            "${it.first.name}+${it.second.name}" == item.target
        }?.let { settings.physicalKeys.chords.binding(it) }
        item.gesture == DiagnosticGesture.SLIDE_UP -> settings.physicalKeys.slideUp.binding
        item.gesture == DiagnosticGesture.SLIDE_DOWN -> settings.physicalKeys.slideDown.binding
        else -> PhysicalKey.entries.firstOrNull { it.name == item.target }?.let { key ->
            val profile = settings.physicalKeys.profile(key)
            when (item.gesture) { DiagnosticGesture.DOUBLE -> profile.double; DiagnosticGesture.LONG -> profile.long; else -> profile.single }
        }
    }
    return "${binding?.action?.name ?: "INPUT_ONLY"}; enabled=${settings.enabled}, multikey=${settings.multiKeyActionsEnabled}, legacy=${settings.operationMode}; selected=${item.action}"
}
