package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Offline classification of diagnostic KeyEvents. Never used for event routing or interception. */
public final class AutoKeyAnalyzer {
    private AutoKeyAnalyzer() {}
    public enum Category { VOLUME_UP, VOLUME_DOWN, POWER, LEFT_CANDIDATE, CAMERA_CANDIDATE, OTHER_OR_CONFLICT }
    /** ROM constant names, not verified physical gestures. Never used for routing. */
    public enum CameraCodeHint { VENDOR_NAMED_SHORT, VENDOR_NAMED_LONG, VENDOR_NAMED_DOUBLE, VENDOR_NAMED_UP, VENDOR_NAMED_DOWN, AMBIGUOUS_OR_OTHER }
    public static CameraCodeHint cameraCodeHint(GuidedLogParser.Event e) {
        if (classify(e) != Category.CAMERA_CANDIDATE) return CameraCodeHint.AMBIGUOUS_OR_OTHER;
        if (e.keyCode == 767) return CameraCodeHint.VENDOR_NAMED_SHORT;
        if (e.keyCode == 768) return CameraCodeHint.VENDOR_NAMED_LONG;
        if (e.keyCode == 769) return CameraCodeHint.VENDOR_NAMED_DOUBLE;
        if (e.keyCode == 770) return CameraCodeHint.VENDOR_NAMED_UP;
        if (e.keyCode == 771) return CameraCodeHint.VENDOR_NAMED_DOWN;
        return CameraCodeHint.AMBIGUOUS_OR_OTHER;
    }
    public static final class Summary {
        public int down, up;
        public int total() { return down + up; }
    }
    public static final class Report {
        public final Map<Category, Summary> groups;
        public final List<GuidedLogParser.Event> events;
        Report(Map<Category, Summary> groups, List<GuidedLogParser.Event> events) {
            this.groups = Collections.unmodifiableMap(groups);
            this.events = Collections.unmodifiableList(events);
        }
    }
    /**
     * Android standard key codes are logical events, not proof of physical origin.
     * Vendor codes are candidates only, based on an examined Oplus framework;
     * codes may differ after OTA. The common 767 event does NOT imply a press or
     * either slide direction. Never infer an absent event or a duration.
     */
    public static Category classify(GuidedLogParser.Event e) {
        int k = e.keyCode, s = e.scanCode;
        if (k == 24 || k == 25 || k == 26) {
            int expected = k == 24 ? 115 : k == 25 ? 114 : 116;
            // Never reinterpret a contradictory protected scan code as the other key.
            if ((s == 114 || s == 115 || s == 116) && s != expected) return Category.OTHER_OR_CONFLICT;
            return k == 24 ? Category.VOLUME_UP : k == 25 ? Category.VOLUME_DOWN : Category.POWER;
        }
        if (s == 114 || s == 115 || s == 116 || k == 164) return Category.OTHER_OR_CONFLICT;
        if (k >= 780 && k <= 783) return Category.LEFT_CANDIDATE;
        if (k >= 765 && k <= 773) return Category.CAMERA_CANDIDATE;
        return Category.OTHER_OR_CONFLICT;
    }
    public static Report analyze(String log, long start, long end) {
        List<GuidedLogParser.Event> events = new ArrayList<>(GuidedLogParser.events(log, start, end));
        events.sort(Comparator.comparingLong((GuidedLogParser.Event e) -> e.time)
                .thenComparingInt(e -> e.keyCode).thenComparingInt(e -> e.scanCode).thenComparingInt(e -> e.action));
        EnumMap<Category, Summary> groups = new EnumMap<>(Category.class);
        for (Category c : Category.values()) groups.put(c, new Summary());
        for (GuidedLogParser.Event e : events) {
            Summary s = groups.get(classify(e));
            if (e.action == 0) s.down++;
            else if (e.action == 1) s.up++;
        }
        return new Report(groups, events);
    }
}
