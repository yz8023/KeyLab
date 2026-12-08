package com.slimenull.customsidebuttonfunctions.xposed

import android.view.KeyEvent
import android.inputmethodservice.InputMethodService
import android.os.Handler
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.gesture.LegacySideEventGate
import com.slimenull.customsidebuttonfunctions.gesture.LegacySideCapturePolicy
import com.slimenull.customsidebuttonfunctions.gesture.VolumeBridgeRoutePolicy
import com.slimenull.customsidebuttonfunctions.gesture.VolumeInputRouter
import com.slimenull.customsidebuttonfunctions.model.CursorControlMode
import com.slimenull.customsidebuttonfunctions.model.CursorLongPressAction
import com.slimenull.customsidebuttonfunctions.model.OperationMode
import com.slimenull.customsidebuttonfunctions.onXposedFailure
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import io.github.libxposed.api.XposedModuleInterface.SystemServerStartingParam
import com.slimenull.customsidebuttonfunctions.status.BridgeRuntimeProtocol as RuntimeStatus

/** Xposed entry point for the framework key hook and shortcut editor. */
class XposedEntry : XposedModule() {
    override fun onModuleLoaded(param: ModuleLoadedParam) {
        XposedRuntime.bind(this)
        SettingsReader.bind(this)
    }

    override fun onSystemServerStarting(param: SystemServerStartingParam) {
        XposedRuntime.bind(this)
        SettingsReader.bind(this)
        LegacyImeCursorHook.install()
        SideKeyModule.install(PackageHookParam("android", param.classLoader))
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.packageName == "com.oplus.gesture") {
            XposedRuntime.bind(this)
            SettingsReader.bind(this)
            GestureDiagnosticHook.install(param.classLoader)
        }
        if (param.packageName == "com.coloros.shortcuts") {
            XposedRuntime.bind(this)
            SettingsReader.bind(this)
            ShortcutsHook.install(PackageHookParam(param.packageName, param.classLoader))
        }
    }
}

/** Fallback for ROMs where the focused InputMethodService receives volume keys directly. */
private object LegacyImeCursorHook {
    private var installed = false
    private val lock = Any()
    private var callbackHandler: Handler? = null
    private data class Press(
        val keyCode: Int,
        val mode: CursorControlMode,
        val action: CursorLongPressAction,
        val repeatIntervalMs: Long,
        val service: InputMethodService,
        val handler: Handler,
        var longRunnable: Runnable? = null,
        var repeatRunnable: Runnable? = null
    )
    private val presses = mutableMapOf<Int, Press>()

