import com.slimenull.customsidebuttonfunctions.zoom.PinchZoomPlanner;
import com.slimenull.customsidebuttonfunctions.zoom.PinchZoomPlanner.Direction;
public class PinchZoomPlannerTest {
    static void check(boolean x,String s) { if(!x)throw new AssertionError(s); }
    static void invalid(Runnable r) { try {r.run(); throw new AssertionError("missing reject");} catch(IllegalArgumentException ok) {} }
    public static void main(String[] args) {
        var in=PinchZoomPlanner.plan(0,100,1080,2200,Direction.IN,.3f,250);
        check(in.x1End<in.x1Start && in.x2End>in.x2Start,"zoom in diverges");
        check(in.x1End>=108 && in.x2End<=972 && in.y==1150,"inset and center");
        var out=PinchZoomPlanner.plan(100,0,2300,1080,Direction.OUT,.3f,250);
        check(out.x1End>out.x1Start && out.x2End<out.x2Start,"zoom out converges");
        check(out.y==540 && out.x1Start>=320 && out.x2Start<=2080,"landscape safety");
        invalid(()->PinchZoomPlanner.plan(0,0,100,100,Direction.IN,.3f,250));
        invalid(()->PinchZoomPlanner.plan(0,0,1000,1000,Direction.IN,Float.NaN,250));
        invalid(()->PinchZoomPlanner.plan(0,0,1000,1000,Direction.IN,.9f,250));
        invalid(()->PinchZoomPlanner.plan(0,0,1000,1000,Direction.IN,.3f,1));
        invalid(()->PinchZoomPlanner.plan(-Float.MAX_VALUE,0,Float.MAX_VALUE,1000,Direction.IN,.3f,250));
        invalid(()->PinchZoomPlanner.plan(3.0e38f,0,3.2e38f,1000,Direction.IN,.3f,250));
        System.out.println("PinchZoomPlanner: 10 checks passed");
    }
}
