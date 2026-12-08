package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.zeroui.kit.components.Card
import com.zeroui.kit.components.Slider
import com.zeroui.kit.components.Text
import com.zeroui.kit.components.TextField
import com.zeroui.kit.theme.ZeroTheme
import com.slimenull.customsidebuttonfunctions.model.*
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.SwitchPreference
import com.zeroui.kit.components.ZeroPageFrame

/** Edits saved bindings while keeping input-source and runtime limitations visible. */
@Composable
internal fun PhysicalKeyScreen(key: PhysicalKey, settings: AppSettings, persist: (AppSettings) -> Unit, onBack: () -> Unit) {
    val keys = settings.physicalKeys
    val profile = keys.profile(key)
    val editsBindings = settings.multiKeyActionsEnabled || (settings.standardVolumeShortcutsEnabled &&
        key in listOf(PhysicalKey.VOLUME_UP, PhysicalKey.VOLUME_DOWN))
    var selectedGesture by rememberSaveable(key.name) { mutableIntStateOf(0) }
    val title = when (key) {
        PhysicalKey.LEFT -> R.string.physical_left
        PhysicalKey.RIGHT -> R.string.physical_right
        PhysicalKey.VOLUME_UP -> R.string.physical_volume_up
        PhysicalKey.VOLUME_DOWN -> R.string.physical_volume_down
    }
    fun saveProfile(value: PhysicalKeyProfile) { persist(settings.copy(physicalKeys = keys.withProfile(key, value))) }
    val margin = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    ZeroPageFrame(title = stringResource(title), onBack = onBack) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            ZeroKeySettings.syncWarning?.let { warning ->
                item { ListCard(margin) { ListRow(title = stringResource(warning)) } }
            }
            if (!editsBindings) {
                item { ListCard(margin) { ListRow(title = stringResource(R.string.keylab_key_binding_inactive)) } }
            }
            item { SectionTitle(stringResource(R.string.keylab_gesture_editor)) }
            item {
                val gestures = listOf(R.string.keylab_single_short, R.string.keylab_double_short, R.string.keylab_long_short)
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    gestures.forEachIndexed { index, label ->
                        Card(Modifier.weight(1f).semantics {
                            selected = selectedGesture == index
                            role = Role.Tab
                        }, onClick = { selectedGesture = index }) {
                            com.zeroui.kit.components.Text(stringResource(label),
                                fontWeight = if (selectedGesture == index) FontWeight.Bold else FontWeight.Normal,
                                color = if (selectedGesture == index) ZeroTheme.colors.accent else ZeroTheme.colors.contentMuted)
                        }
                    }
                }
            }
            item(key = "binding-$selectedGesture") {
                when (selectedGesture) {
                    0 -> BindingEditor(profile.single, margin) { saveProfile(profile.copy(single = it)) }
                    1 -> BindingEditor(profile.double, margin) { saveProfile(profile.copy(double = it)) }
                    else -> BindingEditor(profile.long, margin) { saveProfile(profile.copy(long = it)) }
                }
            }
            item { SectionTitle(stringResource(R.string.section_timing)) }
            item { ListCard(margin) {
                Column(Modifier.padding(16.dp)) {
                    Text(stringResource(R.string.physical_double_time, profile.doubleWindowMs))
                    Slider(value = profile.doubleWindowMs.toFloat(), onValueChange = { saveProfile(profile.copy(doubleWindowMs = it.toLong())) }, valueRange = 100f..2000f)
                    Text(stringResource(R.string.physical_long_time, profile.longPressMs))
                    Slider(value = profile.longPressMs.toFloat(), onValueChange = { saveProfile(profile.copy(longPressMs = it.toLong())) }, valueRange = 100f..3000f)
                }
            } }
            if (key == PhysicalKey.RIGHT) {
                item { ListCard(margin) { SwitchPreference(title = stringResource(R.string.slide_actions_enable),
                    summary = stringResource(R.string.slide_actions_summary), checked = settings.cameraSlideActionsEnabled,
                    onCheckedChange = { persist(settings.copy(cameraSlideActionsEnabled = it)) }) } }
                item { SectionTitle(stringResource(R.string.physical_slide_up)) }
                item { SlideEditor(keys.slideUp, margin) { persist(settings.copy(physicalKeys = keys.copy(slideUp = it))) } }
                item { SectionTitle(stringResource(R.string.physical_slide_down)) }
                item { SlideEditor(keys.slideDown, margin) { persist(settings.copy(physicalKeys = keys.copy(slideDown = it))) } }
                item { ListCard(margin) { ListRow(title = stringResource(R.string.physical_camera_warning)) } }
            }
        }
    }
}

