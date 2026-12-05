package com.slimenull.customsidebuttonfunctions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import io.github.libxposed.service.XposedService
import android.view.RoundedCorner
import android.view.SoundEffectConstants
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.window.Dialog
import com.slimenull.customsidebuttonfunctions.data.SettingsStore
import com.slimenull.customsidebuttonfunctions.data.XposedServiceManager
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CommonAction
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.CursorControlMode
import com.slimenull.customsidebuttonfunctions.model.CursorLongPressAction
import com.slimenull.customsidebuttonfunctions.model.MAX_CURSOR_LONG_PRESS_MS
import com.slimenull.customsidebuttonfunctions.model.MAX_CURSOR_REPEAT_INTERVAL_MS
import com.slimenull.customsidebuttonfunctions.model.MIN_CURSOR_LONG_PRESS_MS
import com.slimenull.customsidebuttonfunctions.model.MIN_CURSOR_REPEAT_INTERVAL_MS
import com.slimenull.customsidebuttonfunctions.model.MorseBinding
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.slimenull.customsidebuttonfunctions.model.SideKeyCombinationAction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import com.slimenull.customsidebuttonfunctions.gesture.GuidedLogParser
import org.json.JSONObject
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

private val AppBackground: Color @Composable get() = com.zeroui.kit.theme.ZeroTheme.colors.page
private val AppBlue = Color(0xFF347FE8)
private val AppBlueDark = Color(0xFF1954A6)
private val AppBlueSoft = Color(0xFFE7F1FF)
private val AppText: Color @Composable get() = com.zeroui.kit.theme.ZeroTheme.colors.content
private val AppMuted: Color @Composable get() = com.zeroui.kit.theme.ZeroTheme.colors.contentMuted
private val AppGreen = Color(0xFF2DAE78)
private const val PageShadeOpacity = 0.24f
private const val PageSlideFraction = 0.25f
private const val PageTransitionDurationMs = 350


private data class ActivityPreset(
    @get:StringRes val titleRes: Int,
    val title: String,
    val packageName: String,
    val className: String,
    val action: String = "",
    val launchInSmallWindow: Boolean = true
)

private data class InstalledApp(
    val packageName: String,
    val label: String
)

private val activityPresets = listOf(
    ActivityPreset(
        titleRes = R.string.preset_quick_note,
        title = "便签速记",
        packageName = "com.coloros.note",
        className = "com.nearme.note.activity.richedit.QuickNoteViewRichEditActivity"
    )
)

private enum class GestureKind(
    @get:StringRes val titleRes: Int,
    @get:StringRes val subtitleRes: Int,
    val defaultTitle: String
) {
    SINGLE(R.string.gesture_single_title, R.string.gesture_single_subtitle, "单击"),
    DOUBLE(R.string.gesture_double_title, R.string.gesture_double_subtitle, "双击"),
    LONG(R.string.gesture_long_title, R.string.gesture_long_subtitle, "长按");

    val title: String get() = defaultTitle
}

private data class ActionChoice(val action: ActionType, val common: CommonAction? = null) {
    @get:StringRes
    val titleRes: Int get() = common?.titleRes ?: action.titleRes
    val title: String get() = common?.title ?: action.title
    val icon: ImageVector get() = if (common != null) Icons.Default.Tune else actionIcon(action)
}

private val actionChoices = ActionType.entries.flatMap { action ->
    if (action == ActionType.COMMON_FUNCTION) {
        CommonAction.entries.map { ActionChoice(action, it) }
    } else {
        listOf(ActionChoice(action))
    }
}
private val morseActionChoices = actionChoices

class MainActivity : ComponentActivity() {
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        InAppDiagnosticBuffer.record(event)
        return super.dispatchKeyEvent(event)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(com.zeroui.template.data.LocaleHelper.wrap(newBase, com.zeroui.template.feature.settings.languageOf(newBase)))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { com.zeroui.template.ZeroUIHost(this) }
        requestShizukuPermissionIfNeeded()
    }

    private fun requestShizukuPermissionIfNeeded() {
        runCatching {
            if (Shizuku.pingBinder() &&
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
            ) {
                Shizuku.requestPermission(SHIZUKU_PERMISSION_REQUEST_CODE)
            }
        }
    }

    private companion object {
        private const val SHIZUKU_PERMISSION_REQUEST_CODE = 735
    }
}

@Composable
private fun GestureScreen(
    kind: GestureKind,
    settings: AppSettings,
    persist: (AppSettings) -> Unit,
    back: () -> Unit,
) {
    val view = LocalView.current
    val action = selectedAction(kind, settings)
    val custom = selectedCustom(kind, settings)
    var sliderValue by remember(kind, settings) {
        mutableFloatStateOf(when (kind) {
            GestureKind.DOUBLE -> settings.doubleClickWindowMs.coerceIn(100L, 800L).toFloat()
            GestureKind.LONG -> settings.longPressMs.coerceIn(100L, 800L).toFloat()
            GestureKind.SINGLE -> 0f
        })
    }
    val margin = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    com.zeroui.kit.components.ZeroPageFrame(title = stringResource(kind.titleRes), onBack = back) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item {
                com.zeroui.kit.components.ListCard(margin) {
                    com.zeroui.kit.components.ListRow(
                        title = stringResource(kind.titleRes),
                        summary = stringResource(when (kind) {
                            GestureKind.SINGLE -> R.string.gesture_single_hint
                            GestureKind.DOUBLE -> R.string.gesture_double_hint
                            GestureKind.LONG -> R.string.gesture_long_hint
                        })
                    )
                }
            }
            if (kind != GestureKind.SINGLE) {
                item { com.zeroui.kit.components.SectionTitle(stringResource(if (kind == GestureKind.DOUBLE) R.string.gesture_wait_time else R.string.gesture_press_duration)) }
                item {
                    com.zeroui.kit.components.ListCard(margin) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Slider(value = sliderValue, onValueChange = { sliderValue = it }, valueRange = 100f..800f,
                                onValueChangeFinished = {
                                    clickSound(view)
                                    val value = sliderValue.toLong()
                                    persist(if (kind == GestureKind.DOUBLE) settings.copy(doubleClickWindowMs = value) else settings.copy(longPressMs = value))
                                }, modifier = Modifier.weight(1f))
                            TimeValueEditor(value = sliderValue.toLong(), minValue = 100L, maxValue = 800L) { value ->
                                sliderValue = value.toFloat()
                                persist(if (kind == GestureKind.DOUBLE) settings.copy(doubleClickWindowMs = value) else settings.copy(longPressMs = value))
                            }
                        }
                    }
                }
            }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.select_action_to_execute)) }
            item {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    ActionPicker(ActionChoice(action, if (action == ActionType.COMMON_FUNCTION) custom.commonAction else null)) { choice ->
                        val next = updateAction(kind, settings, choice.action)
                        persist(if (choice.common != null) updateCustom(kind, next, custom.copy(commonAction = choice.common)) else next)
                    }
                }
            }
            if (action == ActionType.TOGGLE_CURRENT_TASK_WINDOW) {
                item { Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    InfoCard(stringResource(R.string.task_window_runtime_warning))
                } }
                item { com.zeroui.kit.components.ListCard(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    WindowActionEditor(custom) { persist(updateCustom(kind, settings, it)) }
                } }
            }
            if (action in listOf(ActionType.XIAOBU_SHORTCUT, ActionType.CUSTOM_ACTIVITY, ActionType.CUSTOM_URL, ActionType.SHELL_COMMAND)) {
                item { Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    CustomActionEditor(action, custom) { persist(updateCustom(kind, settings, it)) }
                } }
            }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_options)) }
            item {
                com.zeroui.kit.components.ListCard(margin) {
                    com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.option_allow_screen_off), summary = stringResource(R.string.option_allow_screen_off_summary), checked = selectedAllowScreenOff(kind, settings), onCheckedChange = { persist(updateAllowScreenOff(kind, settings, it)) })
                    com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.option_wake_screen), checked = selectedWakeScreen(kind, settings), onCheckedChange = { persist(updateWakeScreen(kind, settings, it)) })
                    if (!settings.vibrationEnabled) {
                        com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.option_vibrate_on_trigger), checked = selectedVibration(kind, settings), onCheckedChange = { persist(updateVibration(kind, settings, it)) })
                    }
                }
            }
            item { Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                InfoCard(if (kind == GestureKind.DOUBLE && settings.doubleAction == ActionType.NONE) stringResource(R.string.gesture_hint_single_no_double) else if (kind == GestureKind.LONG) stringResource(R.string.gesture_hint_long_exclusive) else stringResource(R.string.changes_saved_hot_reload))
            } }
        }
    }
}

