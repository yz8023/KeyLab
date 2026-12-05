package com.slimenull.customsidebuttonfunctions.gesture;

/**
 * Conservative state machine for the observed PLG110 cs_press EV_KEY stream.
 * This class does not open devices, identify hardware, consume input, or dispatch
 * actions. A caller must independently validate model, source, freshness, screen,
 * lock, settings, power/chord state and delivery ownership before using a result.
 * Kernel timestamps are used only for relative ordering, not compared with uptime.
 */
public final class CameraRawSlideGate {
    public enum Result { NONE, UP, DOWN, CANCELLED }
    private static final int EV_SYN = 0, EV_KEY = 1, SYN_DROPPED = 3;
    private static final int TOUCH = 727, UP = 725, DOWN = 726;
    private static final int LIGHT_PRESS = 720, PRESS = 722, PRESS_ALT = 724;
    private static final long MAX_CONTACT_MS = 10_000, MAX_PULSE_MS = 20;
    private boolean contact, blocked;
    private int pending, direction;
    private long contactTime = -1, pulseTime = -1, lastTime = -1;

    public synchronized void reset() {
        contact = false; blocked = false; pending = 0; direction = 0;
        contactTime = pulseTime = lastTime = -1;
    }

    /** Cancel the whole contact rather than interpreting a partial or lost sequence. */
    private Result cancel() { reset(); blocked = true; return Result.CANCELLED; }

    public synchronized Result observe(int type, int code, int value, long relativeMs) {
        if (relativeMs < 0) return cancel();
        if (lastTime >= 0 && relativeMs < lastTime) return cancel();
        lastTime = relativeMs;
        if (type == EV_SYN && code == SYN_DROPPED) return cancel();
        if (type != EV_KEY) return Result.NONE;
        if (code != TOUCH && code != UP && code != DOWN && code != LIGHT_PRESS && code != PRESS && code != PRESS_ALT)
            return Result.NONE;
        if (value != 0 && value != 1) return cancel();
        // Any button press invalidates this contact; do not treat it as a slide.
        if ((code == LIGHT_PRESS || code == PRESS || code == PRESS_ALT) && value == 1) return cancel();
        if (blocked) {
            // Only a clean release ends the invalidated contact; never fire from it.
            if (code == TOUCH && value == 0) reset();
            return Result.NONE;
        }
        if (contact && relativeMs - contactTime > MAX_CONTACT_MS) return cancel();
        if (code == TOUCH) {
            if (value == 1) {
                if (contact) return cancel();
                contact = true; direction = 0; pending = 0; contactTime = relativeMs;
            } else {
                if (!contact || pending != 0) return cancel();
                int completed = direction;
                reset();
                return completed == UP ? Result.UP : completed == DOWN ? Result.DOWN : Result.NONE;
            }
            return Result.NONE;
        }
        if (code == LIGHT_PRESS || code == PRESS || code == PRESS_ALT) return Result.NONE;
        if (!contact) return Result.NONE;
        if (value == 1) {
            if (pending != 0) return cancel();
            pending = code; pulseTime = relativeMs;
            return Result.NONE;
        }
        if (pending != code || relativeMs - pulseTime > MAX_PULSE_MS) return cancel();
        pending = 0;
        if (direction != 0 && direction != code) return cancel();
        direction = code;
        // Commit only on the matching contact release, so a mechanical press
        // or reversal later in the same contact suppresses the action.
        return Result.NONE;
    }
}
