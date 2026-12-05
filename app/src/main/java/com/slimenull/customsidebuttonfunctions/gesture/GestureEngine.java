package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure state machine for one physical button. No Android objects or side effects.
 * Times are monotonic milliseconds; the caller must serialize events and call
 * advanceTo(nextDeadline()) even when no further hardware event arrives.
 *
 * Prototype: not wired to any input hook yet. Each physical key needs its own
 * instance; chord arbitration happens before delivering events to this engine.
 */
public final class GestureEngine {
    public enum Gesture { SINGLE, DOUBLE, LONG }
    private final long doubleWindowMs;
    private final long longPressMs;
    private final boolean doubleEnabled;
    private final boolean longEnabled;
    private boolean pressed;
    private boolean longFired;
    private boolean secondPress;
    private boolean pendingSingle;
    private long downAt;
    private long singleDeadline;
    private long lastTime = -1;

    public GestureEngine(long doubleWindowMs, long longPressMs, boolean doubleEnabled, boolean longEnabled) {
        if (doubleWindowMs <= 0 || longPressMs <= 0) throw new IllegalArgumentException("timeouts must be positive");
        this.doubleWindowMs = doubleWindowMs;
        this.longPressMs = longPressMs;
        this.doubleEnabled = doubleEnabled;
        this.longEnabled = longEnabled;
    }

    /** Handles the first physical down; repeat/down duplicates are ignored. */
    public List<Gesture> down(long now) {
        List<Gesture> out = advanceTo(now);
        if (pressed) return out;
        pressed = true;
        downAt = now;
        longFired = false;
        secondPress = pendingSingle;
        if (secondPress) pendingSingle = false;
        return out;
    }

    public List<Gesture> up(long now) {
        List<Gesture> out = advanceTo(now);
        if (!pressed) return out;
        pressed = false;
        if (longFired) {
            longFired = false;
            secondPress = false;
            return out;
        }
        if (secondPress) {
            secondPress = false;
            out.add(Gesture.DOUBLE);
        } else if (doubleEnabled) {
            pendingSingle = true;
            singleDeadline = safeAdd(now, doubleWindowMs);
        } else {
            out.add(Gesture.SINGLE);
        }
        return out;
    }

    /** Emit due timers before processing an input at the same timestamp. */
    public List<Gesture> advanceTo(long now) {
        if (now < 0 || now < lastTime) throw new IllegalArgumentException("time must be monotonic and nonnegative");
        lastTime = now;
        List<Gesture> out = new ArrayList<>(1);
        if (pendingSingle && now >= singleDeadline) {
            pendingSingle = false;
            out.add(Gesture.SINGLE);
        }
        if (pressed && longEnabled && !longFired && now >= safeAdd(downAt, longPressMs)) {
            longFired = true;
            secondPress = false;
            out.add(Gesture.LONG);
        }
        return out;
    }

    /** Long.MAX_VALUE means there is no scheduled work. */
    public long nextDeadline() {
        long next = pendingSingle ? singleDeadline : Long.MAX_VALUE;
        if (pressed && longEnabled && !longFired) next = Math.min(next, safeAdd(downAt, longPressMs));
        return next;
    }

    /** Drop all pending state without emitting actions (e.g. on cancellation). */
    public void cancel() {
        pressed = false;
        longFired = false;
        secondPress = false;
        pendingSingle = false;
    }

    private static long safeAdd(long start, long delta) {
        return start > Long.MAX_VALUE - delta ? Long.MAX_VALUE : start + delta;
    }
}
