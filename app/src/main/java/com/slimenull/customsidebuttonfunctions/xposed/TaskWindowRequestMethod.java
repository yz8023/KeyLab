package com.slimenull.customsidebuttonfunctions.xposed;

import java.lang.reflect.Method;
import java.lang.reflect.InvocationTargetException;

/** Prepares local reflection before the one remote invocation. No automatic fallback. */
public final class TaskWindowRequestMethod {
    private TaskWindowRequestMethod() {}

    public enum Ack { SENT, ACCEPTED, REJECTED }

    public static final class Prepared {
        public final Method method;
        private final Object receiver;
        private final Object[] arguments;
        private boolean attempted;

        public Prepared(Method method, Object receiver, Object... arguments) throws NoSuchMethodException {
            Class<?> result = method.getReturnType();
            if (result != void.class && result != boolean.class && result != Boolean.class) {
                throw new NoSuchMethodException(method.getName() + " must return void or boolean");
            }
            this.method = method;
            this.receiver = receiver;
            this.arguments = arguments.clone();
        }

        public boolean attempted() { return attempted; }

        public Ack invoke() throws Exception {
            if (attempted) throw new IllegalStateException("request already attempted");
            attempted = true;
            try {
                Object value = method.invoke(receiver, arguments);
                if (method.getReturnType() == void.class) return Ack.SENT;
                if (value == null) throw new IllegalStateException("boolean acknowledgement is null");
                return Boolean.TRUE.equals(value) ? Ack.ACCEPTED : Ack.REJECTED;
            } catch (InvocationTargetException e) {
                Throwable cause = e.getCause();
                if (cause instanceof Exception) throw (Exception) cause;
                if (cause instanceof Error) throw (Error) cause;
                throw e;
            }
        }
    }

    public static Prepared entry(Class<?> type, Object receiver, int taskId, Object bounds,
                                 Class<?> tokenType, Class<?> boundsType) throws NoSuchMethodException {
        if (bounds != null) {
            return new Prepared(type.getMethod("startFlexibleWindowForRecentTasks", int.class, boundsType),
                receiver, taskId, bounds);
        }
        // Preserve the existing entry arguments; the vendor token contract is unverified.
        return new Prepared(type.getMethod("toggleFlexibleWindow", tokenType, int.class, boolean.class, boolean.class),
            receiver, null, taskId, true, true);
    }

    public static Prepared mini(Class<?> type, Object receiver, int taskId, Object bundle,
                                Class<?> bundleType) throws NoSuchMethodException {
        return new Prepared(type.getMethod("notifyFlexibleTaskEvent", int.class, int.class, bundleType),
            receiver, taskId, 2002, bundle);
    }

    /** AOSP WCT operations only. Fullscreen and foregrounding share one transaction. */
    public static Prepared transaction(Class<?> txType, Class<?> organizerType, Class<?> tokenType,
                                       Class<?> boundsType, Object token, boolean fullscreen,
                                       boolean onTop) throws ReflectiveOperationException {
        if (!tokenType.isInstance(token)) throw new IllegalArgumentException("missing container token");
        Object tx = txType.getConstructor().newInstance();
        if (fullscreen) {
            txType.getMethod("setWindowingMode", tokenType, int.class).invoke(tx, token, 1);
            txType.getMethod("setBounds", tokenType, boundsType).invoke(tx, token, boundsType.getConstructor().newInstance());
        }
        txType.getMethod("setHidden", tokenType, boolean.class).invoke(tx, token, !onTop);
        txType.getMethod("reorder", tokenType, boolean.class).invoke(tx, token, onTop);
        Object organizer = organizerType.getConstructor().newInstance();
        return new Prepared(organizerType.getMethod("applyTransaction", txType), organizer, tx);
    }
}
