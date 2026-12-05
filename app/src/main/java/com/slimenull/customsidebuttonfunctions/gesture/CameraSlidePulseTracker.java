package com.slimenull.customsidebuttonfunctions.gesture;

/** Passive tracker for candidate KeyEvent contacts; caller must validate hardware and safety. */
public final class CameraSlidePulseTracker {
    public enum Observation { NONE, CONTACT_BEGIN, CANDIDATE_A, CANDIDATE_B, CONTACT_END, CANCELLED }
    private static final int CANCELLED_FLAG=0x20, KEYBOARD_SOURCE=0x101;
    private static final long MAX_CONTACT_MS=10_000;
    private boolean contact;
    private int device, pulseCode;
    private long pulseDown;
    private long contactDown,lastTime;
    public void cancel(){ contact=false;device=-1;contactDown=-1;lastTime=-1;pulseCode=0;pulseDown=-1; }
    public Observation observe(String model,int sdk,int key,int scan,int action,int deviceId,int source,int flags,long eventTime,long downTime) {
        if(!"PLG110".equals(model)||sdk!=36){cancel();return Observation.NONE;}
        boolean touch=key==772&&scan==727, a=key==770&&scan==725, b=key==771&&scan==726;
        if(!touch&&!a&&!b)return Observation.NONE;
        if(deviceId<0||source!=KEYBOARD_SOURCE||eventTime<0||downTime<0||downTime>eventTime||(flags&CANCELLED_FLAG)!=0){boolean was=contact;cancel();return was?Observation.CANCELLED:Observation.NONE;}
        if(contact&&(deviceId!=device||eventTime<lastTime||eventTime-contactDown>MAX_CONTACT_MS)){cancel();return Observation.CANCELLED;}
        if(touch&&action==0){if(contact||downTime!=eventTime){boolean was=contact;cancel();return was?Observation.CANCELLED:Observation.NONE;}contact=true;device=deviceId;contactDown=downTime;lastTime=eventTime;return Observation.CONTACT_BEGIN;}
        if(!contact)return Observation.NONE;
        lastTime=eventTime;
        if(touch&&action==1){boolean matches=downTime==contactDown && pulseCode==0;cancel();return matches?Observation.CONTACT_END:Observation.CANCELLED;}
        if(a||b) {
            if(action==0 && downTime==eventTime && pulseCode==0) { pulseCode=key; pulseDown=downTime; return Observation.NONE; }
            if(action==1 && eventTime-downTime<=20 && (pulseCode==0 || (pulseCode==key && pulseDown==downTime))) {
                pulseCode=0; pulseDown=-1; return a?Observation.CANDIDATE_A:Observation.CANDIDATE_B;
            }
        }
        cancel();return Observation.CANCELLED;
    }
}
