import com.slimenull.customsidebuttonfunctions.gesture.CameraSlidePulseTracker;
import com.slimenull.customsidebuttonfunctions.gesture.CameraSlidePulseTracker.Observation;

public class CameraSlidePulseTrackerTest {
    static void ck(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    static Observation e(CameraSlidePulseTracker t,int key,int scan,int action,int dev,int flags,long now,long down) {
        return t.observe("PLG110",36,key,scan,action,dev,257,flags,now,down);
    }
    public static void main(String[] args) {
        CameraSlidePulseTracker t=new CameraSlidePulseTracker();
        ck(e(t,770,725,1,4,8,11,11)==Observation.NONE,"pulse outside contact ignored");
        ck(e(t,772,727,0,4,8,100,100)==Observation.CONTACT_BEGIN,"contact begins");
        for (int i=101;i<151;i++) ck(e(t,770,725,1,4,8,i,i)==Observation.CANDIDATE_A,"high frequency candidate A, not clicks");
        ck(e(t,771,726,1,4,8,151,150)==Observation.CANDIDATE_B,"candidate pulse may span one millisecond");
        ck(e(t,772,727,1,4,8,160,100)==Observation.CONTACT_END,"matching end");
        ck(e(t,771,726,1,4,8,161,161)==Observation.NONE,"no action after release");
        ck(e(t,772,727,0,4,8,200,200)==Observation.CONTACT_BEGIN,"new contact");
        ck(e(t,770,725,1,5,8,201,201)==Observation.CANCELLED,"device changed");
        ck(e(t,770,725,1,4,8,202,202)==Observation.NONE,"no replay after device change");
        e(t,772,727,0,4,8,300,300);
        ck(e(t,771,726,1,4,0x28,301,301)==Observation.CANCELLED,"cancel flag");
        e(t,772,727,0,4,8,400,400);
        ck(e(t,772,727,1,4,8,410,409)==Observation.CANCELLED,"down time mismatch");
        e(t,772,727,0,4,8,500,500);
        ck(e(t,770,725,1,4,8,499,499)==Observation.CANCELLED,"time reversal");
        e(t,772,727,0,4,8,600,600);
        ck(e(t,770,725,1,4,8,10601,10601)==Observation.CANCELLED,"contact expired");
        ck(t.observe("other",36,772,727,0,4,257,8,700,700)==Observation.NONE,"wrong model");
        ck(t.observe("PLG110",35,772,727,0,4,257,8,700,700)==Observation.NONE,"wrong SDK");
        ck(t.observe("PLG110",36,772,727,0,4,0,8,700,700)==Observation.NONE,"wrong source");
        System.out.println("CameraSlidePulseTracker: passive contact, candidate pulses, cancellation and identity guards passed");
    }
}
