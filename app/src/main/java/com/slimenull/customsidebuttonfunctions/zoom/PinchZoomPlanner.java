package com.slimenull.customsidebuttonfunctions.zoom;

/** Pure geometry only. Does not inspect screens, inject input or request permissions. */
public final class PinchZoomPlanner {
    private PinchZoomPlanner() {}
    public enum Direction { IN, OUT }
    public static final class Plan {
        public final float x1Start, x1End, x2Start, x2End, y;
        public final int durationMs;
        Plan(float a,float b,float c,float d,float y,int ms) {
            x1Start=a; x1End=b; x2Start=c; x2End=d; this.y=y; durationMs=ms;
        }
    }
    /**
     * Coordinates refer to an explicit target preview rectangle in screen pixels,
     * not the whole screen. The caller must verify target app, display, foreground
     * window and absence of user touch before dispatching anything.
     */
    public static Plan plan(float left, float top, float right, float bottom,
                            Direction direction, float strength, int durationMs) {
        if (!Float.isFinite(left) || !Float.isFinite(top) || !Float.isFinite(right) || !Float.isFinite(bottom)
                || !Float.isFinite(strength) || direction == null || right <= left || bottom <= top
                || Math.abs(left) > 65536 || Math.abs(top) > 65536 || Math.abs(right) > 65536 || Math.abs(bottom) > 65536)
            throw new IllegalArgumentException("invalid rectangle or direction");
        float width = right-left, height=bottom-top;
        if (!Float.isFinite(width) || !Float.isFinite(height) || width < 120 || height < 120 || strength < 0.05f || strength > 0.65f
                || durationMs < 80 || durationMs > 1000)
            throw new IllegalArgumentException("unsafe gesture parameters");
        float cx=left+width/2f, cy=top+height/2f;
        // 10% margin keeps the generated pointers away from borders / system gestures.
        float maxHalfWidth=width*0.4f;
        float startRadius=Math.min(width*0.18f,maxHalfWidth/(1f+strength));
        float endRadius=Math.min(startRadius*(1f+strength), maxHalfWidth);
        if (direction==Direction.OUT) { float tmp=startRadius; startRadius=endRadius; endRadius=tmp; }
        float x1Start = cx-startRadius, x1End = cx-endRadius, x2Start = cx+startRadius, x2End = cx+endRadius;
        if (!Float.isFinite(cx) || !Float.isFinite(cy) || !Float.isFinite(x1Start) || !Float.isFinite(x1End)
                || !Float.isFinite(x2Start) || !Float.isFinite(x2End) || x1Start >= x2Start || x1End >= x2End
                || x1Start < left || x1End < left || x2Start > right || x2End > right || cy < top || cy > bottom)
            throw new IllegalArgumentException("non-representable gesture geometry");
        return new Plan(x1Start,x1End,x2Start,x2End,cy,durationMs);
    }
}
