package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.LinkedHashMap;
import java.util.Objects;

/**
 * Pair ownership for the legacy single side key. Never synthesizes an event.
 * Matched DOWN/UP are either both consumed or both passed, even if settings or
 * screen state change. Invalid/missing DOWN and unexpected actions pass through.
 * This does not prove physical identity or protect a system chord by itself.
 */
public final class LegacySideEventGate {
    public enum Decision { PASS, CAPTURE_START, CAPTURE_CONTINUE, CAPTURE_END }
    public static final int DOWN=0, UP=1;
    private static final int MAX_ENTRIES=64;
    public static final class Token {
        final int deviceId, keyCode, scanCode;
        final long downTime;
        public Token(int deviceId, int keyCode, int scanCode, long downTime) {
            this.deviceId=deviceId;this.keyCode=keyCode;this.scanCode=scanCode;this.downTime=downTime;
        }
        @Override public boolean equals(Object other) {
            if (!(other instanceof Token)) return false;
            Token t=(Token)other;
            return deviceId==t.deviceId && keyCode==t.keyCode && scanCode==t.scanCode && downTime==t.downTime;
        }
        @Override public int hashCode() {return Objects.hash(deviceId,keyCode,scanCode,downTime);}
    }
    private final LinkedHashMap<Token, Boolean> events = new LinkedHashMap<>();
    private boolean saturated = false;
    public synchronized boolean isTracked(Token token) { return token != null && events.containsKey(token); }
    /**
     * candidate means this DOWN matches a validated, non-protected configured key.
     * enabledForThisDown includes settings, screen, and power-state policy.
     * Treat all unknown or inconsistent data as pass-through.
     */
    public synchronized Decision decide(Token token, int action, int repeat, boolean candidate, boolean enabledForThisDown) {
        if (token==null || token.downTime<0 || repeat<0 || (action!=DOWN && action!=UP)) return Decision.PASS;
        if (action==UP) {
            Boolean wasCaptured=events.remove(token);
            return Boolean.TRUE.equals(wasCaptured) ? Decision.CAPTURE_END : Decision.PASS;
        }
        Boolean prior=events.get(token);
        if (prior!=null) return prior ? Decision.CAPTURE_CONTINUE : Decision.PASS;
        if (!candidate || repeat!=0) return Decision.PASS;
        // Negative device IDs identify virtual/unknown devices, not a verified physical
        // input pair. On one observed ColorOS device semantic 782 DOWN/UP events use
        // different downTime values and cannot be owned as a pair. Refuse to start
        // capture; do not assume all virtual events have this shape or that every
        // nonnegative device ID proves a pair. This may leave a configured key inactive.
        if (token.deviceId < 0) return Decision.PASS;
        // Do not evict either captured or passed DOWNs: an orphan duplicate could
        // otherwise change ownership mid-press. At saturation, stop accepting new
        // captures for the lifetime of this gate, while still releasing known pairs.
        if (saturated) return Decision.PASS;
        if (events.size()>=MAX_ENTRIES) { saturated=true; return Decision.PASS; }
        // The legacy controller has just one pressed slot; do not swallow a second
        // physical stream that it cannot represent.
        if (enabledForThisDown && events.containsValue(Boolean.TRUE)) enabledForThisDown=false;
        events.put(token,enabledForThisDown);
        return enabledForThisDown ? Decision.CAPTURE_START : Decision.PASS;
    }
}
