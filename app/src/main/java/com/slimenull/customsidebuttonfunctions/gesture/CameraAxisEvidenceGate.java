package com.slimenull.customsidebuttonfunctions.gesture;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Passive, session-local getevent filter for the observed PLG110 cs_press candidate.
 * Device names and limits are evidence only, never an authorization to route gestures.
 * All non-allowlisted axes, unknown devices and ambiguous device identities are dropped.
 * This class keeps no device content or values other than the single accepted output line.
 */
public final class CameraAxisEvidenceGate {
    private static final Pattern ADD = Pattern.compile("^\\s*add device [0-9]{1,5}: (/dev/input/event[0-9]{1,5})\\s*$");
    private static final Pattern REMOVE = Pattern.compile("^\\s*remove device [0-9]{1,5}: (/dev/input/event[0-9]{1,5})\\s*$");
    private static final Pattern NAME = Pattern.compile("^\\s*name:\\s*\"([^\"\\r\\n]{1,80})\"\\s*$");
    private static final Pattern EVENT = Pattern.compile("^\\s*\\[\\s*([0-9]{1,12}\\.[0-9]{1,9})\\]\\s+(/dev/input/event[0-9]{1,5}):\\s+0003\\s+(0000|0019)\\s+([0-9a-fA-F]{8})\\s*$");
    private String pending, matched;
    private boolean ambiguous;
    private int accepted;

    /** Only call for the explicitly supported device/OS and an active user-started session. */
    public String accept(String line) {
        if (line == null || ambiguous) return null;
        Matcher m = ADD.matcher(line);
        if (m.matches()) {
            pending = m.group(1);
            if (pending.equals(matched)) matched = null; // replacement must be identified again
            return null;
        }
        m = REMOVE.matcher(line);
        if (m.matches()) {
            String removed = m.group(1);
            if (removed.equals(matched)) matched = null;
            if (removed.equals(pending)) pending = null;
            return null;
        }
        m = NAME.matcher(line);
        if (m.matches()) {
            if (pending != null && "cs_press".equals(m.group(1))) {
                if (matched != null && !matched.equals(pending)) { ambiguous = true; matched = null; }
                else matched = pending;
            }
            pending = null;
            return null;
        }
        m = EVENT.matcher(line);
        if (!m.matches()) {
            // An unrecognized line may be an incomplete or unexpected metadata format.
            if (!line.trim().isEmpty()) pending = null;
            return null;
        }
        pending = null;
        if (matched == null || !matched.equals(m.group(2))) return null;
        long raw;
        try { raw = Long.parseLong(m.group(4), 16); }
        catch (NumberFormatException ignored) { return null; }
        int value = (int) raw;
        if (m.group(3).equals("0000") ? (value < 0 || value > 100) : (value < -20 || value > 20)) return null;
        accepted = accepted == Integer.MAX_VALUE ? accepted : accepted + 1;
        return "[" + m.group(1) + "] " + m.group(2) + ": 0003 " + m.group(3) + " " + m.group(4).toLowerCase(Locale.ROOT);
    }
    public String status() { return ambiguous ? "ambiguous" : matched == null ? "not_identified" : "identified"; }
    public int acceptedCount() { return accepted; }
}
