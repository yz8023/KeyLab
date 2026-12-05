package com.slimenull.customsidebuttonfunctions;

/** JVM regression tests. These do not validate Android su or Shizuku privileges. */
public final class ShellProcessCaptureTest {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
    public static void main(String[] args) throws Exception {
        ShellProcessCapture.Result ok = ShellProcessCapture.run("sh", "printf hello; printf bad >&2", 3000);
        check(ok.exitCode == 0 && !ok.timedOut, "success exit");
        check(ok.stdout.equals("hello") && ok.stderr.equals("bad"), "separate streams");
        ShellProcessCapture.Result fail = ShellProcessCapture.run("sh", "exit 7", 3000);
        check(fail.exitCode == 7 && !fail.timedOut, "nonzero exit");
        ShellProcessCapture.Result large = ShellProcessCapture.run("sh", "yes x | head -c 50000", 3000);
        check(large.exitCode == 0 && large.stdoutTruncated, "large output should be drained and truncated");
        check(large.stdout.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= ShellProcessCapture.OUTPUT_LIMIT_BYTES, "output bound");
        ShellProcessCapture.Result both = ShellProcessCapture.run("sh", "i=0; while [ $i -lt 10000 ]; do printf x; printf y >&2; i=$((i+1)); done", 5000);
        check(both.exitCode == 0 && both.stdoutTruncated && both.stderrTruncated, "both streams must drain without deadlock");
        long start = System.nanoTime();
        ShellProcessCapture.Result timeout = ShellProcessCapture.run("sh", "sleep 3", 100);
        long ms = (System.nanoTime() - start) / 1_000_000;
        check(timeout.timedOut && timeout.exitCode == null && ms < 2500, "timeout must return promptly even if child holds pipe");
        ShellProcessCapture.Result missing = ShellProcessCapture.run("keylab-nonexistent-command", "", 1000);
        check(missing.exitCode == null && !missing.timedOut && !missing.error.isEmpty(), "start failure");
        final boolean[] interrupted = {false};
        Thread t = new Thread(() -> {
            try { ShellProcessCapture.run("sh", "sleep 3", 5000); }
            catch (InterruptedException expected) { interrupted[0] = true; }
        });
        t.start(); Thread.sleep(100); t.interrupt(); t.join(2000);
        check(!t.isAlive() && interrupted[0], "interruption");
        System.out.println("ShellProcessCapture: 8 scenarios passed");
    }
}
