package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import com.slimenull.customsidebuttonfunctions.model.PhysicalKeyProfiles
import com.slimenull.customsidebuttonfunctions.model.PhysicalChordBindings
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.data.SettingsStore
import com.slimenull.customsidebuttonfunctions.gesture.PhysicalChordEditPolicy
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeySettingsPolicy
import org.json.JSONObject
import com.zeroui.kit.components.ArrowPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.ZeroPageFrame
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.TextButton
import com.zeroui.template.feature.main.MultiKeyConfigurationCard

private fun chordDraftJson(chords: PhysicalChordBindings): JSONObject =
    SettingsStore.toJson(AppSettings(physicalKeys = PhysicalKeyProfiles(chords = chords)))
        .getJSONObject("physical_keys").getJSONObject("chords")

private fun readChordDraft(json: JSONObject): PhysicalChordBindings = SettingsStore.fromJson(
    JSONObject().put("physical_keys", JSONObject().put("chords", json))).physicalKeys.chords

private val chordSlotsSaver = Saver<PhysicalChordBindings, String>(
    save = { chordDraftJson(it).toString() },
    restore = { runCatching { readChordDraft(JSONObject(it)) }.getOrNull() })
private val chordBindingSaver = Saver<KeyBinding, String>(
    save = { chordDraftJson(PhysicalChordBindings(leftRight = it)).getJSONObject("left_right").toString() },
    restore = { runCatching { readChordDraft(JSONObject().put("left_right", JSONObject(it))).leftRight }.getOrNull() })

