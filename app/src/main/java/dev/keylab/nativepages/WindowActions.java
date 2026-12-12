package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.graphics.Rect;
import android.os.*;
import android.util.Log;
import java.lang.reflect.*;
import java.util.*;
import java.util.concurrent.*;
final class WindowActions {
 static final String TAG="KeyLabWindow";
 static final Set<String> IDS=new HashSet<>(Arrays.asList("TOGGLE_CURRENT_TASK_WINDOW","HIDE_SMALL_WINDOW_BACKGROUND","SWAP_CURRENT_WITH_SMALL","RESTORE_VISIBLE_SMALL_WINDOW"));
 static final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"KeyLabWindow"));
 static volatile Task hidden;
 static boolean installed;
 static final ThreadLocal<Integer> diagnosticTask=new ThreadLocal<>();
 static synchronized void install(Context c){
  if(installed)return;Context app=c.getApplicationContext();
  app.registerReceiver(new BroadcastReceiver(){public void onReceive(Context context,Intent intent){
   String id=intent.getStringExtra("action");if(!IDS.contains(id))return;int target=intent.getIntExtra("task",-1);
   worker.execute(()->{try{if(target>=0)diagnosticTask.set(target);Log.i(TAG,"DIAGNOSTIC_VERIFIED action="+id+" "+run(context,id));}catch(Throwable e){Log.e(TAG,"DIAGNOSTIC_FAILED action="+id,e);}finally{diagnosticTask.remove();}});
  }},new IntentFilter("dev.keylab.nativepages.WINDOW_DIAGNOSTIC"),"android.permission.DUMP",null,Context.RECEIVER_EXPORTED);
  installed=true;Log.i(TAG,"DIAGNOSTIC_READY permission=DUMP uid="+android.os.Process.myUid());
 }
 static Task diagnostic(Context c)throws Exception{Integer id=diagnosticTask.get();if(id==null)return null;Task t=byId(c,id);if(!eligible(t))throw new IllegalStateException("diagnostic target missing");return t;}

 static final class Task {
  final ActivityManager.RunningTaskInfo info;final int id,mode,rawMode,scenario,user,display,type;final boolean visible,supports;final Object token;final String pkg;final Rect bounds;
  Task(ActivityManager.RunningTaskInfo i)throws Exception{
   info=i;id=i.taskId;Object wc=field(field(i,"configuration"),"windowConfiguration");rawMode=(int)call(wc,"getWindowingMode");Bundle extra=(Bundle)field(i,"mOplusExtraBundle");scenario=extra==null?0:extra.getInt("androidx.activity.LaunchScenario",0);mode=(rawMode==100||scenario==1||scenario==2)?100:rawMode;type=(int)call(wc,"getActivityType");bounds=new Rect((Rect)call(wc,"getBounds"));
   user=(int)field(i,"userId");display=(int)field(i,"displayId");visible=(boolean)field(i,"isVisible");supports=(boolean)field(i,"supportsMultiWindow");token=field(i,"token");
   ComponentName component=i.topActivity!=null?i.topActivity:i.baseActivity;pkg=component==null?"":component.getPackageName();
  }
  boolean same(Task o){return o!=null&&id==o.id&&user==o.user&&display==o.display&&Objects.equals(token,o.token);}
  public String toString(){return id+":"+pkg+" mode="+mode+" raw="+rawMode+" scenario="+scenario+" visible="+visible+" bounds="+bounds;}
 }
 static Object field(Object o,String name)throws Exception{for(Class<?> t=o.getClass();t!=null;t=t.getSuperclass())try{Field f=t.getDeclaredField(name);f.setAccessible(true);return f.get(o);}catch(NoSuchFieldException ignored){}throw new NoSuchFieldException(name);}
 static Object call(Object o,String name,Object...args)throws Exception{
  for(Class<?> t=o.getClass();t!=null;t=t.getSuperclass())for(Method m:t.getDeclaredMethods())if(m.getName().equals(name)&&m.getParameterCount()==args.length)try{m.setAccessible(true);return m.invoke(o,args);}catch(IllegalArgumentException ignored){}catch(InvocationTargetException e){Throwable x=e.getCause();if(x instanceof Exception)throw (Exception)x;throw e;}
  throw new NoSuchMethodException(name);
 }
 static Object vendor()throws Exception{return Class.forName("android.app.OplusActivityTaskManager").getMethod("getInstance").invoke(null);}
 static List<Task> tasks(Context c)throws Exception{
  List<ActivityManager.RunningTaskInfo> raw=c.getSystemService(ActivityManager.class).getRunningTasks(128);if(raw.size()>=128)throw new IllegalStateException("task list truncated");
  List<Task> out=new ArrayList<>();for(ActivityManager.RunningTaskInfo i:raw)if(i.isRunning)out.add(new Task(i));return out;
 }
 static Task byId(Context c,int id)throws Exception{for(Task t:tasks(c))if(t.id==id)return t;return null;}
 static boolean eligible(Task t){return t!=null&&t.type==1&&t.display==0&&t.user==android.os.Process.myUid()/100000&&!t.pkg.isEmpty()&&!Arrays.asList("android","com.android.systemui","com.android.launcher","com.oplus.launcher").contains(t.pkg);}
 static Task small(Context c,boolean optional)throws Exception{Task forced=diagnostic(c);if(forced!=null){if(forced.mode==100&&forced.visible)return forced;if(optional)return null;throw new IllegalStateException("diagnostic target is not visible small");}Task found=null;for(Task t:tasks(c))if(eligible(t)&&t.mode==100&&t.visible){if(found==null)found=t;}if(found==null&&!optional)throw new IllegalStateException("no visible small window");return found;}
 static Task full(Context c)throws Exception{for(Task t:tasks(c))if(eligible(t)&&t.mode==1&&t.visible)return t;throw new IllegalStateException("no visible fullscreen task");}
 static Task current(Context c)throws Exception{Task forced=diagnostic(c);if(forced!=null)return forced;for(Task t:tasks(c))if(eligible(t)&&t.visible&&(t.mode==1||t.mode==100))return t;throw new IllegalStateException("no current task");}
 static Task fresh(Context c,Task t,boolean visible)throws Exception{Task now=byId(c,t.id);if(!t.same(now)||now.mode!=t.mode||(visible&&!now.visible))throw new IllegalStateException("target changed: "+t.id);return now;}
 static void ready(Context c)throws Exception{if(!c.getSystemService(PowerManager.class).isInteractive()||c.getSystemService(KeyguardManager.class).isKeyguardLocked())throw new IllegalStateException("screen locked or off");}
 static void submit(Context c,String id){worker.execute(()->{try{String result=run(c,id);Log.i(TAG,"VERIFIED action="+id+" "+result);}catch(Throwable e){Log.e(TAG,"FAILED action="+id,e);Actions.handler.post(()->android.widget.Toast.makeText(c,"小窗操作："+e.getMessage(),1).show());}});}
 static void enter(Context c,Task target)throws Exception{
  ready(c);fresh(c,target,true);if(!target.supports)throw new IllegalStateException("task does not support multiwindow");
  Object ack=call(vendor(),"toggleFlexibleWindow",null,target.id,true,true);Log.i(TAG,"ENTER task="+target.id+" ack="+ack);
  if(!await(c,target,100,true))throw new IllegalStateException("enter small not observed; ack="+ack);
 }
 static void transaction(Context c,Task target,boolean fullscreen,boolean onTop)throws Exception{
  ready(c);fresh(c,target,false);Class<?> txType=Class.forName("android.window.WindowContainerTransaction");Object tx=txType.getConstructor().newInstance();
  if(fullscreen){
   call(tx,"setHidden",target.token,false);call(tx,"reorder",target.token,true);
   Object organizer=Class.forName("android.window.WindowOrganizer").getConstructor().newInstance();call(organizer,"applyTransaction",tx);
   Bundle extra=new Bundle();extra.putBoolean("notify_event_async",true);call(vendor(),"notifyFlexibleTaskEvent",target.id,2001,extra);
   if(!await(c,target,1,true))throw new IllegalStateException("vendor fullscreen not observed");return;
  }
  call(tx,"setHidden",target.token,!onTop);call(tx,"reorder",target.token,onTop);
  Object organizer=Class.forName("android.window.WindowOrganizer").getConstructor().newInstance();call(organizer,"applyTransaction",tx);Log.i(TAG,"WCT task="+target.id+" full="+fullscreen+" top="+onTop);
 }
 static boolean await(Context c,Task t,int mode,boolean visible)throws Exception{for(int n=0;n<26;n++){Task now=byId(c,t.id);if(t.same(now)&&now.mode==mode&&now.visible==visible)return true;Thread.sleep(100);}return false;}
 static int miniState(Task t)throws Exception{Object f=Class.forName("com.oplus.flexiblewindow.FlexibleWindowManager").getMethod("getInstance").invoke(null);return (int)call(f,"getFlexibleWindowState",t.info);}
 static String run(Context c,String id)throws Exception{
  if(!IDS.contains(id))throw new IllegalArgumentException("Unsupported window action: "+id);
  ready(c);Log.i(TAG,"BEGIN action="+id);
  switch(id){
   case "TOGGLE_CURRENT_TASK_WINDOW":{
    Task t=current(c);if(t.mode==100){transaction(c,t,true,true);if(!await(c,t,1,true))throw new IllegalStateException("fullscreen not observed");}else enter(c,t);return "task="+t.id;
   }
   case "RESTORE_VISIBLE_SMALL_WINDOW":{
    Task t=small(c,true);if(t==null)t=hidden;if(t==null)throw new IllegalStateException("no small window to restore");fresh(c,t,false);transaction(c,t,true,true);if(!await(c,t,1,true))throw new IllegalStateException("restore not observed");if(hidden!=null&&hidden.id==t.id)hidden=null;return "task="+t.id;
   }
   case "HIDE_SMALL_WINDOW_BACKGROUND":{
    Task t=small(c,false);if(hidden!=null&&!hidden.same(t)){Task prior=byId(c,hidden.id);if(hidden.same(prior)&&!prior.visible)throw new IllegalStateException("restore previously hidden window first");}
    fresh(c,t,true);hidden=t;transaction(c,t,false,false);if(!await(c,t,100,false))throw new IllegalStateException("hide not observed; restore record retained");return "task="+t.id;
   }
   case "SWAP_CURRENT_WITH_SMALL":{
    Task s=small(c,false),f=full(c);fresh(c,s,true);fresh(c,f,true);enter(c,f);
    Task old=byId(c,s.id);if(!s.same(old))throw new IllegalStateException("swap partial: original small changed");transaction(c,old,true,true);
    if(!await(c,s,1,true)||!await(c,f,100,true))throw new IllegalStateException("swap partial: inspect task states");return "full="+s.id+" small="+f.id;
   }
   default:throw new IllegalArgumentException(id);
  }
 }
 public static void main(String[] args)throws Exception{
  Class<?> vm=Class.forName("dalvik.system.VMRuntime");call(vm.getMethod("getRuntime").invoke(null),"setHiddenApiExemptions",(Object)new String[]{"L"});
  Looper.prepareMainLooper();Object thread=Class.forName("android.app.ActivityThread").getMethod("systemMain").invoke(null);Context c=(Context)call(thread,"getSystemContext");
  if(args.length==0||args[0].equals("list")){for(Task t:tasks(c))if(eligible(t))System.out.println(t+" mini="+miniState(t)+" extra="+field(t.info,"mOplusExtraBundle"));return;}
  if(args[0].equals("full")){Task t=byId(c,Integer.parseInt(args[1]));transaction(c,t,true,true);return;}
  if(args[0].equals("enter")){Task t=byId(c,Integer.parseInt(args[1]));enter(c,t);return;}
  for(String action:args){System.out.println("RESULT "+action+" "+run(c,action));Thread.sleep(400);}
 }
}
