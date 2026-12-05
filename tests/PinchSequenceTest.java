import com.slimenull.customsidebuttonfunctions.zoom.PinchZoomPlanner;
import com.slimenull.customsidebuttonfunctions.zoom.PinchSequence;
import com.slimenull.customsidebuttonfunctions.zoom.PinchSequence.Frame;
import com.slimenull.customsidebuttonfunctions.zoom.PinchSequence.Kind;
import java.util.List;
public class PinchSequenceTest {
    static void check(boolean x,String s){if(!x)throw new AssertionError(s);}
    public static void main(String[] args) {
        for (PinchZoomPlanner.Direction direction : PinchZoomPlanner.Direction.values()) {
            for (int duration : new int[]{80,81,250,1000}) {
                var plan=PinchZoomPlanner.plan(100,200,1100,2200,direction,.3f,duration);
                List<Frame> list=PinchSequence.create(plan);
                check(list.size()==12,"frame count");
                check(list.get(0).kind==Kind.DOWN&&list.get(0).pointerCount==1&&list.get(0).elapsedMs==0,"down");
                check(list.get(1).kind==Kind.POINTER_DOWN&&list.get(1).actionPointerIndex==1&&list.get(1).pointerCount==2,"pointer down");
                check(list.get(10).kind==Kind.POINTER_UP&&list.get(10).actionPointerIndex==1&&list.get(10).pointerCount==2,"pointer up");
                check(list.get(11).kind==Kind.UP&&list.get(11).pointerCount==1&&list.get(11).elapsedMs==duration+2,"up");
                float last0=plan.x1Start,last1=plan.x2Start;
                for(int i=1;i<list.size();i++) check(list.get(i).elapsedMs>list.get(i-1).elapsedMs,"monotonic time");
                for(int i=2;i<10;i++) {
                    Frame f=list.get(i);check(f.kind==Kind.MOVE&&f.pointerCount==2,"move");
                    check(f.x0<f.x1&&f.x0>=200&&f.x1<=1000&&f.y0==1200&&f.y1==1200,"inside safe preview");
                    if(direction==PinchZoomPlanner.Direction.IN) check(f.x0<=last0&&f.x1>=last1,"expands");
                    else check(f.x0>=last0&&f.x1<=last1,"contracts");
                    last0=f.x0;last1=f.x1;
                }
                check(last0==plan.x1End&&last1==plan.x2End,"end geometry");
                try {list.clear();throw new AssertionError("mutable");} catch(UnsupportedOperationException ok) {}
            }
        }
        java.util.Random random=new java.util.Random(91273);
        for(int i=0;i<5000;i++) {
            float x=random.nextInt(10000), y=random.nextInt(10000), width=120+random.nextInt(5000), height=120+random.nextInt(5000);
            float strength=.05f+random.nextFloat()*.60f;
            int duration=80+random.nextInt(921);
            var direction=(i&1)==0 ? PinchZoomPlanner.Direction.IN : PinchZoomPlanner.Direction.OUT;
            var frames=PinchSequence.create(PinchZoomPlanner.plan(x,y,x+width,y+height,direction,strength,duration));
            for(Frame f:frames) {
                check(Float.isFinite(f.x0)&&Float.isFinite(f.y0)&&f.x0>=x&&f.x0<=x+width&&f.y0>=y&&f.y0<=y+height,"random pointer0 bounds");
                if(f.pointerCount==2) check(Float.isFinite(f.x1)&&Float.isFinite(f.y1)&&f.x1>=x&&f.x1<=x+width&&f.y1>=y&&f.y1<=y+height&&f.x0<f.x1,"random pointer1 bounds");
            }
        }
        try {PinchSequence.create(null);throw new AssertionError("null accepted");} catch(IllegalArgumentException ok) {}
        System.out.println("PinchSequence: directions, timing, lifecycle and 5000 randomized geometries passed");
    }
}
