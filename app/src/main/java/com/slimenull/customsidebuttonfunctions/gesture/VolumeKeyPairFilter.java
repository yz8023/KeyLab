package com.slimenull.customsidebuttonfunctions.gesture;

/**
 * Conservative, bounded policy-level observation filter for standard volume edges.
 * Never consumes an Android event, proves physical origin, checks actual OS behavior,
 * routes actions, or installs a Hook. One serialized caller must deliver every edge.
 * An ambiguous or missing pair poisons the filter until a fresh instance is created;
 * the caller must immediately cancel all pending actions, not invent an UP event.
 */
public final class VolumeKeyPairFilter {
    public static final int POLICY_INJECTED = 0x01000000;
    public static final int POLICY_INJECTED_ACCESSIBILITY = 0x00020000;
    public static final int FLAG_CANCELED = 0x20;
    public static final int FLAG_FALLBACK = 0x400;
    private static final int KEYBOARD_SOURCE = 0x101;
    public enum Result { IGNORE, VOLUME_UP_PRESS, VOLUME_UP_RELEASE, VOLUME_DOWN_PRESS, VOLUME_DOWN_RELEASE, CANCEL_ALL }
    private static final class Press {
        final int device, key, scan;
        final long downTime;
        Press(int device,int key,int scan,long downTime) {
            this.device=device; this.key=key; this.scan=scan; this.downTime=downTime;
        }
        boolean same(int d,int k,int s,long t) { return device==d && key==k && scan==s && downTime==t; }
    }
    private Press volumeUp, volumeDown;
    private boolean poisoned;
    /**
     * Input action 0=DOWN, 1=UP. Repeat must not create a new sequence.
     * Device id/scan/source reduce ambiguity but do not prove physical identity.
     * Power is intentionally NOT handled here; caller must forward all power
     * events to the safety arbiter and preserve the platform event unchanged.
     */
    public Result observe(int key, int scan, int device, int source, int action, int repeat,
                          int eventFlags, int policyFlags, long eventTime, long downTime) {
        if (poisoned || (key != 24 && key != 25)) return Result.IGNORE;
        Press previous = key == 24 ? volumeUp : volumeDown;
        boolean plausible = scan == (key == 24 ? 115 : 114) && device >= 0 &&
            (source & KEYBOARD_SOURCE) == KEYBOARD_SOURCE && eventTime >= 0 &&
            downTime >= 0 && downTime <= eventTime && repeat >= 0 &&
            (policyFlags & (POLICY_INJECTED | POLICY_INJECTED_ACCESSIBILITY)) == 0 &&
            (eventFlags & (FLAG_CANCELED | FLAG_FALLBACK)) == 0;
        if (!plausible || (action != 0 && action != 1)) {
            // Any unexplained volume edge could represent a held volume key.
            // Do not dispatch actions while its state is unknowable.
            return poison();
        }
        if (action == 0) {
            if (repeat != 0) {
                if (previous == null || !previous.same(device,key,scan,downTime)) return poison();
                return Result.IGNORE;
            }
            if (previous != null) return previous.same(device,key,scan,downTime) ? Result.IGNORE : poison();
            Press press = new Press(device,key,scan,downTime);
            if (key == 24) volumeUp=press; else volumeDown=press;
            return key == 24 ? Result.VOLUME_UP_PRESS : Result.VOLUME_DOWN_PRESS;
        }
        if (repeat != 0 || previous == null || !previous.same(device,key,scan,downTime)) {
            // An orphan cannot produce an action, and a mismatch during a press
            // makes pair ownership unknown. Fail closed rather than force release.
            return poison();
        }
        if (key == 24) volumeUp=null; else volumeDown=null;
        return key == 24 ? Result.VOLUME_UP_RELEASE : Result.VOLUME_DOWN_RELEASE;
    }
    public boolean isPoisoned() { return poisoned; }
    private Result poison() { poisoned=true; volumeUp=null; volumeDown=null; return Result.CANCEL_ALL; }
}
