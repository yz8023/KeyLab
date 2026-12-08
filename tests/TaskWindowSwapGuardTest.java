import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard.Snapshot;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowSwapGuard;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowSwapGuard.*;
import com.slimenull.customsidebuttonfunctions.xposed.HiddenTaskWindowGuard;
public class TaskWindowSwapGuardTest {
 static Snapshot snap(int id,int mode){return new Snapshot(id,0,0,0,1,mode,"pkg"+id+"/.Main",true,true,true,false,true);}
 static Snapshot state(int id,int user,int currentUser,int display,int type,int mode,String component,
                       boolean visible,boolean interactive,boolean unlocked,boolean protectedTarget){
   return new Snapshot(id,user,currentUser,display,type,mode,component,visible,interactive,unlocked,protectedTarget,true);
 }
 static void ck(boolean b,String s){if(!b)throw new AssertionError(s);}
 static class Fake implements Probe,ById,Backend,Waiter {
   int a=100,b=1,calls,reads; boolean failFirst,failSecond,throwFirst,waitFail,change;
     boolean secondSideEffect,throwSecond,failRollback,throwRollback,rollbackNoEffect,rollbackWaitFail,rollbackSideEffect;
     boolean hideOriginal,autoComplete,replaceOriginal,firstSideEffect,noTokens,hiddenFull;
    final Object originalToken=new Object(), fullToken=new Object(), replacementToken=new Object();
   boolean missingOriginal,missingNew,changedOriginal,changedNew,finalOriginalChanged,lockedAfterSecond;
    Snapshot task(int id,int mode){
      return new Snapshot(id,0,0,0,1,mode,"pkg"+id+"/.Main",!(id==1&&hideOriginal&&calls==1),true,true,false,true,
        noTokens?null:(id==1?(replaceOriginal&&calls>0?replacementToken:originalToken):fullToken));
    }
    public Pair read(){reads++;return new Pair(task(change&&reads==2?3:1,a),task(2,b));}
   public Snapshot read(int id){
     if(calls>=2){
       if(id==1&&missingOriginal||id==2&&missingNew)return null;
       if(id==1&&changedOriginal||id==2&&changedNew||id==1&&calls==3&&finalOriginalChanged)return snap(9,100);
       if(lockedAfterSecond)return state(id,0,0,0,1,100,"pkg"+id+"/.Main",true,true,false,false);
     }
      return id==1?task(1,a):task(2,b);
   }
   public boolean toggle(Snapshot s,boolean small){
      calls++;
      if(calls==3&&rollbackSideEffect)b=1;
      if(calls==1&&firstSideEffect){b=100;if(autoComplete)a=1;}
      if(throwFirst||calls==2&&throwSecond||calls==3&&throwRollback){
        if(calls==2&&secondSideEffect)a=1;
        throw new IllegalStateException();
      }
      if(calls==1&&failFirst||calls==3&&failRollback)return false;
     if(calls==2&&failSecond){if(secondSideEffect)a=1;return false;}
     if(calls==3&&rollbackNoEffect)return true;
      if(s.taskId==1)a=small?100:1;else b=small?100:1;
       if(calls==1&&(autoComplete||hiddenFull))a=1;
     return true;
   }
    public boolean await(Snapshot s){return !waitFail&&!(calls==3&&rollbackWaitFail)&&TaskWindowGuard.transitionObserved(s,read(s.taskId));}
 }
 static Result run(Fake f){return TaskWindowSwapGuard.swap(f,f,f,f);}
 public static void main(String[] args){
   Fake f=new Fake();ck(run(f)==Result.VERIFIED && f.calls==2 && f.a==1&&f.b==100,"two tasks exchange modes");
   f=new Fake();f.change=true;ck(run(f)==Result.CHANGED&&f.calls==0,"race before mutation");
   f=new Fake();f.failFirst=true;ck(run(f)==Result.FIRST_REJECTED&&f.calls==1,"no retry on rejection");
    f=new Fake();f.failSecond=true;ck(run(f)==Result.ROLLED_BACK&&f.calls==3&&f.a==100&&f.b==1,"confirmed compensation restores original pair");
     f=new Fake();f.failSecond=true;f.secondSideEffect=true;ck(run(f)==Result.VERIFIED&&f.calls==2,"observed completion after false avoids compensation");
    f=new Fake();f.throwSecond=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"ambiguous second exception forbids compensation");
    f=new Fake();f.failSecond=true;f.missingOriginal=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"missing original forbids compensation");
    f=new Fake();f.failSecond=true;f.missingNew=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"missing new small forbids compensation");
    f=new Fake();f.failSecond=true;f.changedOriginal=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"changed original forbids compensation");
    f=new Fake();f.failSecond=true;f.changedNew=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"changed new small forbids compensation");
    f=new Fake();f.failSecond=true;f.lockedAfterSecond=true;ck(run(f)==Result.PARTIAL&&f.calls==2,"lock after rejection forbids compensation");
    f=new Fake();f.failSecond=true;f.failRollback=true;ck(run(f)==Result.PARTIAL&&f.calls==3,"rejected compensation is partial without retry");
    f=new Fake();f.failSecond=true;f.throwRollback=true;ck(run(f)==Result.PARTIAL&&f.calls==3,"throwing compensation is partial without retry");
    f=new Fake();f.failSecond=true;f.rollbackNoEffect=true;ck(run(f)==Result.PARTIAL&&f.calls==3,"accepted compensation requires final observed full");
     f=new Fake();f.failSecond=true;f.rollbackWaitFail=true;ck(run(f)==Result.ROLLED_BACK&&f.calls==3,"final observed pair confirms rollback after waiter timeout");
     f=new Fake();f.failSecond=true;f.failRollback=true;f.rollbackSideEffect=true;
     ck(run(f)==Result.ROLLED_BACK&&f.calls==3,"false compensation acknowledgement still observes restored pair");
     f=new Fake();f.failSecond=true;f.throwRollback=true;f.rollbackSideEffect=true;
     ck(run(f)==Result.ROLLED_BACK&&f.calls==3,"throw after compensation side effect still observes restored pair");
    f=new Fake();f.failSecond=true;f.finalOriginalChanged=true;ck(run(f)==Result.PARTIAL&&f.calls==3,"both final identities required for rolled back");
   f=new Fake();f.waitFail=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"never second call without first verification");
    f=new Fake();f.throwFirst=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"exception can have side effect");
    f=new Fake();f.hideOriginal=true;ck(run(f)==Result.VERIFIED&&f.calls==2,"stable token permits hidden original during exchange");
     f=new Fake();f.hideOriginal=true;f.noTokens=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"hidden original requires stable token");
     f=new Fake();f.hideOriginal=true;f.hiddenFull=true;
     ck(run(f)==Result.VERIFIED&&f.calls==2,"hidden fullscreen intermediate is explicitly unhidden and raised");
     f=new Fake();f.hideOriginal=true;f.hiddenFull=true;f.noTokens=true;
     ck(run(f)==Result.PARTIAL&&f.calls==1,"hidden fullscreen intermediate requires original token");
     f=new Fake();f.hideOriginal=true;f.hiddenFull=true;f.replaceOriginal=true;
     ck(run(f)==Result.PARTIAL&&f.calls==1,"replacement hidden fullscreen container is never restored");
     f=new Fake();f.autoComplete=true;ck(run(f)==Result.VERIFIED&&f.calls==1,"firmware completes both transitions without second dispatch");
     f=new Fake();f.autoComplete=true;f.waitFail=true;
     ck(run(f)==Result.VERIFIED&&f.calls==1,"final observed pair confirms completion after waiter timeout");
    f=new Fake();f.replaceOriginal=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"replacement container prevents second dispatch");
    f=new Fake();f.failFirst=true;f.firstSideEffect=true;f.autoComplete=true;
    ck(run(f)==Result.VERIFIED&&f.calls==1,"false first acknowledgement still observes completed pair");
    f=new Fake();f.throwFirst=true;f.firstSideEffect=true;f.autoComplete=true;
    ck(run(f)==Result.VERIFIED&&f.calls==1,"throw after first side effect still observes completed pair");
    f=new Fake();f.failFirst=true;f.firstSideEffect=true;
    ck(run(f)==Result.PARTIAL&&f.calls==1,"false first acknowledgement with one changed task remains partial");
     f=new Fake();f.throwSecond=true;f.secondSideEffect=true;
     ck(run(f)==Result.VERIFIED&&f.calls==2,"throw after second side effect is verified without compensation");
     Fake unavailable=new Fake();
     ck(TaskWindowSwapGuard.swap(unavailable,unavailable,(target,small)->{
       throw new TaskWindowGuard.Aborted(TaskWindowGuard.Result.SERVICE_UNAVAILABLE,"missing vendor method");
     },unavailable)==Result.FAILED&&unavailable.calls==0,"missing API is preparation failure");
     Fake changed=new Fake();
     ck(TaskWindowSwapGuard.swap(changed,changed,(target,small)->{
       throw new TaskWindowGuard.Aborted(TaskWindowGuard.Result.TARGET_CHANGED,"target changed");
     },changed)==Result.CHANGED&&changed.calls==0,"target race is distinct from unavailable API");
    ck(TaskWindowSwapGuard.swap(null,null,null,null)==Result.UNSAFE,"missing probe");
     hiddenTaskChecks();
     hiddenTaskLifecycleChecks();
    System.out.println("TaskWindowSwapGuard: exchange, guarded compensation and exact hidden-task recovery passed");
  }

  static void hiddenTaskChecks(){
    Snapshot before=snap(1,100);
    Snapshot hidden=state(1,0,0,0,1,100,"pkg1/.Main",false,true,true,false);
    Object token=new Object(), replacement=new Object();
    HiddenTaskWindowGuard.Record record=HiddenTaskWindowGuard.record(before,token,hidden,token);
    ck(record!=null&&HiddenTaskWindowGuard.canRestore(record,hidden,token),"verified hide keeps exact token identity");
    ck(HiddenTaskWindowGuard.record(before,token,before,token)==null,"accepted hide with visible task is unverified");
    ck(HiddenTaskWindowGuard.record(before,token,hidden,replacement)==null,"replacement token invalidates hide");
    ck(HiddenTaskWindowGuard.record(snap(1,1),token,hidden,token)==null,"only small windows are recorded");
    ck(!HiddenTaskWindowGuard.canRestore(null,hidden,token),"no recovery without own hide record");
    ck(!HiddenTaskWindowGuard.canRestore(record,null,token),"missing hidden task fails closed");
    ck(!HiddenTaskWindowGuard.canRestore(record,hidden,replacement),"same numeric id with new token fails closed");
    ck(!HiddenTaskWindowGuard.canRestore(record,hidden,null),"unknown token fails closed");
    ck(!HiddenTaskWindowGuard.canRestore(record,before,token),"visible task uses ordinary recovery path");
    Snapshot[] unsafe={
      state(2,0,0,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,1,1,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,1,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,1,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,0,2,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,false,true,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,true,false,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,true,true,true)
    };
     for(Snapshot changed:unsafe)ck(!HiddenTaskWindowGuard.canRestore(record,changed,token),"hidden recovery retains all identity and eligibility gates");
     HiddenTaskWindowGuard.Record pending=HiddenTaskWindowGuard.pending(before,token);
     Snapshot tokenBefore=new Snapshot(1,0,0,0,1,100,"pkg1/.Main",true,true,true,false,true,token);
     Snapshot tokenHidden=new Snapshot(1,0,0,0,1,100,"pkg1/.Other",false,true,true,false,true,token);
     ck(HiddenTaskWindowGuard.pending(tokenBefore,replacement)==null,"pending token must agree with task snapshot");
     HiddenTaskWindowGuard.Record tokenRecord=HiddenTaskWindowGuard.pending(tokenBefore,token);
     ck(HiddenTaskWindowGuard.canRestore(tokenRecord,tokenHidden,token),"same token survives top activity change");
     ck(!HiddenTaskWindowGuard.canRestore(tokenRecord,tokenHidden,replacement),"observed token argument must agree with snapshot");
     ck(pending!=null&&!HiddenTaskWindowGuard.canRestore(pending,before,token),"pending intent retained before delayed hide");
     ck(HiddenTaskWindowGuard.canRestore(pending,hidden,token),"delayed hide can recover from pending intent");
     ck(HiddenTaskWindowGuard.canRestore(pending,state(1,0,0,0,1,1,"other/.Main",false,true,true,false),token),
       "same container survives mode and top-activity changes while hidden");
    ck(!HiddenTaskWindowGuard.restored(record,hidden,token),"void acknowledgement alone is not restoration");
    ck(!HiddenTaskWindowGuard.restored(record,before,token),"visible small alone is not restored full");
    ck(!HiddenTaskWindowGuard.restored(record,snap(1,1),replacement),"restoration requires same token");
    ck(HiddenTaskWindowGuard.restored(record,snap(1,1),token),"only observed same-token visible full is verified");
  }

  static void hiddenTaskLifecycleChecks() {
    Object token = new Object(), replacement = new Object();
    // Legacy callers can supply a separate token even when Snapshot.token is absent.
    HiddenTaskWindowGuard.Record pending = HiddenTaskWindowGuard.pending(snap(1,100), token);
    ck(HiddenTaskWindowGuard.sameContainer(pending,snap(1,100),token),
      "same-container hide checks the saved explicit token");
    ck(!HiddenTaskWindowGuard.sameContainer(pending,snap(1,100),replacement),
      "reused task id cannot overwrite a pending hide");
    ck(HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.missing(true)),
      "confirmed task closure releases the old hide record");
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.missing(false)),
      "absence in a truncated task list preserves recovery intent");
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.unknown()),
      "permission, service or snapshot read failure preserves recovery intent");
    ck(!HiddenTaskWindowGuard.invalidated(pending,null),"unknown observation preserves recovery intent");
    ck(HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.found(snap(1,1),token)),
      "externally restored visible fullscreen releases the record before another task is hidden");
    ck(!HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.found(snap(1,100),token)),
      "visible small window retains delayed hide intent");
    ck(!HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.unknown()),
      "unknown read cannot release the only recovery record");
    ck(HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.missing(true)),
      "confirmed closure releases the record before hiding another task");
    ck(!HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.missing(false)),
      "truncated query preserves the record before hiding another task");

    Snapshot hidden = state(1,0,0,0,1,100,"pkg1/.Main",false,true,true,false);
    ck(!HiddenTaskWindowGuard.shouldClear(pending,HiddenTaskWindowGuard.Observation.found(hidden,token)),
      "confirmed hidden task retains recovery intent");
    ck(HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(hidden,replacement)),
      "same task id with replacement token invalidates the old record");
    ck(!HiddenTaskWindowGuard.canRestore(pending,hidden,replacement) &&
        !HiddenTaskWindowGuard.restored(pending,snap(1,1),replacement),
      "replacement container is never recovered or accepted as restored");
    Snapshot[] identityChanges = {
      state(2,0,0,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,1,1,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,1,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,0,2,100,"pkg1/.Main",false,true,true,false)
    };
    for (Snapshot changed : identityChanges) {
      ck(HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(changed,token)),
        "confirmed task, owner, display or activity-type change clears stale intent");
      ck(!HiddenTaskWindowGuard.canRestore(pending,changed,token),"changed identity cannot be restored");
    }
    Snapshot[] temporaryStates = {
      snap(1,100),
      state(1,0,1,0,1,100,"pkg1/.Main",false,true,true,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,false,true,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,true,false,false),
      state(1,0,0,0,1,100,"pkg1/.Main",false,true,true,true),
      state(1,0,0,0,1,5,"pkg1/.Other",false,true,true,false)
    };
    for (Snapshot temporary : temporaryStates) {
      ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(temporary,token)),
        "visibility, lock, power, active user, restriction and mode changes retain exact-container intent");
      ck(!HiddenTaskWindowGuard.canRestore(pending,temporary,token),"temporary ineligibility blocks recovery");
    }
    Snapshot conflicting = new Snapshot(1,0,0,0,1,100,"pkg1/.Main",false,true,true,false,true,token);
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(conflicting,replacement)),
      "inconsistent snapshot and explicit token are unknown evidence");
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(hidden,null)),
      "lost token preserves pending intent");
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(null,replacement)),
      "incomplete snapshot preserves pending intent");
    ck(!HiddenTaskWindowGuard.invalidated(pending,HiddenTaskWindowGuard.Observation.found(hidden,token)) &&
        HiddenTaskWindowGuard.canRestore(pending,hidden,token),
      "delayed hide remains recoverable after unknown reads and temporary ineligibility");
  }
}
