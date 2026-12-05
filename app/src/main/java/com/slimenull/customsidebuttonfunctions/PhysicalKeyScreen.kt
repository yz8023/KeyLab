package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.model.*
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.SwitchPreference
import com.zeroui.kit.components.ZeroPageFrame

/** Explicitly a configuration draft; never claims that a device event source is wired. */
@Composable
internal fun PhysicalKeyScreen(key: PhysicalKey, settings: AppSettings, persist: (AppSettings) -> Unit, onBack: () -> Unit) {
    val keys = settings.physicalKeys
    val profile = keys.profile(key)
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
            item { ListCard(margin) {
                SwitchPreference(title=stringResource(R.string.multikey_enable), summary=stringResource(R.string.multikey_summary),
                    checked=settings.multiKeyActionsEnabled, onCheckedChange={persist(settings.copy(multiKeyActionsEnabled=it))})
            } }
            if (key == PhysicalKey.VOLUME_UP || key == PhysicalKey.VOLUME_DOWN) {
                item { ListCard(margin) {
                    SwitchPreference(title = stringResource(R.string.volume_observer_title),
                        summary = stringResource(R.string.volume_observer_summary),
                        checked = settings.standardVolumeShortcutsEnabled,
                        onCheckedChange = { persist(settings.copy(standardVolumeShortcutsEnabled = it)) })
                } }
            } else {
                item { ListCard(margin) { ListRow(title = stringResource(if (key == PhysicalKey.RIGHT) R.string.physical_right_draft_title else R.string.physical_draft_title), summary = stringResource(if (key == PhysicalKey.RIGHT) R.string.physical_right_draft_warning else R.string.physical_draft_warning)) } }
            }
            item { ListCard(margin) {
                ListRow(title = stringResource(R.string.physical_legacy_status_title),
                    summary = stringResource(R.string.physical_legacy_status_details,
                        stringResource(if (settings.enabled) R.string.physical_legacy_on else R.string.physical_legacy_off),
                        stringResource(settings.singleAction.titleRes), stringResource(settings.doubleAction.titleRes),
                        stringResource(settings.longAction.titleRes)))
            } }
            item { SectionTitle(stringResource(R.string.gesture_single_title)) }
            item { BindingEditor(profile.single, margin) { saveProfile(profile.copy(single = it)) } }
            item { SectionTitle(stringResource(R.string.gesture_double_title)) }
            item { BindingEditor(profile.double, margin) { saveProfile(profile.copy(double = it)) } }
            item { SectionTitle(stringResource(R.string.gesture_long_title)) }
            item { BindingEditor(profile.long, margin) { saveProfile(profile.copy(long = it)) } }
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
    val modes = SlideMode.entries
    val names = listOf(stringResource(R.string.physical_slide_action), stringResource(R.string.physical_zoom_in), stringResource(R.string.physical_zoom_out))
    ListCard(modifier) {
        DropdownPreference(title = stringResource(R.string.physical_slide_mode), items = names,
            selectedIndex = modes.indexOf(slide.mode).coerceAtLeast(0),
            onSelectedIndexChange = { modes.getOrNull(it)?.let { mode -> onChange(slide.copy(mode = mode)) } })
    }
    if (slide.mode == SlideMode.ACTION) BindingEditor(slide.binding, modifier) { onChange(slide.copy(binding = it)) }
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
        SwitchPreference(title = stringResource(R.string.option_allow_screen_off), checked = binding.allowScreenOff,
            onCheckedChange = { onChange(binding.copy(allowScreenOff = it)) })
        SwitchPreference(title = stringResource(R.string.option_wake_screen), checked = binding.wakeScreen,
            onCheckedChange = { onChange(binding.copy(wakeScreen = it)) })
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
                        OutlinedTextField(custom.activityClass, { save(custom.copy(activityClass = it)) }, label = { Text(stringResource(R.string.field_activity_class)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(custom.activityAction, { save(custom.copy(activityAction = it)) }, label = { Text(stringResource(R.string.field_intent_action)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        SwitchPreference(title = stringResource(R.string.launch_in_small_window), checked = custom.launchInSmallWindow, onCheckedChange = { save(custom.copy(launchInSmallWindow = it)) })
                    }
                    ActionType.CUSTOM_URL -> OutlinedTextField(custom.urlScheme, { save(custom.copy(urlScheme = it)) }, label = { Text(stringResource(R.string.field_url_scheme)) }, modifier = Modifier.fillMaxWidth())
                    ActionType.XIAOBU_SHORTCUT -> OutlinedTextField(custom.xiaobuShortcutId, { save(custom.copy(xiaobuShortcutId = it)) }, label = { Text(stringResource(R.string.field_shortcut_id)) }, modifier = Modifier.fillMaxWidth())
                    ActionType.SHELL_COMMAND -> {
                        OutlinedTextField(custom.shellCommand, { save(custom.copy(shellCommand = it)) }, label = { Text(stringResource(R.string.field_shell_command)) }, modifier = Modifier.fillMaxWidth())
                        ShellTestPanel(custom.shellCommand)
                    }
                    else -> Unit
                }
            }
        }
    }
}
