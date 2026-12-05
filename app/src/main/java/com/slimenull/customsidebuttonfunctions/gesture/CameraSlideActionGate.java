package com.slimenull.customsidebuttonfunctions.gesture;

/** Experimental pass-through candidate gate. Never consumes a stock input event. */
public final class CameraSlideActionGate {
    public enum Decision { NONE, UP, DOWN }
    private final CameraSlidePulseTracker tracker = new CameraSlidePulseTracker();
    private Decision direction = Decision.NONE;
    private boolean invalid;
    public synchronized void cancel() { tracker.cancel(); direction=Decision.NONE; invalid=false; }
    public synchronized Decision observe(boolean allowed,String model,int sdk,int key,int scan,int action,int device,int source,int flags,long time,long downTime) {
        if(!allowed) { cancel(); return Decision.NONE; }
        if((scan==720||scan==722||scan==724) && action==0) { cancel(); return Decision.NONE; }
        CameraSlidePulseTracker.Observation observation=tracker.observe(model,sdk,key,scan,action,device,source,flags,time,downTime);
        switch(observation) {
            case CONTACT_BEGIN: direction=Decision.NONE; invalid=false; break;
            case CANDIDATE_A: if(direction==Decision.DOWN) invalid=true; else direction=Decision.UP; break;
            case CANDIDATE_B: if(direction==Decision.UP) invalid=true; else direction=Decision.DOWN; break;
            case CONTACT_END: Decision result=invalid?Decision.NONE:direction; cancel(); return result;
            case CANCELLED: cancel(); break;
            default: break;
        }
        return Decision.NONE;
    }
}