    fun install() {
        if (installed) return
        installed = true
        runCatching {
            XposedHelpers.hookMethod(
                "android.inputmethodservice.InputMethodService", null, "onKeyDown",
                Int::class.javaPrimitiveType!!, KeyEvent::class.java,
                object : Hooker() {
                    override fun beforeHookedMethod(param: HookParam) {
                        val keyCode = param.args.getOrNull(0) as? Int ?: return
                        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return
                        val event = param.args.getOrNull(1) as? KeyEvent ?: return
                        val settings = SettingsReader.load()
                        val mode = settings.cursorControlMode
                        if (!settings.enabled) return
                        if (mode == CursorControlMode.DISABLED) return
                        val service = param.thisObject as? InputMethodService ?: return
                        if (!runCatching { service.isInputViewShown }
                                .onXposedFailure("read InputMethodService input view visibility")
                                .getOrDefault(false)) return
                        if (event.repeatCount == 0) {
                            startPress(keyCode, mode, settings, service)
                        }
                        param.setResult(true)
                    }
                }
            )
            XposedHelpers.hookMethod(
                "android.inputmethodservice.InputMethodService", null, "onKeyUp",
                Int::class.javaPrimitiveType!!, KeyEvent::class.java,
                object : Hooker() {
                    override fun beforeHookedMethod(param: HookParam) {
                        val keyCode = param.args.getOrNull(0) as? Int ?: return
                        if (keyCode != KeyEvent.KEYCODE_VOLUME_UP && keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return
                        val handled = finishPress(keyCode)
                        val settings = SettingsReader.load()
                        val mode = settings.cursorControlMode
                        if (!settings.enabled) return
                        if (mode == CursorControlMode.DISABLED) return
                        val service = param.thisObject as? InputMethodService ?: return
                        if (handled && runCatching { service.isInputViewShown }
                                .onXposedFailure("read InputMethodService input view visibility")
                                .getOrDefault(false)) {
                            param.setResult(true)
                        }
                    }
                }
            )
            XposedBridge.log("CustomSideButtonFunctions: installed InputMethodService cursor fallback")
        }.onXposedFailure("install InputMethodService cursor fallback")
    }

    private fun cursorKeyCode(volumeKeyCode: Int, mode: CursorControlMode): Int {
        val volumeUpMovesLeft = mode == CursorControlMode.VOLUME_UP_LEFT
        return if (volumeKeyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            if (volumeUpMovesLeft) KeyEvent.KEYCODE_DPAD_LEFT else KeyEvent.KEYCODE_DPAD_RIGHT
        } else {
            if (volumeUpMovesLeft) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT
        }
    }

    private fun startPress(
        keyCode: Int,
        mode: CursorControlMode,
        settings: AppSettings,
        service: InputMethodService
    ) {
        val handler = getCallbackHandler(service)
        val press = Press(
            keyCode = keyCode,
            mode = mode,
            action = settings.cursorLongPressAction,
            repeatIntervalMs = settings.cursorRepeatIntervalMs,
            service = service,
            handler = handler
        )
        synchronized(lock) {
            cancelPressLocked(keyCode)
            presses[keyCode] = press
            service.sendDownUpKeyEvents(cursorKeyCode(keyCode, mode))
            val longRunnable = Runnable { triggerLongPress(press) }
            press.longRunnable = longRunnable
            press.handler.postDelayed(longRunnable, settings.cursorLongPressMs)
        }
    }

    private fun triggerLongPress(press: Press) {
        synchronized(lock) {
            if (presses[press.keyCode] !== press) return
            when (press.action) {
                CursorLongPressAction.NONE -> Unit
                CursorLongPressAction.REPEAT -> {
                    val repeatRunnable = object : Runnable {
                        override fun run() {
                            synchronized(lock) {
                                if (presses[press.keyCode] !== press) return
                                press.service.sendDownUpKeyEvents(cursorKeyCode(press.keyCode, press.mode))
                                press.handler.postDelayed(this, press.repeatIntervalMs)
                            }
                        }
                    }
                    press.repeatRunnable = repeatRunnable
                    press.handler.postDelayed(repeatRunnable, press.repeatIntervalMs)
                }
                CursorLongPressAction.EDGE -> {
                    press.service.sendDownUpKeyEvents(edgeKeyCode(press.keyCode, press.mode))
                }
            }
        }
    }

    private fun finishPress(keyCode: Int): Boolean {
        synchronized(lock) {
            val press = presses.remove(keyCode) ?: return false
            cancelPressLocked(press)
            return true
        }
    }

    private fun cancelPressLocked(keyCode: Int) {
        presses.remove(keyCode)?.let(::cancelPressLocked)
    }

    private fun cancelPressLocked(press: Press) {
        press.longRunnable?.let(press.handler::removeCallbacks)
        press.repeatRunnable?.let(press.handler::removeCallbacks)
    }

    private fun getCallbackHandler(service: InputMethodService): Handler = synchronized(lock) {
        callbackHandler ?: Handler(service.mainLooper).also {
            callbackHandler = it
        }
    }

    private fun edgeKeyCode(volumeKeyCode: Int, mode: CursorControlMode): Int {
        val moveLeft = if (volumeKeyCode == KeyEvent.KEYCODE_VOLUME_UP) {
            mode == CursorControlMode.VOLUME_UP_LEFT
        } else {
            mode == CursorControlMode.VOLUME_UP_RIGHT
        }
        return if (moveLeft) KeyEvent.KEYCODE_MOVE_HOME else KeyEvent.KEYCODE_MOVE_END
    }
}

internal object SideKeyModule {
    private const val TAG = "CustomSideButtonFunctions"
    private var installed = false

