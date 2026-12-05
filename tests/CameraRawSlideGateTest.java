import com.slimenull.customsidebuttonfunctions.gesture.CameraRawSlideGate;
import com.slimenull.customsidebuttonfunctions.gesture.CameraRawSlideGate.Result;

public class CameraRawSlideGateTest {
    static void eq(Result want, Result got) { if (want != got) throw new AssertionError("expected " + want + " got " + got); }
    static Result k(CameraRawSlideGate g, int code, int value, long t) { return g.observe(1, code, value, t); }
    public static void main(String[] args) {
        CameraRawSlideGate g = new CameraRawSlideGate();
        eq(Result.NONE, k(g,725,1,1)); eq(Result.NONE,k(g,725,0,1));
        eq(Result.NONE, k(g,727,1,10)); eq(Result.NONE,k(g,725,1,11)); eq(Result.NONE,k(g,725,0,11));
        eq(Result.NONE,k(g,725,1,12)); eq(Result.NONE,k(g,725,0,12));
        eq(Result.UP,k(g,727,0,20));
        eq(Result.NONE,k(g,727,1,30)); eq(Result.NONE,k(g,726,1,31)); eq(Result.NONE,k(g,726,0,32)); eq(Result.DOWN,k(g,727,0,35));
        eq(Result.NONE,k(g,727,1,40)); eq(Result.NONE,k(g,725,1,41)); eq(Result.CANCELLED,k(g,726,0,42));
        eq(Result.NONE,k(g,725,1,43)); eq(Result.NONE,k(g,725,0,43)); eq(Result.NONE,k(g,727,0,44));
        eq(Result.NONE,k(g,727,1,50)); eq(Result.NONE,k(g,725,1,50)); eq(Result.NONE,k(g,725,0,50)); eq(Result.CANCELLED,k(g,722,1,51)); eq(Result.NONE,k(g,725,1,52)); eq(Result.NONE,k(g,725,0,52)); eq(Result.NONE,k(g,727,0,53));
        eq(Result.NONE,k(g,727,1,55)); eq(Result.NONE,k(g,725,1,56)); eq(Result.NONE,k(g,725,0,56));
        eq(Result.NONE,k(g,726,1,57)); eq(Result.CANCELLED,k(g,726,0,57)); eq(Result.NONE,k(g,727,0,58));
        eq(Result.NONE,k(g,727,1,60)); eq(Result.CANCELLED,g.observe(0,3,0,61)); eq(Result.NONE,k(g,727,0,62));
        eq(Result.NONE,k(g,727,1,100)); eq(Result.NONE,k(g,725,1,101)); eq(Result.CANCELLED,k(g,725,0,200)); eq(Result.NONE,k(g,727,0,201));
        eq(Result.NONE,k(g,727,1,300)); eq(Result.CANCELLED,k(g,725,1,299));
        g.reset(); eq(Result.NONE,k(g,727,1,500)); eq(Result.CANCELLED,k(g,725,1,10501));
        System.out.println("CameraRawSlideGate: one action per complete contact, malformed streams and presses fail closed");
    }
}
