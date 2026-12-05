package com.slimenull.customsidebuttonfunctions.gesture;

/** Screen-off execution is independent from the optional wake request. */
public final class ScreenOffPolicy {
    private ScreenOffPolicy() {}
    /** Unknown screen state must be passed as false. Require both event-time and execution-time on. */
    public static boolean mayExecute(boolean interactiveAtEvent, boolean interactiveNow, boolean allowScreenOff) {
        return allowScreenOff || (interactiveAtEvent && interactiveNow);
    }
}