    fun install(lpparam: PackageHookParam) {
        if (installed) return
        installed = true

        val controller = SideKeyController()
        val actionExecutor = ActionExecutor()
        val sideGate = LegacySideEventGate()
        RawCameraSlideObserver.start(controller)
        val volumeBridge by lazy { VolumePolicyBridge() }
        // Oplus routes its hardware shortcut through this vendor strategy before AOSP policy.
        val cameraSlideBridge = lazy { CameraSlideActionBridge(controller) }
        val multiKeyBridge = MultiKeyPolicyBridge(controller)
        BridgeRuntimeStatus.update(RuntimeStatus.State.STARTING)
        val oplusHookInstalled = installOplusStrategyHook(lpparam, controller, actionExecutor, sideGate, cameraSlideBridge)
        val phoneHookInstalled = installPhoneWindowHook(
            lpparam,
            controller,
            actionExecutor,
            sideGate,
            volumeBridge = { volumeBridge },
            cameraSlideBridge = cameraSlideBridge,
            multiKeyBridge = multiKeyBridge,
            handleSideKey = !oplusHookInstalled
        )
        if (phoneHookInstalled) {
            BridgeRuntimeStatus.source("policy-relay", RuntimeStatus.SourceState.READY)
            BridgeRuntimeStatus.update(RuntimeStatus.State.RUNNING)
            MultiKeyRawReaders.start(multiKeyBridge)
        } else {
            BridgeRuntimeStatus.source("policy-relay", RuntimeStatus.SourceState.MISSING)
            BridgeRuntimeStatus.update(RuntimeStatus.State.STOPPED, RuntimeStatus.Reason.HOOK_UNAVAILABLE)
        }
        Handler(android.os.Looper.getMainLooper()).post {
            runCatching {
                val type = Class.forName("android.app.ActivityThread")
                val thread = type.getMethod("currentActivityThread").invoke(null)
                val context = type.getMethod("getSystemContext").invoke(thread) as? android.content.Context
                if (context != null) BridgeRuntimeStatus.install(context)
            }
        }
        // Register cursor handling after combination handling so configured media chords win over
        // the optional volume-key cursor feature.
        CursorControlController().install(lpparam)
        if (!oplusHookInstalled && !phoneHookInstalled) {
            XposedBridge.log("$TAG: framework key hook unavailable, starting raw input fallback")
            RawInputEventReader.start(controller, actionExecutor)
        }
    }

    private fun installOplusStrategyHook(
        lpparam: PackageHookParam,
        controller: SideKeyController,
        executor: ActionExecutor,
        sideGate: LegacySideEventGate,
        cameraSlideBridge: Lazy<CameraSlideActionBridge>
    ): Boolean {
        return try {
            val strategyClass = XposedHelpers.findClass(
                "com.android.server.policy.StrategyActionButtonKeyLaunchApp",
                lpparam.classLoader
            )
            val vendorReturn = returnType(strategyClass, "actionInterceptKeyBeforeQueueing",
                KeyEvent::class.java, Int::class.javaPrimitiveType!!, Int::class.javaPrimitiveType!!,
                Boolean::class.javaPrimitiveType!!, Boolean::class.javaPrimitiveType!!)
            // Returning null to a primitive boolean (or 0 to an unrelated type)
            // can break policy. Unknown signatures are deliberately not hooked.
            require(vendorReturn == Int::class.javaPrimitiveType || vendorReturn == Void.TYPE) {
                "unsupported vendor interception return type: $vendorReturn"
            }
            XposedHelpers.hookMethod(
                strategyClass,
                "actionInterceptKeyBeforeQueueing",
                KeyEvent::class.java,
                Int::class.javaPrimitiveType!!,
                Int::class.javaPrimitiveType!!,
                Boolean::class.javaPrimitiveType!!,
                Boolean::class.javaPrimitiveType!!,
                object : Hooker() {
                    override fun beforeHookedMethod(param: HookParam) {
                        val event = param.args[0] as? KeyEvent ?: return
                        val settings = SettingsReader.load()
                        // Passive evidence only: vendor strategy may see keys that do not reach AOSP policy.
                        GestureDiagnosticHook.logEvent("vendor-strategy", event, settings.diagnosticEnabled)
                        if (settings.diagnosticEnabled && com.slimenull.customsidebuttonfunctions.gesture.SystemDiagnosticProtocol.permittedKey(event.keyCode)) {
                            runCatching { SystemDiagnosticRelay.observe(resolveContext(param.thisObject), "vendor-strategy", event, true) }
                        }
                        if (settings.cameraSlideActionsEnabled || cameraSlideBridge.isInitialized()) {
                            runCatching { cameraSlideBridge.value.observe(resolveContext(param.thisObject), event, settings,
                                (param.args[4] as? Boolean) == true) }
                                .onFailure { XposedBridge.log("KeyLab slide hook failed: ${it.javaClass.simpleName}") }
                        }
                        val token = token(event)
                        val candidate = SettingsReader.matches(event, settings)
                        if (!candidate && !sideGate.isTracked(token)) {
                            if (!settings.enabled || settings.operationMode == OperationMode.DISABLED) controller.cancel()
                            return
                        }
                        // An absent vendor flag is unknown, never assumed interactive.
                        val interactive = (param.args[4] as? Boolean) ?: false
                        val vendorDown = param.args[3] as? Boolean
                        val consistent = vendorDown != null &&
                            ((event.action == KeyEvent.ACTION_DOWN && vendorDown) || (event.action == KeyEvent.ACTION_UP && !vendorDown))
                        executor.updateStrategy(param.thisObject)
                        executor.updateContext(resolveContext(param.thisObject))
                        if (handleSideEvent(event, token, candidate, consistent, settings, interactive, controller, executor, sideGate)) {
                            param.setResult(if ((param.method as java.lang.reflect.Method).returnType == Int::class.javaPrimitiveType) 0 else null)
                        }
                    }
                }
            )
            XposedBridge.log("$TAG: hooked Oplus StrategyActionButtonKeyLaunchApp")
            true
        } catch (error: Throwable) {
            XposedBridge.log("$TAG: Oplus strategy hook unavailable: ${error.javaClass.simpleName}: ${error.message}")
            false
        }
    }

