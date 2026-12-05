import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowGuard.Snapshot;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowSwapGuard;
import com.slimenull.customsidebuttonfunctions.xposed.TaskWindowSwapGuard.*;
public class TaskWindowSwapGuardTest {
 static Snapshot snap(int id,int mode){return new Snapshot(id,0,0,0,1,mode,"pkg"+id+"/.Main",true,true,true,false,true);}
 static void ck(boolean b,String s){if(!b)throw new AssertionError(s);}
 static class Fake implements Probe,ById,Backend,Waiter {
   int a=100,b=1,calls,reads; boolean failFirst,failSecond,throwFirst,waitFail,change;
   public Pair read(){reads++;return new Pair(snap(change&&reads==2?3:1,a),snap(2,b));}
   public Snapshot read(int id){return id==1?snap(1,a):snap(2,b);}
   public boolean toggle(Snapshot s,boolean small){ calls++;if(throwFirst)throw new IllegalStateException();if(calls==1&&failFirst)return false;if(calls==2&&failSecond)return false;if(s.taskId==1)a=small?100:1;else b=small?100:1;return true; }
   public boolean await(Snapshot s){return !waitFail;}
 }
 static Result run(Fake f){return TaskWindowSwapGuard.swap(f,f,f,f);}
 public static void main(String[] args){
   Fake f=new Fake();ck(run(f)==Result.VERIFIED && f.calls==2 && f.a==1&&f.b==100,"two tasks exchange modes");
   f=new Fake();f.change=true;ck(run(f)==Result.CHANGED&&f.calls==0,"race before mutation");
   f=new Fake();f.failFirst=true;ck(run(f)==Result.FIRST_REJECTED&&f.calls==1,"no retry on rejection");
   f=new Fake();f.failSecond=true;ck(run(f)==Result.PARTIAL&&f.calls==2&&f.a==100&&f.b==100,"partial must be disclosed");
   f=new Fake();f.waitFail=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"never second call without first verification");
   f=new Fake();f.throwFirst=true;ck(run(f)==Result.PARTIAL&&f.calls==1,"exception can have side effect");
   ck(TaskWindowSwapGuard.swap(null,null,null,null)==Result.UNSAFE,"missing probe");
   System.out.println("TaskWindowSwapGuard: exact tasks, two stages, changed targets and partial failure passed");
 }
}
