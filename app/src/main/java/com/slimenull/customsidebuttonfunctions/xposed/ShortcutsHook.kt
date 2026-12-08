package com.slimenull.customsidebuttonfunctions.xposed

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.slimenull.customsidebuttonfunctions.onXposedFailure
import io.github.libxposed.api.XposedInterface
import java.util.concurrent.atomic.AtomicBoolean

/** Copies a Xiaobu shortcut tag when the ColorOS shortcut editor opens one. */
internal object ShortcutsHook {
    private const val PACKAGE = "com.coloros.shortcuts"
    private val installed = AtomicBoolean(false)
    private val active = AtomicBoolean(false)
    @Volatile
    private var context: Context? = null

    fun install(lpparam: PackageHookParam) {
        if (lpparam.packageName != PACKAGE || !installed.compareAndSet(false, true)) return
        val handles = mutableListOf<XposedInterface.HookHandle>()
        runCatching {
            val shortcutClass = XposedHelpers.findClass(
                "com.coloros.shortcuts.framework.db.entity.Shortcut",
                lpparam.classLoader
            )
            val ownerClass = XposedHelpers.findClass("k8.a", lpparam.classLoader)
            val shortcutMethod = ShortcutMethodMatcher.resolve(ownerClass, shortcutClass)
            XposedBridge.log("CustomSideButtonFunctions: shortcuts resolved ${shortcutMethod.toGenericString()}")
            val mainActivity = XposedHelpers.findClass(
                "com.coloros.shortcuts.ui.MainActivity",
                lpparam.classLoader
            )
            val contextMethod = generateSequence(mainActivity) { it.superclass }
                .mapNotNull { type ->
                    type.declaredMethods.singleOrNull {
                        it.name == "onCreate" && it.returnType == Void.TYPE &&
                            it.parameterTypes.contentEquals(arrayOf(Bundle::class.java))
                    }
                }.firstOrNull() ?: error("shortcuts context onCreate(Bundle) not found")
            val api = XposedRuntime.api ?: error("Xposed API is not bound")
            val contextCallback = object : Hooker() {
                override fun afterHookedMethod(param: HookParam) {
                    if (!active.get() || !mainActivity.isInstance(param.thisObject)) return
                    val activity = param.thisObject as? Context ?: return
                    context = activity.applicationContext ?: activity
                    XposedBridge.log("CustomSideButtonFunctions: shortcuts context captured")
                }
            }
            handles += api.hook(contextMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain -> Hooker.HookParam(chain).invoke(contextCallback) }
            val shortcutCallback = object : Hooker() {
                override fun beforeHookedMethod(param: HookParam) {
                    if (!active.get()) return
                    val shortcut = param.args[0] ?: return
                    runCatching {
                        val tag = XposedHelpers.getObjectField(shortcut, "tag") as? String
                        val description = XposedHelpers.getObjectField(shortcut, "des") as? String
                        XposedBridge.log("CustomSideButtonFunctions: shortcut des=$description tag=$tag")
                        if (!tag.isNullOrBlank()) copyToClipboard(tag)
                    }.onXposedFailure("read shortcut")
                }
            }
            // Register the resolved Method directly so helper lookup cannot select another overload.
            handles += api.hook(shortcutMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain -> Hooker.HookParam(chain).invoke(shortcutCallback) }
            active.set(true)
            XposedBridge.log("CustomSideButtonFunctions: shortcuts hooks installed")
        }.onFailure {
            active.set(false)
            context = null
            handles.asReversed().forEach { handle ->
                runCatching { handle.unhook() }.onXposedFailure("rollback shortcuts hook")
            }
        }.onXposedFailure("install shortcuts hooks; shortcuts disabled")
    }

    private fun copyToClipboard(tag: String) {
        val currentContext = context ?: return
        Handler(Looper.getMainLooper()).post {
            runCatching {
                val clipboard = currentContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Shortcut Tag", tag))
                Toast.makeText(currentContext, "Shortcut ID copied to clipboard", Toast.LENGTH_LONG).show()
                XposedBridge.log("CustomSideButtonFunctions: shortcut tag copied")
            }.onXposedFailure("copy shortcut tag to clipboard")
        }
    }
}