@Composable
private fun MorseScreen(
    settings: AppSettings,
    persist: (AppSettings) -> Unit,
    back: () -> Unit
) {
    val view = LocalView.current
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<MorseBinding?>(null) }
    var deleting by remember { mutableStateOf<MorseBinding?>(null) }

    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    com.zeroui.kit.components.ZeroPageFrame(title = stringResource(R.string.morse_code_operations), onBack = back) { contentPadding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = contentPadding) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    com.zeroui.kit.components.SectionTitle(stringResource(R.string.morse_command_mappings))
                    Button(onClick = { clickSound(view); editing = null; editorOpen = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp)); Text(stringResource(R.string.btn_add))
                    }
                }
            }
            if (settings.morseBindings.isEmpty()) {
                item { com.zeroui.kit.components.ListCard(card) { com.zeroui.kit.components.ListRow(title = stringResource(R.string.morse_no_commands)) } }
            }
            items(settings.morseBindings) { binding ->
                com.zeroui.kit.components.ListCard(card) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable { clickSound(view); editing = binding; editorOpen = true }) {
                            com.zeroui.kit.components.Text(morseSequenceTitle(binding.sequence), fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            com.zeroui.kit.components.Text(morseActionTitle(binding), color = com.zeroui.kit.theme.ZeroTheme.colors.contentMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { clickSound(view); editing = binding; editorOpen = true }) { Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit_command)) }
                        IconButton(onClick = { clickSound(view); deleting = binding }) { Icon(Icons.Default.DeleteOutline, contentDescription = stringResource(R.string.action_delete_command)) }
                    }
                }
            }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.morse_key_settings)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.morse_vibrate_on_press), checked = settings.morsePressVibrationEnabled, onCheckedChange = { persist(settings.copy(morsePressVibrationEnabled = it)) })
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.morse_vibrate_on_long_press), checked = settings.morseLongVibrationEnabled, onCheckedChange = { persist(settings.copy(morseLongVibrationEnabled = it)) })
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.morse_immediate_execution), checked = settings.morseImmediateExecutionEnabled, onCheckedChange = { persist(settings.copy(morseImmediateExecutionEnabled = it)) })
            } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_timing)) }
            item { Box(card) { MorseTimingCard(stringResource(R.string.timing_long_press_duration), settings.morseLongPressMs) { persist(settings.copy(morseLongPressMs = it)) } } }
            item { Box(card) { MorseTimingCard(stringResource(R.string.timing_command_timeout), settings.morseCommandWindowMs) { persist(settings.copy(morseCommandWindowMs = it)) } } }
        }
    }

    if (editorOpen) {
        MorseBindingEditorDialog(
            original = editing,
            existing = settings.morseBindings,
            globalVibrationEnabled = settings.vibrationEnabled,
            onDismiss = { editorOpen = false },
            onSave = { binding ->
                val index = settings.morseBindings.indexOfFirst { it.sequence == editing?.sequence }
                val next = settings.morseBindings.toMutableList().apply {
                    if (index >= 0) set(index, binding) else add(binding)
                }
                persist(settings.copy(morseBindings = next))
                editorOpen = false
            }
        )
    }
    deleting?.let { binding ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.dialog_delete_command_title, binding.sequence)) },
            text = { Text(morseActionTitle(binding)) },
            confirmButton = {
                TextButton(onClick = {
                    persist(settings.copy(morseBindings = settings.morseBindings.filterNot { it.sequence == binding.sequence }))
                    deleting = null
                }) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.btn_cancel)) } }
        )
    }
}

@Composable
private fun MorseTimingCard(title: String, value: Long, onChange: (Long) -> Unit) {
    val view = LocalView.current
    var sliderValue by remember(value) {
        mutableFloatStateOf(value.coerceIn(100L, 800L).toFloat())
    }
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Slider(
                    value = sliderValue,
                    onValueChange = { sliderValue = it },
                    onValueChangeFinished = { clickSound(view); onChange(sliderValue.toLong()) },
                    valueRange = 100f..800f,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                TimeValueEditor(
                    value = sliderValue.toLong(),
                    minValue = 100L,
                    maxValue = 800L,
                    onChange = { newValue ->
                        sliderValue = newValue.toFloat()
                        clickSound(view)
                        onChange(newValue)
                    }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("100ms", style = MaterialTheme.typography.labelSmall, color = AppMuted)
                Text("800ms", style = MaterialTheme.typography.labelSmall, color = AppMuted)
            }
        }
    }
}

@Composable
private fun morseActionTitle(binding: MorseBinding): String =
    if (binding.action == ActionType.COMMON_FUNCTION) stringResource(binding.custom.commonAction.titleRes) else stringResource(binding.action.titleRes)

@Composable
private fun morseSequenceTitle(sequence: String): String =
    sequence.map {
        when (it) {
            '0' -> stringResource(R.string.morse_key_short_side)
            '1' -> stringResource(R.string.morse_key_long_side)
            'u' -> stringResource(R.string.morse_key_short_up)
            'U' -> stringResource(R.string.morse_key_long_up)
            'd' -> stringResource(R.string.morse_key_short_down)
            'D' -> stringResource(R.string.morse_key_long_down)
            else -> it.toString()
        }
    }.joinToString(" ")

@Composable
private fun MorseBindingEditorDialog(
    original: MorseBinding?,
    existing: List<MorseBinding>,
    globalVibrationEnabled: Boolean,
    onDismiss: () -> Unit,
    onSave: (MorseBinding) -> Unit
) {
    var sequence by remember(original) { mutableStateOf(original?.sequence.orEmpty()) }
    var action by remember(original) { mutableStateOf(original?.action ?: ActionType.SCREENSHOT) }
    var custom by remember(original) { mutableStateOf(original?.custom ?: CustomActionSettings()) }
    var wakeScreen by remember(original) {
        mutableStateOf(original?.wakeScreen ?: (action == ActionType.CYCLE_RINGER))
    }
    var vibrationEnabled by remember(original) { mutableStateOf(original?.vibrationEnabled ?: false) }
    var showError by remember(original) { mutableStateOf(false) }
    val errorRes = when {
        sequence.isEmpty() -> R.string.morse_input_sequence_prompt
        sequence.first() !in "01" -> R.string.morse_seq_error_start_side
        sequence.any { it !in "01uUdD" } -> R.string.morse_seq_error_chars
        existing.any { it.sequence == sequence && it.sequence != original?.sequence } -> R.string.morse_seq_error_exists
        else -> null
    }
    val selected = ActionChoice(action, if (action == ActionType.COMMON_FUNCTION) custom.commonAction else null)
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f
    val view = LocalView.current

    val keyShape = RoundedCornerShape(8.dp)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = AppBackground,
            modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight)
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(if (original == null) stringResource(R.string.dialog_add_command_title) else stringResource(R.string.dialog_edit_command_title),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = sequence,
                    onValueChange = { sequence = it.filter { symbol -> symbol in "01uUdD" } },
                    label = { Text(stringResource(R.string.morse_seq_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    singleLine = true,
                    isError = showError && errorRes != null,
                    supportingText = if (showError && errorRes != null) { { Text(stringResource(errorRes)) } } else null,
                    modifier = Modifier.fillMaxWidth()
                )
                Column(modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { clickSound(view); sequence += '0' },
                            modifier = Modifier.weight(1f),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_short_side))
                        }
                        OutlinedButton(onClick = { clickSound(view); sequence += '1' },
                            modifier = Modifier.weight(1f),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_long_side))
                        }
                        IconButton(onClick = { clickSound(view); if (sequence.isNotEmpty()) sequence = sequence.dropLast(1) }) {
                            Icon(Icons.Default.Backspace, contentDescription = stringResource(R.string.morse_key_backspace))
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(onClick = { clickSound(view); sequence += 'u' },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_short_up))
                        }
                        OutlinedButton(onClick = { clickSound(view); sequence += 'U' },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_long_up))
                        }
                        OutlinedButton(onClick = { clickSound(view); sequence += 'd' },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_short_down))
                        }
                        OutlinedButton(onClick = { clickSound(view); sequence += 'D' },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp),
                            shape = keyShape) {
                            Text(stringResource(R.string.morse_key_long_down))
                        }
                    }
                }
                SectionLabel(stringResource(R.string.label_execute_action))
                ActionPicker(selected, morseActionChoices) { choice ->
                    action = choice.action
                    wakeScreen = choice.action == ActionType.CYCLE_RINGER
                    vibrationEnabled = false
                    if (choice.common != null) custom = custom.copy(commonAction = choice.common)
                }
                if (action in listOf(ActionType.XIAOBU_SHORTCUT, ActionType.CUSTOM_ACTIVITY,
                        ActionType.CUSTOM_URL, ActionType.SHELL_COMMAND)) {
                    CustomActionEditor(action, custom) { custom = it }
                }
                if (action == ActionType.TOGGLE_CURRENT_TASK_WINDOW) {
                    com.zeroui.kit.components.ListCard { WindowActionEditor(custom) { custom = it } }
                }
                SectionLabel(stringResource(R.string.section_options))
                Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
                    Column(Modifier.padding(14.dp)) {
                        SettingSwitchRow(stringResource(R.string.option_wake_screen), null, wakeScreen) { wakeScreen = it }
                        if (!globalVibrationEnabled) {
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Color(0xFFEAF0F7))
                            SettingSwitchRow(
                                stringResource(R.string.option_vibrate_on_trigger),
                                null,
                                vibrationEnabled
                            ) { vibrationEnabled = it }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
                    Button(onClick = {
                        showError = true
                        if (errorRes == null) onSave(MorseBinding(sequence, action, custom, wakeScreen, vibrationEnabled))
                    }) { Text(stringResource(R.string.btn_save)) }
                }
            }
        }
    }
}

