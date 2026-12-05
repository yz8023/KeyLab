package com.slimenull.customsidebuttonfunctions.model

const val DEFAULT_UNKNOWN_MORSE_TOAST = "未知操作序列"

data class AppSettings(
    val enabled: Boolean = false,
    val diagnosticEnabled: Boolean = false,
    // Explicit opt-in: old four-key drafts must never become active after update.
    val standardVolumeShortcutsEnabled: Boolean = false,
    val cameraSlideActionsEnabled: Boolean = false,
    val multiKeyActionsEnabled: Boolean = false,
    val physicalKeys: PhysicalKeyProfiles = PhysicalKeyProfiles(),
    val keyCode: Int = 735,
    val inputDevicePath: String = "/dev/input/event0",
    val longPressMs: Long = 300L,
    val doubleClickWindowMs: Long = 300L,
    val singleAction: ActionType = ActionType.NONE,
    val singleWakeScreen: Boolean = false,
    val singleAllowScreenOff: Boolean = true,
    val singleVibrationEnabled: Boolean = false,
    val doubleAction: ActionType = ActionType.NONE,
    val doubleWakeScreen: Boolean = false,
    val doubleAllowScreenOff: Boolean = true,
    val doubleVibrationEnabled: Boolean = false,
    val longAction: ActionType = ActionType.NONE,
    val longWakeScreen: Boolean = false,
    val longAllowScreenOff: Boolean = true,
    val longVibrationEnabled: Boolean = false,
    val operationMode: OperationMode = OperationMode.SIMPLE,
    val morseLongPressMs: Long = 300L,
    val morseCommandWindowMs: Long = 300L,
    val morsePressVibrationEnabled: Boolean = false,
    val morseLongVibrationEnabled: Boolean = true,
    val morseImmediateExecutionEnabled: Boolean = true,
    val morseBindings: List<MorseBinding> = emptyList(),
    val singleCustom: CustomActionSettings = CustomActionSettings(),
    val doubleCustom: CustomActionSettings = CustomActionSettings(),
    val longCustom: CustomActionSettings = CustomActionSettings(),
    val vibrationEnabled: Boolean = true,
    val toastEnabled: Boolean = false,
    val toastText: String = "侧键操作已执行",
    val unknownMorseFeedbackEnabled: Boolean = false,
    val unknownMorseToastText: String = DEFAULT_UNKNOWN_MORSE_TOAST,
    val preferSuForShellCommands: Boolean = false,
    val wakeScreenWhenOff: Boolean = false,
    val cursorControlMode: CursorControlMode = CursorControlMode.DISABLED,
    val cursorLongPressAction: CursorLongPressAction = CursorLongPressAction.NONE,
    val cursorLongPressMs: Long = DEFAULT_CURSOR_LONG_PRESS_MS,
    val cursorRepeatIntervalMs: Long = DEFAULT_CURSOR_REPEAT_INTERVAL_MS,
    val combinationEnabled: Boolean = false,
    val combinationVibrationEnabled: Boolean = true,
    val sideVolumeUpAction: SideKeyCombinationAction = SideKeyCombinationAction.NONE,
    val sideVolumeDownAction: SideKeyCombinationAction = SideKeyCombinationAction.NONE,
    val sidePowerAction: SideKeyCombinationAction = SideKeyCombinationAction.NONE
) {
    val hasConfiguredCombination: Boolean
        get() = combinationEnabled && listOf(sideVolumeUpAction, sideVolumeDownAction)
            .any { it != SideKeyCombinationAction.NONE }
}
