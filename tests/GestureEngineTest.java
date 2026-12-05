import java.util.List;
import com.slimenull.customsidebuttonfunctions.gesture.GestureEngine;
import com.slimenull.customsidebuttonfunctions.gesture.GestureEngine.Gesture;

public class GestureEngineTest {
    private static void eq(List<Gesture> actual, Gesture... expected) {
        if (!actual.equals(List.of(expected))) throw new AssertionError("expected=" + List.of(expected) + " actual=" + actual);
    }
    private static GestureEngine g(boolean dbl, boolean lng) { return new GestureEngine(300, 600, dbl, lng); }
    public static void main(String[] args) {
        GestureEngine e = g(false, true); eq(e.down(0)); eq(e.up(50), Gesture.SINGLE);
        e = g(true, true); eq(e.down(0)); eq(e.up(50)); if(e.nextDeadline()!=350) throw new AssertionError(); eq(e.advanceTo(349)); eq(e.advanceTo(350),Gesture.SINGLE);
        e = g(true, true); eq(e.down(0)); eq(e.up(50)); eq(e.down(200)); eq(e.up(220),Gesture.DOUBLE); eq(e.advanceTo(1000));
        e = g(true, true); eq(e.down(0)); eq(e.down(1)); eq(e.advanceTo(600),Gesture.LONG); eq(e.up(700)); eq(e.advanceTo(1200));
        e = g(true, true); eq(e.down(0)); eq(e.up(50)); eq(e.down(200)); eq(e.advanceTo(800),Gesture.LONG); eq(e.up(810)); eq(e.advanceTo(1200));
        e = g(true, true); eq(e.down(0)); eq(e.up(50)); eq(e.down(350),Gesture.SINGLE); eq(e.up(360)); eq(e.advanceTo(660),Gesture.SINGLE);
        e = g(true, true); eq(e.down(0)); e.cancel(); eq(e.up(50)); eq(e.advanceTo(1000));
        e = g(false, false); eq(e.down(0)); eq(e.advanceTo(1000)); eq(e.up(1001),Gesture.SINGLE);
        e = g(true, true); eq(e.up(0)); eq(e.down(1)); boolean failed=false; try {e.advanceTo(0);} catch(IllegalArgumentException ex){failed=true;} if(!failed) throw new AssertionError("monotonic guard");
        // Independent physical keys cannot turn each other's taps into a double click.
        GestureEngine left=g(true,true), right=g(true,true); eq(left.down(0)); eq(left.up(20)); eq(right.down(30)); eq(right.up(40)); eq(left.advanceTo(320),Gesture.SINGLE); eq(right.advanceTo(340),Gesture.SINGLE);
        System.out.println("GestureEngine: 10 scenarios passed");
    }
}
