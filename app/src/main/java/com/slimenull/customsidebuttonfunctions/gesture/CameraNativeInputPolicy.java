package com.slimenull.customsidebuttonfunctions.gesture;

/**
 * Conservative passthrough for the target's unverified camera-key candidates.
 * This does not enable vendor zoom, prove a gesture direction, or guarantee that
 * a different hook or system service will not consume the same input.
 */
public final class CameraNativeInputPolicy {
    private CameraNativeInputPolicy() {}
    private static boolean isTarget(String model, int sdk) {
        return sdk == 36 && "PLG110".equals(model);
    }
    /** Do not initiate a legacy side-key capture on these candidates. */
    public static boolean preserveKeyEvent(String model, int sdk, int keyCode, int scanCode) {
        return isTarget(model,sdk) && ((keyCode >= 765 && keyCode <= 773) || scanCode == 722 || scanCode == 724);
    }
    /** Raw input is observation, not consumption; do not trigger legacy actions on these candidates. */
    public static boolean preserveRawKey(String model, int sdk, int code) {
        return isTarget(model,sdk) && (code == 722 || code == 724);
    }
}
