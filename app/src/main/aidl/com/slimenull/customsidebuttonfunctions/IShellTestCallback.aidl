package com.slimenull.customsidebuttonfunctions;

interface IShellTestCallback {
    void onFinished(int uid, boolean hasExitCode, int exitCode, boolean timedOut,
                    String stdoutText, String stderrText, boolean stdoutTruncated,
                    boolean stderrTruncated, String error);
}
