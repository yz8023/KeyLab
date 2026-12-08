package com.slimenull.customsidebuttonfunctions.xposed;

import java.util.Objects;

/** Process-local hide intent, bound to a container even when hiding is delayed. */
public final class HiddenTaskWindowGuard {
    public static final class Record {
        public final TaskWindowGuard.Snapshot target;
        private final Object token;
        private Record(TaskWindowGuard.Snapshot target, Object token) {
            this.target = target;
            this.token = token;
        }
    }

    /** Absence is conclusive only after a successful, untruncated task query. */
    public static final class Observation {
        public final TaskWindowGuard.Snapshot snapshot;
        public final Object token;
        private final boolean absent;
        private Observation(TaskWindowGuard.Snapshot snapshot, Object token, boolean absent) {
            this.snapshot = snapshot;
            this.token = token;
            this.absent = absent;
        }
        public static Observation unknown() { return new Observation(null, null, false); }
        public static Observation missing(boolean complete) { return new Observation(null, null, complete); }
        public static Observation found(TaskWindowGuard.Snapshot snapshot, Object token) {
            return new Observation(snapshot, token, false);
        }
    }

    private HiddenTaskWindowGuard() {}

    public static boolean shouldClear(Record record, Observation observation) {
        return observation != null && (invalidated(record, observation) ||
            restored(record, observation.snapshot, observation.token));
    }

    /** Eligibility failures (lock, power, current user, mode) do not erase hide intent. */
    public static boolean invalidated(Record record, Observation observation) {
        if (record == null || observation == null) return false;
        if (observation.absent) return true;
        TaskWindowGuard.Snapshot current = observation.snapshot;
        if (current == null || observation.token == null ||
            (current.token != null && !Objects.equals(current.token, observation.token))) return false;
        TaskWindowGuard.Snapshot target = record.target;
        return !Objects.equals(record.token, observation.token) || target.taskId != current.taskId ||
            target.userId != current.userId || target.displayId != current.displayId ||
            target.activityType != current.activityType;
    }

    public static Record pending(TaskWindowGuard.Snapshot before, Object token) {
        return before != null && before.windowMode == 100 && token != null &&
            TaskWindowGuard.stillMatches(before, before) &&
            TaskWindowGuard.sameContainer(before, before, token, token) ? new Record(before, token) : null;
    }

    public static boolean sameContainer(Record record, TaskWindowGuard.Snapshot current, Object token) {
        return record != null && record.token != null && token != null &&
            TaskWindowGuard.sameContainer(record.target, current, record.token, token);
    }

    public static Record record(TaskWindowGuard.Snapshot before, Object beforeToken,
                                TaskWindowGuard.Snapshot after, Object afterToken) {
        Record record = pending(before, beforeToken);
        return canRestore(record, after, afterToken) ? record : null;
    }

    /** A hidden container may change mode or top activity; task, user, display and lock gates still apply. */
    public static boolean canRestore(Record record, TaskWindowGuard.Snapshot current, Object token) {
        return sameContainer(record, current, token) && !current.visible;
    }

    public static boolean restored(Record record, TaskWindowGuard.Snapshot current, Object token) {
        return sameContainer(record, current, token) && current.visible && current.windowMode == 1;
    }
}
