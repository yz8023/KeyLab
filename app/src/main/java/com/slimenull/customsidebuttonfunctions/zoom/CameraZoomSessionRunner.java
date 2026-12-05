package com.slimenull.customsidebuttonfunctions.zoom;

/**
 * Joins an already acquired, independently verified camera session to a targeted
 * pinch dispatch. It does not acquire camera/touch evidence, classify a swipe or
 * observe the resulting zoom. No production input hook calls this class yet.
 * Execute off the Android input, policy and main threads.
 */
public final class CameraZoomSessionRunner {
    private final TargetedPinchDispatcher dispatcher = new TargetedPinchDispatcher();

    /** Always derive both the UID and geometry from the same captured session. */
    public TargetedPinchDispatcher.Result run(CameraSessionLease lease,
            PinchZoomPlanner.Direction direction, float strength, int durationMs,
            TargetedPinchDispatcher.Clock clock, TargetedPinchDispatcher.Injector injector) {
        if (lease == null || direction == null || clock == null || injector == null)
            return TargetedPinchDispatcher.Result.REJECTED;
        final PinchZoomPlanner.Plan plan;
        try { plan = lease.plan(direction, strength, durationMs); }
        catch (IllegalArgumentException e) { return TargetedPinchDispatcher.Result.REJECTED; }
        return dispatcher.dispatch(lease.uid(), plan, lease, clock, injector);
    }
}
