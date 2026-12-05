package com.slimenull.customsidebuttonfunctions.xposed;

import java.lang.reflect.Method;

/**
 * Small allowlisted reflection bridge. No identity escalation or alternate retry:
 * a thrown call may already have taken effect, so retrying can duplicate it.
 * REQUESTED means the method returned, not that the UI actually changed.
 */
public final class SystemActionBridge {
    public enum Result { REQUESTED, UNAVAILABLE, FAILED }
    private SystemActionBridge() {}

    public static Result requestLock(Object windowManager, Class<?> bundleClass) {
        if (windowManager == null || bundleClass == null) return Result.UNAVAILABLE;
        return invoke(windowManager, "lockNow", new Class<?>[]{bundleClass}, new Object[]{null});
    }
    public static Result requestQuickSettings(Object statusBar) {
        if (statusBar == null) return Result.UNAVAILABLE;
        return invoke(statusBar, "expandSettingsPanel", new Class<?>[0], new Object[0]);
    }
    private static Result invoke(Object target, String name, Class<?>[] signature, Object[] arguments) {
        final Method method;
        try {
            method = target.getClass().getMethod(name, signature);
            if (method.getReturnType() != Void.TYPE) return Result.UNAVAILABLE;
            method.setAccessible(true);
        } catch (NoSuchMethodException | SecurityException e) {
            return Result.UNAVAILABLE;
        } catch (RuntimeException e) {
            return Result.UNAVAILABLE;
        }
        try {
            method.invoke(target, arguments);
            return Result.REQUESTED;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return Result.FAILED;
        }
    }
}