@Composable
private fun FeedbackScreen(settings: AppSettings, persist: (AppSettings) -> Unit, back: () -> Unit) {
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    com.zeroui.kit.components.ZeroPageFrame(title = stringResource(R.string.setting_vibration_feedback), onBack = back) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.feedback_vibration_settings)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.option_vibrate_on_trigger), checked = settings.vibrationEnabled, onCheckedChange = { persist(settings.copy(vibrationEnabled = it)) })
            } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.feedback_toast_notifications)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.feedback_show_toast), checked = settings.toastEnabled, onCheckedChange = { persist(settings.copy(toastEnabled = it)) })
                OutlinedTextField(value = settings.toastText, onValueChange = { persist(settings.copy(toastText = it)) },
                    label = { Text(stringResource(R.string.feedback_toast_message)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
            } }
            item { Box(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) { InfoCard(stringResource(R.string.feedback_toast_hint)) } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.feedback_unknown_morse_title)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.feedback_unknown_morse_toast_and_vibe), checked = settings.unknownMorseFeedbackEnabled, onCheckedChange = { persist(settings.copy(unknownMorseFeedbackEnabled = it)) })
                OutlinedTextField(value = settings.unknownMorseToastText, onValueChange = { persist(settings.copy(unknownMorseToastText = it)) },
                    label = { Text(stringResource(R.string.feedback_toast_message)) }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
            } }
        }
    }
}

@Composable
private fun OtherScreen(settings: AppSettings, persist: (AppSettings) -> Unit, back: () -> Unit) {
    var showDiagnostics by remember { mutableStateOf(false) }
    var showGuidedDiagnostics by remember { mutableStateOf(false) }
    var showAutoDiagnostics by rememberSaveable { mutableStateOf(false) }
    if (showAutoDiagnostics) AutoDiagnosticDialog(settings) { showAutoDiagnostics = false }
    if (showDiagnostics) DiagnosticLogDialog(settings) { showDiagnostics = false }
    if (showGuidedDiagnostics) GuidedDiagnosticDialog(settings) { showGuidedDiagnostics = false }
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    val combos = SideKeyCombinationAction.entries
    val comboNames = combos.map { stringResource(it.titleRes) }
    val modes = CursorControlMode.entries
    val modeNames = modes.map { stringResource(it.titleRes) }
    val actions = CursorLongPressAction.entries
    val actionNames = actions.map { stringResource(it.titleRes) }
    com.zeroui.kit.components.ZeroPageFrame(title = stringResource(R.string.tab_other), onBack = back) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.diag_section)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.diag_enable), summary = stringResource(R.string.diag_description), checked = settings.diagnosticEnabled, onCheckedChange = { persist(settings.copy(diagnosticEnabled = it)) })
                com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.auto_diag_title), summary = stringResource(R.string.auto_diag_summary), onClick = { showAutoDiagnostics = true })
                com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.diag_guided_title), onClick = { showGuidedDiagnostics = true })
                com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.diag_view_logs), onClick = { showDiagnostics = true })
            } }
            item { Box(card) { InfoCard(stringResource(R.string.diag_hint)) } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_key_combinations)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.enable_key_combinations), checked = settings.combinationEnabled, onCheckedChange = { persist(settings.copy(combinationEnabled = it)) })
                if (settings.combinationEnabled) {
                    com.zeroui.kit.components.DropdownPreference(title = stringResource(R.string.combo_side_vol_up), items = comboNames, selectedIndex = combos.indexOf(settings.sideVolumeUpAction).coerceAtLeast(0), onSelectedIndexChange = { combos.getOrNull(it)?.let { choice -> persist(settings.copy(sideVolumeUpAction = choice)) } })
                    com.zeroui.kit.components.DropdownPreference(title = stringResource(R.string.combo_side_vol_down), items = comboNames, selectedIndex = combos.indexOf(settings.sideVolumeDownAction).coerceAtLeast(0), onSelectedIndexChange = { combos.getOrNull(it)?.let { choice -> persist(settings.copy(sideVolumeDownAction = choice)) } })
                    com.zeroui.kit.components.ListRow(title = stringResource(R.string.combo_side_power), summary = stringResource(R.string.combo_power_safety_disabled))
                    com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.feedback_vibration), summary = stringResource(R.string.feedback_vibrate_on_combo), checked = settings.combinationVibrationEnabled, onCheckedChange = { persist(settings.copy(combinationVibrationEnabled = it)) })
                }
            } }
            item { Box(card) { InfoCard(stringResource(R.string.combo_hint)) } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_ime_cursor)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.DropdownPreference(title = stringResource(R.string.cursor_vol_control), items = modeNames, selectedIndex = modes.indexOf(settings.cursorControlMode).coerceAtLeast(0), onSelectedIndexChange = { modes.getOrNull(it)?.let { choice -> persist(settings.copy(cursorControlMode = choice)) } })
                com.zeroui.kit.components.DropdownPreference(title = stringResource(R.string.cursor_long_press_action), items = actionNames, selectedIndex = actions.indexOf(settings.cursorLongPressAction).coerceAtLeast(0), onSelectedIndexChange = { actions.getOrNull(it)?.let { choice -> persist(settings.copy(cursorLongPressAction = choice)) } })
                if (settings.cursorLongPressAction != CursorLongPressAction.NONE) {
                    Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { CursorTimingSetting(title = stringResource(R.string.cursor_long_press_delay), value = settings.cursorLongPressMs, minValue = MIN_CURSOR_LONG_PRESS_MS, maxValue = MAX_CURSOR_LONG_PRESS_MS, onChange = { persist(settings.copy(cursorLongPressMs = it)) }) }
                    if (settings.cursorLongPressAction == CursorLongPressAction.REPEAT) {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { CursorTimingSetting(title = stringResource(R.string.cursor_repeat_interval), value = settings.cursorRepeatIntervalMs, minValue = MIN_CURSOR_REPEAT_INTERVAL_MS, maxValue = MAX_CURSOR_REPEAT_INTERVAL_MS, suffix = stringResource(R.string.unit_ms_per_step), onChange = { persist(settings.copy(cursorRepeatIntervalMs = it)) }) }
                    }
                }
            } }
            item { Box(card) { InfoCard(stringResource(R.string.cursor_hint)) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SideKeyCombinationPicker(
    title: String,
    selected: SideKeyCombinationAction,
    onSelect: (SideKeyCombinationAction) -> Unit
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth()
                .clickable { clickSound(view); expanded = !expanded }
                .background(Color(0xFFF3F7FC), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Text(stringResource(selected.titleRes), style = MaterialTheme.typography.bodySmall, color = AppMuted)
                }
                Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.select_key_combo_action), tint = AppMuted)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp)
        ) {
            SideKeyCombinationAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(action.titleRes)) },
                    trailingIcon = if (action == selected) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.label_selected), tint = AppBlue) }
                    } else null,
                    onClick = {
                        clickSound(view)
                        expanded = false
                        onSelect(action)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CursorLongPressPicker(
    selected: CursorLongPressAction,
    onSelect: (CursorLongPressAction) -> Unit
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth()
                .clickable { clickSound(view); expanded = !expanded }
                .background(Color(0xFFF3F7FC), RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.cursor_long_press_action), fontWeight = FontWeight.SemiBold)
                    Text(
                        stringResource(selected.titleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = AppMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.select_long_press_action), tint = AppMuted)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp)
        ) {
            CursorLongPressAction.entries.forEach { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(action.titleRes)) },
                    trailingIcon = if (action == selected) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.label_selected), tint = AppBlue) }
                    } else null,
                    onClick = {
                        clickSound(view)
                        expanded = false
                        onSelect(action)
                    }
                )
            }
        }
    }
}

