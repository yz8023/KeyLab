package com.slimenull.customsidebuttonfunctions.zoom;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Experimental target-UID-bound gesture executor. Not connected to any input hook.
 * A caller must obtain a device-verified camera preview rectangle, a foreground and
 * user-touch ownership lease, and a verified slide direction. A UID alone does NOT
 * identify an activity, window, preview or finger. Do not supply guessed evidence.
 * Dispatch runs synchronously on a dedicated worker, never an input/policy thread.
 */
public final class TargetedPinchDispatcher {
    public enum Result { COMPLETED, BUSY, REJECTED, STALE, INJECTION_FAILED, INTERRUPTED }
    public interface Clock {
        long now();
        void sleepUntil(long uptime) throws InterruptedException;
    }
    /** Must recheck current setting, exact camera target/display/preview and touch ownership. */
    public interface Lease { boolean isStillSafe() throws Exception; }
    /** Backend must enforce target UID for every frame AND cancellation, never fall back. */
    public interface Injector {
        boolean send(int uid, PinchSequence.Frame frame, long downTime, long eventTime) throws Exception;
        boolean cancel(int uid, PinchSequence.Frame lastAttempt, long downTime, long eventTime) throws Exception;
    }
    private static final long MAX_LATENESS_MS = 120;
    // One gesture per process, including callers that accidentally create
    // multiple dispatcher instances. Does not detect the user's real fingers.
    private static final AtomicBoolean busy = new AtomicBoolean(false);

    public Result dispatch(int uid, PinchZoomPlanner.Plan plan, Lease lease, Clock clock, Injector injector) {
        if (uid < 0 || uid % 100000 < 10000 || uid % 100000 > 19999 || plan == null || lease == null || clock == null || injector == null)
            return Result.REJECTED;
        if (!busy.compareAndSet(false, true)) return Result.BUSY;
        PinchSequence.Frame last = null;
        long down = -1, eventTime = -1;
        boolean attemptedDown = false, complete = false;
        try {
            List<PinchSequence.Frame> frames = PinchSequence.create(plan);
            down = clock.now();
            if (down < 0 || down > Long.MAX_VALUE - plan.durationMs - 2) return Result.REJECTED;
            for (PinchSequence.Frame frame : frames) {
                long scheduled = down + frame.elapsedMs;
                clock.sleepUntil(scheduled);
                long now = clock.now();
                if (now < scheduled || now - scheduled > MAX_LATENESS_MS || (eventTime >= 0 && now < eventTime)) return Result.STALE;
                if (!lease.isStillSafe()) return Result.STALE;
                // A target/touch check may block. Re-read time after it rather than
                // injecting a frame using a stale pre-check timestamp.
                now = clock.now();
                if (now < scheduled || now - scheduled > MAX_LATENESS_MS || (eventTime >= 0 && now < eventTime)) return Result.STALE;
                // Injector failure or exception can follow a partial side effect. A
                // target-UID cancellation is attempted once; the frame is never retried.
                last = frame;
                if (frame.kind == PinchSequence.Kind.DOWN) attemptedDown = true;
                if (!injector.send(uid, frame, down, now)) return Result.INJECTION_FAILED;
                eventTime = now;
            }
            complete = true;
            return Result.COMPLETED; // accepted injection is not proof of camera zoom
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.INTERRUPTED;
        } catch (Exception e) {
            return Result.INJECTION_FAILED;
        } finally {
            if (attemptedDown && !complete && last != null) {
                try {
                    long now = clock.now();
                    if (now >= down && (eventTime < 0 || now >= eventTime)) injector.cancel(uid, last, down, now);
                } catch (Exception ignored) { /* best effort only; never retry or fall back */ }
            }
            busy.set(false);
        }
    }
}
