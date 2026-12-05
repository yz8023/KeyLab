package com.slimenull.customsidebuttonfunctions.xposed

import android.annotation.TargetApi
import android.app.ActivityManager
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.graphics.Rect
import android.view.WindowInsets
import android.view.WindowManager
import com.slimenull.customsidebuttonfunctions.gesture.FloatingWindowBounds
import android.os.IBinder
import android.os.PowerManager
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings

/** Experimental vendor call; must run off the policy/input thread, never launches an Activity. */
internal object CurrentTaskWindowAction {
    fun request(context: Context, expectedSettings: AppSettings, custom: CustomActionSettings, restoreVisibleSmall: Boolean = false): TaskWindowGuard.Result {
        val probe: () -> TaskWindowGuard.Snapshot? = { if (restoreVisibleSmall) uniqueVisibleSmall(context) else snapshot(context) }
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
                if (!TaskWindowGuard.stillMatches(target, probe())) return@Backend false
                val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return@Backend false
                val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@Backend false
                if (!power.isInteractive || keyguard.isKeyguardLocked) return@Backend false
                // Firmware's wrapper accepts a nullable token, but whether the server
                // accepts null+taskId is not verified. A false/throw is not retried.
                if (enterSmall && custom.windowBoundsEnabled) {
                    if (Build.VERSION.SDK_INT < 30 || Build.MODEL != "PLG110" || Build.VERSION.SDK_INT != 36) return@Backend false
                    val bounds = planBounds(context, custom) ?: return@Backend false
                    val start = type.getMethod("startFlexibleWindowForRecentTasks", Int::class.javaPrimitiveType, Rect::class.java)
                    if (start.returnType != Boolean::class.javaPrimitiveType) return@Backend false
                    if (!TaskWindowGuard.stillMatches(target, probe()) || !power.isInteractive || keyguard.isKeyguardLocked) return@Backend false
                    start.invoke(instance, target.taskId, bounds) as? Boolean ?: false
                } else if (!enterSmall && restoreVisibleSmall) {
                    // Separate native FULL event; no fallback/retry if it throws.
                    val fullEvent = type.getMethod("notifyFlexibleTaskEvent", Int::class.javaPrimitiveType,
                        Int::class.javaPrimitiveType, Bundle::class.java)
                    if (!TaskWindowGuard.stillMatches(target, probe())) return@Backend false
                    fullEvent.invoke(instance, target.taskId, 2001, Bundle()); true
                } else method.invoke(instance, null, target.taskId, true, enterSmall) as? Boolean ?: false
            }
        } catch (_: Throwable) {
            return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
        }
        val outcome = TaskWindowGuard.requestWithTarget({ probe() }, backend)
        if (outcome.result != TaskWindowGuard.Result.REQUESTED) return outcome.result
        val target = outcome.requestedTarget ?: return TaskWindowGuard.Result.REQUESTED
        // Read-only verification of the *same task* after the vendor animation.
        // The call runs on the single window worker, never the input/policy thread.
        // Missing, invisible or changed foreground snapshots are not success. A
        // request is never repeated, even when verification times out.
        repeat(16) { attempt ->
            val current = try { if (restoreVisibleSmall) snapshotById(context, target.taskId) else snapshot(context) } catch (_: Exception) { null }
            if (TaskWindowGuard.transitionObserved(target, current)) return TaskWindowGuard.Result.VERIFIED
            if (attempt != 15) try { Thread.sleep(100) } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                return TaskWindowGuard.Result.REQUESTED
            }
        }
        return TaskWindowGuard.Result.REQUESTED
    }

    /** Native MINI event is not known to equal edge stashing on this firmware. */
    fun minimizeSmall(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        var invoked=false
        try {
            val target=uniqueVisibleSmall(context) ?: return TaskWindowSwapGuard.Result.UNSAFE
            val fresh=SettingsReader.loadFreshOrNull() ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!fresh.enabled || fresh.copy(wakeScreenWhenOff=expected.wakeScreenWhenOff)!=expected ||
                !TaskWindowGuard.stillMatches(target,uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val type=Class.forName("android.app.OplusActivityTaskManager")
            val instance=type.getMethod("getInstance").invoke(null) ?: return TaskWindowSwapGuard.Result.UNSAFE
            val notify=type.getMethod("notifyFlexibleTaskEvent",Int::class.javaPrimitiveType,Int::class.javaPrimitiveType,Bundle::class.java)
            val power=context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            val keyguard=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!power.isInteractive || keyguard.isKeyguardLocked || !TaskWindowGuard.stillMatches(target,uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            invoked=true
            notify.invoke(instance,target.taskId,2002,Bundle())
            // Void event acknowledgement is not confirmation of the visual edge state.
            return TaskWindowSwapGuard.Result.PARTIAL
        } catch (_: Throwable) { return if(invoked) TaskWindowSwapGuard.Result.PARTIAL else TaskWindowSwapGuard.Result.FAILED }
    }

    /** Request only a guarded task reorder; acceptance does not imply visibility changed. */
    fun hideSmallInBackground(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        var invoked = false
        try {
            if (Build.VERSION.SDK_INT < 31) return TaskWindowSwapGuard.Result.UNSAFE
            val target = uniqueVisibleSmall(context) ?: return TaskWindowSwapGuard.Result.UNSAFE
            val fresh = SettingsReader.loadFreshOrNull() ?: return TaskWindowSwapGuard.Result.UNSAFE
            if (!fresh.enabled || fresh.copy(wakeScreenWhenOff=expected.wakeScreenWhenOff) != expected ||
                !TaskWindowGuard.stillMatches(target, uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val tasks=taskList(context,128) ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(tasks.size>=128) return TaskWindowSwapGuard.Result.UNSAFE
            val task=tasks.singleOrNull { it.taskId==target.taskId && it.isRunning } ?: return TaskWindowSwapGuard.Result.CHANGED
            val token=field(task,"token") ?: return TaskWindowSwapGuard.Result.UNSAFE
            val tokenClass=Class.forName("android.window.WindowContainerToken")
            if(!tokenClass.isInstance(token)) return TaskWindowSwapGuard.Result.UNSAFE
            val txClass=Class.forName("android.window.WindowContainerTransaction")
            val organizerClass=Class.forName("android.window.WindowOrganizer")
            val tx=txClass.getDeclaredConstructor().newInstance()
            txClass.getMethod("reorder",tokenClass,Boolean::class.javaPrimitiveType).invoke(tx,token,false)
            val organizer=organizerClass.getDeclaredConstructor().newInstance()
            val apply=organizerClass.getMethod("applyTransaction",txClass)
            if(!TaskWindowGuard.stillMatches(target, uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val power=context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            val keyguard=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!power.isInteractive || keyguard.isKeyguardLocked) return TaskWindowSwapGuard.Result.UNSAFE
            invoked=true
            apply.invoke(organizer,tx)
            repeat(16) { n ->
                val current=snapshotById(context,target.taskId)
                if(current!=null && current.taskId==target.taskId && current.userId==target.userId &&
                    current.component==target.component && !current.visible) return TaskWindowSwapGuard.Result.VERIFIED
                if(n!=15) Thread.sleep(100)
            }
            return TaskWindowSwapGuard.Result.PARTIAL
        } catch (_: Throwable) { return if(invoked) TaskWindowSwapGuard.Result.PARTIAL else TaskWindowSwapGuard.Result.FAILED }
    }

    /** Two independent vendor calls, never treated as atomic and never retried. */
    fun swap(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        fun readPair(): TaskWindowSwapGuard.Pair? {
            val tasks = taskList(context, 128) ?: return null
            if (tasks.size >= 128) return null
            val candidates = mutableListOf<TaskWindowGuard.Snapshot>()
            for (task in tasks) {
                if (!task.isRunning) continue
                val config = field(task, "configuration") ?: return null
                val windowConfig = field(config, "windowConfiguration") ?: return null
                val mode = (windowConfig.javaClass.getMethod("getWindowingMode").invoke(windowConfig) as? Int) ?: return null
                if (mode != 1 && mode != 100) continue
                val visible = (task.javaClass.getMethod("isVisible").invoke(task) as? Boolean) ?: return null
                if (!visible) continue
                val snap = snapshotTask(context, task) ?: return null
                if (TaskWindowGuard.stillMatches(snap, snap)) candidates.add(snap)
            }
            val small = candidates.filter { it.windowMode == 100 }
            val full = candidates.filter { it.windowMode == 1 }
            return if (small.size == 1 && full.size == 1) TaskWindowSwapGuard.Pair(small.single(), full.single()) else null
        }
        return TaskWindowSwapGuard.swap({ readPair() }, { id -> snapshotById(context, id) }, backend@{ target, enterSmall ->
            val fresh = SettingsReader.loadFreshOrNull() ?: return@backend false
            if (!fresh.enabled || fresh.copy(wakeScreenWhenOff = expected.wakeScreenWhenOff) != expected) return@backend false
            if (!TaskWindowGuard.stillMatches(target, snapshotById(context, target.taskId))) return@backend false
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return@backend false
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return@backend false
            if (!power.isInteractive || keyguard.isKeyguardLocked) return@backend false
            val type = Class.forName("android.app.OplusActivityTaskManager")
            val instance = type.getMethod("getInstance").invoke(null) ?: return@backend false
            val method = type.getMethod("toggleFlexibleWindow", IBinder::class.java, Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType)
            if (method.returnType != Boolean::class.javaPrimitiveType) return@backend false
            method.invoke(instance, null, target.taskId, true, enterSmall) as? Boolean ?: false
        }, { previous ->
            var observed = false
            for (attempt in 0 until 16) {
                if (TaskWindowGuard.transitionObserved(previous, snapshotById(context, previous.taskId))) { observed = true; break }
                if (attempt != 15) Thread.sleep(100)
            }
            observed
        })
    }

    @TargetApi(30)
    private fun planBounds(context: Context, custom: CustomActionSettings): Rect? {
        return try {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return null
            val m = wm.maximumWindowMetrics
            val r = m.bounds
            val i = m.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val safe = FloatingWindowBounds.Rect(r.left+i.left,r.top+i.top,r.right-i.right,r.bottom-i.bottom)
            val result = FloatingWindowBounds.plan(safe,FloatingWindowBounds.Size.CUSTOM,FloatingWindowBounds.Position.CUSTOM,
                custom.windowWidthPercent,custom.windowHeightPercent,custom.windowXPercent,custom.windowYPercent,1,1) ?: return null
            Rect(result.left,result.top,result.right,result.bottom)
        } catch (_: Throwable) { null }
    }

    private fun taskList(context: Context, limit: Int): List<ActivityManager.RunningTaskInfo>? {
        if (context.checkSelfPermission("android.permission.REAL_GET_TASKS") != PackageManager.PERMISSION_GRANTED) return null
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return null
        @Suppress("DEPRECATION")
        return manager.getRunningTasks(limit)
    }
    private fun snapshot(context: Context): TaskWindowGuard.Snapshot? {
        val task = taskList(context, 1)?.firstOrNull() ?: return null
        return snapshotTask(context, task)
    }
    private fun uniqueVisibleSmall(context: Context): TaskWindowGuard.Snapshot? {
        val tasks = taskList(context, 128) ?: return null
        if (tasks.size >= 128) return null
        val candidates = mutableListOf<TaskWindowGuard.Snapshot>()
        for (task in tasks) {
            if (!task.isRunning) continue
            // If eligibility is unknowable, refuse to assume uniqueness.
            val config = field(task, "configuration") ?: return null
            val windowConfig = field(config, "windowConfiguration") ?: return null
            val mode = (windowConfig.javaClass.getMethod("getWindowingMode").invoke(windowConfig) as? Int) ?: return null
            if (mode != 100) continue
            val visible = (task.javaClass.getMethod("isVisible").invoke(task) as? Boolean) ?: return null
            if (visible) candidates.add(snapshotTask(context, task) ?: return null)
        }
        return TaskWindowGuard.uniqueVisibleSmall(candidates)
    }
    private fun snapshotById(context: Context, taskId: Int): TaskWindowGuard.Snapshot? {
        val tasks = taskList(context, 128) ?: return null
        if (tasks.size >= 128) return null
        val matches = tasks.filter { it.taskId == taskId && it.isRunning }
        return if (matches.size == 1) snapshotTask(context, matches.single()) else null
    }
    private fun snapshotTask(context: Context, task: ActivityManager.RunningTaskInfo): TaskWindowGuard.Snapshot? {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName ?: return null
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
