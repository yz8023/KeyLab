package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Parses only our own diagnostic lines inside a user-labelled uptime interval. */
public final class GuidedLogParser {
    private static final Pattern EVENT = Pattern.compile("source=([a-z-]+) keyCode=(-?\\d+) scanCode=(-?\\d+) action=(\\d+) repeat=(\\d+) time=(\\d+)(?: downTime=(\\d+) deviceId=(-?\\d+) inputSource=(-?\\d+) flags=(-?\\d+))?");
    private GuidedLogParser() {}
    public static final class Event {
        public final int keyCode, scanCode, action, repeat;
        public final long time;
        // Null for historical logs without extended metadata. Never use metadata as proof of identity.
        public final Long downTime;
        public final Integer deviceId, inputSource, flags;
        public String sources;
        Event(int keyCode, int scanCode, int action, int repeat, long time, String source,
              Long downTime, Integer deviceId, Integer inputSource, Integer flags) {
            this.keyCode = keyCode; this.scanCode = scanCode; this.action = action; this.repeat = repeat; this.time = time; this.sources = source;
            this.downTime = downTime; this.deviceId = deviceId; this.inputSource = inputSource; this.flags = flags;
        }
    }
    /** Deduplicate the same input observed by multiple hooks; preserve its sources. */
    public static List<Event> events(String raw, long start, long end) {
        if (start < 0 || end < start) return new ArrayList<>();
        Map<String, Event> unique = new LinkedHashMap<>();
        for (String line : raw.split("\\r?\\n")) {
            if (!line.contains("KeyLabDiag")) continue;
            Matcher m = EVENT.matcher(line);
            if (!m.find()) continue;
            try {
                int key = Integer.parseInt(m.group(2));
                int scan = Integer.parseInt(m.group(3));
                int action = Integer.parseInt(m.group(4));
                int repeat = Integer.parseInt(m.group(5));
                long at = Long.parseLong(m.group(6));
                if (at < start || at > end || (action != 0 && action != 1)) continue;
                Long downTime = m.group(7) == null ? null : Long.parseLong(m.group(7));
                Integer deviceId = m.group(8) == null ? null : Integer.parseInt(m.group(8));
                Integer inputSource = m.group(9) == null ? null : Integer.parseInt(m.group(9));
                Integer flags = m.group(10) == null ? null : Integer.parseInt(m.group(10));
                String id = key + ":" + scan + ":" + action + ":" + at + ":" + deviceId + ":" + downTime + ":" + inputSource + ":" + flags + ":" + repeat;
                Event event = unique.get(id);
                if (event == null) unique.put(id, new Event(key, scan, action, repeat, at, m.group(1), downTime, deviceId, inputSource, flags));
                else if (!java.util.Arrays.asList(event.sources.split(",")).contains(m.group(1))) event.sources += "," + m.group(1);
            } catch (NumberFormatException ignored) { /* malformed record */ }
        }
        return new ArrayList<>(unique.values());
    }
    /** A set of key/scan/action triples, independent of timestamps and source duplicates.
     * This can disprove distinct observed signatures, never prove physical direction. */
    public static String fingerprint(List<Event> events) {
        java.util.SortedSet<String> triples = new java.util.TreeSet<>();
        for (Event e : events) {
            if (e.action == 0 || e.action == 1) triples.add(e.keyCode + "/" + e.scanCode + "/" + e.action);
        }
        return String.join(";", triples);
    }
    public enum Comparison { NOT_ENOUGH, INDISTINGUISHABLE, DIFFERENT_CANDIDATES }
    public static Comparison compareCameraFingerprints(String press, String up, String down) {
        if (press == null || press.isEmpty() || up == null || up.isEmpty() || down == null || down.isEmpty())
            return Comparison.NOT_ENOUGH;
        java.util.Set<String> a = keyPairs(press), b = keyPairs(up), c = keyPairs(down);
        if (a.isEmpty() || b.isEmpty() || c.isEmpty()) return Comparison.NOT_ENOUGH;
        if (!java.util.Collections.disjoint(a, b) || !java.util.Collections.disjoint(a, c)
                || !java.util.Collections.disjoint(b, c)) return Comparison.INDISTINGUISHABLE;
        return Comparison.DIFFERENT_CANDIDATES;
    }
    private static java.util.Set<String> keyPairs(String fingerprint) {
        java.util.Set<String> pairs = new java.util.HashSet<>();
        for (String triple : fingerprint.split(";")) {
            String[] fields = triple.split("/", -1);
            if (fields.length != 3 || !fields[0].matches("-?\\d+") || !fields[1].matches("-?\\d+")
                    || !(fields[2].equals("0") || fields[2].equals("1"))) return java.util.Collections.emptySet();
            pairs.add(fields[0] + "/" + fields[1]);
        }
        return pairs;
    }

    public static boolean isCandidate(Event e, int expectedKey) {
        if (expectedKey >= 0) return e.keyCode == expectedKey;
        // When the target code is unknown, ignore navigation, power and volume
        // used to return to the app. This is still a candidate, not proof.
        return e.keyCode != 3 && e.keyCode != 4 && e.keyCode != 24 && e.keyCode != 25 && e.keyCode != 26 && e.keyCode != 187;
    }
}
