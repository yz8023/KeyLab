package com.slimenull.customsidebuttonfunctions.xposed;

import java.util.Objects;

/**
 * Exact-task conservative gate for an experimental vendor window request. It does
 * not query Android, create an Activity, launch a task, or retry a side effect.
 * REQUESTED is a vendor acceptance only: never proof of a window transition.
 */
public final class TaskWindowGuard {
    public enum Result { VERIFIED, REQUESTED, UNSAFE_OR_UNSUPPORTED, TARGET_CHANGED, SERVICE_UNAVAILABLE, REJECTED, FAILED }
    /** The accepted target is retained solely for a read-only postcondition check. */
    public static final class Outcome {
        public final Result result;
        public final Snapshot requestedTarget;
        private Outcome(Result result, Snapshot target) { this.result = result; this.requestedTarget = target; }
    }
    public interface Probe { Snapshot foreground() throws Exception; }
    public interface Backend { boolean toggle(Snapshot target, boolean enterSmallWindow) throws Exception; }
    public static final class Snapshot {
        public final int taskId, userId, currentUserId, displayId, activityType, windowMode;
        public final String component;
        public final boolean visible, interactive, unlocked, protectedTarget, supportsMultiWindow;
        public Snapshot(int taskId, int userId, int currentUserId, int displayId, int activityType, int windowMode,
                        String component, boolean visible, boolean interactive, boolean unlocked,
                        boolean protectedTarget, boolean supportsMultiWindow) {
            this.taskId = taskId; this.userId = userId; this.currentUserId = currentUserId; this.displayId = displayId;
            this.activityType = activityType; this.windowMode = windowMode; this.component = component;
            this.visible = visible; this.interactive = interactive; this.unlocked = unlocked;
            this.protectedTarget = protectedTarget; this.supportsMultiWindow = supportsMultiWindow;
        }
    }
    private TaskWindowGuard() {}
    private static boolean eligible(Snapshot s) {
        return s != null && s.taskId >= 0 && s.userId >= 0 && s.userId == s.currentUserId && s.displayId == 0 &&
            s.activityType == 1 && (s.windowMode == 1 || s.windowMode == 100) &&
            s.component != null && !s.component.isEmpty() && s.visible && s.interactive && s.unlocked && !s.protectedTarget &&
            (s.windowMode != 1 || s.supportsMultiWindow);
    }
    /** Only one visible eligible candidate; a restricted task list may still be incomplete. */
    public static Snapshot uniqueVisibleSmall(java.util.List<Snapshot> candidates) {
        if(candidates==null || candidates.size()!=1)return null;
        Snapshot s=candidates.get(0);
        return eligible(s) && s.windowMode==100 ? s : null;
    }
    private static boolean sameTarget(Snapshot a, Snapshot b) {
        return a.taskId == b.taskId && a.userId == b.userId && a.currentUserId == b.currentUserId &&
            a.displayId == b.displayId && a.activityType == b.activityType && a.windowMode == b.windowMode &&
            Objects.equals(a.component, b.component);
    }
    /** Revalidate again immediately before dispatch; still not an atomic OS transaction. */
    public static boolean stillMatches(Snapshot expected, Snapshot actual) {
        return eligible(expected) && eligible(actual) && sameTarget(expected, actual);
    }
    public static Result request(Probe probe, Backend backend) {
        return requestWithTarget(probe, backend).result;
    }
    public static Outcome requestWithTarget(Probe probe, Backend backend) {
        if (probe == null || backend == null) return new Outcome(Result.SERVICE_UNAVAILABLE, null);
        try {
            Snapshot first = probe.foreground();
            if (!eligible(first)) return new Outcome(Result.UNSAFE_OR_UNSUPPORTED, null);
            Snapshot second = probe.foreground();
            if (!eligible(second)) return new Outcome(Result.UNSAFE_OR_UNSUPPORTED, null);
            if (!sameTarget(first, second)) return new Outcome(Result.TARGET_CHANGED, null);
            // A false result or thrown exception may follow a partial side effect.
            // Never retry with a different token, API, shell command or new Activity.
            return backend.toggle(second, second.windowMode == 1)
                ? new Outcome(Result.REQUESTED, second) : new Outcome(Result.REJECTED, null);
        } catch (Exception e) {
            return new Outcome(Result.FAILED, null);
        }
    }
    /** True only for a visible, unlocked, exact same task now in the opposite
     * supported mode. This is an observed postcondition, not a promise the
     * transition will persist. Missing, changed or restricted targets are false. */
    public static boolean transitionObserved(Snapshot requested, Snapshot current) {
        if (!eligible(requested) || !eligible(current)) return false;
        return requested.taskId == current.taskId && requested.userId == current.userId &&
            requested.currentUserId == current.currentUserId && requested.displayId == current.displayId &&
            requested.activityType == current.activityType && Objects.equals(requested.component, current.component) &&
            current.windowMode == (requested.windowMode == 1 ? 100 : 1);
    }
}
