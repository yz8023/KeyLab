import com.slimenull.customsidebuttonfunctions.zoom.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

public class TargetedPinchDispatcherTest {
    static void ck(boolean v,String m){if(!v)throw new AssertionError(m);}
    static class Clock implements TargetedPinchDispatcher.Clock {
        long time=1000; long lateness=0; boolean interrupt;
        public long now(){return time;}
        public void sleepUntil(long at) throws InterruptedException { if(interrupt)throw new InterruptedException(); time=at+lateness; }
    }
    static class Inject implements TargetedPinchDispatcher.Injector {
        final List<PinchSequence.Kind> kinds=new ArrayList<>();
        int failureAt=-1, attempts, cancels; long last=-1; int uid=-1;
        public boolean send(int target,PinchSequence.Frame f,long d,long e){ck(e>=d&&e>=last,"time monotonic");uid=target;last=e;kinds.add(f.kind);return ++attempts!=failureAt;}
        public boolean cancel(int target,PinchSequence.Frame f,long d,long e){ck(target==uid && e>=d && e>=last,"target-bound cancel");cancels++;return true;}
    }
    static PinchZoomPlanner.Plan plan(){return PinchZoomPlanner.plan(0,0,600,900,PinchZoomPlanner.Direction.IN,.3f,160);}
    public static void main(String[] args) throws Exception {
        var d=new TargetedPinchDispatcher(); var c=new Clock(); var i=new Inject();
        ck(d.dispatch(10123,plan(),()->true,c,i)==TargetedPinchDispatcher.Result.COMPLETED,"complete");
        ck(i.kinds.size()==12 && i.kinds.get(0)==PinchSequence.Kind.DOWN && i.kinds.get(11)==PinchSequence.Kind.UP && i.cancels==0,"sequence");
        i=new Inject(); c=new Clock();
        ck(d.dispatch(1000,plan(),()->true,c,i)==TargetedPinchDispatcher.Result.REJECTED && i.attempts==0,"deny system UID target");
        i=new Inject(); c=new Clock();
        ck(d.dispatch(10123,plan(),()->false,c,i)==TargetedPinchDispatcher.Result.STALE && i.cancels==0,"no down means no cancel");
        i=new Inject(); c=new Clock(); final AtomicInteger checks=new AtomicInteger();
        ck(d.dispatch(10123,plan(),()->checks.incrementAndGet()<4,c,i)==TargetedPinchDispatcher.Result.STALE,"lease change");
        ck(i.attempts==3 && i.cancels==1,"cancel once when lease changes");
        i=new Inject(); i.failureAt=2; c=new Clock();
        ck(d.dispatch(10123,plan(),()->true,c,i)==TargetedPinchDispatcher.Result.INJECTION_FAILED && i.cancels==1 && i.attempts==2,"failed injection no retry");
        i=new Inject(); c=new Clock(); c.lateness=121;
        ck(d.dispatch(10123,plan(),()->true,c,i)==TargetedPinchDispatcher.Result.STALE && i.attempts==0,"late frame not injected");
        i=new Inject(); c=new Clock(); final Clock delayed=c;
        ck(d.dispatch(10123,plan(),()->{ delayed.time += 121; return true; },c,i)==TargetedPinchDispatcher.Result.STALE && i.attempts==0,
            "a slow safety check must not inject a stale first frame");
        i=new Inject(); c=new Clock(); final Clock delayedSecond=c; final AtomicInteger secondChecks=new AtomicInteger();
        ck(d.dispatch(10123,plan(),()->{ if(secondChecks.incrementAndGet()==2) delayedSecond.time += 121; return true; },c,i)==TargetedPinchDispatcher.Result.STALE && i.attempts==1 && i.cancels==1,
            "a slow later safety check cancels the active gesture");
        i=new Inject(); c=new Clock(); c.interrupt=true;
        ck(d.dispatch(10123,plan(),()->true,c,i)==TargetedPinchDispatcher.Result.INTERRUPTED && Thread.interrupted(),"interrupted flag restored");
        CountDownLatch entered=new CountDownLatch(1), release=new CountDownLatch(1);
        var c2=new Clock(); var i2=new Inject();
        Thread t=new Thread(()->d.dispatch(10123,plan(),()->{entered.countDown();release.await(5,TimeUnit.SECONDS);return true;},c2,i2));
        t.start();ck(entered.await(5,TimeUnit.SECONDS),"first running");
        ck(new TargetedPinchDispatcher().dispatch(10123,plan(),()->true,new Clock(),new Inject())==TargetedPinchDispatcher.Result.BUSY,"no concurrent dispatch, even across instances");
        release.countDown();t.join(5000);ck(!t.isAlive(),"finished");
        ck(d.dispatch(10123,plan(),()->true,new Clock(),new Inject())==TargetedPinchDispatcher.Result.COMPLETED,"busy resets");
        System.out.println("TargetedPinchDispatcher: guarded sequence, failure, cancellation and concurrency passed");
    }
}
