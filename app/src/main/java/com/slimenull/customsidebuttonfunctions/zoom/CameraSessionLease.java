package com.slimenull.customsidebuttonfunctions.zoom;

/**
 * Fail-closed equality/freshness gate for a camera session. This is not an Android
 * camera, focus, touch or preview detector. The probe is responsible for deriving
 * every field from a continuously monitored and independently verified source.
 * An unverified source MUST set its verified flag false. This class is deliberately
 * not connected to any production hook; UID and task identity alone do not prove
 * the real preview region or exclusive ownership of a user's touch stream.
 */
public final class CameraSessionLease implements TargetedPinchDispatcher.Lease {
    public interface Probe { Snapshot read() throws Exception; }
    public interface Clock { long now(); }
    public static final class Snapshot {
        public final int taskId, uid, userId, displayId, rotation, displayWidth, displayHeight;
        public final String component;
        /** An opaque, locally verified window identity; object identity, not equality. */
        public final Object window;
        public final float left, top, right, bottom;
        public final long observedAt, focusEpoch, touchEpoch, settingsEpoch;
        public final boolean enabled, interactive, unlocked, foreground, cameraVerified, previewVerified, touchMonitorTrusted, touchIdle;
        public Snapshot(int taskId, int uid, int userId, int displayId, int rotation, int displayWidth, int displayHeight,
                        String component, Object window, float left, float top, float right, float bottom,
                        long observedAt, long focusEpoch, long touchEpoch, long settingsEpoch,
                        boolean enabled, boolean interactive, boolean unlocked, boolean foreground,
                        boolean cameraVerified, boolean previewVerified, boolean touchMonitorTrusted, boolean touchIdle) {
            this.taskId=taskId; this.uid=uid; this.userId=userId; this.displayId=displayId; this.rotation=rotation;
            this.displayWidth=displayWidth; this.displayHeight=displayHeight; this.component=component; this.window=window;
            this.left=left; this.top=top; this.right=right; this.bottom=bottom; this.observedAt=observedAt;
            this.focusEpoch=focusEpoch; this.touchEpoch=touchEpoch; this.settingsEpoch=settingsEpoch;
            this.enabled=enabled; this.interactive=interactive; this.unlocked=unlocked; this.foreground=foreground;
            this.cameraVerified=cameraVerified; this.previewVerified=previewVerified;
            this.touchMonitorTrusted=touchMonitorTrusted; this.touchIdle=touchIdle;
        }
    }
    private static final long MAX_SNAPSHOT_AGE_MS=80;
    private final Snapshot initial;
    private final Probe probe;
    private final Clock clock;
    private long previousTime, previousObservation;
    private boolean invalid;
    private CameraSessionLease(Snapshot initial, Probe probe, Clock clock, long now) {
        this.initial=initial; this.probe=probe; this.clock=clock; this.previousTime=now; this.previousObservation=initial.observedAt;
    }
    /** Acquires no system lock and cannot prevent changes immediately after a probe. */
    public static CameraSessionLease acquire(Snapshot initial, Probe probe, Clock clock) {
        if (probe==null || clock==null) return null;
        long now;
        try { now=clock.now(); } catch (Exception e) { return null; }
        return eligible(initial,now) ? new CameraSessionLease(initial,probe,clock,now) : null;
    }
    public PinchZoomPlanner.Plan plan(PinchZoomPlanner.Direction direction,float strength,int durationMs) {
        return PinchZoomPlanner.plan(initial.left,initial.top,initial.right,initial.bottom,direction,strength,durationMs);
    }
    public int uid() { return initial.uid; }
    @Override public synchronized boolean isStillSafe() {
        if (invalid) return false;
        try {
            Snapshot nowSnapshot=probe.read();
            long now=clock.now();
            if (now<previousTime || !eligible(nowSnapshot,now) || nowSnapshot.observedAt<previousObservation || !same(initial,nowSnapshot)) {
                invalid=true; return false;
            }
            previousTime=now; previousObservation=nowSnapshot.observedAt;
            return true;
        } catch (Exception e) { invalid=true; return false; }
    }
    private static boolean eligible(Snapshot s,long now) {
        if(s==null || now<0 || s.observedAt<0 || s.observedAt>now || now-s.observedAt>MAX_SNAPSHOT_AGE_MS ||
            s.taskId<0 || s.uid<0 || s.uid%100000<10000 || s.uid%100000>19999 || s.userId<0 || s.uid/100000!=s.userId ||
            s.displayId!=0 || s.rotation<0 || s.rotation>3 || s.displayWidth<120 || s.displayHeight<120 ||
            s.displayWidth>65536 || s.displayHeight>65536 || s.component==null || s.component.isEmpty() || s.window==null ||
            s.focusEpoch<0 || s.touchEpoch<0 || s.settingsEpoch<0 || !s.enabled || !s.interactive || !s.unlocked || !s.foreground ||
            !s.cameraVerified || !s.previewVerified || !s.touchMonitorTrusted || !s.touchIdle) return false;
        return Float.isFinite(s.left) && Float.isFinite(s.top) && Float.isFinite(s.right) && Float.isFinite(s.bottom) &&
            s.left>=0 && s.top>=0 && s.right<=s.displayWidth && s.bottom<=s.displayHeight &&
            s.right-s.left>=120 && s.bottom-s.top>=120;
    }
    private static boolean same(Snapshot a,Snapshot b) {
        return a.taskId==b.taskId && a.uid==b.uid && a.userId==b.userId && a.displayId==b.displayId &&
            a.rotation==b.rotation && a.displayWidth==b.displayWidth && a.displayHeight==b.displayHeight &&
            a.component.equals(b.component) && a.window==b.window &&
            Float.compare(a.left,b.left)==0 && Float.compare(a.top,b.top)==0 && Float.compare(a.right,b.right)==0 && Float.compare(a.bottom,b.bottom)==0 &&
            a.focusEpoch==b.focusEpoch && a.touchEpoch==b.touchEpoch && a.settingsEpoch==b.settingsEpoch;
    }
}
