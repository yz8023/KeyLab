package com.slimenull.customsidebuttonfunctions.zoom;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Offline multi-touch timeline. No MotionEvent creation, target discovery, input
 * injection, timing thread, or Android permission is implemented here. Before any
 * eventual use, a device-tested adapter must bind to an explicitly validated camera
 * preview and display, reject concurrent user touches, handle focus changes and
 * guarantee target-bound cancellation. A timeline alone cannot provide that safety.
 */
public final class PinchSequence {
    public enum Kind { DOWN, POINTER_DOWN, MOVE, POINTER_UP, UP }
    public static final class Frame {
        public final Kind kind;
        /** Relative time from DOWN; pointer IDs are always 0 then 1. */
        public final int elapsedMs, actionPointerIndex;
        public final float x0, y0, x1, y1;
        public final int pointerCount;
        private Frame(Kind kind, int elapsedMs, int index, int count, float x0, float y0, float x1, float y1) {
            this.kind=kind; this.elapsedMs=elapsedMs; actionPointerIndex=index; pointerCount=count;
            this.x0=x0; this.y0=y0; this.x1=x1; this.y1=y1;
        }
    }
    private PinchSequence() {}
    /** Fixed 8 evenly spaced moves to keep size and execution duration bounded. */
    public static List<Frame> create(PinchZoomPlanner.Plan p) {
        if (p == null || p.durationMs < 80 || p.durationMs > 1000
                || !Float.isFinite(p.x1Start) || !Float.isFinite(p.x1End)
                || !Float.isFinite(p.x2Start) || !Float.isFinite(p.x2End) || !Float.isFinite(p.y)
                || p.x1Start >= p.x2Start || p.x1End >= p.x2End)
            throw new IllegalArgumentException("invalid geometry");
        List<Frame> f = new ArrayList<>();
        f.add(new Frame(Kind.DOWN,0,0,1,p.x1Start,p.y,Float.NaN,Float.NaN));
        f.add(new Frame(Kind.POINTER_DOWN,1,1,2,p.x1Start,p.y,p.x2Start,p.y));
        for (int i=1; i<=8; i++) {
            // Compute in double to avoid overflow when subtracting otherwise finite floats.
            double t=i/8.0;
            float left=(float)(p.x1Start*(1-t)+p.x1End*t);
            float right=(float)(p.x2Start*(1-t)+p.x2End*t);
            if (!Float.isFinite(left) || !Float.isFinite(right) || left>=right) throw new IllegalArgumentException("invalid interpolation");
            f.add(new Frame(Kind.MOVE,1+(p.durationMs-1)*i/8,0,2,left,p.y,right,p.y));
        }
        f.add(new Frame(Kind.POINTER_UP,p.durationMs+1,1,2,p.x1End,p.y,p.x2End,p.y));
        f.add(new Frame(Kind.UP,p.durationMs+2,0,1,p.x1End,p.y,Float.NaN,Float.NaN));
        return Collections.unmodifiableList(f);
    }
}
