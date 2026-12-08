import com.slimenull.customsidebuttonfunctions.xposed.InputEventTime;

public class InputEventTimeTest {
    private static final long WALL = 1_800_000_000_000L;
    private static final long UPTIME = 123_456L;

    static void eq(long expected, long actual, String message) {
        if (expected != actual)
            throw new AssertionError(message + ": expected " + expected + " got " + actual);
    }

    static long convert(long timestamp, long uptime, long wall) {
        return InputEventTime.toUptimeMillis(timestamp / 1000, timestamp % 1000 * 1000, uptime, wall);
    }

    public static void main(String[] args) {
        eq(UPTIME, convert(UPTIME, UPTIME, WALL), "current monotonic");
        eq(UPTIME, convert(WALL, UPTIME, WALL), "current realtime");
        for (long age : new long[] {1, 250, 499, 500}) {
            eq(UPTIME - age, convert(UPTIME - age, UPTIME, WALL), "fresh monotonic " + age);
            eq(UPTIME - age, convert(WALL - age, UPTIME, WALL), "fresh realtime " + age);
        }
        for (long delta : new long[] {-501, -10_000, 1, 501}) {
            eq(InputEventTime.INVALID, convert(UPTIME + delta, UPTIME, WALL), "invalid monotonic " + delta);
            eq(InputEventTime.INVALID, convert(WALL + delta, UPTIME, WALL), "invalid realtime " + delta);
        }
        eq(InputEventTime.INVALID, convert(UPTIME, UPTIME, UPTIME), "identical clocks are ambiguous");
        eq(InputEventTime.INVALID, convert(UPTIME - 100, UPTIME, UPTIME + 100), "two fresh matches");
        eq(InputEventTime.INVALID, convert(WALL - 500, 499, WALL), "converted uptime would be negative");
        eq(0, convert(WALL - 500, 500, WALL), "converted uptime zero");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(-1, 0, UPTIME, WALL), "negative seconds");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(123, -1, UPTIME, WALL), "negative usec");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(123, 1_000_000, UPTIME, WALL), "usec upper bound");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(123, Long.MAX_VALUE, UPTIME, WALL), "huge usec");
        eq(123_999, InputEventTime.toUptimeMillis(123, 999_999, 124_000, WALL), "valid fractional usec");
        eq(UPTIME, InputEventTime.toUptimeMillis(123, 456_001, UPTIME, WALL), "same millisecond monotonic quantization");
        eq(UPTIME, InputEventTime.toUptimeMillis(WALL / 1000, 1, UPTIME, WALL), "same millisecond realtime quantization");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(122, 955_999, UPTIME, WALL), "over 500ms by one usec");
        eq(122_956, InputEventTime.toUptimeMillis(122, 956_001, UPTIME, WALL), "inside 500ms by one usec");
        eq(InputEventTime.INVALID, convert(UPTIME, -1, WALL), "negative uptime sample");
        eq(InputEventTime.INVALID, convert(UPTIME, UPTIME, -1), "negative wall sample");
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(Long.MAX_VALUE, 0, UPTIME, WALL), "seconds overflow");
        long maxSeconds = Long.MAX_VALUE / 1000;
        eq(InputEventTime.INVALID, InputEventTime.toUptimeMillis(maxSeconds, 808_000, Long.MAX_VALUE, WALL), "fraction addition overflow");
        eq(Long.MAX_VALUE, InputEventTime.toUptimeMillis(maxSeconds, 807_000, Long.MAX_VALUE, WALL), "largest representable millis");
        eq(UPTIME, convert(Long.MAX_VALUE, UPTIME, Long.MAX_VALUE), "extreme realtime offset");
        eq(InputEventTime.INVALID, convert(0, Long.MAX_VALUE, Long.MAX_VALUE - 1), "extreme stale clocks");
        long highWater = InputEventTime.acceptOrderedMillis(convert(WALL, UPTIME, WALL), InputEventTime.INVALID);
        eq(UPTIME, highWater, "initial realtime high-water mark");
        highWater = InputEventTime.acceptOrderedMillis(
            convert(WALL - 1990, UPTIME + 10, WALL - 1990), highWater);
        eq(UPTIME + 10, highWater, "realtime rollback across seconds preserves uptime order");

        highWater = InputEventTime.acceptOrderedMillis(1000, InputEventTime.INVALID);
        eq(1000, highWater, "first ordered timestamp");
        eq(1000, InputEventTime.acceptOrderedMillis(1000, highWater), "equal timestamp accepted");
        highWater = InputEventTime.acceptOrderedMillis(999, highWater);
        eq(1000, highWater, "one millisecond jitter retains high-water mark");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(998, highWater), "cumulative rollback rejected");
        eq(1001, InputEventTime.acceptOrderedMillis(1001, highWater), "advance after rejected rollback");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(InputEventTime.INVALID, highWater), "invalid conversion rejected");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(InputEventTime.INVALID, InputEventTime.INVALID), "invalid initial conversion rejected");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(
            convert(WALL - 501, UPTIME, WALL), highWater), "stale conversion remains invalid");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(
            convert(WALL + 1, UPTIME, WALL), highWater), "future conversion remains invalid");
        eq(0, InputEventTime.acceptOrderedMillis(0, InputEventTime.INVALID), "zero initial timestamp");
        eq(Long.MAX_VALUE, InputEventTime.acceptOrderedMillis(Long.MAX_VALUE - 1, Long.MAX_VALUE), "extreme one millisecond jitter");
        eq(InputEventTime.INVALID, InputEventTime.acceptOrderedMillis(0, Long.MAX_VALUE), "extreme rollback rejected without overflow");
        System.out.println("InputEventTime: fresh clock conversion, rollback tolerance and high-water ordering");
    }
}
