package com.slimenull.customsidebuttonfunctions.gesture;

/** Fail-closed guard for an explicitly configured side-key code, not a chord arbiter. */
public final class KeySafetyPolicy {
    private KeySafetyPolicy() {}

    // Android KEYCODE_VOLUME_UP/DOWN, POWER, VOLUME_MUTE and Linux KEY_VOLUMEDOWN,
    // KEY_VOLUMEUP, KEY_POWER.  Never match an absent scan code (0).
    public static boolean isProtectedCode(int code) {
        return code == 24 || code == 25 || code == 26 || code == 164 ||
                code == 114 || code == 115 || code == 116;
    }

    public static boolean mayConfigure(int code) {
        return code > 0 && !isProtectedCode(code);
    }

    public static boolean matches(int configuredCode, int keyCode, int scanCode) {
        if (!mayConfigure(configuredCode)) return false;
        if (isProtectedCode(keyCode) || isProtectedCode(scanCode)) return false;
        return keyCode == configuredCode || (scanCode > 0 && scanCode == configuredCode);
    }

    public static boolean matchesRaw(int configuredCode, int linuxCode) {
        return mayConfigure(configuredCode) && !isProtectedCode(linuxCode) && configuredCode == linuxCode;
    }
}
