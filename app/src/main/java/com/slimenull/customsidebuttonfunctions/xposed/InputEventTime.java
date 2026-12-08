package com.slimenull.customsidebuttonfunctions.xposed;

/** Converts evdev timeval timestamps using a unique, fresh clock match. */
public final class InputEventTime {
    public static final long INVALID = -1L;
    private static final long MAX_AGE_MS = 500L;
    private static final long ORDER_TOLERANCE_MS = 1L;

    private InputEventTime() {}

    /** Returns the next high-water mark, or INVALID; use INVALID as the initial mark. */
    public static long acceptOrderedMillis(long converted, long lastHighWater) {
        if (converted < 0 || lastHighWater < INVALID) return INVALID;
        // Subtract only ordered, nonnegative values to avoid overflow at extreme uptimes.
        if (converted < lastHighWater && lastHighWater - converted > ORDER_TOLERANCE_MS)
            return INVALID;
        return Math.max(converted, lastHighWater);
    }

    /**
     * nowRealtime is wall-clock milliseconds (System.currentTimeMillis), not
     * elapsedRealtime. Both event and local samples use millisecond precision.
     * Returns INVALID for malformed, overflowing, stale, future or ambiguous input.
     */
    public static long toUptimeMillis(long seconds, long micros, long nowUptime, long nowRealtime) {
        if (seconds < 0 || micros < 0 || micros > 999_999 || nowUptime < 0 || nowRealtime < 0)
            return INVALID;
        long fraction = micros / 1000;
        if (seconds > (Long.MAX_VALUE - fraction) / 1000) return INVALID;
        long timestamp = seconds * 1000 + fraction;
        // Compare before subtracting so even extreme clock values cannot wrap.
        boolean uptimeMatch = timestamp <= nowUptime
            && nowUptime - timestamp <= MAX_AGE_MS;
        boolean realtimeMatch = timestamp <= nowRealtime
            && nowRealtime - timestamp <= MAX_AGE_MS;
        if (uptimeMatch == realtimeMatch) return INVALID;
        if (uptimeMatch) return timestamp;
        long age = nowRealtime - timestamp;
        return age <= nowUptime ? nowUptime - age : INVALID;
    }
}
