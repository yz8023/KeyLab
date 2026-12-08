package com.zeroui.template.feature.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.slimenull.customsidebuttonfunctions.R
import com.slimenull.customsidebuttonfunctions.SystemRuntimeStatusCard
import com.slimenull.customsidebuttonfunctions.ZeroKeySettings
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeySettingsPolicy
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.KeyBinding
import com.slimenull.customsidebuttonfunctions.model.PhysicalKey
import com.slimenull.customsidebuttonfunctions.model.PhysicalChord
import com.zeroui.kit.components.ArrowPreference
import com.zeroui.kit.components.Card
import com.zeroui.kit.components.Icon
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.SwitchPreference
import com.zeroui.kit.components.Text
import com.zeroui.kit.components.ZeroPageFrame
import com.zeroui.kit.theme.ZeroTheme
import com.zeroui.kit.glass.LocalPageBackground
import com.zeroui.template.feature.home.rememberPageBackground

private val PageCard = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)

@Composable
internal fun KeyLabPageIntro(text: String) {
    Text(text, Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        color = ZeroTheme.colors.contentMuted, fontSize = 14.sp)
}

@Composable
fun KeyLabHomeScreen(bottomInset: Dp, openDetail: (String) -> Unit) {
    val settings = ZeroKeySettings.load(LocalContext.current)
    val background = LocalPageBackground.current ?: rememberPageBackground()
    CompositionLocalProvider(LocalPageBackground provides background) {
        ZeroPageFrame(title = stringResource(R.string.zero_key_title), bottomInset = bottomInset) { padding ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
                item { KeyLabPageIntro(stringResource(R.string.session_home_intro)) }
                item { SectionTitle(stringResource(R.string.keylab_runtime_section)) }
                item { Box(PageCard) { SystemRuntimeStatusCard() } }
                item { ListCard(PageCard) { ListRow(title = stringResource(R.string.session_restart_notice)) } }
                ZeroKeySettings.syncWarning?.let { warning ->
                    item { ListCard(PageCard) { ListRow(title = stringResource(warning)) } }
                }
                item { Box(PageCard) { KeyLabDiagnosticPanel(settings) } }
                item {
                    ListCard(PageCard) {
                        ArrowPreference(title = stringResource(R.string.tab_other),
                            summary = stringResource(R.string.zero_key_diagnostics_summary),
                            onClick = { openDetail("OTHER") })
                    }
                }
            }
        }
    }
}

@Composable
internal fun KeyLabKeysScreen(bottomInset: Dp, openDetail: (String) -> Unit) {
    val settings = ZeroKeySettings.load(LocalContext.current)
    var savedHere by remember { mutableStateOf(false) }
    val bindingCount = PhysicalKey.entries.sumOf { key ->
        settings.physicalKeys.profile(key).let { listOf(it.single, it.double, it.long).count { b -> b.action != ActionType.NONE } }
    }
    ZeroPageFrame(title = stringResource(R.string.keylab_tab_keys), bottomInset = bottomInset) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { KeyLabPageIntro(stringResource(R.string.keylab_keys_intro)) }
            item {
                Card(PageCard.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
                    Text(stringResource(R.string.session_config_overview), fontWeight = FontWeight.Bold, fontSize = 21.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.session_config_count, bindingCount,
                        PhysicalChord.entries.count { settings.physicalKeys.chords.binding(it).action != ActionType.NONE },
                        listOf(settings.physicalKeys.slideUp, settings.physicalKeys.slideDown).count { it.binding.action != ActionType.NONE || it.mode != com.slimenull.customsidebuttonfunctions.model.SlideMode.ACTION }),
                        color = ZeroTheme.colors.contentMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    SwitchPreference(title = stringResource(R.string.zero_key_enable),
                        summary = stringResource(R.string.zero_key_enable_summary), checked = settings.enabled,
                        onCheckedChange = { ZeroKeySettings.save(settings.copy(enabled = it)); savedHere = true })
                    Text(stringResource(ZeroKeySettings.syncWarning ?: if (savedHere) R.string.session_sync_ok else R.string.session_sync_unknown),
                        color = ZeroTheme.colors.contentMuted, fontSize = 13.sp)
                }
            }
            item {
                ListCard(PageCard) {
                    ArrowPreference(title = stringResource(R.string.keylab_key_mode_title),
                        summary = stringResource(R.string.keylab_key_mode_summary),
                        onClick = { openDetail("KEY_MODE") })
                }
            }
            item { MultiKeyConfigurationCard(settings, PageCard) }
            ZeroKeySettings.syncWarning?.let { warning ->
                item { ListCard(PageCard) { ListRow(title = stringResource(warning)) } }
            }
            item { SectionTitle(stringResource(R.string.keylab_gesture_editor)) }
            item { KeyCards(settings, openDetail, showBindings = true) }
            item {
                ListCard(PageCard) {
                    ArrowPreference(title = stringResource(R.string.physical_chords_title),
                        summary = stringResource(R.string.physical_chord_info),
                        onClick = { openDetail("PHYSICAL_CHORDS") })
                    if (!settings.multiKeyActionsEnabled) {
                        ArrowPreference(title = stringResource(R.string.keylab_legacy_input_title),
                            onClick = { openDetail("LEGACY_INPUT") })
                    }
                }
            }
            item {
                ListCard(PageCard) {
                    ListRow(title = stringResource(R.string.keylab_physical_capability_title),
                        summary = stringResource(R.string.keylab_physical_capability_summary))
                }
            }
        }
    }
}