@Composable
private fun SlideEditor(slide: SlideBinding, modifier: Modifier, onChange: (SlideBinding) -> Unit) {
    // Keep an existing zoom draft visible while offering only the wired action backend.
    val modes = listOf(SlideMode.ACTION) + listOfNotNull(slide.mode.takeIf { it != SlideMode.ACTION })
    val names = modes.map { mode -> stringResource(when (mode) {
        SlideMode.ACTION -> R.string.physical_slide_action
        SlideMode.CAMERA_ZOOM_IN -> R.string.physical_zoom_in_unavailable
        SlideMode.CAMERA_ZOOM_OUT -> R.string.physical_zoom_out_unavailable
    }) }
    ListCard(modifier) {
        DropdownPreference(title = stringResource(R.string.physical_slide_mode), items = names,
            selectedIndex = modes.indexOf(slide.mode).coerceAtLeast(0),
            onSelectedIndexChange = { modes.getOrNull(it)?.let { mode -> onChange(slide.copy(mode = mode)) } })
    }
    if (slide.mode == SlideMode.ACTION) BindingEditor(slide.binding, modifier) { onChange(slide.copy(binding = it)) }
    else ListCard(modifier) {
        ListRow(title = stringResource(R.string.physical_zoom_unavailable_title),
            summary = stringResource(R.string.physical_zoom_unavailable_summary))
    }
}

@Composable
internal fun BindingEditor(binding: KeyBinding, modifier: Modifier, onChange: (KeyBinding) -> Unit) {
    val actions = ActionType.entries
    val actionNames = actions.map { stringResource(it.titleRes) }
    val common = CommonAction.entries
    val commonNames = common.map { stringResource(it.titleRes) }
    ListCard(modifier) {
        DropdownPreference(title = stringResource(R.string.select_action_to_execute), items = actionNames,
            selectedIndex = actions.indexOf(binding.action).coerceAtLeast(0),
            onSelectedIndexChange = { actions.getOrNull(it)?.let { action -> onChange(binding.copy(action = action)) } })
        if (binding.action == ActionType.COMMON_FUNCTION) {
            DropdownPreference(title = stringResource(R.string.title_common_actions), items = commonNames,
                selectedIndex = common.indexOf(binding.custom.commonAction).coerceAtLeast(0),
                onSelectedIndexChange = { common.getOrNull(it)?.let { c -> onChange(binding.copy(custom = binding.custom.copy(commonAction = c))) } })
        }
        if (binding.action == ActionType.TOGGLE_CURRENT_TASK_WINDOW) {
            WindowActionEditor(binding.custom) { onChange(binding.copy(custom = it)) }
        }
        SwitchPreference(title = stringResource(R.string.option_vibrate_on_trigger), checked = binding.vibrate,
            onCheckedChange = { onChange(binding.copy(vibrate = it)) })
        if (binding.action in listOf(ActionType.CUSTOM_ACTIVITY, ActionType.CUSTOM_URL, ActionType.XIAOBU_SHORTCUT, ActionType.SHELL_COMMAND)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val custom = binding.custom
                fun save(c: CustomActionSettings) { onChange(binding.copy(custom = c)) }
                when (binding.action) {
                    ActionType.CUSTOM_ACTIVITY -> {
                        ActivityPackagePicker(custom.activityPackage,
                            onPicked = { save(custom.copy(activityPackage = it, activityClass = "", activityAction = "")) },
                            onSelect = { save(custom.copy(activityPackage = it)) })
                        TextField(custom.activityClass, { save(custom.copy(activityClass = it)) }, label = stringResource(R.string.field_activity_class), singleLine = true, modifier = Modifier.fillMaxWidth())
                        TextField(custom.activityAction, { save(custom.copy(activityAction = it)) }, label = stringResource(R.string.field_intent_action), singleLine = true, modifier = Modifier.fillMaxWidth())
                        SwitchPreference(title = stringResource(R.string.launch_in_small_window), checked = custom.launchInSmallWindow, onCheckedChange = { save(custom.copy(launchInSmallWindow = it)) })
                    }
                    ActionType.CUSTOM_URL -> TextField(custom.urlScheme, { save(custom.copy(urlScheme = it)) }, label = stringResource(R.string.field_url_scheme), modifier = Modifier.fillMaxWidth())
                    ActionType.XIAOBU_SHORTCUT -> TextField(custom.xiaobuShortcutId, { save(custom.copy(xiaobuShortcutId = it)) }, label = stringResource(R.string.field_shortcut_id), modifier = Modifier.fillMaxWidth())
                    ActionType.SHELL_COMMAND -> {
                        TextField(custom.shellCommand, { save(custom.copy(shellCommand = it)) }, label = stringResource(R.string.field_shell_command), modifier = Modifier.fillMaxWidth())
                        ShellTestPanel(custom.shellCommand)
                    }
                    else -> Unit
                }
            }
        }
    }
}
