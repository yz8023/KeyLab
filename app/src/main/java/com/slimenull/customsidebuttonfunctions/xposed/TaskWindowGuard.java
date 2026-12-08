package com.slimenull.customsidebuttonfunctions.xposed;

import java.util.Objects;

/**
 * Exact-task conservative gate for an experimental vendor window request. It does
 * not query Android, create an Activity, launch a task, or retry a side effect.
 * REQUESTED is a vendor acceptance only: never proof of a window transition.
 */
public final class TaskWindowGuard {
    public enum Result { VERIFIED, REQUESTED, UNKNOWN, UNSAFE_OR_UNSUPPORTED, TARGET_CHANGED, SERVICE_UNAVAILABLE, REJECTED, FAILED }
    /** Even false/throw may follow a side effect; retain the target for observation. */
    public static final class Outcome {
        public final Result result;
        public final Snapshot requestedTarget;
        public final Exception error;
        private Outcome(Result result, Snapshot target) { this(result, target, null); }
        private Outcome(Result result, Snapshot target, Exception error) {
            this.result = result; this.requestedTarget = target; this.error = error;
        }
    }
    public static final class Aborted extends Exception {
        public final Result result;
        public Aborted(Result result, String reason) { super(reason); this.result = result; }
    }
    public interface Probe { Snapshot foreground() throws Exception; }
    public interface ById { Snapshot read(int taskId) throws Exception; }
    public interface Pause { void pause() throws InterruptedException; }
    public interface Backend { boolean toggle(Snapshot target, boolean enterSmallWindow) throws Exception; }
    public static final class Snapshot {
        public final int taskId, userId, currentUserId, displayId, activityType, windowMode;
        public final String component;
        public final boolean visible, interactive, unlocked, protectedTarget, supportsMultiWindow;
        public final Object token;
        public Snapshot(int taskId, int userId, int currentUserId, int displayId, int activityType, int windowMode,
                        String component, boolean visible, boolean interactive, boolean unlocked,
                         boolean protectedTarget, boolean supportsMultiWindow) {
            this(taskId, userId, currentUserId, displayId, activityType, windowMode, component,
                visible, interactive, unlocked, protectedTarget, supportsMultiWindow, null);
        }
        public Snapshot(int taskId, int userId, int currentUserId, int displayId, int activityType, int windowMode,
                        String component, boolean visible, boolean interactive, boolean unlocked,
                        boolean protectedTarget, boolean supportsMultiWindow, Object token) {
            this.taskId = taskId; this.userId = userId; this.currentUserId = currentUserId; this.displayId = displayId;
            this.activityType = activityType; this.windowMode = windowMode; this.component = component;
            this.visible = visible; this.interactive = interactive; this.unlocked = unlocked;
            this.protectedTarget = protectedTarget; this.supportsMultiWindow = supportsMultiWindow;
            this.token = token;
        }
    }
    private TaskWindowGuard() {}
    public static boolean accessible(Snapshot s) {
        return s != null && s.taskId >= 0 && s.userId >= 0 && s.userId == s.currentUserId && s.displayId == 0 &&
            s.activityType == 1 && (s.windowMode == 1 || s.windowMode == 100) &&
            s.component != null && !s.component.isEmpty() && s.interactive && s.unlocked && !s.protectedTarget;
    }
    private static boolean eligible(Snapshot s) {
        return accessible(s) && s.visible && (s.windowMode != 1 || s.supportsMultiWindow);
    }
    /** Only one visible eligible candidate; a restricted task list may still be incomplete. */
    public static Snapshot uniqueVisibleSmall(java.util.List<Snapshot> candidates) {
        if(candidates==null || candidates.size()!=1)return null;
        Snapshot s=candidates.get(0);
        return eligible(s) && s.windowMode==100 ? s : null;
    }
    public static boolean sameContainer(Snapshot a, Snapshot b, Object firstToken, Object secondToken) {
        if (!accessible(a) || !accessible(b)) return false;
        if ((a.token != null && !Objects.equals(a.token, firstToken)) ||
            (b.token != null && !Objects.equals(b.token, secondToken))) return false;
        boolean identity = firstToken != null || secondToken != null
            ? firstToken != null && Objects.equals(firstToken, secondToken)
            : Objects.equals(a.component, b.component);
        return identity && a.taskId == b.taskId && a.userId == b.userId && a.currentUserId == b.currentUserId &&
            a.displayId == b.displayId && a.activityType == b.activityType;
    }
    public static boolean sameIdentity(Snapshot a, Snapshot b) {
        return a != null && b != null && sameContainer(a, b, a.token, b.token);
    }
    public static boolean inMode(Snapshot expected, Snapshot actual, int mode, boolean requireVisible) {
        return sameIdentity(expected, actual) && actual.windowMode == mode && (!requireVisible || actual.visible);
    }
    /** Revalidate again immediately before dispatch; still not an atomic OS transaction. */
    public static boolean stillMatches(Snapshot expected, Snapshot actual) {
        return eligible(expected) && eligible(actual) && inMode(expected, actual, expected.windowMode, true);
    }
    public static Result request(Probe probe, Backend backend) {
        return requestWithTarget(probe, backend).result;
    }
    public static Outcome requestWithTarget(Probe probe, Backend backend) {
        if (probe == null || backend == null) return new Outcome(Result.SERVICE_UNAVAILABLE, null);
        Snapshot target = null;
        try {
            Snapshot first = probe.foreground();
            if (!eligible(first)) return new Outcome(Result.UNSAFE_OR_UNSUPPORTED, null);
            Snapshot second = probe.foreground();
            if (!eligible(second)) return new Outcome(Result.UNSAFE_OR_UNSUPPORTED, null);
            if (!sameIdentity(first, second) || first.windowMode != second.windowMode) return new Outcome(Result.TARGET_CHANGED, null);
            // A false result or thrown exception may follow a partial side effect.
            // Never retry with a different token, API, shell command or new Activity.
            target = second;
            return backend.toggle(second, second.windowMode == 1)
                ? new Outcome(Result.REQUESTED, second) : new Outcome(Result.REJECTED, second);
        } catch (Aborted e) {
            return new Outcome(e.result, null, e);
        } catch (Exception e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            return new Outcome(target == null ? Result.FAILED : Result.UNKNOWN, target, e);
        }
    }
    /** True only for a visible, unlocked, exact same task now in the opposite
     * supported mode. This is an observed postcondition, not a promise the
     * transition will persist. Missing, changed or restricted targets are false. */
    public static boolean transitionObserved(Snapshot requested, Snapshot current) {
        return requested != null && inMode(requested, current, requested.windowMode == 1 ? 100 : 1, true);
    }

    /** Read-only polling always uses the dispatched ID, including false/throw outcomes. */
    public static Result verify(Outcome outcome, ById byId, Pause pause, int attempts) {
        if (outcome.requestedTarget == null) return outcome.result;
        for (int n = 0; n < attempts; n++) {
            try {
                if (transitionObserved(outcome.requestedTarget, byId.read(outcome.requestedTarget.taskId))) return Result.VERIFIED;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return outcome.result;
            } catch (Exception ignored) { /* A transient read failure can recover on the next observation. */ }
            if (n + 1 < attempts) {
                try { pause.pause(); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); return outcome.result; }
            }
        }
        return outcome.result;
    }
}
