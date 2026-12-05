package com.slimenull.customsidebuttonfunctions.xposed

import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.PowerManager
import com.slimenull.customsidebuttonfunctions.model.AppSettings

/** Experimental vendor call; must run off the policy/input thread, never launches an Activity. */
internal object CurrentTaskWindowAction {
    fun request(context: Context, expectedSettings: AppSettings): TaskWindowGuard.Result {
        val backend = try {
            val type = Class.forName("android.app.OplusActivityTaskManager")
            val instance = type.getMethod("getInstance").invoke(null) ?: return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
            val method = type.getMethod("toggleFlexibleWindow", IBinder::class.java,
                Int::class.javaPrimitiveType, Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
            if (method.returnType != Boolean::class.javaPrimitiveType) return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
            TaskWindowGuard.Backend { target, enterSmall ->
                // A changed/unreadable snapshot means do not mutate a task. The global
                // legacy wake flag is irrelevant to the foreground task transition.
                val latest = SettingsReader.loadFreshOrNull() ?: return@Backend false
                if (!latest.enabled || latest.copy(wakeScreenWhenOff = expectedSettings.wakeScreenWhenOff) != expectedSettings)
                    return@Backend false
                // Remote-file I/O may take time: identify the same eligible task again
                // immediately before dispatch. This narrows, but cannot eliminate, races.
                if (!TaskWindowGuard.stillMatches(target, snapshot(context))) return@Backend false
                val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return@Backend false
                val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@Backend false
                if (!power.isInteractive || keyguard.isKeyguardLocked) return@Backend false
                // Firmware's wrapper accepts a nullable token, but whether the server
                // accepts null+taskId is not verified. A false/throw is not retried.
                method.invoke(instance, null, target.taskId, true, enterSmall) as? Boolean ?: false
            }
        } catch (_: Throwable) {
            return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
        }
        val outcome = TaskWindowGuard.requestWithTarget({ snapshot(context) }, backend)
        if (outcome.result != TaskWindowGuard.Result.REQUESTED) return outcome.result
        val target = outcome.requestedTarget ?: return TaskWindowGuard.Result.REQUESTED
        // Read-only verification of the *same task* after the vendor animation.
        // The call runs on the single window worker, never the input/policy thread.
        // Missing, invisible or changed foreground snapshots are not success. A
        // request is never repeated, even when verification times out.
        repeat(16) { attempt ->
            val current = try { snapshot(context) } catch (_: Exception) { null }
            if (TaskWindowGuard.transitionObserved(target, current)) return TaskWindowGuard.Result.VERIFIED
            if (attempt != 15) try { Thread.sleep(100) } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return TaskWindowGuard.Result.REQUESTED
            }
        }
        return TaskWindowGuard.Result.REQUESTED
    }

    private fun snapshot(context: Context): TaskWindowGuard.Snapshot? {
        // Without this privileged permission getRunningTasks may silently return only
        // a restricted subset, which is not enough to identify the foreground task.
        if (context.checkSelfPermission("android.permission.REAL_GET_TASKS") != PackageManager.PERMISSION_GRANTED) return null
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName ?: return null
        @Suppress("DEPRECATION")
        val task = manager.getRunningTasks(1).firstOrNull() ?: return null
        if (!task.isRunning) return null
        val component = task.topActivity ?: return null
        val pkg = component.packageName
        val excluded = pkg == home || pkg in setOf("android", "com.android.systemui", "com.android.launcher", "com.oplus.launcher", "com.arena.sidekeylab")
        val configuration = field(task, "configuration") ?: return null
        val windowConfig = field(configuration, "windowConfiguration") ?: return null
        val mode = (windowConfig.javaClass.getMethod("getWindowingMode").invoke(windowConfig) as? Int) ?: return null
        val activityType = (windowConfig.javaClass.getMethod("getActivityType").invoke(windowConfig) as? Int) ?: return null
        val displayId = (field(task, "displayId") as? Int) ?: return null
        val userId = (field(task, "userId") as? Int) ?: return null
        val currentUser = (ActivityManager::class.java.getMethod("getCurrentUser").invoke(null) as? Int) ?: return null
        val supports = (field(task, "supportsMultiWindow") as? Boolean) ?: return null
        val visible = (task.javaClass.getMethod("isVisible").invoke(task) as? Boolean) ?: return null
        return TaskWindowGuard.Snapshot(task.taskId, userId, currentUser, displayId, activityType, mode,
            component.flattenToShortString(), visible, power.isInteractive, !keyguard.isKeyguardLocked, excluded, supports)
    }

    private fun field(target: Any, name: String): Any? {
        var type: Class<*>? = target.javaClass
        while (type != null) {
            try {
                return type.getDeclaredField(name).also { it.isAccessible = true }.get(target)
            } catch (_: NoSuchFieldException) { type = type.superclass }
        }
        return null
    }
}