    private fun installPhoneWindowHook(
        lpparam: PackageHookParam,
        controller: SideKeyController,
        executor: ActionExecutor,
        sideGate: LegacySideEventGate,
        volumeBridge: () -> VolumePolicyBridge,
        cameraSlideBridge: Lazy<CameraSlideActionBridge>,
        multiKeyBridge: MultiKeyPolicyBridge,
        handleSideKey: Boolean
    ): Boolean {
        val classNames = listOf(
            "com.android.server.policy.PhoneWindowManager",
            "com.android.server.policy.PhoneWindowManagerExt"
        )
        val volumeRoutes = VolumeBridgeRoutePolicy()
        for (className in classNames) {
            try {
                val policyClass = XposedHelpers.findClass(className, lpparam.classLoader)
                require(returnType(policyClass, "interceptKeyBeforeQueueing", KeyEvent::class.java,
                    Int::class.javaPrimitiveType!!) == Int::class.javaPrimitiveType) {
                    "unsupported policy interception return type"
                }
                XposedHelpers.hookMethod(
                    policyClass,
                    "interceptKeyBeforeQueueing",
                    KeyEvent::class.java,
                    Int::class.javaPrimitiveType!!,
                    object : Hooker() {
                        override fun beforeHookedMethod(param: HookParam) {
                            val event = param.args[0] as? KeyEvent ?: return
                            resolveContext(param.thisObject)?.let { BridgeRuntimeStatus.install(it) }
                            // Never consume power for a side-key combination. Also cancel pending
                            // side actions when a system power/screenshot chord starts.
                            val policyFlags = param.args.getOrNull(1) as? Int
                            if (event.keyCode == KeyEvent.KEYCODE_POWER) {
                                // Update the passive power fence before remote-file I/O.
                                if (policyFlags != null) runCatching { volumeBridge().observe(event, policyFlags, false) }
                                multiKeyBridge.power(event)
                                controller.observePowerEvent(event)
                                if (event.action == KeyEvent.ACTION_DOWN) RawCameraSlideObserver.cancelOnPower()
                                if (event.action == KeyEvent.ACTION_DOWN && cameraSlideBridge.isInitialized())
                                    runCatching { cameraSlideBridge.value.cancelOnPower() }
                            }
                            val settings = SettingsReader.load()
                            synchronized(volumeRoutes) {
                                if (volumeRoutes.configure(settings)) {
                                    volumeBridge().cancelActions()
                                    multiKeyBridge.cancelActions()
                                }
                                if ((event.keyCode == KeyEvent.KEYCODE_VOLUME_UP || event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) && policyFlags != null) {
                                    val decision = volumeRoutes.observe(VolumeInputRouter.Edge(event.keyCode, event.scanCode,
                                        event.deviceId, event.source, event.action, event.repeatCount, event.flags,
                                        policyFlags, event.eventTime, event.downTime))
                                    if (decision.invalid) {
                                        volumeBridge().invalidRoute()
                                        multiKeyBridge.fail()
                                    } else when (decision.route) {
                                        VolumeBridgeRoutePolicy.Route.LEGACY -> runCatching { volumeBridge().observe(event, policyFlags, true) }
                                        VolumeBridgeRoutePolicy.Route.MULTI_KEY -> runCatching { multiKeyBridge.volume(event, policyFlags, true) }
                                        VolumeBridgeRoutePolicy.Route.NONE -> Unit
                                    }
                                }
                            }
                            GestureDiagnosticHook.logEvent("policy", event, settings.diagnosticEnabled)
                            if (settings.diagnosticEnabled && com.slimenull.customsidebuttonfunctions.gesture.SystemDiagnosticProtocol.permittedKey(event.keyCode)) {
                                runCatching { SystemDiagnosticRelay.observe(resolveContext(param.thisObject), "policy-relay", event, true) }
                            }
                            if (!settings.enabled || settings.operationMode == OperationMode.DISABLED) controller.cancel()
                            if (settings.enabled && settings.operationMode != OperationMode.DISABLED &&
                                controller.onAuxiliaryKeyEvent(event, executor)) {
                                param.setResult(0)
                                return
                            }
                            if (!handleSideKey) return
                            val token = token(event)
                            val candidate = SettingsReader.matches(event, settings)
                            if (!candidate && !sideGate.isTracked(token)) return
                            val context = runCatching {
                                XposedHelpers.getObjectField(param.thisObject, "mContext") as? android.content.Context
                            }.onXposedFailure("read policy context").getOrNull()
                            executor.updateContext(context)
                            if (handleSideEvent(event, token, candidate, true, settings, executor.isInteractive(), controller, executor, sideGate)) {
                                param.setResult(0)
                            }
                        }
                    }
                )
                XposedBridge.log("$TAG: hooked $className.interceptKeyBeforeQueueing")
                android.util.Log.i("KeyLabDiag", "framework policy hook installed: $className")
                return true
            } catch (error: Throwable) {
                XposedBridge.log("$TAG: cannot hook $className: ${error.javaClass.simpleName}: ${error.message}")
            }
        }
        return false
    }

