import com.slimenull.customsidebuttonfunctions.zoom.*;
import java.util.*;
import java.util.concurrent.atomic.*;

public class CameraZoomSessionRunnerTest {
    static void ck(boolean v,String m){if(!v)throw new AssertionError(m);}
    static final class Clock implements TargetedPinchDispatcher.Clock {
        long now=200; public long now(){return now;} public void sleepUntil(long at){now=at;}
    }
    static CameraSessionLease.Snapshot snapshot(Object window,long now,long touch) {
        return new CameraSessionLease.Snapshot(7,10123,0,0,0,1080,2400,"camera/.Main",window,
            100,200,900,1800,now,1,touch,1,true,true,true,true,true,true,true,true);
    }
    static final class Injector implements TargetedPinchDispatcher.Injector {
        final List<PinchSequence.Frame> frames=new ArrayList<>(); int uid=-1,cancels;
        AtomicLong touch; int invalidateAt;
        public boolean send(int target,PinchSequence.Frame f,long down,long time) {
            uid=target; frames.add(f); if(touch!=null && frames.size()==invalidateAt)touch.incrementAndGet(); return true;
        }
        public boolean cancel(int target,PinchSequence.Frame f,long down,long time) {ck(target==uid,"cancel same uid");cancels++;return true;}
    }
    public static void main(String[] args) {
        Object window=new Object(); var clock=new Clock(); var touch=new AtomicLong(1);
        final var clock1=clock; final var touch1=touch;
        CameraSessionLease.Probe probe=()->snapshot(window,clock1.now(),touch1.get());
        var lease=CameraSessionLease.acquire(snapshot(window,clock1.now(),touch1.get()),probe,clock1::now);
        var runner=new CameraZoomSessionRunner(); var injector=new Injector();
        ck(runner.run(lease,PinchZoomPlanner.Direction.IN,.3f,160,clock,injector)==TargetedPinchDispatcher.Result.COMPLETED,"in dispatch");
        ck(injector.uid==10123 && injector.frames.size()==12 && injector.cancels==0,"target from lease");
        var first=injector.frames.get(1);var last=injector.frames.get(9);
        ck(first.x1-first.x0 < last.x1-last.x0,"zoom in expands");
        clock=new Clock(); final var clock2=clock; touch=new AtomicLong(1); final var touch2=touch;
        lease=CameraSessionLease.acquire(snapshot(window,clock2.now(),touch2.get()),()->snapshot(window,clock2.now(),touch2.get()),clock2::now);
        injector=new Injector();
        ck(runner.run(lease,PinchZoomPlanner.Direction.OUT,.3f,160,clock2,injector)==TargetedPinchDispatcher.Result.COMPLETED,"out dispatch");
        first=injector.frames.get(1);last=injector.frames.get(9);
        ck(first.x1-first.x0 > last.x1-last.x0,"zoom out contracts");
        clock=new Clock(); final var clock3=clock; touch=new AtomicLong(1); final var touch3=touch;
        lease=CameraSessionLease.acquire(snapshot(window,clock3.now(),touch3.get()),()->snapshot(window,clock3.now(),touch3.get()),clock3::now);
        injector=new Injector();injector.touch=touch3;injector.invalidateAt=2;
        ck(runner.run(lease,PinchZoomPlanner.Direction.IN,.3f,160,clock3,injector)==TargetedPinchDispatcher.Result.STALE,"touch invalidates");
        ck(injector.frames.size()==2 && injector.cancels==1,"one target-bound cancel");
        ck(runner.run(null,PinchZoomPlanner.Direction.IN,.3f,160,clock3,injector)==TargetedPinchDispatcher.Result.REJECTED,"null lease");
        ck(runner.run(lease,PinchZoomPlanner.Direction.IN,3f,160,clock3,injector)==TargetedPinchDispatcher.Result.REJECTED,"invalid strength");
        System.out.println("CameraZoomSessionRunner: lease-bound target, zoom direction and cancellation passed");
    }
}
