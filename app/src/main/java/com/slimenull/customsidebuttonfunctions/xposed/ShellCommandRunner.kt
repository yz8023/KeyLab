package com.slimenull.customsidebuttonfunctions.xposed

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import com.slimenull.customsidebuttonfunctions.RootCommandTrampolineActivity
import com.slimenull.customsidebuttonfunctions.RootCommandReceiver
import com.slimenull.customsidebuttonfunctions.RootCommandService
import com.slimenull.customsidebuttonfunctions.onXposedFailure

/** Runs in the process that handled the side key; never blocks its input thread. */
internal object ShellCommandRunner {
    fun executeAsRoot(
        context: Context,
        command: String,
        showToast: Boolean = true,
        preferSu: Boolean = false
    ): Boolean {
        return executeViaActivity(context, command, showToast, preferSu)
    }

    fun executeViaReceiver(
        context: Context,
        command: String,
        showToast: Boolean = true,
        preferSu: Boolean = false
    ): Boolean {
        return runCatching {
            context.sendBroadcast(
                appIntent(RootCommandReceiver::class.java, RootCommandReceiver.ACTION, command, showToast, preferSu)
            )
            XposedBridge.log("CustomSideButtonFunctions: dispatched root command to app receiver")
            true
        }.onXposedFailure("receiver dispatch").getOrDefault(false)
    }

    fun executeViaService(
        context: Context,
        command: String,
        showToast: Boolean = true,
        preferSu: Boolean = false
    ): Boolean {
        return runCatching {
            val intent = appIntent(
                RootCommandService::class.java,
                RootCommandService.ACTION,
                command,
                showToast,
                preferSu
            )
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            XposedBridge.log("CustomSideButtonFunctions: dispatched root command to app service")
            true
        }.onXposedFailure("service dispatch").getOrDefault(false)
    }

    fun executeViaActivity(
        context: Context,
        command: String,
        showToast: Boolean = true,
        preferSu: Boolean = false
    ): Boolean {
        return runCatching {
            val intent = appIntent(
                RootCommandTrampolineActivity::class.java,
                RootCommandTrampolineActivity.ACTION,
                command,
                showToast,
                preferSu
            ).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            context.startActivity(intent)
            XposedBridge.log("CustomSideButtonFunctions: dispatched root command to app trampoline")
            true
        }.onXposedFailure("activity dispatch").getOrDefault(false)
    }

    private fun appIntent(
        component: Class<*>,
        action: String,
        command: String,
        showToast: Boolean,
        preferSu: Boolean
    ): Intent = Intent()
        .setComponent(ComponentName(PACKAGE, component.name))
        .setAction(action)
        .putExtra("command", command)
        .putExtra("show_toast", showToast)
        .putExtra("prefer_su", preferSu)

    private const val PACKAGE = "com.arena.sidekeylab"
}