@Composable
private fun CursorTimingSetting(
    title: String,
    value: Long,
    minValue: Long,
    maxValue: Long,
    suffix: String = "ms",
    onChange: (Long) -> Unit
) {
    val view = LocalView.current
    var sliderValue by remember(value) {
        mutableFloatStateOf(value.coerceIn(minValue, maxValue).toFloat())
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Slider(
                value = sliderValue,
                onValueChange = { sliderValue = it },
                onValueChangeFinished = {
                    clickSound(view)
                    onChange(sliderValue.toLong().coerceIn(minValue, maxValue))
                },
                valueRange = minValue.toFloat()..maxValue.toFloat(),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(4.dp))
            TimeValueEditor(
                value = sliderValue.toLong(),
                minValue = minValue,
                maxValue = maxValue,
                suffix = suffix,
                onChange = { newValue ->
                    sliderValue = newValue.toFloat()
                    onChange(newValue)
                }
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${minValue}ms", style = MaterialTheme.typography.labelSmall, color = AppMuted)
            Text("${maxValue}ms", style = MaterialTheme.typography.labelSmall, color = AppMuted)
        }
    }
}

@Composable
private fun AdvancedScreen(settings: AppSettings, persist: (AppSettings) -> Unit, back: () -> Unit) {
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    com.zeroui.kit.components.ZeroPageFrame(title = stringResource(R.string.setting_advanced), onBack = back) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { Box(card) { ScopeRequestCard() } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.advanced_system_behavior)) }
            item { com.zeroui.kit.components.ListCard(card) {
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.advanced_prefer_su), summary = stringResource(R.string.advanced_prefer_su_desc), checked = settings.preferSuForShellCommands, onCheckedChange = { persist(settings.copy(preferSuForShellCommands = it)) })
                com.zeroui.kit.components.SwitchPreference(title = stringResource(R.string.advanced_wake_screen), summary = stringResource(R.string.advanced_wake_screen_desc), checked = settings.wakeScreenWhenOff, onCheckedChange = { persist(settings.copy(wakeScreenWhenOff = it)) })
                com.zeroui.kit.components.ListRow(title = stringResource(R.string.advanced_key_event_source), summary = "Oplus StrategyActionButtonKeyLaunchApp")
            } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.advanced_input_device)) }
            item { com.zeroui.kit.components.ListCard(card) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = settings.inputDevicePath, onValueChange = { persist(settings.copy(inputDevicePath = it)) }, label = { Text(stringResource(R.string.advanced_device_path)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    NumberField(settings.keyCode.toString(), stringResource(R.string.advanced_key_code)) { it.toIntOrNull()?.let { code -> persist(settings.copy(keyCode = code)) } }
                }
            } }
            item { Box(card) { InfoCard(stringResource(R.string.advanced_device_hint)) } }
        }
    }
}

/** Requests only declared scopes, with explicit user action and no automatic approval. */
@Composable
private fun ScopeRequestCard() {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var serviceReady by remember { mutableStateOf(false) }
    var currentScope by remember { mutableStateOf<Set<String>?>(null) }
    var info by remember { mutableStateOf("正在检查模块服务…") }
    var requesting by remember { mutableStateOf(false) }
    val alive = remember { java.util.concurrent.atomic.AtomicBoolean(true) }
    val required = remember { listOf("system", "com.coloros.shortcuts", "com.oplus.gesture") }

    fun refresh() {
        val service = XposedServiceManager.xposedService
        serviceReady = service != null
        if (service == null) {
            currentScope = null
            info = "模块服务未连接：请先在 LSPosed 启用模块，然后返回刷新。"
            return
        }
        runCatching { service.scope.toSet() }
            .onSuccess { scope ->
                currentScope = scope
                info = if (required.all { it in scope }) "所列作用域已勾选；不代表 Hook 已生效。" else "请选择申请，等待 LSPosed 批准。"
            }.onFailure { e ->
                currentScope = null
                info = "读取作用域失败：${e.message ?: e.javaClass.simpleName}"
            }
    }

    DisposableEffect(Unit) {
        alive.set(true)
        refresh()
        onDispose { alive.set(false) }
    }
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("LSPosed 作用域", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(info, style = MaterialTheme.typography.bodySmall, color = AppMuted)
            val labels = listOf("系统框架", "系统快捷入口", "手势服务（诊断）")
            required.forEachIndexed { i, pkg ->
                val status = currentScope?.let { if (pkg in it) "已勾选" else "未勾选" } ?: "未知"
                Text("${labels[i]}  ·  $status", style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { refresh() }, enabled = !requesting) { Text("刷新") }
                Button(enabled = serviceReady && currentScope != null && !requesting && required.any { it !in (currentScope ?: emptySet()) }, onClick = {
                    val service = XposedServiceManager.xposedService
                    if (service == null) {
                        refresh()
                    } else {
                        val missing = required.filterNot { it in (currentScope ?: emptySet()) }
                        if (missing.isNotEmpty()) {
                            requesting = true
                            info = "已发起申请，等待 LSPosed 响应。"
                            runCatching {
                                service.requestScope(missing, object : XposedService.OnScopeEventListener {
                                    override fun onScopeRequestApproved(approved: List<String>) {
                                        mainHandler.post {
                                            if (alive.get()) { requesting = false; refresh(); info = "申请已处理；${info}" }
                                        }
                                    }
                                    override fun onScopeRequestFailed(message: String) {
                                        mainHandler.post {
                                            if (alive.get()) { requesting = false; refresh(); info = "申请未完成：$message。可在 LSPosed 中手动勾选。" }
                                        }
                                    }
                                })
                            }.onFailure { e ->
                                requesting = false
                                info = "申请失败：${e.message ?: e.javaClass.simpleName}；可在 LSPosed 中手动勾选。"
                            }
                        }
                    }
                }) { Text(if (requesting) "等待批准" else "申请缺失项") }
            }
            Text("首次启用系统框架或作用域变化后，可能仍需重启；作用域批准不等于功能已经生效。", style = MaterialTheme.typography.bodySmall, color = AppMuted)
        }
    }
}

@Composable
private fun AboutScreen(padding: PaddingValues) {
    val context = LocalContext.current
    val view = LocalView.current
    Column(Modifier.fillMaxSize().padding(padding)) {
        Text(stringResource(R.string.tab_about), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
          item {
            Spacer(Modifier.height(34.dp))
            IconBadge(Icons.Default.Tune, size = 76.dp, iconSize = 38.dp)
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.about_app_name), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.about_app_slogan), color = AppMuted, modifier = Modifier.padding(top = 6.dp))
            Text("com.arena.sidekeylab", style = MaterialTheme.typography.bodySmall, color = AppMuted, modifier = Modifier.padding(top = 8.dp))
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodySmall, color = AppMuted)
          }
           item {
             Spacer(Modifier.height(22.dp))
             Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                     Text(stringResource(R.string.about_developer), style = MaterialTheme.typography.labelMedium, color = AppMuted)
                    Text("SlimeNull Issac", modifier = Modifier.padding(top = 4.dp))
                 }
             }
           }
           item {
             Row(
                 Modifier.fillMaxWidth(),
                 horizontalArrangement = Arrangement.spacedBy(10.dp)
             ) {
                 OutlinedButton(
                     onClick = {
                         clickSound(view)
                         openExternalUrl(context, "https://www.gnu.org/licenses/lgpl-3.0.html")
                     },
                     modifier = Modifier.weight(1f)
                 ) {
                     Icon(Icons.Default.Code, contentDescription = null)
                     Spacer(Modifier.width(6.dp))
                     Text(stringResource(R.string.about_license))
                 }
                 OutlinedButton(
                     onClick = {
                         clickSound(view)
                         openExternalUrl(context, "https://github.com/SlimeNull/OppoCustomSideButtonFunctions")
                     },
                     modifier = Modifier.weight(1f)
                 ) {
                     Icon(Icons.Default.OpenInNew, contentDescription = null)
                     Spacer(Modifier.width(6.dp))
                     Text(stringResource(R.string.about_repository))
                 }
             }
           }
           item {
             Text(
                 "GNU Lesser General Public License v3.0",
                 style = MaterialTheme.typography.bodySmall,
                 color = AppMuted,
                 modifier = Modifier.fillMaxWidth(),
                 textAlign = androidx.compose.ui.text.style.TextAlign.Center
             )
           }
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
        )
    }.onXposedFailure("open external URL")
}

@Composable
private fun BackTitle(title: String, back: () -> Unit) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { clickSound(view); back() }) { Icon(Icons.Default.ArrowBack, contentDescription = stringResource(R.string.btn_back), tint = AppText) }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    val view = LocalView.current
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card),
        modifier = Modifier.fillMaxWidth().clip(shape).clickable {
            clickSound(view)
            onClick()
        }
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = AppMuted)
            }
            Icon(Icons.Default.ArrowForward, contentDescription = null, tint = AppMuted, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun IntroCard(icon: ImageVector, title: String, description: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, size = 48.dp, iconSize = 26.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = AppMuted, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActionPicker(
    selected: ActionChoice,
    choices: List<ActionChoice> = actionChoices,
    onSelect: (ActionChoice) -> Unit
) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card),
            modifier = Modifier.fillMaxWidth().clickable { clickSound(view); expanded = !expanded }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconBadge(selected.icon, size = 34.dp, iconSize = 19.dp)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(selected.titleRes), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.cd_select_action), tint = AppMuted)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp)
        ) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(stringResource(choice.titleRes)) },
                    leadingIcon = { Icon(choice.icon, contentDescription = null) },
                    trailingIcon = if (choice == selected) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = stringResource(R.string.cd_selected), tint = AppBlue) }
                    } else null,
                    onClick = {
                        clickSound(view)
                        expanded = false
                        onSelect(choice)
                    }
                )
            }
        }
    }
}

