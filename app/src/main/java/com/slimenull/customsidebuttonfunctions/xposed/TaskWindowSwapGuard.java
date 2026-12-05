package com.slimenull.customsidebuttonfunctions.xposed;

/** Non-atomic two-task exchange. A partial side effect is never silently retried or rolled back. */
public final class TaskWindowSwapGuard {
    public enum Result { VERIFIED, UNSAFE, CHANGED, FIRST_REJECTED, PARTIAL, FAILED }
    public static final class Pair {
        public final TaskWindowGuard.Snapshot small, full;
        public Pair(TaskWindowGuard.Snapshot small, TaskWindowGuard.Snapshot full) {this.small=small;this.full=full;}
    }
    public interface Probe { Pair read() throws Exception; }
    public interface ById { TaskWindowGuard.Snapshot read(int taskId) throws Exception; }
    public interface Backend { boolean toggle(TaskWindowGuard.Snapshot target, boolean small) throws Exception; }
    public interface Waiter { boolean await(TaskWindowGuard.Snapshot previous) throws Exception; }
    private TaskWindowSwapGuard() {}
    private static boolean safe(Pair p) {
        return p!=null && p.small!=null && p.full!=null && p.small.taskId!=p.full.taskId &&
            p.small.userId==p.full.userId && p.small.displayId==p.full.displayId &&
            p.small.windowMode==100 && p.full.windowMode==1 &&
            TaskWindowGuard.stillMatches(p.small,p.small) && TaskWindowGuard.stillMatches(p.full,p.full);
    }
    public static Result swap(Probe probe, ById byId, Backend backend, Waiter waiter) {
        if(probe==null||byId==null||backend==null||waiter==null) return Result.UNSAFE;
        boolean attemptedFirst=false;
        try {
            Pair first=probe.read(); if(!safe(first))return Result.UNSAFE;
            Pair second=probe.read();
            if(!safe(second)||!TaskWindowGuard.stillMatches(first.small,second.small)||!TaskWindowGuard.stillMatches(first.full,second.full)) return Result.CHANGED;
            attemptedFirst=true;
            if(!backend.toggle(second.full,true)) return Result.FIRST_REJECTED;
            if(!waiter.await(second.full)) return Result.PARTIAL;
            TaskWindowGuard.Snapshot originalSmall=byId.read(second.small.taskId);
            TaskWindowGuard.Snapshot newSmall=byId.read(second.full.taskId);
            if(!TaskWindowGuard.stillMatches(second.small,originalSmall)||!TaskWindowGuard.transitionObserved(second.full,newSmall)) return Result.PARTIAL;
            if(!backend.toggle(originalSmall,false)) return Result.PARTIAL;
            if(!waiter.await(originalSmall)) return Result.PARTIAL;
            TaskWindowGuard.Snapshot newFull=byId.read(second.small.taskId), finalSmall=byId.read(second.full.taskId);
            return TaskWindowGuard.transitionObserved(second.small,newFull)&&TaskWindowGuard.transitionObserved(second.full,finalSmall) ? Result.VERIFIED : Result.PARTIAL;
        } catch(Exception e) { return attemptedFirst ? Result.PARTIAL : Result.FAILED; }
    }
}
