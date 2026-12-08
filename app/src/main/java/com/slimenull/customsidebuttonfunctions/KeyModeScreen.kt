package com.slimenull.customsidebuttonfunctions

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.slimenull.customsidebuttonfunctions.gesture.MultiKeySettingsPolicy
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.zeroui.kit.components.ArrowPreference
import com.zeroui.kit.components.DropdownPreference
import com.zeroui.kit.components.ListCard
import com.zeroui.kit.components.ListRow
import com.zeroui.kit.components.SectionTitle
import com.zeroui.kit.components.SwitchPreference
import com.zeroui.kit.components.TextField
import com.zeroui.kit.components.ZeroPageFrame

@Composable
internal fun KeyModeScreen(settings: AppSettings, persist: (AppSettings) -> Unit, back: () -> Unit) {
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    ZeroPageFrame(title = stringResource(R.string.keylab_key_mode_title), onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { ListCard(card) {
                SwitchPreference(title = stringResource(R.string.multikey_enable),
                    summary = stringResource(R.string.keylab_key_mode_summary),
                    checked = settings.multiKeyActionsEnabled,
                    onCheckedChange = { enabled -> persist(if (enabled) MultiKeySettingsPolicy.enable(settings)
                        else settings.copy(multiKeyActionsEnabled = false)) })
                if (!settings.multiKeyActionsEnabled && !MultiKeySettingsPolicy.enable(settings).multiKeyActionsEnabled) {
                    ListRow(title = stringResource(R.string.keylab_custom_code_retained))
                }
            } }
            item { ListCard(card) { ListRow(title = stringResource(R.string.keylab_mode_migration_title),
                summary = stringResource(R.string.keylab_mode_migration_summary))
                ListRow(title = stringResource(R.string.multikey_enable), summary = stringResource(R.string.multikey_summary))
            } }
            item { com.zeroui.template.feature.main.MultiKeyConfigurationCard(settings, card) }
            if (!settings.multiKeyActionsEnabled) {
                item { SectionTitle(stringResource(R.string.advanced_input_device)) }
                item { ListCard(card) {
                    Column(Modifier.padding(16.dp)) {
                        TextField(value = settings.inputDevicePath,
                            onValueChange = { persist(settings.copy(inputDevicePath = it)) },
                            label = stringResource(R.string.advanced_device_path), singleLine = true,
                            modifier = Modifier.fillMaxWidth())
                        TextField(value = settings.keyCode.toString(),
                            onValueChange = { text -> text.toIntOrNull()?.let { persist(settings.copy(keyCode = it)) } },
                            label = stringResource(R.string.advanced_key_code), singleLine = true,
                            modifier = Modifier.fillMaxWidth())
                    }
                    ListRow(title = stringResource(R.string.advanced_device_hint))
                } }
            }
        }
    }
}

@Composable
internal fun LegacySideScreen(settings: AppSettings, persist: (AppSettings) -> Unit,
    openDetail: (String) -> Unit, back: () -> Unit) {
    if (settings.multiKeyActionsEnabled) {
        KeyModeScreen(settings, persist, back)
        return
    }
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    val modes = OperationMode.entries
    ZeroPageFrame(title = stringResource(R.string.physical_left), onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            item { ListCard(card) {
                DropdownPreference(title = stringResource(R.string.section_operation_mode),
                    items = modes.map { stringResource(it.titleRes) },
                    selectedIndex = modes.indexOf(settings.operationMode).coerceAtLeast(0),
                    onSelectedIndexChange = { index -> modes.getOrNull(index)?.let { persist(settings.copy(operationMode = it)) } })
            } }
            if (settings.operationMode == OperationMode.SIMPLE) {
                item { SectionTitle(stringResource(R.string.zero_key_gestures)) }
                item { ListCard(card) {
                    for ((kind, action) in listOf(GestureKind.SINGLE to settings.singleAction,
                        GestureKind.DOUBLE to settings.doubleAction, GestureKind.LONG to settings.longAction)) {
                        ArrowPreference(title = stringResource(kind.titleRes), summary = stringResource(action.titleRes),
                            onClick = { openDetail(kind.name) })
                    }
                } }
            }
            if (settings.operationMode == OperationMode.MORSE) {
                item { ListCard(card) { ArrowPreference(title = stringResource(R.string.morse_code_settings),
                    onClick = { openDetail("MORSE") }) } }
            }
        }
    }
}
