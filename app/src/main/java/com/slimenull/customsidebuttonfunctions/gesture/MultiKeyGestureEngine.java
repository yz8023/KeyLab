package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Experimental pure recognizer for four *already arbitrated* logical buttons.
 * It does not observe input devices, suppress/replay events, execute actions,
 * handle chords, or identify ambiguous vendor slide events. Not connected to Hook.
 *
 * The caller must serialize every method, use monotonic uptime, schedule the
 * earliest deadline, and cancel/reconfigure whenever focus, source or permission
 * changes. Reconfiguration cancels all pending gestures without emitting them.
 * Avoid feeding system-protected events before a device-specific safety arbiter.
 */
public final class MultiKeyGestureEngine {
    public enum Button { LEFT, RIGHT, VOLUME_UP, VOLUME_DOWN }
    public static final class Config {
        public final long doubleWindowMs, longPressMs;
        public final boolean doubleEnabled, longEnabled;
        public Config(long doubleWindowMs, long longPressMs, boolean doubleEnabled, boolean longEnabled) {
            if (doubleWindowMs < 1 || doubleWindowMs > 5000 || longPressMs < 1 || longPressMs > 10000)
                throw new IllegalArgumentException("invalid gesture timeout");
            this.doubleWindowMs = doubleWindowMs;
            this.longPressMs = longPressMs;
            this.doubleEnabled = doubleEnabled;
            this.longEnabled = longEnabled;
        }
    }
    public static final class Result {
        public final Button button;
        public final GestureEngine.Gesture gesture;
        public final long deadline;
        private Result(Button button, GestureEngine.Gesture gesture, long deadline) {
            this.button = button; this.gesture = gesture; this.deadline = deadline;
        }
        @Override public String toString() { return button + ":" + gesture + "@" + deadline; }
    }
    private final EnumMap<Button, GestureEngine> engines = new EnumMap<>(Button.class);
    private long lastTime = -1;

    /** Absent buttons are disabled; this operation deliberately drops all pending state. */
    public void configure(Map<Button, Config> configurations, long now) {
        checkTime(now);
        Objects.requireNonNull(configurations, "configurations");
        EnumMap<Button, GestureEngine> next = new EnumMap<>(Button.class);
        for (Map.Entry<Button, Config> entry : configurations.entrySet()) {
            Button button = Objects.requireNonNull(entry.getKey(), "button");
            Config c = Objects.requireNonNull(entry.getValue(), "config");
            next.put(button, new GestureEngine(c.doubleWindowMs, c.longPressMs, c.doubleEnabled, c.longEnabled));
        }
        engines.clear(); engines.putAll(next); lastTime = now;
    }
    public List<Result> down(Button button, long now) { return event(button, now, true); }
    public List<Result> up(Button button, long now) { return event(button, now, false); }
    private List<Result> event(Button button, long now, boolean down) {
        Objects.requireNonNull(button, "button");
        List<Result> out = advanceTo(now);
        GestureEngine engine = engines.get(button);
        if (engine != null) append(out, button, down ? engine.down(now) : engine.up(now), now);
        return out;
    }
    /** Drain timers in deadline order, with Button enum order breaking exact ties. */
    public List<Result> advanceTo(long now) {
        checkTime(now);
        List<Result> out = new ArrayList<>();
        while (true) {
            Button due = null; long deadline = Long.MAX_VALUE;
            for (Button b : Button.values()) {
                GestureEngine e = engines.get(b);
                if (e != null && e.nextDeadline() < deadline) { due = b; deadline = e.nextDeadline(); }
            }
            if (due == null || deadline > now) break;
            append(out, due, engines.get(due).advanceTo(deadline), deadline);
        }
        // Saturated Long.MAX_VALUE deadlines mean "none" in GestureEngine and
        // intentionally do not fire: uptime overflow is not a supported runtime.
        for (GestureEngine e : engines.values()) e.advanceTo(now);
        lastTime = now;
        return out;
    }
    public long nextDeadline() {
        long result = Long.MAX_VALUE;
        for (GestureEngine e : engines.values()) result = Math.min(result, e.nextDeadline());
        return result;
    }
    /** Cancel just one button after chord arbitration takes ownership. */
    public void cancel(Button button, long now) {
        Objects.requireNonNull(button, "button"); checkTime(now);
        // Cancellation never emits actions, including timers that became due;
        // the caller must drain advanceTo(now) first if it wants those actions.
        GestureEngine e = engines.get(button);
        if (e != null) e.cancel();
        // Leave other deadlines unmodified: cancel is not a timer-drain operation.
        lastTime = now;
    }
    public void cancelAll(long now) {
        checkTime(now);
        for (GestureEngine e : engines.values()) e.cancel();
        lastTime = now;
    }
    private void checkTime(long now) {
        if (now < 0 || now < lastTime) throw new IllegalArgumentException("time must be monotonic and nonnegative");
    }
    private static void append(List<Result> out, Button b, List<GestureEngine.Gesture> gestures, long at) {
        for (GestureEngine.Gesture g : gestures) out.add(new Result(b, g, at));
    }
}