@Composable
internal fun PhysicalChordScreen(settings: AppSettings, persist: (AppSettings) -> Unit, openDetail: (String) -> Unit, back: () -> Unit) {
    val margin = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    val pairs = listOf(
        PhysicalChord.LEFT_RIGHT to R.string.physical_chord_left_right,
        PhysicalChord.LEFT_VOLUME_UP to R.string.physical_chord_left_up,
        PhysicalChord.LEFT_VOLUME_DOWN to R.string.physical_chord_left_down,
        PhysicalChord.RIGHT_VOLUME_UP to R.string.physical_chord_right_up,
        PhysicalChord.RIGHT_VOLUME_DOWN to R.string.physical_chord_right_down,
        PhysicalChord.VOLUME_UP_DOWN to R.string.physical_chord_up_down
    )
    var originalName by rememberSaveable { mutableStateOf<String?>(null) }
    var firstName by rememberSaveable { mutableStateOf(PhysicalKey.LEFT.name) }
    var secondName by rememberSaveable { mutableStateOf(PhysicalKey.RIGHT.name) }
    var baseline by rememberSaveable(stateSaver = chordSlotsSaver) { mutableStateOf(settings.physicalKeys.chords) }
    var binding by rememberSaveable(stateSaver = chordBindingSaver) { mutableStateOf(KeyBinding()) }
    var message by rememberSaveable { mutableStateOf<Int?>(null) }
    var submitted by rememberSaveable(stateSaver = chordSlotsSaver) { mutableStateOf(settings.physicalKeys.chords) }
    var awaitingSave by rememberSaveable { mutableStateOf(false) }
    var submittedChordName by rememberSaveable { mutableStateOf<String?>(null) }
    val original = originalName?.let(PhysicalChord::valueOf)
    val first = PhysicalKey.valueOf(firstName)
    val second = PhysicalKey.valueOf(secondName)
    val keys = PhysicalKey.entries
    val labels = keys.map { key -> stringResource(when (key) {
        PhysicalKey.LEFT -> R.string.physical_left
        PhysicalKey.RIGHT -> R.string.physical_right
        PhysicalKey.VOLUME_UP -> R.string.physical_volume_up
        PhysicalKey.VOLUME_DOWN -> R.string.physical_volume_down
    }) }
    fun load(chord: PhysicalChord?) {
        originalName = chord?.name
        firstName = (chord?.first ?: PhysicalKey.LEFT).name
        secondName = (chord?.second ?: PhysicalKey.RIGHT).name
        baseline = settings.physicalKeys.chords
        binding = chord?.let { settings.physicalKeys.chords.binding(it) } ?: KeyBinding()
        message = null
        awaitingSave = false
    }
    LaunchedEffect(settings, awaitingSave) {
        if (awaitingSave && settings.physicalKeys.chords == submitted) {
            baseline = settings.physicalKeys.chords
            originalName = submittedChordName
            awaitingSave = false
            message = R.string.chord_saved
        }
    }
    val validation = PhysicalChordEditPolicy.save(settings, baseline, original, first, second, binding)
    val conflicts = MultiKeySettingsPolicy.conflicts(settings).map { conflict -> stringResource(when (conflict) {
        MultiKeySettingsPolicy.Conflict.LEGACY_ACTIONS -> R.string.multikey_conflict_legacy
        MultiKeySettingsPolicy.Conflict.MORSE -> R.string.multikey_conflict_morse
        MultiKeySettingsPolicy.Conflict.COMBINATION -> R.string.multikey_conflict_combination
        MultiKeySettingsPolicy.Conflict.CURSOR -> R.string.multikey_conflict_cursor
    }) }
    val errorText = when (validation.error) {
        PhysicalChordEditPolicy.Error.SAME_KEY -> R.string.chord_error_same
        PhysicalChordEditPolicy.Error.OCCUPIED -> R.string.chord_error_occupied
        PhysicalChordEditPolicy.Error.STALE -> R.string.chord_error_stale
        PhysicalChordEditPolicy.Error.LEGACY_CONFLICT -> R.string.chord_error_legacy
        PhysicalChordEditPolicy.Error.EMPTY_NEW_BINDING -> R.string.chord_error_empty
        null -> null
    }
    ZeroPageFrame(title = stringResource(R.string.physical_chords_title), onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { MultiKeyConfigurationCard(settings, margin) }
            ZeroKeySettings.syncWarning?.let { warning ->
                item { ListCard(margin) { ListRow(title = stringResource(warning)) } }
            }
            item { ListCard(margin) {
                ArrowPreference(title = stringResource(R.string.keylab_key_mode_title),
                    summary = stringResource(R.string.keylab_key_mode_summary),
                    onClick = { openDetail("KEY_MODE") })
            } }
            if (!settings.multiKeyActionsEnabled) {
                item { LegacyCombinationSettings(settings, persist, margin) }
            }
            item { ListCard(margin) { ListRow(title = stringResource(R.string.physical_chords_title), summary = stringResource(R.string.physical_chord_info)) } }
            item { ListCard(margin) {
                TextButton(text = stringResource(R.string.chord_new), onClick = { load(null) })
                pairs.filter { settings.physicalKeys.chords.binding(it.first) != KeyBinding() }.forEach { (chord, label) ->
                    ArrowPreference(title = stringResource(label),
                        summary = stringResource(settings.physicalKeys.chords.binding(chord).action.titleRes),
                        onClick = { load(chord) })
                }
            } }
            item { SectionTitle(stringResource(if (original == null) R.string.chord_new else R.string.chord_edit)) }
            item { ListCard(margin) {
                DropdownPreference(title = stringResource(R.string.chord_first), items = labels,
                    selectedIndex = keys.indexOf(first), onSelectedIndexChange = { index ->
                        keys.getOrNull(index)?.let {
                            if (it == second) secondName = firstName
                            firstName = it.name
                            message = null
                        }
                    })
                val seconds = keys.filter { it != first }
                DropdownPreference(title = stringResource(R.string.chord_second),
                    items = seconds.map { labels[keys.indexOf(it)] },
                    selectedIndex = seconds.indexOf(second), onSelectedIndexChange = { index ->
                        seconds.getOrNull(index)?.let { secondName = it.name; message = null }
                    })
                ListRow(title = stringResource(R.string.chord_draft_hint))
                if (!settings.multiKeyActionsEnabled && !(settings.standardVolumeShortcutsEnabled &&
                        PhysicalChord.of(first, second) == PhysicalChord.VOLUME_UP_DOWN)) {
                    ListRow(title = stringResource(R.string.chord_saved_inactive))
                    if (conflicts.isNotEmpty())
                        ListRow(title = stringResource(R.string.chord_legacy_draft), summary = conflicts.joinToString("\n"))
                }
            } }
            item { BindingEditor(binding, margin) { binding = it; message = null } }
            item { ListCard(margin) {
                errorText?.let { ListRow(title = stringResource(it)) }
                if (validation.error == PhysicalChordEditPolicy.Error.LEGACY_CONFLICT)
                    ListRow(title = conflicts.joinToString("\n"))
                message?.let { ListRow(title = stringResource(it)) }
                TextButton(text = stringResource(R.string.chord_save), enabled = validation.error == null, onClick = {
                    val result = PhysicalChordEditPolicy.save(settings, baseline, original, first, second, binding)
                    result.settings?.let { next ->
                        submitted = next.physicalKeys.chords
                        submittedChordName = PhysicalChord.of(first, second)?.name
                        awaitingSave = true
                        persist(next)
                        // Keep the old baseline until persistence is observed; a failed save remains retryable.
                        message = R.string.chord_save_requested
                    }
                })
                TextButton(text = stringResource(R.string.chord_reload), onClick = { load(original) })
            } }
        }
    }
}
