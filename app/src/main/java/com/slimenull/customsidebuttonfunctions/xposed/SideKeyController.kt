package com.slimenull.customsidebuttonfunctions.xposed

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.gesture.LegacySideSettingsPolicy
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.slimenull.customsidebuttonfunctions.model.SideKeyCombinationAction

/** Published only inside system_server so the cursor hook can yield Morse volume keys. */
internal object MorseSequenceRuntimeState {
    @Volatile
    var active: Boolean = false
}

private data class MorseAppendResult(
    val commandExecuted: Boolean = false,
    val vibrationExecuted: Boolean = false
)

/** Thread-safe gesture state machine shared by framework and raw input sources. */
internal class SideKeyController {
    private val handler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var pressed = false
    private var powerHeld = false
    private var longTriggered = false
    private var longPressReached = false
    private var secondClick = false
    private var pendingSingle = false
    private var combinationTriggered = false
    private val combinationKeysDown = mutableSetOf<Int>()
    // One value snapshot spans the entire click/double-click or Morse gesture.
    private var activeSettings = AppSettings()
    private var activeInteractive = true
    private var longRunnable: Runnable? = null
    private var singleRunnable: Runnable? = null
    private val morseSequence = StringBuilder()
    private var morseDownAt = 0L
    private var morseLastUpAt = 0L
    private var morseLongReached = false
    private var morseTriggeredWhilePressed = false
    private var morseThresholdRunnable: Runnable? = null
    private var morseFinishRunnable: Runnable? = null
    private val morseAuxiliaryDownAt = mutableMapOf<Int, Long>()
    private val morseAuxiliaryLongReached = mutableSetOf<Int>()
    private val morseAuxiliaryLongRunnables = mutableMapOf<Int, Runnable>()

