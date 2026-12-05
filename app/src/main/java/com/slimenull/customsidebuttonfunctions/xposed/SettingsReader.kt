package com.slimenull.customsidebuttonfunctions.xposed

import android.os.ParcelFileDescriptor
import android.os.Build
import com.slimenull.customsidebuttonfunctions.gesture.CameraNativeInputPolicy
import com.slimenull.customsidebuttonfunctions.data.SettingsStore
import com.slimenull.customsidebuttonfunctions.data.RemoteSettingsCodec
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import android.view.KeyEvent
import java.io.FileNotFoundException
import io.github.libxposed.api.XposedInterface

internal object SettingsReader {
    @Volatile
    private var api: XposedInterface? = null
    fun bind(value: XposedInterface) {
        api = value
    }

    /** An unreadable or invalid snapshot must not keep remapping on from a stale cache. */
    fun load(): AppSettings = loadFreshOrNull() ?: AppSettings()

    /** A failure is explicitly unavailable; never substitute a stale enabled snapshot. */
    fun loadFreshOrNull(): AppSettings? = readRemote()

    private fun readRemote(): AppSettings? {
        val module = api ?: return null
        return try {
            val descriptor = module.openRemoteFile(SettingsStore.REMOTE_FILE_NAME)
            if (descriptor.statSize <= 0L || descriptor.statSize > RemoteSettingsCodec.MAX_BYTES) {
                descriptor.close()
                null
            } else {
                ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { input ->
                    RemoteSettingsCodec.read(input)
                }
            }
        } catch (_: FileNotFoundException) {
            null
        } catch (error: Throwable) {
            XposedBridge.log("CustomSideButtonFunctions: load remote settings file failed: ${error.message}")
            XposedBridge.log(error)
            null
        }
    }

    fun peekKeyCode(): Int = load().keyCode

    /** Vendor buttons often expose the Linux BTN_TRIGGER_HAPPY value as scanCode, not keyCode. */
    fun matches(event: KeyEvent): Boolean {
        return matches(event, load())
    }

    fun matches(event: KeyEvent, settings: AppSettings): Boolean {
        // The explicitly opted-in passive multi-key route replaces old side-key ownership.
        if (settings.multiKeyActionsEnabled && Build.MODEL == "PLG110" && Build.VERSION.SDK_INT == 36) return false
        if (CameraNativeInputPolicy.preserveKeyEvent(Build.MODEL, Build.VERSION.SDK_INT, event.keyCode, event.scanCode)) return false
        return com.slimenull.customsidebuttonfunctions.gesture.KeySafetyPolicy.matches(
            settings.keyCode, event.keyCode, event.scanCode
        )
    }
}