    private fun returnType(clazz: Class<*>, name: String, vararg types: Class<*>): Class<*>? =
        generateSequence(clazz as Class<*>?) { it.superclass }
            .flatMap { it.declaredMethods.asSequence() }
            .firstOrNull { it.name == name && it.parameterTypes.contentEquals(types) }?.returnType

    private fun token(event: KeyEvent) = LegacySideEventGate.Token(event.deviceId, event.keyCode, event.scanCode, event.downTime)

    /** Retain DOWN ownership until its UP even when disabled/remapped mid-press. */
    private fun handleSideEvent(event: KeyEvent, token: LegacySideEventGate.Token, candidate: Boolean,
        sourceConsistent: Boolean, settings: AppSettings, interactive: Boolean,
        controller: SideKeyController, executor: ActionExecutor, gate: LegacySideEventGate): Boolean {
        val cancelled = event.flags and KeyEvent.FLAG_CANCELED != 0
        val eligible = !cancelled && sourceConsistent &&
            LegacySideCapturePolicy.mayStart(settings, interactive, controller.isPowerHeld())
        val decision = gate.decide(token, event.action, event.repeatCount, candidate, eligible)
        if (decision == LegacySideEventGate.Decision.PASS) return false
        // Ownership has already been decided. Even if the controller throws,
        // consume this edge and cancel pending work so the original target does not
        // receive only one edge of the pair. Never retry an action after an error.
        try {
            when (decision) {
                LegacySideEventGate.Decision.CAPTURE_START -> controller.onDown(settings, executor, interactive)
                LegacySideEventGate.Decision.CAPTURE_CONTINUE -> {
                    if (!settings.enabled || settings.operationMode == OperationMode.DISABLED || cancelled) controller.cancel()
                }
                LegacySideEventGate.Decision.CAPTURE_END -> {
                    if (cancelled || !settings.enabled || settings.operationMode == OperationMode.DISABLED) controller.cancel()
                    else controller.onUp(settings, executor, interactive)
                }
                LegacySideEventGate.Decision.PASS -> Unit
            }
        } catch (error: Throwable) {
            runCatching { controller.cancel() }
            runCatching { XposedBridge.log("$TAG: legacy side event failed: ${error.javaClass.simpleName}") }
        }
        return true
    }

    private fun resolveContext(instance: Any): android.content.Context? = runCatching {
        XposedHelpers.getObjectField(instance, "mContext") as? android.content.Context
    }.getOrNull() ?: runCatching {
        val activityThread = Class.forName("android.app.ActivityThread")
        val application = activityThread.getMethod("currentApplication").invoke(null) as? android.content.Context
        if (application != null) application else {
            // system_server need not have a current Application. Use the system
            // context if present; failure remains passive and never blocks a key.
            val thread = activityThread.getMethod("currentActivityThread").invoke(null)
                ?: return@runCatching null
            activityThread.getMethod("getSystemContext").invoke(thread) as? android.content.Context
        }
    }.getOrNull()
}
