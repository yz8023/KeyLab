package com.slimenull.customsidebuttonfunctions.gesture;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Offline evidence only: pair filtered EV_KEY edges from the same input device and code.
 * This is not a physical-key classifier, event normalizer for hooks, or input source.
 * Kernel clock correspondence with Android uptime is intentionally not assumed. */
public final class RawKeyPairAnalyzer {
    private RawKeyPairAnalyzer() {}
    private static final Pattern LINE = Pattern.compile("^\\s*\\[\\s*(\\d{1,12}\\.\\d{1,9})\\]\\s+(/dev/input/event\\d{1,5}):\\s+0001\\s+([0-9a-fA-F]{4})\\s+([0-9a-fA-F]{8})\\s*$");
    private static final int MAX_EVENTS = 5000, MAX_PAIRS = 1000, MAX_ACTIVE = 128;
    private static final long MAX_DURATION_MS = 60000;
    public static final class Pair {
        public final String device;
        public final int code;
        public final long downMs, upMs;
        private Pair(String device, int code, long downMs, long upMs) {
            this.device=device; this.code=code; this.downMs=downMs; this.upMs=upMs;
        }
    }
    public static final class Result {
        public final List<Pair> pairs;
        public final int unmatched, invalidated;
        public final boolean limited;
        private Result(List<Pair> pairs, int unmatched, int invalidated, boolean limited) {
            this.pairs=Collections.unmodifiableList(pairs); this.unmatched=unmatched;
            this.invalidated=invalidated; this.limited=limited;
        }
    }
    private static boolean permitted(int code) {
        return code == 114 || code == 115 || code == 116 || code == 143 || code == 148 || code == 149 ||
            code == 167 || code == 212 || code == 528 || code == 583 || (code >= 0x2c0 && code <= 0x2e7);
    }
    public static Result analyze(String text) {
        Map<String, Long> active = new LinkedHashMap<>();
        List<Pair> pairs = new ArrayList<>();
        int unmatched=0, invalidated=0, seen=0;
        boolean limited=false;
        if (text == null) text = "";
        for (String line : text.split("\\r?\\n")) {
            Matcher m=LINE.matcher(line);
            if (!m.matches()) continue;
            if (++seen > MAX_EVENTS) { limited=true; break; }
            try {
                int code=Integer.parseInt(m.group(3),16);
                long value=Long.parseLong(m.group(4),16);
                if (!permitted(code) || value > 2) continue;
                long time=new BigDecimal(m.group(1)).movePointRight(3).setScale(0, RoundingMode.DOWN).longValueExact();
                String device=m.group(2), key=device+":"+code;
                if (value == 2) continue; // key repeat is not a new DOWN
                if (value == 1) {
                    if (active.containsKey(key)) { if (active.get(key) >= 0) invalidated++; active.put(key,-1L); }
                    else if (active.size() < MAX_ACTIVE) active.put(key,time);
                    else { limited=true; invalidated++; }
                } else {
                    Long down=active.remove(key);
                    if (down == null) { unmatched++; continue; }
                    if (down < 0) continue; // ambiguous duplicate DOWN; wait for UP
                    if (time < down || time - down > MAX_DURATION_MS) { invalidated++; continue; }
                    if (pairs.size() == MAX_PAIRS) { limited=true; continue; }
                    pairs.add(new Pair(device,code,down,time));
                }
            } catch (NumberFormatException | ArithmeticException ignored) { invalidated++; }
        }
        unmatched += active.size();
        return new Result(pairs,unmatched,invalidated,limited);
    }
}
