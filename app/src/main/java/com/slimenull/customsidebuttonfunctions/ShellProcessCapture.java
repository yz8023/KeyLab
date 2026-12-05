package com.slimenull.customsidebuttonfunctions;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Runs exactly one process and continuously drains bounded output off the caller's thread. */
final class ShellProcessCapture {
    static final int OUTPUT_LIMIT_BYTES = 8192;
    static final long TIMEOUT_MS = 10_000;
    private static final long DRAIN_WAIT_MS = 500;

    static final class Result {
        final Integer exitCode;
        final boolean timedOut;
        final String stdout;
        final String stderr;
        final boolean stdoutTruncated;
        final boolean stderrTruncated;
        final String error;

        Result(Integer exitCode, boolean timedOut, String stdout, String stderr,
               boolean stdoutTruncated, boolean stderrTruncated, String error) {
            this.exitCode = exitCode;
            this.timedOut = timedOut;
            this.stdout = stdout;
            this.stderr = stderr;
            this.stdoutTruncated = stdoutTruncated;
            this.stderrTruncated = stderrTruncated;
            this.error = error;
        }
    }

    static Result run(String executable, String command, long timeoutMs) throws InterruptedException {
        if (timeoutMs <= 0) throw new IllegalArgumentException("timeout must be positive");
        Process process;
        try {
            process = new ProcessBuilder(executable, "-c", command).start();
        } catch (IOException | SecurityException e) {
            return new Result(null, false, "", "", false, false,
                    "Failed to start " + executable + ": " + e.getClass().getSimpleName());
        }
        try { process.getOutputStream().close(); } catch (IOException ignored) { }
        Drain out = new Drain(process.getInputStream());
        Drain err = new Drain(process.getErrorStream());
        Thread outThread = startDrain(out, "KeyLab-stdout");
        Thread errThread = startDrain(err, "KeyLab-stderr");
        boolean finished;
        try {
            finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!finished) process.destroyForcibly();
            // Descendants may keep pipe ends open. Never block forever waiting for EOF.
            outThread.join(DRAIN_WAIT_MS);
            errThread.join(DRAIN_WAIT_MS);
        } catch (InterruptedException interrupted) {
            process.destroyForcibly();
            closeAsync(process.getInputStream());
            closeAsync(process.getErrorStream());
            throw interrupted;
        }
        boolean incomplete = outThread.isAlive() || errThread.isAlive();
        if (outThread.isAlive()) closeAsync(process.getInputStream());
        if (errThread.isAlive()) closeAsync(process.getErrorStream());
        String error = incomplete ? "Output collection incomplete; a child process may still hold a pipe." : "";
        return new Result(finished ? process.exitValue() : null, !finished,
                out.text(), err.text(), out.truncated(), err.truncated(), error);
    }

    private static Thread startDrain(Drain drain, String name) {
        Thread thread = new Thread(drain, name);
        thread.setDaemon(true);
        thread.start();
        return thread;
    }
    private static void closeAsync(InputStream input) {
        // Closing a stream while another thread is blocked in read may itself block.
        Thread closer = new Thread(() -> {
            try { input.close(); } catch (IOException ignored) { }
        }, "KeyLab-pipe-close");
        closer.setDaemon(true);
        closer.start();
    }
    private static final class Drain implements Runnable {
        private final InputStream input;
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private boolean truncated;
        Drain(InputStream input) { this.input = input; }
        @Override public void run() {
            byte[] buffer = new byte[4096];
            try (InputStream in = input) {
                int count;
                while ((count = in.read(buffer)) != -1) {
                    synchronized (this) {
                        int available = OUTPUT_LIMIT_BYTES - bytes.size();
                        int keep = Math.min(available, count);
                        if (keep > 0) bytes.write(buffer, 0, keep);
                        if (keep < count) truncated = true;
                    }
                }
            } catch (IOException ignored) {
                // The caller closes the pipe during timeout or cancellation.
            }
        }
        synchronized String text() { return new String(bytes.toByteArray(), StandardCharsets.UTF_8); }
        synchronized boolean truncated() { return truncated; }
    }
    private ShellProcessCapture() { }
}
