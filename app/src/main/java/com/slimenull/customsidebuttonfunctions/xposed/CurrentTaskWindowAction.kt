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
import android.os.SystemClock
import android.util.Log
import com.slimenull.customsidebuttonfunctions.model.AppSettings
import com.slimenull.customsidebuttonfunctions.model.CustomActionSettings

/** Experimental vendor call; must run off the policy/input thread, never launches an Activity. */
internal object CurrentTaskWindowAction {
    private data class HiddenTask(val record: HiddenTaskWindowGuard.Record)
    private data class TaskIdentity(val snapshot: TaskWindowGuard.Snapshot, val token: Any)
    @Volatile private var hiddenTask: HiddenTask? = null

    private class Trace(val action: String) {
        private val id = SystemClock.elapsedRealtimeNanos()
        var stage = "select"
        fun log(detail: String, error: Throwable? = null) {
            val cause = if (error is java.lang.reflect.InvocationTargetException) error.targetException else error
            val text = "window_stage request=$id action=$action stage=$stage $detail" +
                (cause?.let { " error=${it.javaClass.name} message=${it.message}" } ?: "")
            XposedBridge.log(text)
            Log.i("KeyLabDiag", text, cause)
            if (cause != null) XposedBridge.log(cause)
        }
    }

    private fun transaction(identity: TaskIdentity, fullscreen: Boolean, onTop: Boolean): TaskWindowRequestMethod.Prepared {
        check(Build.VERSION.SDK_INT >= 31) { "WCT requires API 31" }
        return TaskWindowRequestMethod.transaction(Class.forName("android.window.WindowContainerTransaction"),
            Class.forName("android.window.WindowOrganizer"), Class.forName("android.window.WindowContainerToken"),
            Rect::class.java, identity.token, fullscreen, onTop)
    }

    private fun dispatch(context: Context, expected: AppSettings, target: TaskWindowGuard.Snapshot,
                         enterSmall: Boolean, custom: CustomActionSettings, trace: Trace,
                         allowHidden: Boolean = false): Boolean {
        trace.stage = "prepare"
        val current = snapshotById(context, target.taskId)
        if (!TaskWindowGuard.inMode(target, current, target.windowMode, !allowHidden) ||
            (enterSmall && current?.supportsMultiWindow != true))
            throw TaskWindowGuard.Aborted(TaskWindowGuard.Result.TARGET_CHANGED, "target changed before prepare")
        val prepared = try {
            if (!enterSmall) {
                val identity = taskIdentity(context, target.taskId)
                    ?: throw IllegalStateException("container token unavailable")
                if (!TaskWindowGuard.sameIdentity(target, identity.snapshot))
                    throw TaskWindowGuard.Aborted(TaskWindowGuard.Result.TARGET_CHANGED, "container changed")
                transaction(identity, fullscreen = true, onTop = true)
            } else {
                val bounds = if (custom.windowBoundsEnabled) {
                    check(Build.VERSION.SDK_INT >= 30 && Build.MODEL == "PLG110" && Build.VERSION.SDK_INT == 36) {
                        "custom bounds capability unverified on this device"
                    }
                    planBounds(context, custom) ?: throw IllegalStateException("bounds unavailable")
                } else null
                val type = Class.forName("android.app.OplusActivityTaskManager")
                val instance = type.getMethod("getInstance").invoke(null) ?: error("vendor service unavailable")
                TaskWindowRequestMethod.entry(type, instance, target.taskId, bounds, IBinder::class.java, Rect::class.java)
            }
        } catch (error: TaskWindowGuard.Aborted) { throw error }
        catch (error: Throwable) {
            trace.log("task=${target.taskId} capability_unavailable", error)
            throw TaskWindowGuard.Aborted(TaskWindowGuard.Result.SERVICE_UNAVAILABLE, "prepare failed")
        }
        trace.stage = "revalidate"
        if (!settingsMatch(expected))
            throw TaskWindowGuard.Aborted(TaskWindowGuard.Result.TARGET_CHANGED, "settings changed")
        val latest = snapshotById(context, target.taskId)
        if (!TaskWindowGuard.inMode(target, latest, target.windowMode, !allowHidden) ||
            (enterSmall && latest?.supportsMultiWindow != true))
            throw TaskWindowGuard.Aborted(TaskWindowGuard.Result.TARGET_CHANGED, "settings or target changed")
        trace.stage = "dispatch"
        trace.log("task=${target.taskId} from=${target.windowMode} to=${if (enterSmall) 100 else 1} api=${prepared.method.toGenericString()}")
        try {
            val ack = prepared.invoke()
            trace.log("task=${target.taskId} ack=$ack")
            return ack != TaskWindowRequestMethod.Ack.REJECTED
        } catch (error: Throwable) {
            trace.log("task=${target.taskId} attempted=${prepared.attempted()}", error)
            throw error
        }
    }

