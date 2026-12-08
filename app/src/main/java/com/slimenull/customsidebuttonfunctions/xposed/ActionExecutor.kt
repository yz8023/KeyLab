package com.slimenull.customsidebuttonfunctions.xposed

import android.content.Context
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.app.ActivityOptions
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.AudioManager.RINGER_MODE_NORMAL
import android.media.AudioManager.RINGER_MODE_SILENT
import android.media.AudioManager.RINGER_MODE_VIBRATE
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import android.os.UserHandle
import android.os.VibrationEffect
import android.os.Vibrator
import android.net.Uri
import android.util.Log
import android.widget.Toast
import android.view.KeyEvent
import com.slimenull.customsidebuttonfunctions.model.ActionType
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CommonAction
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings
import com.slimenull.customsidebuttonfunctions.model.DEFAULT_UNKNOWN_MORSE_TOAST
import com.slimenull.customsidebuttonfunctions.model.SideKeyCombinationAction
import com.slimenull.customsidebuttonfunctions.onXposedFailure
import java.util.function.Consumer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal class ActionExecutor {
    private companion object {
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"
        private const val FLASHLIGHT_SERVICE =
            "com.oplus.systemui.statusbar.notification.keymagicservice.KeyFlashlightService"
        private const val DND_SERVICE =
            "com.oplus.systemui.statusbar.notification.keymagicservice.KeyDndService"
        private const val SEEDLING_ACTION = "com.oplus.seedlingservice.action.SEEDLING_SERVICE"
        private const val RECORDING_ACTION = "oplus.intent.action.START_RECORD_FROM_CUBE_BUTTON"
        private const val SMALL_WINDOW_MODE = 100
        private const val ACTION_TIMEOUT_MS = 3000L
        private val torchHandler = Handler(Looper.getMainLooper())
        private val torchState = TorchRequestState(ACTION_TIMEOUT_MS)
        private val vendorBindings = mutableMapOf<String, ServiceConnection>()
        private val windowTaskPending = AtomicBoolean(false)
        private val windowWorker = Executors.newSingleThreadExecutor { task -> Thread(task, "KeyLabTaskWindow").apply { isDaemon = true } }
        private val RECORDING_PACKAGES = listOf(
            "com.coloros.soundrecorder",
            "com.oneplus.soundrecorder"
        )
    }

    private var context: Context? = null
    private var strategy: Any? = null
    private val flashlightReplyMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) {
            XposedBridge.log("CustomSideButtonFunctions: flashlight service reply what=${message.what}")
        }
    })
    private val dndReplyMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) {
            XposedBridge.log("CustomSideButtonFunctions: DND service reply what=${message.what}")
        }
    })
    private val ringReplyMessenger = Messenger(object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(message: Message) {
            XposedBridge.log("CustomSideButtonFunctions: ring-mode seedling reply what=${message.what}")
        }
    })
    private var screenshotHelper: Any? = null
    private var screenshotMethod: java.lang.reflect.Method? = null

    fun updateContext(value: Context?) {
        if (value != null) context = value
    }

    /** Unknown screen state is treated as non-interactive, never as confirmed screen-on. */
    fun isInteractive(): Boolean = runCatching {
        val current = context ?: resolveSystemContext()?.also { context = it } ?: return@runCatching false
        val power = current.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
        power?.isInteractive == true
    }.onXposedFailure("read interactive state").getOrDefault(false)

    fun updateStrategy(value: Any?) {
        if (value != null) strategy = value
    }

    fun vibrateInstantCue() {
        val currentContext = context ?: resolveSystemContext()?.also { context = it } ?: return
        vibrateInstant(currentContext)
    }

    fun notifyUnknownMorseSequence(settings: AppSettings) {
        if (!settings.unknownMorseFeedbackEnabled) return
        val currentContext = context ?: resolveSystemContext()?.also { context = it } ?: return
        showToast(currentContext, settings.unknownMorseToastText.ifBlank { DEFAULT_UNKNOWN_MORSE_TOAST })
        vibrateInstant(currentContext)
        Handler(Looper.getMainLooper()).postDelayed({ vibrateInstantCue() }, 100L)
    }

    fun executeCombination(action: SideKeyCombinationAction, vibrationEnabled: Boolean = false) {
        if (action == SideKeyCombinationAction.NONE) return
        val currentContext = context ?: resolveSystemContext()?.also { context = it } ?: return
        runCatching {
            val keyCode = when (action) {
                SideKeyCombinationAction.MEDIA_PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                SideKeyCombinationAction.MEDIA_NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
                SideKeyCombinationAction.MEDIA_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
                SideKeyCombinationAction.NONE -> return@runCatching
            }
            val downTime = android.os.SystemClock.uptimeMillis()
            val audio = currentContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audio.dispatchMediaKeyEvent(KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, keyCode, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(downTime, android.os.SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, keyCode, 0))
            XposedBridge.log("CustomSideButtonFunctions: side-key combination action=$action result=${ActionResult.Status.REQUESTED}")
        }.onXposedFailure("execute side-key combination")
    }

    fun execute(
        action: ActionType,
        custom: CustomActionSettings,
        settings: AppSettings,
        interactive: Boolean = true,
        wakeScreen: Boolean = false,
        vibrationEnabled: Boolean = settings.vibrationEnabled,
        route: ActionDispatchRoute
    ) {
        if (settings.diagnosticEnabled) runCatching {
            Log.i("KeyLabDiag", "action_route route=$route action=${action.name} uptime=${android.os.SystemClock.uptimeMillis()}")
        }
        XposedBridge.log("CustomSideButtonFunctions: executing action=$action")
        val currentContext = context ?: resolveSystemContext()?.also { context = it } ?: run {
            XposedBridge.log("CustomSideButtonFunctions: action=$action result=${ActionResult.Status.FAILED} reason=context unavailable")
            return
        }
        runCatching {
            if (wakeScreen || (!interactive && settings.wakeScreenWhenOff)) {
                // Oplus' strategy exposes the same wakeup operation used by its stock shortcut.
                runCatching { strategy?.let { XposedHelpers.callMethod(it, "wakeup") } }
                    .onXposedFailure("wake screen")
            }
            var cycleMode: Int? = null
            val result = when (action) {
                ActionType.SHOW_RINGER -> showRingerMode(currentContext)
                ActionType.CYCLE_RINGER -> {
                    cycleMode = cycleRinger(currentContext)
                    val audio = currentContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                    if (getRingerModeInternal(audio) == cycleMode) ActionResult.confirmed()
                    else ActionResult.failed("ringer state unconfirmed")
                }
                ActionType.MEDIA_PREVIOUS -> dispatchMediaKey(currentContext, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                ActionType.MEDIA_NEXT -> dispatchMediaKey(currentContext, KeyEvent.KEYCODE_MEDIA_NEXT)
                ActionType.MEDIA_PLAY_PAUSE -> dispatchMediaKey(currentContext, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ActionType.TOGGLE_DND -> toggleDnd(currentContext)
                ActionType.CAMERA -> openCamera(currentContext)
                ActionType.FLASHLIGHT -> {
                    toggleTorch(currentContext, settings, vibrationEnabled)
                    return
                }
                ActionType.RECORDING -> toggleRecording(currentContext)
                ActionType.SCREENSHOT -> requestScreenshot(currentContext)
                ActionType.SWAP_CURRENT_WITH_SMALL, ActionType.HIDE_SMALL_WINDOW_BACKGROUND, ActionType.NATIVE_MINIMIZE_SMALL_WINDOW -> {
                    requestWindowSwap(currentContext, settings, vibrationEnabled, action)
                    return
                }
                ActionType.TOGGLE_CURRENT_TASK_WINDOW, ActionType.RESTORE_VISIBLE_SMALL_WINDOW -> {
                    requestCurrentTaskWindow(currentContext, settings, custom, vibrationEnabled, action == ActionType.RESTORE_VISIBLE_SMALL_WINDOW)
                    return
                }
                ActionType.LOCK_SCREEN, ActionType.QUICK_SETTINGS -> {
                    requestPrivilegedSystemAction(currentContext, action)
                }
                ActionType.COMMON_FUNCTION -> executeCommon(currentContext, custom.commonAction)
                ActionType.XIAOBU_SHORTCUT -> executeXiaobuShortcut(currentContext, custom.xiaobuShortcutId)
                ActionType.CUSTOM_ACTIVITY -> startCustomActivity(currentContext, custom)
                ActionType.CUSTOM_URL -> openUrl(currentContext, custom.urlScheme)
                ActionType.SHELL_COMMAND -> executeShell(
                    custom.shellCommand,
                    custom.shellToastEnabled,
                    settings.preferSuForShellCommands
                )
                ActionType.NONE -> return
            }
            reportResult(currentContext, action, settings, result, cycleMode, vibrationEnabled)
        }.onXposedFailure("execute action").onFailure {
            val result = when (it) {
                is SecurityException -> ActionResult.rejected("permission denied")
                is android.content.ActivityNotFoundException -> ActionResult.unsupported("activity target unavailable")
                else -> ActionResult.failed(it.javaClass.simpleName)
            }
            reportResult(currentContext, action, settings, result, null, false)
        }
    }

    private fun requestWindowSwap(context: Context, settings: AppSettings, vibrationEnabled: Boolean, windowAction: ActionType) {
        val chinese = java.util.Locale.getDefault().language == "zh"
        if (!windowTaskPending.compareAndSet(false, true)) {
            showToast(context, if (chinese) "小窗请求处理中" else "Window request pending"); return
        }
        try {
            windowWorker.execute {
                try {
                    val result = when (windowAction) {
                        ActionType.HIDE_SMALL_WINDOW_BACKGROUND -> CurrentTaskWindowAction.hideSmallInBackground(context, settings)
                        ActionType.NATIVE_MINIMIZE_SMALL_WINDOW -> CurrentTaskWindowAction.minimizeSmall(context, settings)
                        else -> CurrentTaskWindowAction.swap(context, settings)
                    }
                    XposedBridge.log("CustomSideButtonFunctions: task-window action=$windowAction result=$result")
                    if (settings.diagnosticEnabled) runCatching {
                        Log.i("KeyLabDiag", "swap_result result=${result.name} action=${windowAction.name} uptime=${android.os.SystemClock.uptimeMillis()}")
                    }
                    if (result == TaskWindowSwapGuard.Result.VERIFIED) {
                        if (vibrationEnabled) vibrateInstant(context)
                        if (settings.toastEnabled) showToast(context, if (windowAction == ActionType.HIDE_SMALL_WINDOW_BACKGROUND) { if (chinese) "已观察到小窗不再可见" else "Observed window no longer visible" }
                                else { if (chinese) "已观察到双任务互换" else "Observed both tasks swap" })
                    } else showToast(context, if (result == TaskWindowSwapGuard.Result.ROLLED_BACK) {
                        if (chinese) "互换未完成，已恢复原窗口状态" else "Swap declined; original window modes restored"
                    } else if (result == TaskWindowSwapGuard.Result.UNSAFE) {
                        if (chinese) "窗口目标不唯一、状态不符或能力不可用，请查看日志" else "Window target ambiguous, ineligible or unavailable; check logs"
                    } else if (result == TaskWindowSwapGuard.Result.CHANGED) {
                        if (chinese) "窗口或设置已变化，操作已停止" else "Window or settings changed; operation stopped"
                    } else if (result == TaskWindowSwapGuard.Result.FIRST_REJECTED) {
                        if (chinese) "系统拒绝窗口请求，请查看日志" else "System rejected window request; check logs"
                    } else if (result == TaskWindowSwapGuard.Result.FAILED) {
                        if (chinese) "窗口能力准备失败，请查看阶段日志" else "Window preparation failed; check stage logs"
                    } else if (result == TaskWindowSwapGuard.Result.UNKNOWN) {
                        if (chinese) "窗口调用异常，结果待确认，请检查窗口及日志" else "Window call failed with unknown outcome; check window and logs"
                    } else if (windowAction == ActionType.HIDE_SMALL_WINDOW_BACKGROUND) { if (chinese) "后台收起未确认，请检查窗口状态" else "Background hide not verified; check window" }
                        else if (windowAction == ActionType.NATIVE_MINIMIZE_SMALL_WINDOW) { if (chinese) "已发送厂商 MINI 事件，事件语义、迷你形态及边缘收起效果待设备确认" else "Vendor MINI event sent; event semantics, mini shape and edge stashing need device verification" }
                        else { if (chinese) "互换未完成，可能只改变了一个窗口，请检查" else "Swap incomplete; one window may have changed" })
                } catch (error: Throwable) {
                    XposedBridge.log("CustomSideButtonFunctions: task-window action=$windowAction failed: ${error.javaClass.name}: ${error.message}")
                    XposedBridge.log(error)
                    showToast(context, if (chinese) "窗口操作异常，请检查窗口状态和日志" else "Window action failed; check window state and logs")
                } finally { windowTaskPending.set(false) }
            }
        } catch (error: Throwable) {
            windowTaskPending.set(false)
            XposedBridge.log("CustomSideButtonFunctions: task-window action=$windowAction worker unavailable")
            XposedBridge.log(error)
            showToast(context, if (chinese) "窗口操作不可用，请查看日志" else "Window action unavailable; check logs")
        }
    }

    /** One in-flight request, off the policy thread. Acceptance is not transition verification. */
    private fun requestCurrentTaskWindow(context: Context, settings: AppSettings, custom: CustomActionSettings, vibrationEnabled: Boolean, restoreVisibleSmall: Boolean) {
        val chinese = java.util.Locale.getDefault().language == "zh"
        if (!windowTaskPending.compareAndSet(false, true)) {
            showToast(context, if (chinese) "小窗切换请求处理中" else "Window request already pending")
            return
        }
        try {
            windowWorker.execute {
                try {
                    val result = CurrentTaskWindowAction.request(context, settings, custom, restoreVisibleSmall)
                    if (settings.diagnosticEnabled) runCatching {
                        Log.i("KeyLabDiag", "window_result result=${result.name} action=${if (restoreVisibleSmall) ActionType.RESTORE_VISIBLE_SMALL_WINDOW else ActionType.TOGGLE_CURRENT_TASK_WINDOW} uptime=${android.os.SystemClock.uptimeMillis()}")
                    }
                    XposedBridge.log("CustomSideButtonFunctions: task-window request=$result")
                    when (result) {
                        TaskWindowGuard.Result.VERIFIED -> {
                            if (vibrationEnabled) vibrateInstant(context)
                            if (settings.toastEnabled) showToast(context,
                                if (chinese) "已观察到同一任务切换" else "Observed the same task switch window mode")
                        }
                        TaskWindowGuard.Result.REQUESTED -> {
                            // Acceptance is not proof of a transition. Surface this
                            // even when optional success feedback is disabled.
                            showToast(context, if (chinese) "已发送窗口请求，切换结果待确认" else "Window request sent; transition unverified")
                        }
                        TaskWindowGuard.Result.UNKNOWN -> showToast(context, if (chinese) "窗口调用异常，结果待确认，请检查窗口及日志" else "Window call outcome unknown; check window and logs")
                        TaskWindowGuard.Result.TARGET_CHANGED -> showToast(context, if (chinese) "窗口目标或设置已变化，操作已停止" else "Window target or settings changed; operation stopped")
                        TaskWindowGuard.Result.REJECTED -> showToast(context, if (chinese) "系统拒绝窗口请求" else "System rejected window request")
                        TaskWindowGuard.Result.SERVICE_UNAVAILABLE -> showToast(context, if (chinese) "窗口接口或任务 token 不可用，请查看阶段日志" else "Window API or task token unavailable; check stage logs")
                        else -> showToast(context, if (chinese) "缺少合格窗口目标或读取失败，请查看阶段日志" else "No eligible window target or task read failed; check stage logs")
                    }
                } catch (error: Throwable) {
                    XposedBridge.log("CustomSideButtonFunctions: task-window request failed: ${error.javaClass.simpleName}")
                    XposedBridge.log(error)
                    showToast(context, if (chinese) "小窗切换失败，请查看模块日志" else "Window request failed; check module logs")
                } finally { windowTaskPending.set(false) }
            }
        } catch (error: Throwable) {
            windowTaskPending.set(false)
            XposedBridge.log("CustomSideButtonFunctions: task-window worker unavailable: ${error.javaClass.simpleName}")
            showToast(context, if (chinese) "小窗切换不可用" else "Window request unavailable")
        }
    }

    /** No shell fallback: a failed Binder call may already have caused a side effect. */
    private fun requestPrivilegedSystemAction(context: Context, action: ActionType): ActionResult {
        val result = when (action) {
            ActionType.LOCK_SCREEN -> {
                val service = runCatching {
                    Class.forName("android.view.WindowManagerGlobal")
                        .getMethod("getWindowManagerService").invoke(null)
                }.onXposedFailure("resolve window manager").getOrNull()
                SystemActionBridge.requestLock(service, Bundle::class.java)
            }
            ActionType.QUICK_SETTINGS -> {
                val service = runCatching { context.getSystemService("statusbar") }
                    .onXposedFailure("resolve status bar service").getOrNull()
                SystemActionBridge.requestQuickSettings(service)
            }
            else -> SystemActionBridge.Result.UNAVAILABLE
        }
        XposedBridge.log("CustomSideButtonFunctions: system action=$action request=$result")
        return when (result) {
            SystemActionBridge.Result.REQUESTED -> ActionResult.requested()
            SystemActionBridge.Result.UNAVAILABLE -> ActionResult.unsupported("system action unavailable")
            else -> ActionResult.failed("system action request failed")
        }
    }

    private fun resolveSystemContext(): Context? = runCatching {
        val threadClass = Class.forName("android.app.ActivityThread")
        val application = threadClass.getMethod("currentApplication").invoke(null) as? Context
        if (application != null) return@runCatching application
        val thread = threadClass.getMethod("currentActivityThread").invoke(null)
        threadClass.getMethod("getSystemContext").invoke(thread) as? Context
    }.onXposedFailure("resolve system context").getOrNull()

    private fun showRingerMode(context: Context): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return sendRingModeSeedling(context, getRingerModeInternal(audio))
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int): ActionResult {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val downTime = android.os.SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(downTime, downTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audio.dispatchMediaKeyEvent(
            KeyEvent(downTime, android.os.SystemClock.uptimeMillis(), KeyEvent.ACTION_UP, keyCode, 0)
        )
        return ActionResult.requested()
    }

    private fun cycleRinger(context: Context): Int {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val nextMode = when (getRingerModeInternal(audio)) {
            RINGER_MODE_NORMAL -> RINGER_MODE_VIBRATE
            RINGER_MODE_VIBRATE -> RINGER_MODE_SILENT
            else -> RINGER_MODE_NORMAL
        }
        // Match ActionKeyStartApp.w(): send the Seedling event and then update the same
        // internal AudioManager state used by the stock action.
        sendRingModeSeedling(context, nextMode)
        setRingerMode(audio, nextMode)
        return nextMode
    }

    /** ActionKeyStartApp reads the internal state before cycling; public ringerMode is fallback. */
    private fun getRingerModeInternal(audio: AudioManager): Int = runCatching {
        val method = audio.javaClass.methods.firstOrNull {
            it.name == "getRingerModeInternal" && it.parameterTypes.isEmpty()
        } ?: return@runCatching audio.ringerMode
        method.isAccessible = true
        (method.invoke(audio) as? Int) ?: audio.ringerMode
    }.onXposedFailure("read internal ringer mode").getOrDefault(audio.ringerMode)

    private fun setRingerMode(audio: AudioManager, mode: Int) {
        val internal = audio.javaClass.methods.firstOrNull { method ->
            method.name == "setRingerModeInternal" && method.parameterTypes.isNotEmpty()
        }
        if (internal != null) {
            runCatching {
                val args = internal.parameterTypes.mapIndexed { index, type ->
                    when {
                        type == Int::class.javaPrimitiveType -> mode
                        type == String::class.java -> if (index == 1) "customsidebuttonfunctions" else "side_key"
                        type == Boolean::class.javaPrimitiveType -> false
                        else -> null
                    }
                }.toTypedArray<Any?>()
                internal.isAccessible = true
                internal.invoke(audio, *args)
            }.onXposedFailure("set internal ringer mode").onSuccess { return }
        }
        audio.ringerMode = mode
    }

    private fun toggleDnd(context: Context): ActionResult {
        // ColorOS SystemUI owns ZenModeController and the associated fluid-cloud/UI effects.
        val intent = Intent().setComponent(ComponentName(SYSTEM_UI_PACKAGE, DND_SERVICE))
        return requestVendorService(context, "DND", intent, ::sendDndCommand) {
            // Only a definite bind refusal permits the framework fallback.
            val notification = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            if (!notification.isNotificationPolicyAccessGranted) ActionResult.rejected("Do Not Disturb access required")
            else {
                notification.setInterruptionFilter(
                    if (notification.currentInterruptionFilter == android.app.NotificationManager.INTERRUPTION_FILTER_NONE)
                        android.app.NotificationManager.INTERRUPTION_FILTER_ALL
                    else android.app.NotificationManager.INTERRUPTION_FILTER_NONE
                )
                ActionResult.requested()
            }
        }
    }

    private fun sendDndCommand(messenger: Messenger): Boolean = runCatching {
        val message = Message.obtain().apply {
            what = 2 // KeyBaseService: handleActionButtonLongPress()
            data = Bundle().apply { putString("key", "LONG_PRESS") }
            replyTo = dndReplyMessenger
        }
        messenger.send(message)
        XposedBridge.log("CustomSideButtonFunctions: sent DND long-press command")
        true
    }.onXposedFailure("send DND service command").getOrDefault(false)

    private fun sendRingModeSeedling(context: Context, mode: Int): ActionResult {
        val intent = Intent(SEEDLING_ACTION).setPackage(SYSTEM_UI_PACKAGE)
        return requestVendorService(context, "ringer", intent, { sendRingModeMessage(it, mode) })
    }

    /** Binding and Messenger.send acknowledge dispatch only; replies have no verified state contract. */
    private fun requestVendorService(
        context: Context, key: String, intent: Intent, send: (Messenger) -> Boolean,
        unavailable: () -> ActionResult = { ActionResult.unsupported("$key service unavailable") }
    ): ActionResult {
        val posted = torchHandler.post {
            fun report(result: ActionResult) {
                XposedBridge.log("CustomSideButtonFunctions: service=$key result=${result.status} reason=${result.reason}")
                if (result.status != ActionResult.Status.REQUESTED) showToast(context, "$key: ${result.status} (${result.reason})")
            }
            if (vendorBindings.containsKey(key)) {
                report(ActionResult.rejected("service request pending"))
                return@post
            }
            var finished = false
            var bindingAttempted = false
            val deadline = android.os.SystemClock.elapsedRealtime() + ACTION_TIMEOUT_MS
            lateinit var timeout: Runnable
            lateinit var connection: ServiceConnection
            fun finish(result: ActionResult) {
                if (finished) return
                finished = true
                torchHandler.removeCallbacks(timeout)
                vendorBindings.remove(key)
                if (bindingAttempted) runCatching { context.unbindService(connection) }.onXposedFailure("unbind $key")
                report(result)
            }
            connection = object : ServiceConnection {
                override fun onServiceConnected(name: ComponentName, service: IBinder) {
                    if (finished) return
                    if (android.os.SystemClock.elapsedRealtime() >= deadline) {
                        finish(ActionResult.failed("service binding timed out"))
                        return
                    }
                    val result = runCatching {
                        if (send(Messenger(service))) ActionResult.requested() else ActionResult.failed("service send failed")
                    }.onXposedFailure("send $key").getOrElse { ActionResult.failed(it.javaClass.simpleName) }
                    finish(result)
                }
                override fun onServiceDisconnected(name: ComponentName) { finish(ActionResult.failed("service disconnected")) }
                override fun onNullBinding(name: ComponentName) { finish(ActionResult.unsupported("null binding")) }
                override fun onBindingDied(name: ComponentName) { finish(ActionResult.failed("binding died")) }
            }
            timeout = Runnable { finish(ActionResult.failed("service binding timed out")) }
            vendorBindings[key] = connection
            if (!torchHandler.postDelayed(timeout, ACTION_TIMEOUT_MS)) {
                finish(ActionResult.failed("timeout scheduling failed"))
                return@post
            }
            try {
                bindingAttempted = true
                if (!context.bindService(intent, connection, Context.BIND_AUTO_CREATE)) finish(unavailable())
            } catch (error: Throwable) {
                finish(ActionResult.failed(error.javaClass.simpleName))
            }
        }
        return if (posted) ActionResult.requested() else ActionResult.failed("$key request handler unavailable")
    }

    private fun sendRingModeMessage(messenger: Messenger, mode: Int): Boolean = runCatching {
        val message = Message.obtain().apply {
            what = 1 // BaseService: seedling update
            data = Bundle().apply {
                putInt("ringModeType", mode)
                putString("seedling_event", "ringModeEvent")
            }
            replyTo = ringReplyMessenger
        }
        messenger.send(message)
        XposedBridge.log("CustomSideButtonFunctions: sent ring-mode seedling mode=$mode")
        true
    }.onXposedFailure("send ring-mode seedling command").getOrDefault(false)

    private fun openCamera(context: Context): ActionResult {
        // Open the camera itself, including over the lock screen, rather than request a capture result.
        context.startActivity(
            Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA_SECURE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return ActionResult.requested()
    }

    /** Uses the same ColorOS action-button entry that starts or finishes a recording. */
    private fun toggleRecording(context: Context): ActionResult {
        val packageName = RECORDING_PACKAGES.firstOrNull { packageName ->
            val intent = Intent(RECORDING_ACTION).setPackage(packageName)
            context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        }
        if (packageName == null) {
            XposedBridge.log("CustomSideButtonFunctions: ColorOS recorder activity is unavailable")
            return ActionResult.unsupported("recorder activity unavailable")
        }
        val intent = Intent(RECORDING_ACTION)
            .setPackage(packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val startedAsCurrentUser = runCatching {
            XposedHelpers.callMethod(
                context,
                "startActivityAsUser",
                intent,
                UserHandle.getUserHandleForUid(Process.myUid())
            )
            true
        }.onXposedFailure("start system recorder as current user").getOrDefault(false)
        if (!startedAsCurrentUser) context.startActivity(intent)
        XposedBridge.log("CustomSideButtonFunctions: triggered system recorder action package=$packageName")
        return ActionResult.requested()
    }

    private fun toggleTorch(context: Context, settings: AppSettings, vibrationEnabled: Boolean) {
        // All requests, service callbacks and camera observations share one looper.
        val posted = torchHandler.post {
            val accepted = torchState.begin(android.os.SystemClock.elapsedRealtime())
            reportResult(context, ActionType.FLASHLIGHT, settings, accepted, null, false)
            if (accepted.status != ActionResult.Status.REQUESTED) return@post
            val id = torchState.activeId ?: return@post
            var camera: CameraManager? = null
            var connection: ServiceConnection? = null
            var bindingAttempted = false
            var finished = false
            var registered = false
            lateinit var callback: CameraManager.TorchCallback
            lateinit var timeout: Runnable

            fun finish(result: ActionResult) {
                if (finished) return
                finished = true
                torchHandler.removeCallbacks(timeout)
                if (registered) runCatching { camera?.unregisterTorchCallback(callback) }
                    .onXposedFailure("unregister torch callback")
                if (bindingAttempted) connection?.let { serviceConnection ->
                    runCatching { context.unbindService(serviceConnection) }.onXposedFailure("unbind flashlight service")
                }
                reportResult(context, ActionType.FLASHLIGHT, settings, result, null, vibrationEnabled)
            }

            fun fail(reason: String) {
                torchState.fail(id, reason)?.let { finish(it) }
            }

            timeout = Runnable {
                torchState.expire(id, android.os.SystemClock.elapsedRealtime())?.let { finish(it) }
            }
            if (!torchHandler.postDelayed(timeout, ACTION_TIMEOUT_MS)) {
                fail("torch timeout scheduling failed")
                return@post
            }
            try {
                val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: run {
                    torchState.unavailable(id)?.let { finish(it) }
                    return@post
                }
                camera = manager
                val cameraId = manager.cameraIdList.firstOrNull { candidate ->
                    manager.getCameraCharacteristics(candidate).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                }
                if (cameraId == null) {
                    torchState.unavailable(id)?.let { finish(it) }
                    return@post
                }

                fun dispatch(target: Boolean, messenger: Messenger? = null) {
                    if (finished || torchState.activeId != id) return
                    if (!torchState.markDispatched(id, android.os.SystemClock.elapsedRealtime())) {
                        fail("torch dispatch expired")
                        return
                    }
                    try {
                        if (messenger != null) {
                            // A failed send has an unknown outcome; avoid a second toggle.
                            if (!sendFlashlightCommand(messenger)) fail("flashlight service send failed")
                        } else manager.setTorchMode(cameraId, target)
                    } catch (error: Throwable) {
                        XposedBridge.log(error)
                        fail("torch dispatch ${error.javaClass.simpleName}")
                    }
                }

                callback = object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(changedId: String, enabled: Boolean) {
                        if (finished || changedId != cameraId) return
                        val step = torchState.observe(id, enabled, android.os.SystemClock.elapsedRealtime())
                        step.result?.let { finish(it) }
                        val target = step.target ?: return
                        if (!target) {
                            dispatch(target)
                            return
                        }
                        // Preserve the vendor entry for enabling, with a fresh observed baseline.
                        val serviceConnection = object : ServiceConnection {
                            override fun onServiceConnected(name: ComponentName, service: IBinder) {
                                if (finished) return
                                runCatching { dispatch(target, Messenger(service)) }
                                    .onFailure { fail("flashlight service ${it.javaClass.simpleName}") }
                            }
                            override fun onServiceDisconnected(name: ComponentName) { fail("flashlight service disconnected") }
                            override fun onNullBinding(name: ComponentName) { fail("flashlight service null binding") }
                            override fun onBindingDied(name: ComponentName) { fail("flashlight service binding died") }
                        }
                        connection = serviceConnection
                        val intent = Intent().setComponent(ComponentName(SYSTEM_UI_PACKAGE, FLASHLIGHT_SERVICE))
                        bindingAttempted = true
                        val bound = runCatching { context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE) }
                            .onXposedFailure("bind flashlight service").getOrDefault(false)
                        if (!bound) dispatch(target)
                    }

                    override fun onTorchModeUnavailable(changedId: String) {
                        if (!finished && changedId == cameraId) torchState.unavailable(id)?.let { finish(it) }
                    }
                }
                registered = true
                manager.registerTorchCallback(callback, torchHandler)
            } catch (error: Throwable) {
                XposedBridge.log(error)
                fail("torch setup ${error.javaClass.simpleName}")
            }
        }
        if (!posted) reportResult(context, ActionType.FLASHLIGHT, settings,
            ActionResult.failed("torch handler unavailable"), null, false)
    }

    private fun sendFlashlightCommand(messenger: Messenger): Boolean = runCatching {
        val message = Message.obtain().apply {
            what = 2 // KeyBaseService: handleActionButtonLongPress()
            data = Bundle().apply { putString("key", "LONG_PRESS") }
            replyTo = flashlightReplyMessenger
        }
        messenger.send(message)
        XposedBridge.log("CustomSideButtonFunctions: sent flashlight long-press command")
        true
    }.onFailure {
        XposedBridge.log("CustomSideButtonFunctions: flashlight service command failed: ${it.message}")
    }.getOrDefault(false)

    private fun requestScreenshot(context: Context): ActionResult {
        if (requestScreenshotWithHelper(context)) return ActionResult.requested()
        val statusBar = context.getSystemService("statusbar")
        val requested = runCatching {
            val method = statusBar?.javaClass?.declaredMethods?.firstOrNull {
                it.name == "requestScreenshot"
            } ?: statusBar?.javaClass?.methods?.firstOrNull { it.name == "requestScreenshot" }
                ?: return@runCatching false
            method.isAccessible = true
            val arguments = method.parameterTypes.map { type ->
                when {
                    type == Int::class.javaPrimitiveType -> 0
                    type == Long::class.javaPrimitiveType -> 0L
                    type == Boolean::class.javaPrimitiveType -> false
                    type == String::class.java -> "side_key"
                    else -> null
                }
            }.toTypedArray<Any?>()
            method.invoke(statusBar, *arguments)
            true
        }.onXposedFailure("request screenshot through status bar").getOrDefault(false)
        if (!requested) {
            return executeShell("service call color_screenshot 1") {
                context.sendBroadcast(
                    Intent("com.android.systemui.action.SCREENSHOT").setPackage("com.android.systemui")
                )
                context.sendBroadcast(Intent("android.intent.action.SCREENSHOT").setPackage("com.android.systemui"))
            }
        }
        return ActionResult.requested()
    }

    /** Uses the framework's ScreenshotHelper so the request reaches SystemUI without a shell. */
    private fun requestScreenshotWithHelper(context: Context): Boolean = runCatching {
        val helper = screenshotHelper ?: Class.forName("com.android.internal.util.ScreenshotHelper")
            .getConstructor(Context::class.java)
            .newInstance(context)
            .also { screenshotHelper = it }
        val method = screenshotMethod ?: helper.javaClass.methods.firstOrNull { candidate ->
            if (candidate.name != "takeScreenshot") return@firstOrNull false
            val types = candidate.parameterTypes
            (types.size == 3 && types[0] == Int::class.javaPrimitiveType &&
                Handler::class.java.isAssignableFrom(types[1])) ||
                (types.size == 6 && types[0] == Int::class.javaPrimitiveType &&
                    types[1] == Boolean::class.javaPrimitiveType &&
                    types[2] == Boolean::class.javaPrimitiveType &&
                    types[3] == Int::class.javaPrimitiveType &&
                    Handler::class.java.isAssignableFrom(types[4]))
        } ?: error("ScreenshotHelper.takeScreenshot is unavailable")
            .also { screenshotMethod = it }

        val callback = Consumer<Any?> { result ->
            if (result == null) {
                XposedBridge.log("CustomSideButtonFunctions: ScreenshotHelper returned no URI")
            }
        }
        val handler = Handler(Looper.getMainLooper())
        method.isAccessible = true
        when (method.parameterTypes.size) {
            3 -> method.invoke(helper, 0, handler, callback)
            6 -> method.invoke(helper, 1, true, true, 0, handler, callback)
            else -> error("Unsupported ScreenshotHelper signature")
        }
        XposedBridge.log("CustomSideButtonFunctions: screenshot requested through ScreenshotHelper")
        true
    }.onXposedFailure("request screenshot through ScreenshotHelper").getOrDefault(false)

    private fun executeCommon(context: Context, action: CommonAction): ActionResult =
        when (action) {
            CommonAction.WECHAT_PAY -> startWechatShortcut(context, "launch_type_offline_wallet")
            CommonAction.WECHAT_SCAN -> startWechatShortcut(context, "launch_type_scan_qrcode")
            CommonAction.ALIPAY_PAY -> openUrl(context, "alipays://platformapi/startapp?saId=20000056")
            CommonAction.ALIPAY_RECEIVE -> openUrl(context, "alipays://platformapi/startapp?appId=20000123")
            CommonAction.ALIPAY_SCAN -> openUrl(context, "alipays://platformapi/startapp?saId=10000007")
            CommonAction.FLASH_MEMORY -> startFlashMemory(context)
            CommonAction.XIAOBU_MEMORY -> startActivity(context, "com.oplus.aimemory", "com.oplus.aimemory.MainActivity", "")
        }

    private fun startWechatShortcut(context: Context, launchType: String): ActionResult {
        val intent = Intent("com.tencent.mm.ui.ShortCutDispatchAction")
            .setComponent(ComponentName("com.tencent.mm", "com.tencent.mm.ui.ShortCutDispatchActivity"))
            .setPackage("com.tencent.mm")
            .putExtra("LauncherUI.Shortcut.LaunchType", launchType)
            .putExtra("LauncherUI.From.Scaner.Shortcut", false)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        context.startActivity(intent)
        return ActionResult.requested()
    }

    private fun startActivity(
        context: Context,
        packageName: String,
        className: String,
        action: String,
        launchInSmallWindow: Boolean = false
    ): ActionResult {
        if (packageName.isBlank()) return ActionResult.rejected("empty activity package")
        val intent = if (className.isBlank()) {
            context.packageManager.getLaunchIntentForPackage(packageName)
                ?: Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setPackage(packageName)
        } else {
            Intent().setComponent(ComponentName(packageName, className))
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (action.isNotBlank()) intent.action = action

        if (launchInSmallWindow) {
            val launched = runCatching {
                val options = ActivityOptions.makeBasic()
                XposedHelpers.callMethod(options, "setLaunchWindowingMode", SMALL_WINDOW_MODE)
                context.startActivity(intent, options.toBundle())
                true
            }.onXposedFailure("launch Activity in small-window mode").getOrDefault(false)
            if (launched) return ActionResult.requested()
            XposedBridge.log("CustomSideButtonFunctions: small-window launch unavailable, falling back to normal launch")
        }
        context.startActivity(intent)
        return ActionResult.requested()
    }

    private fun startCustomActivity(context: Context, custom: CustomActionSettings): ActionResult =
        ActionResult.configured(custom.activityPackage) { startActivity(
            context,
            custom.activityPackage,
            custom.activityClass,
            custom.activityAction,
            custom.launchInSmallWindow
        ) }

    private fun openUrl(context: Context, value: String): ActionResult = ActionResult.configured(value) {
        if (Uri.parse(value).scheme.isNullOrBlank()) return@configured ActionResult.rejected("URL scheme required")
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(value))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        )
        ActionResult.requested()
    }

    private fun startFlashMemory(context: Context): ActionResult {
        val intent = resolveFlashNotesIntent(context)
            ?: return ActionResult.unsupported("Flash Notes service unavailable")
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        return if (started != null) ActionResult.requested() else ActionResult.failed("Flash Notes service rejected")
    }

    /**
     * Flash Notes moved packages/classes across ColorOS releases. Resolve the installed service
     * instead of using a ColorOS version cutoff, since regional builds do not share exact versions.
     */
    private fun resolveFlashNotesIntent(context: Context): Intent? {
        val candidates = listOf(
            Candidate(
                packageName = "com.oplus.gleanerservice",
                className = "com.oplus.gleanerservice.flashnotes.business.service.DataCollectService",
                action = "oplus.gleanerservice.intent.action.COLLECT_DATA"
            ),
            Candidate(
                packageName = "com.coloros.colordirectservice",
                className = "com.oplus.directservice.flashnotes.business.service.DataCollectService",
                action = "coloros.colordirectservice.intent.action.COLLECT_DATA"
            ),
        )
        val packageManager = context.packageManager
        for (candidate in candidates) {
            val component = ComponentName(candidate.packageName, candidate.className)
            val serviceInfo = runCatching {
                packageManager.getServiceInfo(component, PackageManager.MATCH_ALL)
            }.onXposedFailure("resolve Flash Notes service $component").getOrNull() ?: continue
            if (!serviceInfo.enabled) continue
            val intent = Intent(candidate.action)
                .setComponent(component)
                .putExtra("triggerType", 1)
                .putExtra("longPressEventType", 0)
            if (packageManager.resolveService(intent, PackageManager.MATCH_ALL) != null) {
                XposedBridge.log("CustomSideButtonFunctions: resolved Flash Notes service $component")
                return intent
            }
        }
        return null
    }

    private data class Candidate(
        val packageName: String,
        val className: String,
        val action: String
    )

    private fun executeXiaobuShortcut(context: Context, shortcutId: String): ActionResult = ActionResult.configured(shortcutId) {
        if (context.packageManager.resolveContentProvider("com.coloros.shortcuts.basecard.provider.FunctionSpecProvider", 0) == null) {
            return@configured ActionResult.unsupported("Xiaobu shortcut provider unavailable")
        }
        val params = Bundle().apply {
            putString("tag", shortcutId)
            putString("widgetCode", "")
        }
        context.contentResolver.call(
            Uri.parse("content://com.coloros.shortcuts.basecard.provider.FunctionSpecProvider"),
            "execute_one_shortcut",
            null,
            params
        )
        ActionResult.requested()
    }

    private fun executeShell(
        command: String,
        showToast: Boolean = true,
        preferSu: Boolean = false,
        onFailure: (() -> Unit)? = null
    ): ActionResult = ActionResult.configured(command) {
        val currentContext = context ?: return@configured ActionResult.failed("shell context unavailable")
        Thread {
            val requested = runCatching { ShellCommandRunner.executeAsRoot(currentContext, command, showToast, preferSu) }
                .onXposedFailure("dispatch shell command").getOrDefault(false)
            XposedBridge.log("CustomSideButtonFunctions: shell result=${if (requested) ActionResult.Status.REQUESTED else ActionResult.Status.FAILED}")
            if (!requested) {
                this.showToast(currentContext, "Shell request failed")
                runCatching { onFailure?.invoke() }.onXposedFailure("shell dispatch fallback")
            }
        }.apply {
            isDaemon = true
            name = "CustomSideButtonShell"
            start()
        }
        ActionResult.requested()
    }

    private fun reportResult(
        context: Context, action: ActionType, settings: AppSettings, result: ActionResult,
        cycleMode: Int?, vibrationEnabled: Boolean
    ) {
        XposedBridge.log("CustomSideButtonFunctions: action=$action result=${result.status} reason=${result.reason}")
        if (result.allowsSuccessFeedback) {
            feedback(context, action, settings, cycleMode, vibrationEnabled)
            return
        }
        val chinese = java.util.Locale.getDefault().language == "zh"
        if (result.status == ActionResult.Status.REQUESTED) {
            if (settings.toastEnabled) showToast(context,
                if (chinese) "动作请求已受理，效果待确认" else "Action requested; outcome unverified")
        } else {
            val message = when (result.status) {
                ActionResult.Status.UNSUPPORTED -> if (chinese) "动作能力或目标不可用" else "Action capability or target unavailable"
                ActionResult.Status.REJECTED -> if (chinese) "动作请求已拒绝，请检查配置、权限或处理中请求" else "Action rejected; check configuration, permissions or pending request"
                else -> if (chinese) "动作失败或状态确认超时，请查看日志" else "Action failed or observation timed out; check logs"
            }
            showToast(context, message)
        }
    }

    private fun feedback(
        context: Context,
        action: ActionType,
        settings: AppSettings,
        cycleMode: Int?,
        vibrationEnabled: Boolean
    ) {
        if (vibrationEnabled) {
            if (action == ActionType.CYCLE_RINGER && cycleMode != null) {
                vibrateRingerMode(context, cycleMode)
            } else {
                vibrateInstant(context)
            }
        }
        if (settings.toastEnabled) showToast(context, settings.toastText.ifBlank { action.title })
    }

    private fun vibrateRingerMode(context: Context, mode: Int) {
        when (mode) {
            RINGER_MODE_NORMAL -> vibrateDuration(context, 200L)
            RINGER_MODE_VIBRATE -> repeatTapVibration(context, 3)
            RINGER_MODE_SILENT -> vibrateInstant(context)
            else -> vibrateInstant(context)
        }
    }

    private fun repeatTapVibration(context: Context, count: Int) {
        val handler = Handler(Looper.getMainLooper())
        repeat(count) { index ->
            handler.postDelayed({ vibrateInstant(context) }, index * 100L)
        }
    }

    private fun vibrateDuration(context: Context, durationMs: Long) {
        runCatching {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        }.onXposedFailure("vibrate duration")
    }

    private fun vibrateInstant(context: Context) {
        runCatching {
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (vibrator?.hasVibrator() != true) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(10L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(10L)
            }
        }.onXposedFailure("vibrate")
    }

    private fun showToast(context: Context, message: String) {
        HandlerBridge.post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }
}