    fun onKeyEvent(event: KeyEvent, executor: ActionExecutor) {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> onDown(SettingsReader.load(), executor, executor.isInteractive())
            KeyEvent.ACTION_UP -> onUp(SettingsReader.load(), executor, executor.isInteractive())
        }
    }

    fun cancel() {
        synchronized(lock) {
            pressed = false
            longTriggered = false
            longPressReached = false
            resetClickState()
            longRunnable?.let(handler::removeCallbacks)
            longRunnable = null
            combinationTriggered = false
            combinationKeysDown.clear()
            resetMorseState()
        }
    }

    private fun ensureSettingsCurrent(snapshot: AppSettings = activeSettings): Boolean {
        if (LegacySideSettingsPolicy.isCurrent(snapshot, SettingsReader.loadFreshOrNull())) return true
        // Gesture cancellation leaves DOWN/UP ownership with the upstream event gate.
        cancel()
        return false
    }

    private fun vibrateInstantCue(executor: ActionExecutor) {
        if (ensureSettingsCurrent()) executor.vibrateInstantCue()
    }

    /** Observe power without consuming it; immediately abandon pending side-key actions. */
    fun observePowerEvent(event: KeyEvent) {
        if (event.keyCode != KeyEvent.KEYCODE_POWER) return
        synchronized(lock) {
            when (event.action) {
                KeyEvent.ACTION_DOWN -> { powerHeld = true; cancel() }
                KeyEvent.ACTION_UP -> powerHeld = false
            }
        }
    }

    fun isPowerHeld(): Boolean = synchronized(lock) { powerHeld }

    /** Handles volume events while the side key is held for a configured combination. */
    fun onAuxiliaryKeyEvent(event: KeyEvent, executor: ActionExecutor): Boolean {
        synchronized(lock) {
            if (!ensureSettingsCurrent() || powerHeld) return false
            val action = when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP -> activeSettings.sideVolumeUpAction
                KeyEvent.KEYCODE_VOLUME_DOWN -> activeSettings.sideVolumeDownAction
                else -> SideKeyCombinationAction.NONE
            }
            if (pressed && activeInteractive && executor.isInteractive() && activeSettings.hasConfiguredCombination && action != SideKeyCombinationAction.NONE) {
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> {
                        if (!combinationKeysDown.add(event.keyCode)) return true
                        combinationTriggered = true
                        longRunnable?.let(handler::removeCallbacks)
                        longRunnable = null
                        resetClickState()
                        resetMorseState()
                        if (ensureSettingsCurrent()) {
                            executor.executeCombination(action, activeSettings.combinationVibrationEnabled)
                        }
                        return true
                    }
                    KeyEvent.ACTION_UP -> {
                        if (combinationKeysDown.remove(event.keyCode)) return true
                    }
                }
                return false
            }
            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) {
                if (activeSettings.operationMode == OperationMode.MORSE && handleMorseAuxiliaryKey(event, executor, activeSettings)) {
                    return true
                }
            }
            return false
        }
    }

    /**
     * Adds a volume-key short/long symbol to an already started Morse sequence.
     * A volume key is deliberately ignored while the sequence is empty so a
     * volume press can still perform its normal system volume operation.
     */
    private fun handleMorseAuxiliaryKey(
        event: KeyEvent,
        executor: ActionExecutor,
        settings: AppSettings
    ): Boolean {
        val now = SystemClock.uptimeMillis()
        if (morseSequence.isEmpty()) return false
        if (now - morseLastUpAt >= settings.morseCommandWindowMs && morseAuxiliaryDownAt.isEmpty()) {
            finishMorseSequence(executor, settings)
            return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            if (morseAuxiliaryDownAt.containsKey(event.keyCode)) return true
            morseFinishRunnable?.let(handler::removeCallbacks)
            morseFinishRunnable = null
            morseAuxiliaryDownAt[event.keyCode] = now
            morseAuxiliaryLongReached.remove(event.keyCode)
            val runnable = object : Runnable {
                override fun run() = synchronized(lock) {
                    if (morseAuxiliaryLongRunnables[event.keyCode] !== this) return@synchronized
                    if (!ensureSettingsCurrent(settings)) return@synchronized
                    if (morseAuxiliaryDownAt[event.keyCode] == now &&
                        morseAuxiliaryLongReached.add(event.keyCode)
                    ) {
                        val result = appendMorseSymbol(
                            if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) 'U' else 'D',
                            executor,
                            settings
                        )
                        if (!result.vibrationExecuted && settings.morseLongVibrationEnabled) {
                            vibrateInstantCue(executor)
                        }
                    }
                }
            }
            morseAuxiliaryLongRunnables[event.keyCode] = runnable
            handler.postDelayed(runnable, settings.morseLongPressMs)
            return true
        }
        if (event.action != KeyEvent.ACTION_UP) return true
        val downAt = morseAuxiliaryDownAt.remove(event.keyCode) ?: return true
        morseAuxiliaryLongRunnables.remove(event.keyCode)?.let(handler::removeCallbacks)
        val longReached = morseAuxiliaryLongReached.remove(event.keyCode)
        val isLong = longReached || now - downAt >= settings.morseLongPressMs
        if (isLong && !longReached) {
            val result = appendMorseSymbol(
                if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) 'U' else 'D',
                executor,
                settings
            )
            if (!result.vibrationExecuted && settings.morseLongVibrationEnabled) {
                vibrateInstantCue(executor)
            }
        } else if (!longReached) {
            appendMorseSymbol(
                if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP) 'u' else 'd',
                executor,
                settings
            )
        }
        if (longReached && MorseSequenceRuntimeState.active) {
            morseLastUpAt = now
            scheduleMorseFinish(executor, settings)
        }
        return true
    }

    fun onDown(settings: AppSettings, executor: ActionExecutor, interactive: Boolean) {
        synchronized(lock) {
            if (!ensureSettingsCurrent(settings)) return
            // Preserve the snapshot across a double click or a multi-key Morse sequence.
            if ((pressed || pendingSingle || morseSequence.isNotEmpty() || morseAuxiliaryDownAt.isNotEmpty()) &&
                !LegacySideSettingsPolicy.isCurrent(activeSettings, settings)
            ) {
                cancel()
                return
            }
            if (pressed || powerHeld) return
            if (settings.operationMode == OperationMode.MORSE) {
                resetClickState()
                longRunnable?.let(handler::removeCallbacks)
                longRunnable = null
                onMorseDown(settings, executor, interactive)
                return
            }
            resetMorseState()
            pressed = true
            activeSettings = settings
            activeInteractive = interactive
            longTriggered = false
            longPressReached = false
            combinationTriggered = false
            combinationKeysDown.clear()
            secondClick = pendingSingle
            if (secondClick) {
                pendingSingle = false
                singleRunnable?.let(handler::removeCallbacks)
                singleRunnable = null
            }
            val runnable = object : Runnable {
                override fun run() = synchronized(lock) callback@ {
                    if (longRunnable !== this) return@callback
                    if (!ensureSettingsCurrent(settings)) return@callback
                    if (pressed && !longTriggered) {
                        if (activeSettings.hasConfiguredCombination) {
                            // Keep the side key pending so a later volume/power key can form a
                            // combination. If no combination arrives, execute on side-key up.
                            longPressReached = true
                            if (activeSettings.vibrationEnabled && activeSettings.longAction != ActionType.NONE) {
                                vibrateInstantCue(executor)
                            }
                        } else {
                            longTriggered = true
                            execute(
                                activeSettings.longAction,
                                activeSettings.longCustom,
                                activeSettings,
                                executor,
                                activeInteractive,
                                activeSettings.longWakeScreen,
                                activeSettings.vibrationEnabled || activeSettings.longVibrationEnabled,
                                activeSettings.longAllowScreenOff
                            )
                        }
                    }
                }
            }
            longRunnable = runnable
            handler.postDelayed(runnable, settings.longPressMs)
        }
    }

    fun onUp(settings: AppSettings, executor: ActionExecutor, interactive: Boolean) {
        synchronized(lock) {
            if (!LegacySideSettingsPolicy.isCurrent(activeSettings, settings)) {
                cancel()
                return
            }
            if (!ensureSettingsCurrent() || !pressed) return
            if (combinationTriggered) {
                pressed = false
                combinationTriggered = false
                combinationKeysDown.clear()
                longPressReached = false
                longRunnable?.let(handler::removeCallbacks)
                longRunnable = null
                resetClickState()
                resetMorseState()
                return
            }
            if (activeSettings.operationMode == OperationMode.MORSE) {
                onMorseUp(executor, interactive)
                return
            }
            pressed = false
            longRunnable?.let(handler::removeCallbacks)
            longRunnable = null
            if (!longTriggered) activeInteractive = activeInteractive && interactive
            if (longPressReached) {
                longPressReached = false
                resetClickState()
                execute(
                    activeSettings.longAction,
                    activeSettings.longCustom,
                    activeSettings,
                    executor,
                    activeInteractive,
                    activeSettings.longWakeScreen,
                    activeSettings.vibrationEnabled || activeSettings.longVibrationEnabled,
                    activeSettings.longAllowScreenOff
                )
                return
            }
            if (longTriggered) {
                resetClickState()
                return
            }
            if (secondClick) {
                secondClick = false
                execute(
                    activeSettings.doubleAction,
                    activeSettings.doubleCustom,
                    activeSettings,
                    executor,
                    activeInteractive,
                    activeSettings.doubleWakeScreen,
                    activeSettings.vibrationEnabled || activeSettings.doubleVibrationEnabled,
                    activeSettings.doubleAllowScreenOff
                )
                return
            }
            if (settings.doubleAction == ActionType.NONE) {
                execute(
                    activeSettings.singleAction,
                    activeSettings.singleCustom,
                    activeSettings,
                    executor,
                    activeInteractive,
                    activeSettings.singleWakeScreen,
                    activeSettings.vibrationEnabled || activeSettings.singleVibrationEnabled,
                    activeSettings.singleAllowScreenOff
                )
                return
            }
            pendingSingle = true
            val runnable = object : Runnable {
                override fun run() = synchronized(lock) callback@ {
                    if (singleRunnable !== this) return@callback
                    if (!ensureSettingsCurrent(settings)) return@callback
                    if (pendingSingle) {
                        pendingSingle = false
                        execute(
                            activeSettings.singleAction,
                            activeSettings.singleCustom,
                            activeSettings,
                            executor,
                            activeInteractive,
                            activeSettings.singleWakeScreen,
                            activeSettings.vibrationEnabled || activeSettings.singleVibrationEnabled,
                            activeSettings.singleAllowScreenOff
                        )
                    }
                }
            }
            singleRunnable = runnable
            handler.postDelayed(runnable, settings.doubleClickWindowMs)
        }
    }

    private fun resetClickState() {
        secondClick = false
        pendingSingle = false
        singleRunnable?.let(handler::removeCallbacks)
        singleRunnable = null
    }

    private fun onMorseDown(settings: AppSettings, executor: ActionExecutor, interactive: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (morseSequence.isNotEmpty() && now - morseLastUpAt >= activeSettings.morseCommandWindowMs) {
            finishMorseSequence(executor)
            if (!ensureSettingsCurrent(settings)) return
        }
        morseFinishRunnable?.let(handler::removeCallbacks)
        morseFinishRunnable = null
        if (morseSequence.isEmpty()) {
            activeSettings = settings
            activeInteractive = interactive
        } else {
            activeInteractive = activeInteractive && interactive
        }
        pressed = true
        morseDownAt = now
        morseLongReached = false
        morseTriggeredWhilePressed = false
        if (activeSettings.morsePressVibrationEnabled) vibrateInstantCue(executor)
        if (!pressed) return

        val runnable = object : Runnable {
            override fun run() {
                synchronized(lock) {
                    if (morseThresholdRunnable !== this) return@synchronized
                    if (!ensureSettingsCurrent(settings)) return@synchronized
                    if (pressed && !morseLongReached) {
                        morseLongReached = true
                        val result = appendMorseSymbol(
                            '1',
                            executor,
                            activeSettings,
                            allowImmediate = !(activeSettings.hasConfiguredCombination && morseSequence.isEmpty())
                        )
                        if (result.commandExecuted) {
                            morseTriggeredWhilePressed = true
                            return@synchronized
                        }
                        if (!result.vibrationExecuted && activeSettings.morseLongVibrationEnabled) {
                            vibrateInstantCue(executor)
                        }
                    }
                }
            }
        }
        morseThresholdRunnable = runnable
        handler.postDelayed(runnable, activeSettings.morseLongPressMs)
    }

    private fun onMorseUp(executor: ActionExecutor, interactive: Boolean) {
        if (!pressed) return
        pressed = false
        morseThresholdRunnable?.let(handler::removeCallbacks)
        morseThresholdRunnable = null
        if (morseTriggeredWhilePressed) {
            morseTriggeredWhilePressed = false
            morseSequence.clear()
            MorseSequenceRuntimeState.active = false
            morseFinishRunnable?.let(handler::removeCallbacks)
            morseFinishRunnable = null
            morseLongReached = false
            return
        }
        val now = SystemClock.uptimeMillis()
        val isLong = morseLongReached || now - morseDownAt >= activeSettings.morseLongPressMs
        if (isLong && !morseLongReached) {
            val result = appendMorseSymbol('1', executor, activeSettings)
            if (!result.vibrationExecuted && activeSettings.morseLongVibrationEnabled) {
                vibrateInstantCue(executor)
            }
        } else if (!morseLongReached) {
            appendMorseSymbol('0', executor, activeSettings)
        }
        activeInteractive = activeInteractive && interactive
        if (morseLongReached && MorseSequenceRuntimeState.active) {
            morseLastUpAt = now
            scheduleMorseFinish(executor, activeSettings)
        }
    }

    private fun appendMorseSymbol(
        symbol: Char,
        executor: ActionExecutor,
        settings: AppSettings,
        allowImmediate: Boolean = true
    ): MorseAppendResult {
        if (!ensureSettingsCurrent(settings)) return MorseAppendResult()
        morseSequence.append(symbol)
        MorseSequenceRuntimeState.active = true
        morseLastUpAt = SystemClock.uptimeMillis()
        val sequence = morseSequence.toString()
        val exactMatch = settings.morseBindings.any { it.sequence == sequence }
        val hasLongerMatch = settings.morseBindings.any {
            it.sequence.length > sequence.length && it.sequence.startsWith(sequence)
        }
        // A unique short side-key or volume-key sequence can be executed as soon
        // as its final key is released. A configured side-key combination only
        // blocks the old long-side-key immediate path, which is checked in the
        // long-press threshold runnable above.
        if (allowImmediate && settings.morseImmediateExecutionEnabled && exactMatch && !hasLongerMatch) {
            val binding = settings.morseBindings.firstOrNull { it.sequence == sequence }
                ?: return MorseAppendResult()
            val vibrationExecuted = binding.action != ActionType.NONE &&
                (settings.vibrationEnabled || binding.vibrationEnabled)
            finishMorseSequence(executor, settings)
            return MorseAppendResult(commandExecuted = true, vibrationExecuted = vibrationExecuted)
        }
        scheduleMorseFinish(executor, settings)
        return MorseAppendResult()
    }

    private fun scheduleMorseFinish(executor: ActionExecutor, settings: AppSettings) {
        if (!ensureSettingsCurrent(settings)) return
        morseFinishRunnable?.let(handler::removeCallbacks)
        val runnable = object : Runnable {
            override fun run() {
                synchronized(lock) {
                    if (morseFinishRunnable !== this) return@synchronized
                    if (!ensureSettingsCurrent(settings)) return@synchronized
                    if (!pressed && morseAuxiliaryDownAt.isEmpty()) {
                        finishMorseSequence(executor, settings)
                    }
                }
            }
        }
        morseFinishRunnable = runnable
        handler.postDelayed(runnable, settings.morseCommandWindowMs)
    }

    private fun finishMorseSequence(executor: ActionExecutor, settings: AppSettings = activeSettings) {
        if (!ensureSettingsCurrent(settings)) return
        morseFinishRunnable?.let(handler::removeCallbacks)
        morseFinishRunnable = null
        val sequence = morseSequence.toString()
        morseSequence.clear()
        MorseSequenceRuntimeState.active = false
        if (sequence.isEmpty()) return
        val binding = settings.morseBindings.firstOrNull { it.sequence == sequence }
        if (binding == null) {
            executor.notifyUnknownMorseSequence(settings)
            return
        }
        execute(
            binding.action,
            binding.custom,
            settings,
            executor,
            activeInteractive,
            binding.wakeScreen,
            settings.vibrationEnabled || binding.vibrationEnabled
        )
    }

    private fun resetMorseState() {
        morseThresholdRunnable?.let(handler::removeCallbacks)
        morseThresholdRunnable = null
        morseFinishRunnable?.let(handler::removeCallbacks)
        morseFinishRunnable = null
        morseAuxiliaryLongRunnables.values.forEach(handler::removeCallbacks)
        morseAuxiliaryLongRunnables.clear()
        morseAuxiliaryDownAt.clear()
        morseAuxiliaryLongReached.clear()
        morseSequence.clear()
        MorseSequenceRuntimeState.active = false
        morseLongReached = false
        morseTriggeredWhilePressed = false
    }

    private fun execute(
        action: ActionType,
        custom: CustomActionSettings,
        settings: AppSettings,
        executor: ActionExecutor,
        interactive: Boolean,
        wakeScreen: Boolean,
        vibrationEnabled: Boolean,
        allowScreenOff: Boolean = true // Morse retains its previous behavior for compatibility.
    ) {
        if (!ensureSettingsCurrent(settings)) return
        if (action != ActionType.NONE && com.slimenull.customsidebuttonfunctions.gesture.ScreenOffPolicy.mayExecute(
                interactive, executor.isInteractive(), allowScreenOff
            )) {
            executor.execute(action, custom, settings, interactive, wakeScreen, vibrationEnabled, ActionDispatchRoute.legacy)
        }
    }
}
