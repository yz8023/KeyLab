package com.slimenull.customsidebuttonfunctions.xposed;

/** Non-atomic exchange with one guarded compensation after an explicit second-step rejection. */
public final class TaskWindowSwapGuard {
    public enum Result { VERIFIED, ROLLED_BACK, UNSAFE, CHANGED, FIRST_REJECTED, SENT_UNVERIFIED, UNKNOWN, PARTIAL, FAILED }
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
            boolean acceptedFirst;
            try { acceptedFirst = backend.toggle(second.full,true); }
            catch (TaskWindowGuard.Aborted e) {
                return e.result == TaskWindowGuard.Result.TARGET_CHANGED ? Result.CHANGED : Result.FAILED;
            }
            catch (InterruptedException e) { throw e; }
            catch (Exception e) {
                // Observe an ambiguous invocation, then stop before another mutation.
                waiter.await(second.full);
                return completed(second, byId) ? Result.VERIFIED : Result.PARTIAL;
            }
            if(!acceptedFirst) {
                waiter.await(second.full);
                if (completed(second, byId)) return Result.VERIFIED;
                return TaskWindowGuard.stillMatches(second.small, byId.read(second.small.taskId)) &&
                    TaskWindowGuard.stillMatches(second.full, byId.read(second.full.taskId))
                    ? Result.FIRST_REJECTED : Result.PARTIAL;
            }
            if(!waiter.await(second.full)) return completed(second, byId) ? Result.VERIFIED : Result.PARTIAL;
            TaskWindowGuard.Snapshot originalSmall=byId.read(second.small.taskId);
            TaskWindowGuard.Snapshot newSmall=byId.read(second.full.taskId);
            if(completed(second, byId)) return Result.VERIFIED;
            // Firmware may hide the old task in small or fullscreen mode during step one.
            // A stable token permits an explicit unhide/fullscreen request for that container.
            if(!TaskWindowGuard.sameIdentity(second.small,originalSmall) ||
                (originalSmall.windowMode != 100 && (originalSmall.windowMode != 1 || originalSmall.visible)) ||
                (!originalSmall.visible && second.small.token == null) ||
                !TaskWindowGuard.transitionObserved(second.full,newSmall)) return Result.PARTIAL;
            boolean acceptedSecond;
            try { acceptedSecond = backend.toggle(originalSmall,false); }
            catch (TaskWindowGuard.Aborted e) { return Result.PARTIAL; }
            catch (InterruptedException e) { throw e; }
            catch (Exception e) {
                waiter.await(second.small);
                return completed(second, byId) ? Result.VERIFIED : Result.PARTIAL;
            }
            if(!acceptedSecond) {
                waiter.await(second.small);
                if (completed(second, byId)) return Result.VERIFIED;
                // False alone is insufficient: the rejected call may have had a side effect.
                TaskWindowGuard.Snapshot retainedSmall=byId.read(second.small.taskId);
                TaskWindowGuard.Snapshot retainedNewSmall=byId.read(second.full.taskId);
                if(!TaskWindowGuard.stillMatches(second.small,retainedSmall) ||
                    !TaskWindowGuard.stillMatches(newSmall,retainedNewSmall)) return Result.PARTIAL;
                try { backend.toggle(retainedNewSmall,false); }
                catch (TaskWindowGuard.Aborted e) { return Result.PARTIAL; }
                catch (InterruptedException e) { throw e; }
                catch (Exception ignored) { /* Compensation may have completed before the exception. */ }
                waiter.await(retainedNewSmall);
                TaskWindowGuard.Snapshot restoredFull=byId.read(second.full.taskId);
                TaskWindowGuard.Snapshot restoredSmall=byId.read(second.small.taskId);
                return TaskWindowGuard.inMode(second.full,restoredFull,1,true) &&
                    TaskWindowGuard.inMode(second.small,restoredSmall,100,true) ? Result.ROLLED_BACK : Result.PARTIAL;
            }
            waiter.await(second.small);
            TaskWindowGuard.Snapshot newFull=byId.read(second.small.taskId), finalSmall=byId.read(second.full.taskId);
            return TaskWindowGuard.transitionObserved(second.small,newFull)&&TaskWindowGuard.transitionObserved(second.full,finalSmall) ? Result.VERIFIED : Result.PARTIAL;
        } catch(InterruptedException e) {
            Thread.currentThread().interrupt();
            return attemptedFirst ? Result.PARTIAL : Result.FAILED;
        } catch(Exception e) { return attemptedFirst ? Result.PARTIAL : Result.FAILED; }
    }

    private static boolean completed(Pair original, ById byId) throws Exception {
        return TaskWindowGuard.transitionObserved(original.small, byId.read(original.small.taskId)) &&
            TaskWindowGuard.transitionObserved(original.full, byId.read(original.full.taskId));
    }
}