@Composable
private fun ActivityPresetPicker(onSelect: (ActivityPreset) -> Unit) {
    val view = LocalView.current
    var expanded by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { clickSound(view); expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.load_preset), modifier = Modifier.weight(1f))
            Icon(Icons.Default.ExpandMore, contentDescription = stringResource(R.string.cd_select_preset))
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(14.dp)
        ) {
            activityPresets.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(stringResource(preset.titleRes)) },
                    onClick = {
                        clickSound(view)
                        expanded = false
                        onSelect(preset)
                    }
                )
            }
        }
    }
}

private fun loadInstalledApps(context: Context): List<InstalledApp> {
    val packageManager = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcherIntent, 0)
        .asSequence()
        .mapNotNull { resolveInfo ->
            val packageName = resolveInfo.activityInfo?.packageName ?: return@mapNotNull null
            val label = resolveInfo.loadLabel(packageManager)?.toString()?.trim().orEmpty()
            InstalledApp(packageName, label.ifBlank { packageName })
        }
        .distinctBy { it.packageName }
        .sortedWith(
            compareBy<InstalledApp, String>(String.CASE_INSENSITIVE_ORDER) { it.label }
                .thenBy { it.packageName }
        )
        .toList()
}

@Composable
internal fun ActivityPackagePicker(
    currentPackage: String,
    onPicked: ((String) -> Unit)? = null,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    var dialogVisible by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var availableApps by remember { mutableStateOf<List<InstalledApp>?>(null) }
    var appLoadFailed by remember { mutableStateOf(false) }
    val filteredApps = remember(availableApps, query) {
        val apps = availableApps.orEmpty()
        val normalizedQuery = query.trim()
        if (normalizedQuery.isEmpty()) apps else apps.filter {
            it.label.contains(normalizedQuery, ignoreCase = true) ||
                it.packageName.contains(normalizedQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(dialogVisible) {
        if (dialogVisible && availableApps == null) {
            try {
                availableApps = withContext(Dispatchers.Default) { loadInstalledApps(context) }
                appLoadFailed = false
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the editor usable if package visibility or package-manager calls fail.
                appLoadFailed = true
                availableApps = emptyList()
            }
        }
    }

    OutlinedTextField(
        value = currentPackage,
        onValueChange = onSelect,
        label = { Text(stringResource(R.string.field_package_name)) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        trailingIcon = {
            IconButton(
                onClick = {
                    clickSound(view)
                    query = ""
                    availableApps = null
                    appLoadFailed = false
                    dialogVisible = true
                }
            ) {
                Icon(Icons.Default.Apps, contentDescription = stringResource(R.string.cd_select_app), tint = AppBlue)
            }
        }
    )

    if (dialogVisible) {
        AlertDialog(
            onDismissRequest = { dialogVisible = false },
            title = { Text(stringResource(R.string.title_select_app)) },
            text = {
                Column(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.search_apps)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }
                    )
                    Spacer(Modifier.height(8.dp))
                    if (availableApps == null) {
                        Text(stringResource(R.string.loading_apps), color = AppMuted, modifier = Modifier.padding(16.dp))
                    } else if (appLoadFailed) {
                        Text(stringResource(R.string.app_picker_load_failed), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp))
                    } else if (filteredApps.isEmpty()) {
                        Text(stringResource(R.string.no_matching_apps), color = AppMuted, modifier = Modifier.padding(16.dp))
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        ) {
                            items(filteredApps, key = { it.packageName }) { app ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            clickSound(view)
                                            if (onPicked != null) onPicked(app.packageName) else onSelect(app.packageName)
                                            dialogVisible = false
                                        }
                                        .padding(vertical = 10.dp, horizontal = 4.dp)
                                ) {
                                    Text(
                                        app.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AppText
                                    )
                                    Text(
                                        app.packageName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AppText
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { dialogVisible = false }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}

@Composable
private fun CustomActionEditor(
    action: ActionType,
    custom: CustomActionSettings,
    onChange: (CustomActionSettings) -> Unit
) {
    when (action) {
        ActionType.COMMON_FUNCTION -> {
            ParameterCard(stringResource(R.string.title_common_actions)) {
                Text(stringResource(R.string.selected_with_title, stringResource(custom.commonAction.titleRes)), color = AppMuted)
            }
        }
        ActionType.XIAOBU_SHORTCUT -> {
            ParameterCard(stringResource(R.string.title_xiaobu_shortcut)) {
                OutlinedTextField(
                    value = custom.xiaobuShortcutId,
                    onValueChange = { onChange(custom.copy(xiaobuShortcutId = it)) },
                    label = { Text(stringResource(R.string.field_shortcut_id)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingSwitchRow(
                    title = stringResource(R.string.show_execution_toast),
                    description = null,
                    checked = custom.shellToastEnabled
                ) { onChange(custom.copy(shellToastEnabled = it)) }
            }
        }
        ActionType.CUSTOM_ACTIVITY -> {
            ParameterCard(stringResource(R.string.title_activity_parameters)) {
                ActivityPackagePicker(
                    currentPackage = custom.activityPackage,
                    onPicked = { onChange(custom.copy(activityPackage = it, activityClass = "", activityAction = "")) },
                    onSelect = { onChange(custom.copy(activityPackage = it)) }
                )
                OutlinedTextField(custom.activityClass, { onChange(custom.copy(activityClass = it)) }, label = { Text(stringResource(R.string.field_activity_class)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(custom.activityAction, { onChange(custom.copy(activityAction = it)) }, label = { Text(stringResource(R.string.field_intent_action)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SettingSwitchRow(
                    title = stringResource(R.string.launch_in_small_window),
                    description = null,
                    checked = custom.launchInSmallWindow
                ) { onChange(custom.copy(launchInSmallWindow = it)) }
                ActivityPresetPicker { preset ->
                    onChange(
                        custom.copy(
                            activityPackage = preset.packageName,
                            activityClass = preset.className,
                            activityAction = preset.action,
                            launchInSmallWindow = preset.launchInSmallWindow
                        )
                    )
                }
            }
        }
        ActionType.CUSTOM_URL -> {
            ParameterCard(stringResource(R.string.title_url_scheme_parameters)) {
                OutlinedTextField(
                    value = custom.urlScheme,
                    onValueChange = { onChange(custom.copy(urlScheme = it)) },
                    label = { Text(stringResource(R.string.field_url_scheme)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        ActionType.SHELL_COMMAND -> {
            ParameterCard(stringResource(R.string.title_shell_parameters)) {
                OutlinedTextField(
                    value = custom.shellCommand,
                    onValueChange = { onChange(custom.copy(shellCommand = it)) },
                    label = { Text(stringResource(R.string.field_shell_command)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingSwitchRow(
                    title = stringResource(R.string.show_execution_toast),
                    description = null,
                    checked = custom.shellToastEnabled
                ) { onChange(custom.copy(shellToastEnabled = it)) }
                HorizontalDivider()
                ShellTestPanel(custom.shellCommand)
            }
        }
        else -> Unit
    }
}

@Composable
private fun ParameterCard(title: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = com.zeroui.kit.theme.ZeroTheme.colors.card)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

private data class DiagnosticStep(val id: String, val label: String, val instruction: String, val expectedKey: Int)

private val diagnosticSteps = listOf(
    DiagnosticStep("volume_up", "音量加", "轻按一次音量加，再松开。", 24),
    DiagnosticStep("volume_down", "音量减", "轻按一次音量减，再松开。", 25),
    DiagnosticStep("power", "电源键", "轻按一次电源键。若屏幕熄灭，请先唤醒并返回本页面，再结束检测。不要长按。", 26),
    DiagnosticStep("left_shortcut", "左侧快捷键", "轻按一次左侧快捷键，再松开。", -1),
    DiagnosticStep("camera_press", "右侧拍照键 · 按压", "轻按一次电源键下方的拍照键，再松开。如果打开相机，请返回本页面。", -1),
    DiagnosticStep("camera_swipe_up", "右侧拍照键 · 向上滑", "手持竖屏，在右侧拍照键上向上滑动一次；不要按压其他键。", -1),
    DiagnosticStep("camera_swipe_down", "右侧拍照键 · 向下滑", "手持竖屏，在右侧拍照键上向下滑动一次；不要按压其他键。", -1)
)

@Composable
private fun GuidedDiagnosticDialog(settings: AppSettings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var startAt by rememberSaveable { mutableStateOf(0L) }
    val guidePrefs = remember(context) { context.getSharedPreferences("keylab_guide", Context.MODE_PRIVATE) }
    var resultsJson by rememberSaveable { mutableStateOf(guidePrefs.getString("results", "{}") ?: "{}") }
    var loading by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf("") }
    val step = diagnosticSteps[selected.coerceIn(0, diagnosticSteps.lastIndex)]
    val results = remember(resultsJson) { runCatching { JSONObject(resultsJson) }.getOrDefault(JSONObject()) }
    val remaining = diagnosticSteps.filter { results.optJSONObject(it.id)?.optBoolean("found") != true }
    fun fingerprint(id: String): String = results.optJSONObject(id)?.optString("fingerprint").orEmpty()
    val cameraComparison = GuidedLogParser.compareCameraFingerprints(
        fingerprint("camera_press"), fingerprint("camera_swipe_up"), fingerprint("camera_swipe_down")
    )
    val comparisonMessage = context.getString(when (cameraComparison) {
        GuidedLogParser.Comparison.NOT_ENOUGH -> R.string.diag_camera_comparison_missing
        GuidedLogParser.Comparison.INDISTINGUISHABLE -> R.string.diag_camera_comparison_ambiguous
        GuidedLogParser.Comparison.DIFFERENT_CANDIDATES -> R.string.diag_camera_comparison_different
    })
    val report = buildString {
        appendLine("Key Lab 逐键诊断报告")
        appendLine("设备=${Build.MODEL}, Android=${Build.VERSION.RELEASE}, SDK=${Build.VERSION.SDK_INT}")
        appendLine("模块服务已连接=${XposedServiceManager.isModuleActive}, 诊断开关=${settings.diagnosticEnabled}, 按键接管总开关=${settings.enabled}")
        appendLine("重要：下列名称按用户选择的测试步骤标注，事件只是该时间段内的候选，不证明设备映射；同一事件按来源去重。")
        appendLine()
        diagnosticSteps.forEach { item ->
            val result = results.optJSONObject(item.id)
            appendLine("【${item.label}】${if (result == null) "尚未测试" else if (result.optBoolean("found")) "捕获到候选" else "未捕获到目标候选"}")
            if (result != null) appendLine(result.optString("detail"))
            appendLine()
        }
        appendLine(comparisonMessage)
        appendLine("待测试或未捕获：${if (remaining.isEmpty()) "无" else remaining.joinToString("、") { it.label }}")
        appendLine("无法捕获的原因可能是按键不经过 KeyEvent、事件被过滤、权限或作用域问题；请勿根据候选单独判定映射。")
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) scope.launch {
            message = runCatching {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri) ?: error("无法打开所选文件")
                    output.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                }
            }.fold({ "报告已导出，发送前请检查内容。" }, { "导出失败：${it.message ?: it.javaClass.simpleName}" })
        }
    }
    AlertDialog(
        onDismissRequest = { if (!loading && startAt == 0L) onDismiss() },
        title = { Text("逐个按键检测") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 480.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("请选择项目，点开始后只操作该按键，再返回本页点结束。读取日志时需允许 Root。", style = MaterialTheme.typography.bodySmall)
                if (!settings.diagnosticEnabled) Text("请先打开‘记录按键事件’。", color = MaterialTheme.colorScheme.error)
                if (settings.enabled) Text("请先关闭首页的自定义按键总开关，避免接管事件影响检测。", color = MaterialTheme.colorScheme.error)
                Text("当前：${step.label}", fontWeight = FontWeight.Bold)
                Text(step.instruction, style = MaterialTheme.typography.bodyMedium)
                Text("进度：${diagnosticSteps.size - remaining.size}/${diagnosticSteps.size} 项捕获到候选", style = MaterialTheme.typography.bodySmall)
                Text(comparisonMessage, style = MaterialTheme.typography.bodySmall)
                diagnosticSteps.forEachIndexed { index, item ->
                    val r = results.optJSONObject(item.id)
                    val state = when { r == null -> "待测试"; r.optBoolean("found") -> "已捕获候选"; else -> "未捕获，请重试" }
                    TextButton(enabled = !loading && startAt == 0L, onClick = { selected = index; message = "" }) {
                        Text("${if (index == selected) "● " else "○ "}${item.label}：$state")
                    }
                }
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
                results.optJSONObject(step.id)?.let { result ->
                    Text(result.optString("detail"), style = MaterialTheme.typography.bodySmall)
                }
                if (startAt == 0L) {
                    Button(enabled = !loading && settings.diagnosticEnabled && !settings.enabled, onClick = {
                        startAt = android.os.SystemClock.uptimeMillis()
                        message = "正在检测 ${step.label}：请操作后返回此处，点击结束。"
                    }, modifier = Modifier.fillMaxWidth()) { Text("开始：${step.label}") }
                } else {
                    Button(enabled = !loading, onClick = {
                        val start = startAt
                        val end = android.os.SystemClock.uptimeMillis()
                        val stepIndex = selected
                        val activeStep = diagnosticSteps[stepIndex]
                        loading = true
                        message = "正在读取日志，请允许 Root 授权…"
                        scope.launch {
                            delay(350)
                            val read = withContext(Dispatchers.IO) { DiagnosticLogReader.read() }
                            val events = GuidedLogParser.events(read.output, start, end)
                            val matches = events.filter { GuidedLogParser.isCandidate(it, activeStep.expectedKey) }
                            val found = read.status == "ok" && matches.isNotEmpty()
                            val detail = buildString {
                                appendLine("用户标注：${activeStep.label}")
                                appendLine("读取状态：${read.status}；测试时间 uptime=$start..$end")
                                if (read.status != "ok") appendLine(read.output.take(1200))
                                if (matches.isEmpty()) appendLine("未捕获到符合条件的事件。请检查作用域、Root 和诊断开关；某些滑动可能不是 KeyEvent。")
                                else matches.take(80).forEach { e ->
                                    val action = when (e.action) { 0 -> "按下"; 1 -> "抬起"; else -> e.action.toString() }
                                    appendLine("候选 keyCode=${e.keyCode} scanCode=${e.scanCode} action=$action eventTime=${e.time} source=${e.sources}")
                                }
                                if (matches.size > 80) appendLine("候选过多，仅显示前 80 条。")
                                if (events.size > matches.size) appendLine("另过滤 ${events.size - matches.size} 条返回应用时的其他按键事件。")
                                append("说明：按键名称来自所选测试项，候选需要进一步验证。")
                            }
                            val updated = runCatching { JSONObject(resultsJson) }.getOrDefault(JSONObject())
                            updated.put(activeStep.id, JSONObject().put("found", found).put("detail", detail)
                                .put("fingerprint", if (found) GuidedLogParser.fingerprint(matches) else ""))
                            resultsJson = updated.toString()
                            guidePrefs.edit().putString("results", resultsJson).apply()
                            startAt = 0L
                            loading = false
                            if (found) {
                                message = "${activeStep.label} 已捕获候选，请继续下一项。"
                                val next = (diagnosticSteps.indices).firstOrNull { i -> updated.optJSONObject(diagnosticSteps[i].id)?.optBoolean("found") != true }
                                if (next != null) selected = next
                            } else {
                                message = "${activeStep.label} 未捕获到目标候选，可重新检测，或选择其他项目。"
                            }
                        }
                    }, modifier = Modifier.fillMaxWidth()) { Text(if (loading) "读取中…" else "结束并检查") }
                    TextButton(enabled = !loading, onClick = { startAt = 0L; message = "已取消本次检测。" }) { Text("取消本次检测") }
                }
                OutlinedButton(enabled = !loading && startAt == 0L, onClick = { exporter.launch("KeyLab-逐键诊断.txt") }, modifier = Modifier.fillMaxWidth()) { Text("导出逐键报告（包含未完成项）") }
                TextButton(enabled = !loading && startAt == 0L, onClick = {
                    resultsJson = "{}"
                    guidePrefs.edit().remove("results").apply()
                    selected = 0
                    message = "已清除应用内检测结果，系统日志没有被清除。"
                }) { Text("清除本次检测结果") }
                Text("标注依据你的操作顺序，不是自动识别的物理按键；滑动不一定会生成 KeyEvent。", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(enabled = !loading && startAt == 0L, onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun DiagnosticLogDialog(settings: AppSettings, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null && report.isNotEmpty()) {
            scope.launch {
                status = runCatching {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("Cannot open the selected file")
                        output.use { it.write(report.toByteArray(Charsets.UTF_8)) }
                    }
                }.fold({ context.getString(R.string.diag_export_ok) },
                    { context.getString(R.string.diag_export_failed, it.message ?: it.javaClass.simpleName) })
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(stringResource(R.string.diag_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.diag_root_explanation), style = MaterialTheme.typography.bodySmall)
                Text(
                    if (report.isEmpty()) stringResource(R.string.diag_no_report) else report,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp, max = 350.dp).verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall
                )
                if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(enabled = !loading, onClick = {
                        loading = true
                        status = context.getString(R.string.diag_loading)
                        android.util.Log.i("KeyLabDiag", "diagnostic viewer requested")
                        scope.launch {
                            val serviceBound = XposedServiceManager.isModuleActive
                            val result = withContext(Dispatchers.IO) { DiagnosticLogReader.read() }
                            report = buildString {
                                appendLine("Key Lab diagnostic report")
                                appendLine("model=${Build.MODEL}, android=${Build.VERSION.RELEASE}, sdk=${Build.VERSION.SDK_INT}")
                                appendLine("module_service_bound=$serviceBound")
                                appendLine("diagnostic_enabled=${settings.diagnosticEnabled}")
                                appendLine("custom_key_master_enabled=${settings.enabled}")
                                appendLine("result=${result.status}")
                                appendLine()
                                append(result.output.ifBlank { context.getString(R.string.diag_empty_log) })
                            }
                            status = context.getString(R.string.diag_read_finished)
                            loading = false
                        }
                    }) { Text(stringResource(R.string.diag_refresh)) }
                    OutlinedButton(enabled = !loading && report.isNotEmpty(), onClick = {
                        exporter.launch("KeyLabDiag.txt")
                    }) { Text(stringResource(R.string.diag_export)) }
                }
            }
        },
        confirmButton = { TextButton(enabled = !loading, onClick = onDismiss) { Text(stringResource(R.string.diag_close)) } }
    )
}

@Composable
private fun SettingSwitchRow(
    title: String,
    description: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val view = LocalView.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (!description.isNullOrBlank()) {
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppMuted)
            }
        }
        Switch(checked, { clickSound(view); onCheckedChange(it) })
    }
}

@Composable
private fun IconBadge(icon: ImageVector, size: androidx.compose.ui.unit.Dp = 40.dp, iconSize: androidx.compose.ui.unit.Dp = 21.dp) {
    Box(Modifier.size(size).background(AppBlueSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = AppBlueDark, modifier = Modifier.size(iconSize))
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 2.dp))
}

@Composable
private fun InfoCard(text: String) {
    Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF3FF))) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, contentDescription = null, tint = AppBlue)
            Spacer(Modifier.width(8.dp))
            Text(text, style = MaterialTheme.typography.bodySmall, color = AppBlueDark)
        }
    }
}

@Composable
private fun TimeValueEditor(
    value: Long,
    minValue: Long,
    maxValue: Long,
    suffix: String = "ms",
    onChange: (Long) -> Unit
) {
    var text by remember(value) { mutableStateOf(value.coerceIn(minValue, maxValue).toString()) }
    val focusManager = LocalFocusManager.current

    fun commit() {
        val committed = (text.toLongOrNull() ?: value).coerceIn(minValue, maxValue)
        text = committed.toString()
        if (committed != value) onChange(committed)
    }

    BasicTextField(
        value = text,
        onValueChange = { input ->
            text = input.filter(Char::isDigit).take(6)
        },
        singleLine = true,
        textStyle = MaterialTheme.typography.labelMedium.copy(color = AppText),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            commit()
            focusManager.clearFocus()
        }),
        modifier = Modifier
            .width(54.dp)
            .height(32.dp)
            .onFocusChanged { state -> if (!state.isFocused) commit() },
        decorationBox = { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF3F7FC), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFFD6E1EC), RoundedCornerShape(8.dp))
                    .padding(horizontal = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) { innerTextField() }
                Text(suffix, style = MaterialTheme.typography.labelSmall, color = AppMuted)
            }
        }
    )
}

@Composable
private fun NumberField(value: String, label: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth()
    )
}

private fun clickSound(view: View) {
    view.playSoundEffect(SoundEffectConstants.CLICK)
}

private fun selectedAction(kind: GestureKind, settings: AppSettings): ActionType = when (kind) {
    GestureKind.SINGLE -> settings.singleAction
    GestureKind.DOUBLE -> settings.doubleAction
    GestureKind.LONG -> settings.longAction
}

private fun selectedCustom(kind: GestureKind, settings: AppSettings): CustomActionSettings = when (kind) {
    GestureKind.SINGLE -> settings.singleCustom
    GestureKind.DOUBLE -> settings.doubleCustom
    GestureKind.LONG -> settings.longCustom
}

private fun selectedWakeScreen(kind: GestureKind, settings: AppSettings): Boolean = when (kind) {
    GestureKind.SINGLE -> settings.singleWakeScreen
    GestureKind.DOUBLE -> settings.doubleWakeScreen
    GestureKind.LONG -> settings.longWakeScreen
}

private fun selectedAllowScreenOff(kind: GestureKind, settings: AppSettings): Boolean = when (kind) {
    GestureKind.SINGLE -> settings.singleAllowScreenOff
    GestureKind.DOUBLE -> settings.doubleAllowScreenOff
    GestureKind.LONG -> settings.longAllowScreenOff
}

private fun updateAllowScreenOff(kind: GestureKind, settings: AppSettings, enabled: Boolean): AppSettings = when (kind) {
    GestureKind.SINGLE -> settings.copy(singleAllowScreenOff = enabled)
    GestureKind.DOUBLE -> settings.copy(doubleAllowScreenOff = enabled)
    GestureKind.LONG -> settings.copy(longAllowScreenOff = enabled)
}

private fun selectedVibration(kind: GestureKind, settings: AppSettings): Boolean = when (kind) {
    GestureKind.SINGLE -> settings.singleVibrationEnabled
    GestureKind.DOUBLE -> settings.doubleVibrationEnabled
    GestureKind.LONG -> settings.longVibrationEnabled
}

private fun updateAction(kind: GestureKind, settings: AppSettings, action: ActionType): AppSettings = when (kind) {
    GestureKind.SINGLE -> settings.copy(singleAction = action)
    GestureKind.DOUBLE -> settings.copy(doubleAction = action)
    GestureKind.LONG -> settings.copy(longAction = action)
}

private fun updateWakeScreen(kind: GestureKind, settings: AppSettings, enabled: Boolean): AppSettings = when (kind) {
    GestureKind.SINGLE -> settings.copy(singleWakeScreen = enabled)
    GestureKind.DOUBLE -> settings.copy(doubleWakeScreen = enabled)
    GestureKind.LONG -> settings.copy(longWakeScreen = enabled)
}

private fun updateVibration(kind: GestureKind, settings: AppSettings, enabled: Boolean): AppSettings = when (kind) {
    GestureKind.SINGLE -> settings.copy(singleVibrationEnabled = enabled)
    GestureKind.DOUBLE -> settings.copy(doubleVibrationEnabled = enabled)
    GestureKind.LONG -> settings.copy(longVibrationEnabled = enabled)
}

private fun updateCustom(kind: GestureKind, settings: AppSettings, custom: CustomActionSettings): AppSettings = when (kind) {
    GestureKind.SINGLE -> settings.copy(singleCustom = custom)
    GestureKind.DOUBLE -> settings.copy(doubleCustom = custom)
    GestureKind.LONG -> settings.copy(longCustom = custom)
}

private fun gestureIcon(kind: GestureKind): ImageVector = when (kind) {
    GestureKind.SINGLE -> Icons.Default.Vibration
    GestureKind.DOUBLE -> Icons.Default.Vibration
    GestureKind.LONG -> Icons.Default.AccessTime
}

private fun actionIcon(action: ActionType): ImageVector = when (action) {
    ActionType.NONE -> Icons.Default.RemoveCircleOutline
    ActionType.SHOW_RINGER -> Icons.Default.VolumeUp
    ActionType.CYCLE_RINGER -> Icons.Default.VolumeUp
    ActionType.MEDIA_PREVIOUS -> Icons.Default.ArrowBack
    ActionType.MEDIA_NEXT -> Icons.Default.ArrowForward
    ActionType.MEDIA_PLAY_PAUSE -> Icons.Default.VolumeUp
    ActionType.TOGGLE_DND -> Icons.Default.NotificationsOff
    ActionType.CAMERA -> Icons.Default.CameraAlt
    ActionType.FLASHLIGHT -> Icons.Default.FlashOn
    ActionType.RECORDING -> Icons.Default.Mic
    ActionType.SCREENSHOT -> Icons.Default.CropFree
    ActionType.LOCK_SCREEN -> Icons.Default.Lock
    ActionType.QUICK_SETTINGS -> Icons.Default.Tune
    ActionType.TOGGLE_CURRENT_TASK_WINDOW, ActionType.RESTORE_VISIBLE_SMALL_WINDOW, ActionType.SWAP_CURRENT_WITH_SMALL, ActionType.HIDE_SMALL_WINDOW_BACKGROUND, ActionType.NATIVE_MINIMIZE_SMALL_WINDOW -> Icons.Default.CropFree
    ActionType.COMMON_FUNCTION -> Icons.Default.Tune
    ActionType.XIAOBU_SHORTCUT -> Icons.Default.Tune
    ActionType.CUSTOM_ACTIVITY -> Icons.Default.Code
    ActionType.CUSTOM_URL -> Icons.Default.OpenInNew
    ActionType.SHELL_COMMAND -> Icons.Default.Code
}

/** Shared state across ZeroUI's retained home page and pushed configuration pages. */
internal object ZeroKeySettings {
    var value by mutableStateOf<AppSettings?>(null)
    private var listeningForBind = false
    private var applicationContext: Context? = null
    private var lastWarningAt = 0L
    var syncWarning by mutableStateOf<Int?>(null)
        private set
    fun load(context: Context): AppSettings = value ?: SettingsStore.load(context).also { initial ->
        applicationContext = context.applicationContext
        value = initial
        if (!listeningForBind) {
            listeningForBind = true
            val application = context.applicationContext
            // A service can bind after the first screen was displayed and migrate
            // settings from remote storage. Re-read the latest local snapshot on
            // the UI thread instead of leaving an obsolete default in the screen.
            XposedServiceManager.registerBindListener {
                Handler(Looper.getMainLooper()).post { value = SettingsStore.load(application) }
            }
        }
    }
    fun save(next: AppSettings) {
        val result = SettingsStore.saveChecked(next)
        if (result.localSaved) value = next
        val warning = when {
            !result.localSaved -> R.string.sync_local_failed
            !result.remoteSynced -> R.string.sync_remote_failed
            else -> null
        }
        val now = android.os.SystemClock.uptimeMillis()
        if (warning != null && (warning != syncWarning || now - lastWarningAt >= 5000L)) {
            applicationContext?.let { android.widget.Toast.makeText(it, it.getString(warning), android.widget.Toast.LENGTH_LONG).show() }
            lastWarningAt = now
        }
        syncWarning = warning
    }
    fun applyImported(next: AppSettings): SettingsStore.SaveResult {
        val result = SettingsStore.saveChecked(next)
        if (result.localSaved) value = next
        return result
    }
}

/** Application-specific home implemented with ZeroUI's page and preference components. */
@Composable
fun ZeroKeyHome(bottomInset: Dp, openDetail: (String) -> Unit) {
    val context = LocalContext.current
    val settings = ZeroKeySettings.load(context)
    val modes = OperationMode.entries
    val modeNames = modes.map { stringResource(it.titleRes) }
    val card = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
    com.zeroui.kit.components.ZeroPageFrame(
        title = stringResource(R.string.zero_key_title), bottomInset = bottomInset
    ) { padding ->
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.zero_key_status_section)) }
            item {
                com.zeroui.kit.components.ListCard(card) {
                    com.zeroui.kit.components.SwitchPreference(
                        title = stringResource(R.string.zero_key_enable),
                        summary = stringResource(R.string.zero_key_enable_summary),
                        checked = settings.enabled,
                        onCheckedChange = { ZeroKeySettings.save(settings.copy(enabled = it)) },
                        startAction = { com.zeroui.kit.components.PreferenceIcon(com.zeroui.kit.components.SettingIcons.tune) }
                    )
                }
            }
            item { Box(card) { SystemRuntimeStatusCard() } }
            ZeroKeySettings.syncWarning?.let { warning ->
                item { com.zeroui.kit.components.ListCard(card) { com.zeroui.kit.components.ListRow(title = stringResource(warning)) } }
            }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.physical_section)) }
            item { com.zeroui.kit.components.ListCard(card) {
                listOf(
                    "PHYSICAL_LEFT" to R.string.physical_left,
                    "PHYSICAL_RIGHT" to R.string.physical_right,
                    "PHYSICAL_VOLUME_UP" to R.string.physical_volume_up,
                    "PHYSICAL_VOLUME_DOWN" to R.string.physical_volume_down
                ).forEach { (route, label) ->
                    val summary = if (route == "PHYSICAL_VOLUME_UP" || route == "PHYSICAL_VOLUME_DOWN")
                        R.string.volume_observer_short else R.string.physical_draft_short
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(label), summary = stringResource(summary), onClick = { openDetail(route) })
                }
                com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.physical_chords_title), summary = stringResource(R.string.physical_chord_info), onClick = { openDetail("PHYSICAL_CHORDS") })
            } }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.physical_legacy_section)) }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_operation_mode)) }
            item {
                com.zeroui.kit.components.ListCard(card) {
                    com.zeroui.kit.components.DropdownPreference(
                        title = stringResource(R.string.section_operation_mode), items = modeNames,
                        selectedIndex = modes.indexOf(settings.operationMode).coerceAtLeast(0),
                        onSelectedIndexChange = { index -> modes.getOrNull(index)?.let { ZeroKeySettings.save(settings.copy(operationMode = it)) } }
                    )
                }
            }
            if (settings.operationMode == OperationMode.SIMPLE) {
                item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.zero_key_gestures)) }
                item {
                    com.zeroui.kit.components.ListCard(card) {
                        for (kind in GestureKind.entries) {
                            val action = selectedAction(kind, settings)
                            val custom = selectedCustom(kind, settings)
                            val title = if (action == ActionType.NONE) stringResource(R.string.not_configured)
                                else if (action == ActionType.COMMON_FUNCTION) stringResource(custom.commonAction.titleRes)
                                else stringResource(action.titleRes)
                            com.zeroui.kit.components.ArrowPreference(
                                title = stringResource(kind.titleRes), summary = title,
                                onClick = { openDetail(kind.name) }
                            )
                        }
                    }
                }
            }
            if (settings.operationMode == OperationMode.MORSE) {
                item { com.zeroui.kit.components.ListCard(card) {
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.morse_code_settings), onClick = { openDetail("MORSE") })
                } }
            }
            item { com.zeroui.kit.components.SectionTitle(stringResource(R.string.section_other_settings)) }
            item {
                com.zeroui.kit.components.ListCard(card) {
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.setting_vibration_feedback), summary = stringResource(R.string.setting_vibration_feedback_desc), onClick = { openDetail("FEEDBACK") })
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.setting_advanced), summary = stringResource(R.string.setting_advanced_desc), onClick = { openDetail("ADVANCED") })
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.backup_title), summary = stringResource(R.string.backup_summary), onClick = { openDetail("BACKUP") })
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.tab_other), summary = stringResource(R.string.zero_key_diagnostics_summary), onClick = { openDetail("OTHER") })
                    com.zeroui.kit.components.ArrowPreference(title = stringResource(R.string.tab_about), onClick = { openDetail("ABOUT") })
                }
            }
        }
    }
}