@Composable
internal fun MultiKeyConfigurationCard(settings: AppSettings, modifier: Modifier = Modifier) {
    val conflicts = MultiKeySettingsPolicy.conflicts(settings)
    val conflictNames = conflicts.map { conflict ->
        stringResource(when (conflict) {
            MultiKeySettingsPolicy.Conflict.LEGACY_ACTIONS -> R.string.multikey_conflict_legacy
            MultiKeySettingsPolicy.Conflict.MORSE -> R.string.multikey_conflict_morse
            MultiKeySettingsPolicy.Conflict.COMBINATION -> R.string.multikey_conflict_combination
            MultiKeySettingsPolicy.Conflict.CURSOR -> R.string.multikey_conflict_cursor
        })
    }
    ListCard(modifier) {
        ListRow(title = stringResource(R.string.multikey_configuration_title), summary = when {
            !settings.enabled -> stringResource(R.string.multikey_master_disabled)
            !settings.multiKeyActionsEnabled -> stringResource(R.string.keylab_legacy_active_hint)
            conflicts.isNotEmpty() -> stringResource(R.string.multikey_configuration_conflict, conflictNames.joinToString("\n"))
            else -> stringResource(R.string.multikey_configuration_ready)
        })
    }
}

@Composable
private fun KeyCards(settings: AppSettings, openDetail: (String) -> Unit, showBindings: Boolean) {
    BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        // Stack cards when large fonts or narrow windows need more reading space.
        val columns = if (maxWidth < 320.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f) 1 else 2
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PhysicalKey.entries.chunked(columns).forEach { keys ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    keys.forEach { key ->
                        Card(modifier = Modifier.weight(1f), contentPadding = PaddingValues(16.dp),
                            onClick = { openDetail("PHYSICAL_${key.name}") }) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(imageVector = when (key) {
                                    PhysicalKey.LEFT -> Icons.Default.Tune
                                    PhysicalKey.RIGHT -> Icons.Default.CameraAlt
                                    else -> Icons.Default.VolumeUp
                                }, contentDescription = null, tint = ZeroTheme.colors.accent,
                                    modifier = Modifier.size(26.dp))
                                Icon(Icons.Default.ArrowForward, stringResource(R.string.keylab_edit_key),
                                    modifier = Modifier.size(18.dp), tint = ZeroTheme.colors.contentMuted)
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(stringResource(when (key) {
                                PhysicalKey.LEFT -> R.string.physical_left
                                PhysicalKey.RIGHT -> R.string.physical_right
                                PhysicalKey.VOLUME_UP -> R.string.physical_volume_up
                                PhysicalKey.VOLUME_DOWN -> R.string.physical_volume_down
                            }), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(8.dp))
                            if (showBindings && (settings.multiKeyActionsEnabled ||
                                (settings.standardVolumeShortcutsEnabled && key in listOf(PhysicalKey.VOLUME_UP, PhysicalKey.VOLUME_DOWN)))) {
                                val profile = settings.physicalKeys.profile(key)
                                BindingSummary(R.string.keylab_single_short, profile.single)
                                BindingSummary(R.string.keylab_double_short, profile.double)
                                BindingSummary(R.string.keylab_long_short, profile.long)
                            } else {
                                Text(stringResource(if (!settings.multiKeyActionsEnabled)
                                    R.string.keylab_legacy_active_hint else R.string.keylab_key_hint), fontSize = 13.sp,
                                    color = ZeroTheme.colors.contentMuted, minLines = 2)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BindingSummary(label: Int, binding: KeyBinding) {
    val actionTitle = stringResource(if (binding.action == ActionType.COMMON_FUNCTION)
        binding.custom.commonAction.titleRes else binding.action.titleRes)
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(stringResource(label), color = ZeroTheme.colors.contentMuted, fontSize = 11.sp)
        Text(actionTitle, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
