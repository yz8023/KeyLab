import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard.Result;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard.Snapshot;

public class TaskWindowGuardTest {
    static Snapshot snap(int id,int user,int current,int display,int type,int mode,String component,boolean visible,boolean interactive,boolean unlocked,boolean restricted,boolean supports) {
        return new Snapshot(id,user,current,display,type,mode,component,visible,interactive,unlocked,restricted,supports);
    }
    static Snapshot good(int id,int mode) { return snap(id,0,0,0,1,mode,"com.example/.Main",true,true,true,false,true); }
    static void check(boolean b,String m) { if(!b) throw new AssertionError(m); }
    static class Fake implements TaskWindowGuard.Backend { int calls,task; boolean entering,answer=true,throwAfter=false;
        public boolean toggle(Snapshot target, boolean enter) { calls++;task=target.taskId;entering=enter;if(throwAfter)throw new RuntimeException();return answer; } }
    static void denied(Snapshot s) { Fake f=new Fake(); check(TaskWindowGuard.request(()->s,f)==Result.UNSAFE_OR_UNSUPPORTED,"deny");check(f.calls==0,"must not invoke"); }
    public static void main(String[] args) {
        check(TaskWindowGuard.uniqueVisibleSmall(java.util.List.of()) == null,"no small window");
        check(TaskWindowGuard.uniqueVisibleSmall(java.util.List.of(good(1,100),good(2,100))) == null,"ambiguous small windows");
        check(TaskWindowGuard.uniqueVisibleSmall(java.util.List.of(good(1,100))).taskId == 1,"unique small window");
        check(TaskWindowGuard.uniqueVisibleSmall(java.util.List.of(good(1,1))) == null,"fullscreen is not a small window");
        check(TaskWindowGuard.uniqueVisibleSmall(java.util.List.of(snap(1,0,0,0,1,100,"x",true,true,false,false,true))) == null,"locked denied");
        Fake f=new Fake(); check(TaskWindowGuard.request(()->good(42,1),f)==Result.REQUESTED,"enter"); check(f.calls==1&&f.task==42&&f.entering,"exact task enter");
        f=new Fake(); Fake g=f; check(TaskWindowGuard.request(()->good(42,100),g)==Result.REQUESTED,"exit");check(!g.entering&&g.task==42,"exact task exit");
        denied(null);denied(snap(1,0,0,0,1,1,"x",false,true,true,false,true));
        denied(snap(1,0,0,0,1,1,"x",true,false,true,false,true));
        denied(snap(1,0,0,0,1,1,"x",true,true,false,false,true));
        denied(snap(1,0,0,0,1,1,"x",true,true,true,true,true));
        denied(snap(1,1,0,0,1,1,"x",true,true,true,false,true));
        denied(snap(1,0,0,1,1,1,"x",true,true,true,false,true));
        denied(snap(1,0,0,0,2,1,"x",true,true,true,false,true));
        denied(snap(1,0,0,0,1,5,"x",true,true,true,false,true));
        denied(snap(1,0,0,0,1,1,"x",true,true,true,false,false));
        denied(snap(-1,0,0,0,1,1,"x",true,true,true,false,true));
        denied(snap(1,0,0,0,1,1,"",true,true,true,false,true));
        final int[] n={0}; Fake changed=new Fake(); check(TaskWindowGuard.request(()-> ++n[0]==1?good(7,1):good(8,1),changed)==Result.TARGET_CHANGED,"task changed"); check(changed.calls==0,"changed must not invoke");
        n[0]=0; check(TaskWindowGuard.request(()-> ++n[0]==1?good(7,1):good(7,100),changed)==Result.TARGET_CHANGED,"mode changed");
        Fake fail=new Fake();fail.throwAfter=true;check(TaskWindowGuard.request(()->good(3,1),fail)==Result.UNKNOWN&&fail.calls==1,"no retry after throw; outcome unknown");
        Fake reject=new Fake();reject.answer=false;check(TaskWindowGuard.request(()->good(3,1),reject)==Result.REJECTED&&reject.calls==1,"no retry after false");
        check(TaskWindowGuard.stillMatches(good(4,1),good(4,1)),"revalidation same");
        check(!TaskWindowGuard.stillMatches(good(4,1),good(5,1)),"revalidation changed");
        check(!TaskWindowGuard.stillMatches(good(4,1),null),"revalidation missing");
        var accepted = TaskWindowGuard.requestWithTarget(()->good(12,1),new Fake());
        check(accepted.result==Result.REQUESTED && accepted.requestedTarget.taskId==12,"accepted retains requested task");
        check(TaskWindowGuard.transitionObserved(accepted.requestedTarget,good(12,100)),"same task entered small window");
        check(TaskWindowGuard.transitionObserved(good(12,100),good(12,1)),"same task returned fullscreen");
        check(!TaskWindowGuard.transitionObserved(good(12,1),good(12,1)),"acceptance alone not observed transition");
        check(!TaskWindowGuard.transitionObserved(good(12,1),good(13,100)),"different task not success");
        check(!TaskWindowGuard.transitionObserved(good(12,1),snap(12,0,0,0,1,100,"other/.Main",true,true,true,false,true)),"different top activity not success");
        check(!TaskWindowGuard.transitionObserved(good(12,1),snap(12,1,0,0,1,100,"com.example/.Main",true,true,true,false,true)),"other user not success");
        check(!TaskWindowGuard.transitionObserved(good(12,1),snap(12,0,0,0,1,100,"com.example/.Main",false,true,true,false,true)),"invisible not success");
        check(!TaskWindowGuard.transitionObserved(good(12,1),null),"missing not success");
        check(TaskWindowGuard.requestWithTarget(()->good(12,1),reject).requestedTarget.taskId==12,"rejection retains target for observation");
        check(TaskWindowGuard.request(null,reject)==Result.SERVICE_UNAVAILABLE,"unavailable");
        check(TaskWindowGuard.request(()->{throw new Exception();},reject)==Result.FAILED,"probe failed");
        verificationChecks();
        System.out.println("TaskWindowGuard: request guards and exact-task postcondition checks passed");
    }