/** Existing functional editors hosted as destinations in the ZeroUI navigation stack. */
@Composable
fun ZeroKeyDetail(screen: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = ZeroKeySettings.load(context)
    val persist: (AppSettings) -> Unit = ZeroKeySettings::save
    androidx.activity.compose.BackHandler(onBack = onBack)
    val zero = com.zeroui.kit.theme.ZeroTheme.colors
    val base = if (com.zeroui.kit.theme.LocalIsDark.current) androidx.compose.material3.darkColorScheme() else lightColorScheme()
    val colors = base.copy(primary = zero.accent, onPrimary = zero.onAccent, primaryContainer = zero.accentContainer, onPrimaryContainer = zero.onAccentContainer,
        background = zero.page, onBackground = zero.content, surface = zero.card, onSurface = zero.content,
        surfaceVariant = zero.card, onSurfaceVariant = zero.contentMuted, outline = zero.outline)
    MaterialTheme(colorScheme = colors) {
    if (screen == "PHYSICAL_CHORDS") {
        PhysicalChordScreen(settings, persist, onBack)
    } else if (screen.startsWith("PHYSICAL_")) {
        val key = runCatching { com.slimenull.customsidebuttonfunctions.model.PhysicalKey.valueOf(screen.removePrefix("PHYSICAL_")) }.getOrNull()
        if (key == null) LaunchedEffect(screen) { onBack() } else PhysicalKeyScreen(key, settings, persist, onBack)
    } else if (screen in listOf("SINGLE", "DOUBLE", "LONG")) {
        GestureScreen(GestureKind.valueOf(screen), settings, persist, onBack)
    } else if (screen == "FEEDBACK") {
        FeedbackScreen(settings, persist, onBack)
    } else if (screen == "BACKUP") {
        BackupScreen(settings, onBack)
    } else when (screen) {
        "MORSE" -> MorseScreen(settings, persist, onBack)
        "ADVANCED" -> AdvancedScreen(settings, persist, onBack)
        "OTHER" -> OtherScreen(settings, persist, onBack)
        "ABOUT" -> Box(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding().navigationBarsPadding()) {
            Column { BackTitle(stringResource(R.string.tab_about), onBack); AboutScreen(PaddingValues()) }
        }
        else -> LaunchedEffect(screen) { onBack() }
    }
    }
}
