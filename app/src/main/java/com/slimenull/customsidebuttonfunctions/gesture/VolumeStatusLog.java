package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Collections;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Whitelist-only extraction of untrusted diagnostic log status lines. Logcat is
 * not authenticated: a matching message does not prove the system route works. */
public final class VolumeStatusLog {
    private static final Pattern LINE = Pattern.compile("volume_route status=(armed|blocked) reason=([a-z_]+) uptime=([0-9]{1,19})\\s*$");
    private static final Set<String> BLOCK_REASONS = Collections.unmodifiableSet(new HashSet<>(Arrays.asList("already_stopped", "queue_overflow", "queue_rejected",
        "device_unverified", "power_unpaired", "router_invalid", "timer_or_worker_failure")));
    private VolumeStatusLog() {}
    public static List<String> events(String text, long start, long end) {
        if (text == null || start < 0 || end < start) return new ArrayList<>();
        Set<String> result = new LinkedHashSet<>();
        for (String line : text.split("\\r?\\n")) {
            if (!line.contains("KeyLabDiag")) continue;
            Matcher m = LINE.matcher(line);
            if (!m.find()) continue;
            try {
                long time = Long.parseLong(m.group(3));
                if (time < start || time > end) continue;
                String status = m.group(1), reason = m.group(2);
                if (!(status.equals("armed") && reason.equals("opt_in")) &&
                    !(status.equals("blocked") && BLOCK_REASONS.contains(reason))) continue;
                result.add("status=" + status + " reason=" + reason + " uptime=" + time);
                if (result.size() == 50) break;
            } catch (NumberFormatException ignored) { }
        }
        return new ArrayList<>(result);
    }
}