    fun request(context: Context, expectedSettings: AppSettings, custom: CustomActionSettings, restoreVisibleSmall: Boolean = false): TaskWindowGuard.Result {
        val trace = Trace(if (restoreVisibleSmall) "restore" else "toggle")
        try {
            if (restoreVisibleSmall) {
                val visible = visibleSmallCandidates(context) ?: return TaskWindowGuard.Result.UNSAFE_OR_UNSUPPORTED
                if (visible.isEmpty()) return restoreHidden(context, expectedSettings)
            }
            val outcome = TaskWindowGuard.requestWithTarget(
                { if (restoreVisibleSmall) uniqueVisibleSmall(context) else snapshot(context) },
                { target, enterSmall -> dispatch(context, expectedSettings, target, enterSmall, custom, trace) })
            trace.stage = "verify"
            outcome.error?.let { trace.log("result=${outcome.result}", it) }
            val result = TaskWindowGuard.verify(outcome, { id ->
                snapshotById(context, id).also { trace.log("task=$id mode=${it?.windowMode} visible=${it?.visible}") }
            }, { Thread.sleep(100) }, 21)
            trace.log("result=$result")
            return result
        } catch (error: Throwable) {
            trace.log("request_failed", error)
            if (error is InterruptedException) Thread.currentThread().interrupt()
            return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
        }
    }

