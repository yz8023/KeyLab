package com.slimenull.customsidebuttonfunctions.xposed

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.os.Build
import android.os.Process
import android.os.Looper
import android.view.InputDevice
import android.view.InputEvent
import android.view.MotionEvent
import com.slimenull.customsidebuttonfunctions.zoom.PinchSequence
import com.slimenull.customsidebuttonfunctions.zoom.TargetedPinchDispatcher

/**
 * Experimental backend only; no production input hook calls it. Target-UID mode
 * is mandatory: a UID does not identify the exact window or camera preview.
 * The caller must separately hold a device-verified target/touch lease and must
 * never run this synchronously on an input, policy or main thread.
 */
internal class AndroidTargetedPinchInjector(private val context: Context) : TargetedPinchDispatcher.Injector {
    override fun send(uid: Int, frame: PinchSequence.Frame, downTime: Long, eventTime: Long): Boolean {
        val action = when (frame.kind) {
            PinchSequence.Kind.DOWN -> MotionEvent.ACTION_DOWN
            PinchSequence.Kind.POINTER_DOWN -> MotionEvent.ACTION_POINTER_DOWN or (frame.actionPointerIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            PinchSequence.Kind.MOVE -> MotionEvent.ACTION_MOVE
            PinchSequence.Kind.POINTER_UP -> MotionEvent.ACTION_POINTER_UP or (frame.actionPointerIndex shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
            PinchSequence.Kind.UP -> MotionEvent.ACTION_UP
            else -> return false
        }
        return inject(uid, frame, action, downTime, eventTime)
    }

    override fun cancel(uid: Int, lastAttempt: PinchSequence.Frame, downTime: Long, eventTime: Long): Boolean =
        inject(uid, lastAttempt, MotionEvent.ACTION_CANCEL, downTime, eventTime)

    private fun inject(uid: Int, frame: PinchSequence.Frame, action: Int, downTime: Long, eventTime: Long): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper() || Process.myUid() != Process.SYSTEM_UID || Build.MODEL != "PLG110" || Build.VERSION.SDK_INT != 36 ||
            uid < 0 || uid % 100000 !in 10000..19999 || downTime < 0 || eventTime < downTime ||
            frame.pointerCount !in 1..2 || context.checkSelfPermission("android.permission.INJECT_EVENTS") != PackageManager.PERMISSION_GRANTED)
            return false
        if (!frame.x0.isFinite() || !frame.y0.isFinite() ||
            (frame.pointerCount == 2 && (!frame.x1.isFinite() || !frame.y1.isFinite()))) return false
        val input = context.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return false
        // Only the explicit target-UID overload is allowed; never use the two-argument method.
        val method = try {
            input.javaClass.getMethod("injectInputEvent", InputEvent::class.java, Int::class.javaPrimitiveType, Int::class.javaPrimitiveType)
        } catch (_: ReflectiveOperationException) { return false }
        val setDisplay = try {
            MotionEvent::class.java.getMethod("setDisplayId", Int::class.javaPrimitiveType)
        } catch (_: ReflectiveOperationException) { return false }
        val properties = Array(frame.pointerCount) { i -> MotionEvent.PointerProperties().apply {
            id = i; toolType = MotionEvent.TOOL_TYPE_FINGER
        } }
        val coords = Array(frame.pointerCount) { i -> MotionEvent.PointerCoords().apply {
            x = if (i == 0) frame.x0 else frame.x1
            y = if (i == 0) frame.y0 else frame.y1
            pressure = 1f; size = 1f
        } }
        val event = MotionEvent.obtain(downTime, eventTime, action, frame.pointerCount, properties, coords,
            0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        return try {
            setDisplay.invoke(event, 0) // only a separately verified default-display target is eligible
            // WAIT_FOR_RESULT: reports dispatch acceptance, not a verified zoom.
            method.invoke(input, event, 1, uid) as? Boolean ?: false
        } catch (_: Exception) { false }
        finally { event.recycle() }
    }
}
