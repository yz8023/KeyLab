package com.slimenull.customsidebuttonfunctions;

/** Local regression for single-dispatch safety, not a test of Root or Shizuku. */
public final class ShellExecutionRouterTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void scenario(boolean preferSu, boolean authorized, boolean result,
                                 int expectedSu, int expectedShizuku) {
        int[] calls = new int[2];
        boolean actual = ShellExecutionRouter.run(preferSu, authorized,
                () -> { calls[0]++; return result; },
                () -> { calls[1]++; return result; });
        check(actual == result, "result");
        check(calls[0] == expectedSu && calls[1] == expectedShizuku,
                "command must be dispatched exactly once, even on failure");
    }

    public static void main(String[] args) {
        for (boolean success : new boolean[] {true, false}) {
            scenario(false, true, success, 0, 1);
            scenario(false, false, success, 1, 0);
            scenario(true, true, success, 1, 0);
            scenario(true, false, success, 1, 0);
        }
        System.out.println("ShellExecutionRouter: 8 scenarios passed");
    }
}