    /** Native MINI event is not known to equal edge stashing on this firmware. */
    fun minimizeSmall(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        val trace = Trace("mini")
        var invoked=false
        try {
            val target=uniqueVisibleSmall(context) ?: run {
                trace.log("result=UNSAFE unique_visible_small_unavailable")
                return TaskWindowSwapGuard.Result.UNSAFE
            }
            val fresh=SettingsReader.loadFreshOrNull() ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!fresh.enabled || fresh.copy(wakeScreenWhenOff=expected.wakeScreenWhenOff)!=expected ||
                !TaskWindowGuard.stillMatches(target,uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val type=Class.forName("android.app.OplusActivityTaskManager")
            val instance=type.getMethod("getInstance").invoke(null) ?: return TaskWindowSwapGuard.Result.UNSAFE
            trace.stage = "prepare"
            val prepared = TaskWindowRequestMethod.mini(type, instance, target.taskId, Bundle(), Bundle::class.java)
            val power=context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            val keyguard=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!power.isInteractive || keyguard.isKeyguardLocked || !settingsMatch(expected) ||
                !TaskWindowGuard.stillMatches(target,uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            invoked=true
            trace.stage = "dispatch"
            trace.log("task=${target.taskId} event=2002 semantics_unverified api=${prepared.method.toGenericString()}")
            val ack = prepared.invoke()
            trace.log("task=${target.taskId} event=2002 ack=$ack")
            trace.stage = "observe"
            val current = try { snapshotById(context, target.taskId) }
                catch (error: Exception) {
                    if (error is InterruptedException) throw error
                    trace.log("task=${target.taskId} read_failed ack=$ack", error)
                    null
                }
            trace.log("task=${target.taskId} mode=${current?.windowMode} visible=${current?.visible} mini_shape_unverified")
            return if (ack == TaskWindowRequestMethod.Ack.REJECTED) TaskWindowSwapGuard.Result.FIRST_REJECTED
                else TaskWindowSwapGuard.Result.SENT_UNVERIFIED
        } catch (error: Throwable) {
            trace.log("attempted=$invoked", error)
            if (error is InterruptedException) Thread.currentThread().interrupt()
            return if(invoked) TaskWindowSwapGuard.Result.UNKNOWN else TaskWindowSwapGuard.Result.FAILED
        }
    }

    /** Force-hide and lower the exact container, then observe visibility separately. */
    fun hideSmallInBackground(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        var invoked = false
        var unknown = false
        var rejected = false
        val trace = Trace("hide")
        try {
            if (Build.VERSION.SDK_INT < 31) return TaskWindowSwapGuard.Result.UNSAFE
            val target = uniqueVisibleSmall(context) ?: run {
                trace.log("result=UNSAFE unique_visible_small_unavailable")
                return TaskWindowSwapGuard.Result.UNSAFE
            }
            val fresh = SettingsReader.loadFreshOrNull() ?: return TaskWindowSwapGuard.Result.UNSAFE
            if (!fresh.enabled || fresh.copy(wakeScreenWhenOff=expected.wakeScreenWhenOff) != expected ||
                !TaskWindowGuard.stillMatches(target, uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val identity = taskIdentity(context, target.taskId) ?: return TaskWindowSwapGuard.Result.UNSAFE
            val token = identity.token
            if (!TaskWindowGuard.stillMatches(target, identity.snapshot)) return TaskWindowSwapGuard.Result.CHANGED
            val saved = hiddenTask
            if (saved != null) observeHidden(context, saved, trace)
            val active = hiddenTask
            if (active != null && !HiddenTaskWindowGuard.sameContainer(active.record, target, token)) {
                trace.log("task=${target.taskId} existing_hide_record=${active.record.target.taskId} restore_previous_first")
                return TaskWindowSwapGuard.Result.UNSAFE
            }
            trace.stage = "prepare"
            val prepared = transaction(identity, fullscreen = false, onTop = false)
            if(!TaskWindowGuard.stillMatches(target, uniqueVisibleSmall(context))) return TaskWindowSwapGuard.Result.CHANGED
            val power=context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            val keyguard=context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return TaskWindowSwapGuard.Result.UNSAFE
            if(!power.isInteractive || keyguard.isKeyguardLocked) return TaskWindowSwapGuard.Result.UNSAFE
            if (!settingsMatch(expected)) return TaskWindowSwapGuard.Result.CHANGED
            val finalIdentity = taskIdentity(context, target.taskId) ?: return TaskWindowSwapGuard.Result.CHANGED
            if (!TaskWindowGuard.stillMatches(target, finalIdentity.snapshot) ||
                token != finalIdentity.token) return TaskWindowSwapGuard.Result.CHANGED
            val pending = HiddenTaskWindowGuard.pending(target, token) ?: return TaskWindowSwapGuard.Result.UNSAFE
            // Save before dispatch: a delayed hide or an exception can still change the task.
            val pendingTask = HiddenTask(pending)
            hiddenTask = pendingTask
            invoked=true
            trace.stage = "dispatch"
            try {
                val ack = prepared.invoke()
                rejected = ack == TaskWindowRequestMethod.Ack.REJECTED
                trace.log("task=${target.taskId} ack=$ack api=WCT.setHidden+reorder")
            }
            catch (error: Throwable) {
                unknown = true
                trace.log("task=${target.taskId} outcome_unknown", error)
                if (error is InterruptedException) throw error
            }
            trace.stage = "verify"
            repeat(21) { n ->
                val current = observeHidden(context, pendingTask, trace)
                if (HiddenTaskWindowGuard.invalidated(pending, current)) return TaskWindowSwapGuard.Result.CHANGED
                if (HiddenTaskWindowGuard.canRestore(pending,current.snapshot,current.token)) {
                    trace.log("task=${target.taskId} result=VERIFIED visible=false")
                    return TaskWindowSwapGuard.Result.VERIFIED
                }
                if(n!=20) Thread.sleep(100)
            }
            trace.log("task=${target.taskId} hide_unverified record_retained")
            return if (unknown) TaskWindowSwapGuard.Result.UNKNOWN
                else if (rejected) TaskWindowSwapGuard.Result.FIRST_REJECTED else TaskWindowSwapGuard.Result.SENT_UNVERIFIED
        } catch (error: Throwable) {
            trace.log("attempted=$invoked", error)
            if (error is InterruptedException) Thread.currentThread().interrupt()
            return if(invoked) TaskWindowSwapGuard.Result.UNKNOWN else TaskWindowSwapGuard.Result.FAILED
        }
    }

    private fun settingsMatch(expected: AppSettings): Boolean {
        val fresh = SettingsReader.loadFreshOrNull() ?: return false
        return fresh.enabled && fresh.copy(wakeScreenWhenOff = expected.wakeScreenWhenOff) == expected
    }

    private fun observeHidden(context: Context, saved: HiddenTask, trace: Trace): HiddenTaskWindowGuard.Observation {
        val observed = try { taskIdentityObservation(context, saved.record.target.taskId) }
        catch (error: Exception) {
            if (error is InterruptedException) throw error
            trace.log("task=${saved.record.target.taskId} read_failed record_retained", error)
            HiddenTaskWindowGuard.Observation.unknown()
        }
        if (HiddenTaskWindowGuard.shouldClear(saved.record, observed)) {
            if (hiddenTask === saved) hiddenTask = null
            trace.log("task=${saved.record.target.taskId} hide_record_released")
        }
        return observed
    }

    /** A process-local hide intent plus the exact hidden container permits recovery. */
    private fun restoreHidden(context: Context, expected: AppSettings): TaskWindowGuard.Result {
        val saved = hiddenTask ?: return TaskWindowGuard.Result.UNSAFE_OR_UNSUPPORTED
        val trace = Trace("restore_hidden")
        var invoked = false
        var dispatchResult = TaskWindowGuard.Result.REQUESTED
        try {
            if (!settingsMatch(expected)) return TaskWindowGuard.Result.TARGET_CHANGED
            val id = saved.record.target.taskId
            val first = observeHidden(context, saved, trace)
            if (HiddenTaskWindowGuard.invalidated(saved.record, first)) return TaskWindowGuard.Result.TARGET_CHANGED
            if (first.snapshot == null) return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
            if (HiddenTaskWindowGuard.restored(saved.record, first.snapshot, first.token)) {
                if (hiddenTask === saved) hiddenTask = null
                trace.log("task=$id result=VERIFIED already_restored=true")
                return TaskWindowGuard.Result.VERIFIED
            }
            if (!HiddenTaskWindowGuard.canRestore(saved.record, first.snapshot, first.token))
                return TaskWindowGuard.Result.TARGET_CHANGED
            if (!settingsMatch(expected)) return TaskWindowGuard.Result.TARGET_CHANGED
            val visible = visibleSmallCandidates(context) ?: return TaskWindowGuard.Result.UNSAFE_OR_UNSUPPORTED
            if (visible.isNotEmpty()) return TaskWindowGuard.Result.TARGET_CHANGED
            val current = observeHidden(context, saved, trace)
            if (HiddenTaskWindowGuard.invalidated(saved.record, current)) return TaskWindowGuard.Result.TARGET_CHANGED
            if (current.snapshot == null) return TaskWindowGuard.Result.SERVICE_UNAVAILABLE
            if (!HiddenTaskWindowGuard.canRestore(saved.record, current.snapshot, current.token))
                return TaskWindowGuard.Result.TARGET_CHANGED
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return TaskWindowGuard.Result.UNSAFE_OR_UNSUPPORTED
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return TaskWindowGuard.Result.UNSAFE_OR_UNSUPPORTED
            if (!power.isInteractive || keyguard.isKeyguardLocked) return TaskWindowGuard.Result.TARGET_CHANGED
            try {
                if (!dispatch(context, expected, current.snapshot, false, CustomActionSettings(), trace, allowHidden = true))
                    dispatchResult = TaskWindowGuard.Result.REJECTED
                invoked = true
            } catch (error: TaskWindowGuard.Aborted) { return error.result }
            catch (error: Throwable) {
                invoked = true
                dispatchResult = TaskWindowGuard.Result.UNKNOWN
                trace.log("outcome_unknown", error)
                if (error is InterruptedException) throw error
            }
            trace.stage = "verify"
            repeat(21) { attempt ->
                val observed = observeHidden(context, saved, trace)
                if (HiddenTaskWindowGuard.invalidated(saved.record, observed)) return TaskWindowGuard.Result.TARGET_CHANGED
                if (HiddenTaskWindowGuard.restored(saved.record, observed.snapshot, observed.token)) {
                    if (hiddenTask === saved) hiddenTask = null
                    trace.log("task=$id result=VERIFIED mode=1 visible=true")
                    return TaskWindowGuard.Result.VERIFIED
                }
                if (attempt != 20) Thread.sleep(100)
            }
            return dispatchResult
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            return if (invoked) dispatchResult else TaskWindowGuard.Result.FAILED
        } catch (error: Throwable) {
            trace.log("attempted=$invoked", error)
            return if (invoked) TaskWindowGuard.Result.UNKNOWN else TaskWindowGuard.Result.SERVICE_UNAVAILABLE
        }
    }

    /** Non-atomic exchange; explicit rejection permits one separately guarded compensation. */
    fun swap(context: Context, expected: AppSettings): TaskWindowSwapGuard.Result {
        if (Build.VERSION.SDK_INT < 29) return TaskWindowSwapGuard.Result.UNSAFE
        val trace = Trace("swap")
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
                val visible = taskVisible(task) ?: return null
                if (!visible) continue
                val snap = snapshotTask(context, task) ?: return null
                if (TaskWindowGuard.stillMatches(snap, snap)) candidates.add(snap)
            }
            val small = candidates.filter { it.windowMode == 100 }
            val full = candidates.filter { it.windowMode == 1 }
            val pair = if (small.size == 1 && full.size == 1) TaskWindowSwapGuard.Pair(small.single(), full.single()) else null
            return pair
        }
        return TaskWindowSwapGuard.swap({
            try { readPair().also { trace.log("small=${it?.small?.taskId} full=${it?.full?.taskId}") } }
            catch (error: Exception) { trace.log("pair_read_failed", error); throw error }
        }, { id ->
            try { snapshotById(context, id) }
            catch (error: Exception) { trace.log("task=$id read_failed", error); throw error }
        }, backend@{ target, enterSmall ->
            dispatch(context, expected, target, enterSmall, CustomActionSettings(), trace, allowHidden = !enterSmall)
        }, { previous ->
            var observed = false
            trace.stage = "verify"
            for (attempt in 0 until 21) {
                val current = try { snapshotById(context, previous.taskId) }
                    catch (error: Exception) {
                        if (error is InterruptedException) throw error
                        trace.log("task=${previous.taskId} read_failed", error); null
                    }
                trace.log("task=${previous.taskId} mode=${current?.windowMode} visible=${current?.visible}")
                if (TaskWindowGuard.transitionObserved(previous, current)) { observed = true; break }
                if (attempt != 20) Thread.sleep(100)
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
        return TaskWindowGuard.uniqueVisibleSmall(visibleSmallCandidates(context))
    }
    private fun visibleSmallCandidates(context: Context): List<TaskWindowGuard.Snapshot>? {
        if (Build.VERSION.SDK_INT < 29) return null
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
            val visible = taskVisible(task) ?: return null
            if (visible) candidates.add(snapshotTask(context, task) ?: return null)
        }
        return candidates
    }
    private fun taskIdentity(context: Context, taskId: Int): TaskIdentity? {
        val observed = taskIdentityObservation(context, taskId)
        val snapshot = observed.snapshot ?: return null
        val token = observed.token ?: return null
        return TaskIdentity(snapshot, token)
    }
    private fun taskIdentityObservation(context: Context, taskId: Int): HiddenTaskWindowGuard.Observation {
        if (Build.VERSION.SDK_INT < 31) return HiddenTaskWindowGuard.Observation.unknown()
        val tasks = taskList(context, 128) ?: return HiddenTaskWindowGuard.Observation.unknown()
        val matches = tasks.filter { it.taskId == taskId && it.isRunning }
        if (matches.isEmpty()) return HiddenTaskWindowGuard.Observation.missing(tasks.size < 128)
        val task = matches.singleOrNull() ?: return HiddenTaskWindowGuard.Observation.unknown()
        val snapshot = snapshotTask(context, task) ?: return HiddenTaskWindowGuard.Observation.unknown()
        val token = snapshot.token ?: return HiddenTaskWindowGuard.Observation.unknown()
        return HiddenTaskWindowGuard.Observation.found(snapshot, token)
    }
    private fun snapshotById(context: Context, taskId: Int): TaskWindowGuard.Snapshot? {
        if (Build.VERSION.SDK_INT < 29) return null
        val tasks = taskList(context, 128) ?: return null
        val matches = tasks.filter { it.taskId == taskId && it.isRunning }
        return if (matches.size == 1) snapshotTask(context, matches.single()) else null
    }
    private fun snapshotTask(context: Context, task: ActivityManager.RunningTaskInfo): TaskWindowGuard.Snapshot? {
        if (Build.VERSION.SDK_INT < 29) return null
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return null
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return null
        val home = context.packageManager.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName ?: return null
        if (!task.isRunning) return null
        // A hidden task can temporarily omit topActivity. Its base component remains
        // diagnostic metadata; the container token is the task identity on API 31+.
        val component = task.topActivity ?: task.baseActivity ?: return null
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
        val visible = taskVisible(task) ?: return null
        return TaskWindowGuard.Snapshot(task.taskId, userId, currentUser, displayId, activityType, mode,
            component.flattenToShortString(), visible, power.isInteractive, !keyguard.isKeyguardLocked, excluded, supports,
            if (Build.VERSION.SDK_INT >= 31) field(task, "token") else null)
    }

    private fun taskVisible(task: ActivityManager.RunningTaskInfo): Boolean? {
        // TaskInfo exposes a field on AOSP; some vendor versions also expose a getter.
        return (field(task, "isVisible") as? Boolean) ?: try {
            task.javaClass.getMethod("isVisible").invoke(task) as? Boolean
        } catch (_: NoSuchMethodException) { null }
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