    static Snapshot tokenSnapshot(int mode, String component, boolean visible, boolean supports, Object token) {
        return new Snapshot(42,0,0,0,1,mode,component,visible,true,true,false,supports,token);
    }
    static void verificationChecks() {
        Object token = new Object();
        Snapshot small = tokenSnapshot(100,"pkg/.First",true,true,token);
        Snapshot full = tokenSnapshot(1,"pkg/.Second",true,false,token);
        check(TaskWindowGuard.transitionObserved(small,full), "same container may change top activity and fullscreen support flag");
        check(!TaskWindowGuard.transitionObserved(small,tokenSnapshot(1,"pkg/.First",true,true,new Object())), "task id reuse rejected");
        check(!TaskWindowGuard.transitionObserved(small,tokenSnapshot(1,"pkg/.First",true,true,null)), "lost token rejected");
        check(!TaskWindowGuard.transitionObserved(small,tokenSnapshot(1,"pkg/.First",false,true,token)), "fullscreen must be visible");
        check(!TaskWindowGuard.sameContainer(small,full,new Object(),token), "explicit token must match original snapshot");
        check(!TaskWindowGuard.sameContainer(small,full,token,new Object()), "explicit token must match observed snapshot");
        var outcome = TaskWindowGuard.requestWithTarget(()->small,(target,enter)->false);
        final int[] reads={0}, pauses={0};
        Result result = TaskWindowGuard.verify(outcome,id->{
            check(id==42,"verification uses dispatched id even after focus changes");
            if (++reads[0]==1) throw new IllegalStateException("transient read");
            return reads[0]==2?small:full;
        },()->pauses[0]++,4);
        check(result==Result.VERIFIED && reads[0]==3 && pauses[0]==2,"false return still verified after delayed transition");
        outcome=TaskWindowGuard.requestWithTarget(()->small,(target,enter)->{throw new IllegalStateException("after change");});
        check(outcome.error!=null && TaskWindowGuard.verify(outcome,id->full,()->{},1)==Result.VERIFIED,
            "exception after side effect is verified without retry");
        check(TaskWindowGuard.verify(outcome,id->small,()->{},1)==Result.UNKNOWN,"unobserved exception stays unknown");
        check(TaskWindowGuard.verify(outcome,id->good(99,1),()->{},1)==Result.UNKNOWN,
            "another task reaching fullscreen cannot verify the requested task");
        outcome=TaskWindowGuard.requestWithTarget(()->small,(target,enter)->{
            throw new TaskWindowGuard.Aborted(Result.SERVICE_UNAVAILABLE,"missing WCT");
        });
        check(outcome.requestedTarget==null && outcome.result==Result.SERVICE_UNAVAILABLE,"pre-dispatch failure has no observation target");
        check(TaskWindowGuard.verify(outcome,id->{throw new AssertionError("unexpected read");},()->{},3)==Result.SERVICE_UNAVAILABLE,
            "aborted request never polled");
        outcome=TaskWindowGuard.requestWithTarget(()->small,(target,enter)->true);
        check(TaskWindowGuard.verify(outcome,id->small,()->{throw new InterruptedException();},2)==Result.REQUESTED,
            "interruption preserves unverified request");
        check(Thread.interrupted(),"interruption flag restored");
    }
}
