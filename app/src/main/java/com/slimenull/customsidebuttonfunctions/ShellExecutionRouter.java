package com.slimenull.customsidebuttonfunctions;

/** Selects one backend before execution. Never retry a possibly executed command. */
final class ShellExecutionRouter {
    interface Backend {
        boolean execute();
    }

    static boolean run(boolean preferSu, boolean shizukuAuthorized, Backend su, Backend shizuku) {
        // Failure, timeout or a lost callback does not mean a command had no side effects.
        // Replaying it using another identity could perform a destructive operation twice.
        return preferSu || !shizukuAuthorized ? su.execute() : shizuku.execute();
    }

    private ShellExecutionRouter() {}
}
