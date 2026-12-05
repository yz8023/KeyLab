package com.slimenull.customsidebuttonfunctions.xposed

import android.view.KeyEvent

/**
 * Passive diagnostics only. This build targets the exact com.oplus.gesture
 * class found in PLG110_16.0.8.301. Obfuscated names can change after an OTA.
 * It never changes the callback result and never registers a new observer.
 */
internal object GestureDiagnosticHook {
    private var installed = false

    fun install(classLoader: ClassLoader) {
        if (installed) return
        installed = true
        runCatching {
            XposedHelpers.hookMethod(
                "k8.o\$a", classLoader, "onKeyEvent", KeyEvent::class.java,
                object : Hooker() {
                    override fun beforeHookedMethod(param: HookParam) {
                        runCatching {
                            val event = param.args.getOrNull(0) as? KeyEvent ?: return
                            logEvent("oplus-observer", event, SettingsReader.load().diagnosticEnabled)
                        }.onFailure { XposedBridge.log("KeyLabDiag: observer diagnostic failed: ${it.javaClass.simpleName}") }
                    }
                }
            )
            XposedBridge.log("KeyLabDiag: passive gesture observer hook installed")
            android.util.Log.i("KeyLabDiag", "gesture observer hook installed")
        }.onFailure {
            XposedBridge.log("KeyLabDiag: gesture observer unavailable: ${it.javaClass.simpleName}: ${it.message}")
            android.util.Log.w("KeyLabDiag", "gesture observer hook unavailable: ${it.javaClass.simpleName}")
        }
    }

    fun logEvent(source: String, event: KeyEvent, enabled: Boolean) {
        if (!enabled || event.repeatCount != 0) return
        val keyCode = event.keyCode
        // Do not record alphabetic, numeric or other printable text keys.
        // Vendor non-printing key codes are not known ahead of time on this ROM.
        if (runCatching { event.isPrintingKey }.getOrDefault(true)) return
        if (event.action != KeyEvent.ACTION_DOWN && event.action != KeyEvent.ACTION_UP) return
        android.util.Log.i(
            "KeyLabDiag",
            "source=$source keyCode=$keyCode scanCode=${event.scanCode} " +
                "action=${event.action} repeat=${event.repeatCount} time=${event.eventTime} " +
                "downTime=${event.downTime} deviceId=${event.deviceId} inputSource=${event.source} flags=${event.flags}"
        )
    }
}
