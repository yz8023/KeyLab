package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/** Synchronous, bounded guard for observed logical POWER edges. Never consumes keys.
 * Unexpected or lost edges latch blocked; it does not prove no earlier power edge
 * was missed or close races with actions that were already dispatched. */
public final class PowerSafetyFence {
    private static final int LIMIT = 16;
    private static final class Token {
        final int device; final long down;
        Token(int device,long down){this.device=device;this.down=down;}
        @Override public boolean equals(Object o){return o instanceof Token && ((Token)o).device==device && ((Token)o).down==down;}
        @Override public int hashCode(){return Objects.hash(device,down);}
    }
    private final Set<Token> held = new HashSet<>();
    private boolean poisoned;
    public synchronized boolean observe(int action,int repeat,int flags,int device,long time,long down) {
        if (poisoned) return false;
        if ((action != 0 && action != 1) || repeat < 0 || time < 0 || down < 0 || down > time ||
            (flags & VolumeKeyPairFilter.FLAG_CANCELED) != 0) return poison();
        Token token = new Token(device,down);
        if (action == 0) {
            if (repeat > 0 && !held.contains(token)) return poison();
            if (repeat == 0 && held.add(token) && held.size() > LIMIT) return poison();
        } else if (repeat != 0 || !held.remove(token)) return poison();
        return true;
    }
    public synchronized boolean isBlocked() { return poisoned || !held.isEmpty(); }
    private boolean poison() { poisoned=true; held.clear(); return false; }
}
