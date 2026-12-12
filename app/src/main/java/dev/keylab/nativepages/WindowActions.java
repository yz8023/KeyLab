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
 static final Set<String> IDS=new HashSet<>(Arrays.asList("RESTORE_BACKGROUND_APP","TOGGLE_CURRENT_APP_BACKGROUND","BACKGROUND_CURRENT_APP","TOGGLE_CURRENT_TASK_WINDOW","HIDE_SMALL_WINDOW_BACKGROUND","SWAP_CURRENT_WITH_SMALL","RESTORE_VISIBLE_SMALL_WINDOW"));
 static final ExecutorService worker=Executors.newSingleThreadExecutor(r->new Thread(r,"KeyLabWindow"));
 static volatile Task hidden;
 static Task toggledBackground;
 static boolean installed;
 static boolean directBackground,changedRecents;
 static final String RECORD="keylab_native_background_record";
 static final ThreadLocal<Integer> diagnosticTask=new ThreadLocal<>();
 static synchronized void install(Context c){
  if(installed||!"com.oplus.gesture".equals(Application.getProcessName()))return;Context app=c.getApplicationContext();
  app.registerReceiver(new BroadcastReceiver(){public void onReceive(Context context,Intent intent){
   String id=intent.getStringExtra("action");
   if("LIST_TASKS".equals(id)){worker.execute(()->{try{for(Task task:tasks(context))Log.i(TAG,"TASK_SNAPSHOT "+task+" type="+task.type+" user="+task.user+" display="+task.display+" eligible="+eligible(task)+" mini="+miniState(task));}catch(Throwable e){Log.e(TAG,"TASK_SNAPSHOT_FAILED",e);}});return;}
   if(!IDS.contains(id))return;int target=intent.getIntExtra("task",-1);
   worker.execute(()->{try{if(target>=0)diagnosticTask.set(target);Log.i(TAG,"DIAGNOSTIC_VERIFIED action="+id+" "+run(context,id,intent.getStringExtra("arg")));}catch(Throwable e){Log.e(TAG,"DIAGNOSTIC_FAILED action="+id,e);}finally{diagnosticTask.remove();}});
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
 static boolean eligible(Task t){return t!=null&&(t.type==0||t.type==1)&&t.display==0&&t.user==android.os.Process.myUid()/100000&&!t.pkg.isEmpty()&&!Arrays.asList("android","com.android.systemui","com.android.launcher","com.oplus.launcher").contains(t.pkg);}
 static Task small(Context c,boolean optional)throws Exception{
  Task forced=diagnostic(c);if(forced!=null){if(forced.mode==100&&forced.visible)return forced;if(optional)return null;throw new IllegalStateException("指定任务当前不是可见小窗");}
  // A short transition can temporarily clear isVisible; retry the snapshot, never pick a hidden task.
  List<Task> last=Collections.emptyList();
  for(int attempt=0;attempt<4;attempt++){
   last=tasks(c);for(Task t:last)if(eligible(t)&&t.mode==100&&t.visible)return t;
   if(attempt<3)Thread.sleep(100);
  }
  for(Task t:last)Log.i(TAG,"SMALL_CANDIDATE "+t+" type="+t.type+" display="+t.display+" user="+t.user+" eligible="+eligible(t));
  if(!optional)throw new IllegalStateException("未识别到可见小窗（任务数="+last.size()+"），请先展开小窗后重试");return null;
 }
 static Task full(Context c)throws Exception{for(Task t:tasks(c))if(eligible(t)&&t.mode==1&&t.visible)return t;throw new IllegalStateException("no visible fullscreen task");}
 static Task current(Context c)throws Exception{Task forced=diagnostic(c);if(forced!=null)return forced;for(Task t:tasks(c))if(eligible(t)&&t.visible&&(t.mode==1||t.mode==100))return t;throw new IllegalStateException("no current task");}
 static Task fresh(Context c,Task t,boolean visible)throws Exception{Task now=byId(c,t.id);if(!t.same(now)||now.mode!=t.mode||(visible&&!now.visible))throw new IllegalStateException("target changed: "+t.id);return now;}
 static void ready(Context c)throws Exception{if(!c.getSystemService(PowerManager.class).isInteractive()||c.getSystemService(KeyguardManager.class).isKeyguardLocked())throw new IllegalStateException("screen locked or off");}
 static void submit(Context c,String id,String arg){worker.execute(()->{try{String result=run(c,id,arg);Log.i(TAG,"VERIFIED action="+id+" "+result);}catch(Throwable e){Log.e(TAG,"FAILED action="+id,e);Actions.handler.post(()->android.widget.Toast.makeText(c,"窗口操作："+e.getMessage(),1).show());}});}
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
 // Check before entering a new small window so a prior restore record is never lost.
 static void checkHiddenSlot(Context c,Task t)throws Exception{
  if(hidden==null)return;Task prior=byId(c,hidden.id);
  if(hidden.same(prior)&&!prior.visible&&!hidden.same(t))throw new IllegalStateException("请先恢复之前转入后台的应用");
  // A launcher or other entry may have foregrounded the saved task. Undo only
  // the exclusion owned by this module before replacing its restore record.
  if(hidden.same(prior)&&prior.visible&&changedRecents)exclude(c,prior,false);
  if(prior==null||prior.visible){hidden=null;toggledBackground=null;directBackground=false;changedRecents=false;persist(c);}
 }
 static void hide(Context c,Task t)throws Exception{
  checkHiddenSlot(c,t);fresh(c,t,true);hidden=t;directBackground=false;changedRecents=false;persist(c);transaction(c,t,false,false);
  // The ROM may normalize a hidden flexible task back to fullscreen after its animation.
  int stable=0;
  for(int n=0;n<30;n++){
   Task now=byId(c,t.id);
   if(!t.same(now))throw new IllegalStateException("hidden target changed; restore record retained");
   if(!now.visible&&(now.mode==100||now.mode==1)){hidden=now;persist(c);if(++stable>=6){Log.i(TAG,"BACKGROUND_STABLE "+now);return;}}else stable=0;
   Thread.sleep(100);
  }
  throw new IllegalStateException("hide not stable; restore record retained");
 }
 static Object organizer()throws Exception{return Class.forName("android.window.WindowOrganizer").getConstructor().newInstance();}
 static Object newTransaction()throws Exception{return Class.forName("android.window.WindowContainerTransaction").getConstructor().newInstance();}
 static boolean inRecents(Context c,Task t)throws Exception{
  Object manager=Class.forName("android.app.ActivityTaskManager").getMethod("getInstance").invoke(null);
  List<?> list=(List<?>)call(manager,"getRecentTasks",128,1,t.user);
  for(Object item:list)if((int)field(item,"taskId")==t.id)return true;return false;
 }
 static void exclude(Context c,Task t,boolean value)throws Exception{
  fresh(c,t,false);Object tx=newTransaction();call(tx,"setTaskForceExcludedFromRecents",t.token,value);call(organizer(),"applyTransaction",tx);
  Log.i(TAG,"RECENTS_EXCLUDE task="+t.id+" excluded="+value);
 }
 static int boot(Context c){return android.provider.Settings.Global.getInt(c.getContentResolver(),"boot_count",-1);}
 static void persist(Context c)throws Exception{
  if(hidden==null){android.provider.Settings.System.putString(c.getContentResolver(),RECORD,"");return;}
  org.json.JSONObject j=new org.json.JSONObject().put("boot",boot(c)).put("id",hidden.id).put("user",hidden.user).put("pkg",hidden.pkg).put("base",hidden.info.baseActivity==null?"":hidden.info.baseActivity.flattenToString()).put("direct",directBackground).put("changedRecents",changedRecents).put("toggle",toggledBackground!=null);
  if(!android.provider.Settings.System.putString(c.getContentResolver(),RECORD,j.toString()))throw new IllegalStateException("background restore record not saved");
 }
 static void recover(Context c)throws Exception{
  if(hidden!=null)return;String value=android.provider.Settings.System.getString(c.getContentResolver(),RECORD);if(value==null||value.isEmpty())return;
  org.json.JSONObject j=new org.json.JSONObject(value);
  if(j.optInt("boot",-2)!=boot(c)){android.provider.Settings.System.putString(c.getContentResolver(),RECORD,"");return;}
  Task t=byId(c,j.getInt("id"));String base=t==null||t.info.baseActivity==null?"":t.info.baseActivity.flattenToString();
  if(t==null||t.user!=j.getInt("user")||!t.pkg.equals(j.getString("pkg"))||!base.equals(j.optString("base"))){android.provider.Settings.System.putString(c.getContentResolver(),RECORD,"");return;}
  hidden=t;directBackground=j.optBoolean("direct");changedRecents=j.optBoolean("changedRecents");toggledBackground=j.optBoolean("toggle")?t:null;
  Log.i(TAG,"BACKGROUND_RECORD_RECOVERED task="+t.id+" direct="+directBackground+" recentsChanged="+changedRecents);
 }
 static String restoreBackground(Context c,Task saved)throws Exception{
  Task now=byId(c,saved.id);if(!saved.same(now))throw new IllegalStateException("记录的后台任务已结束");
  if(changedRecents){exclude(c,now,false);changedRecents=false;persist(c);}
  if(directBackground&&now.mode!=100){
   Object tx=newTransaction();call(tx,"setHidden",now.token,false);call(tx,"reorder",now.token,true);call(organizer(),"applyTransaction",tx);
   if(!await(c,now,now.mode,true))throw new IllegalStateException("direct foreground not observed; record retained");
  }else transaction(c,now,true,true);
  hidden=null;toggledBackground=null;directBackground=false;changedRecents=false;persist(c);
  Log.i(TAG,"DIRECT_FOREGROUND task="+now.id);return "task="+now.id+" foreground=true";
 }
 static String background(Context c,boolean toggle,boolean hideRecents)throws Exception{
  Task start=current(c);checkHiddenSlot(c,start);fresh(c,start,true);
  hidden=start;toggledBackground=toggle?start:null;directBackground=true;changedRecents=hideRecents&&inRecents(c,start);persist(c);
  try{
   if(changedRecents)exclude(c,start,true);
   // Use the ROM's task-to-back IPC; never enter flexible window or setHidden here.
   call(vendor(),"moveTaskToBack",start.id,true);
  }catch(Exception e){if(changedRecents){try{exclude(c,start,false);changedRecents=false;persist(c);}catch(Exception rollback){e.addSuppressed(rollback);}}throw e;}
  int stable=0;
  for(int n=0;n<32;n++){Task now=byId(c,start.id);if(!start.same(now))throw new IllegalStateException("background task changed; record retained");
   if(!now.visible&&now.mode==start.mode){if(++stable>=6){hidden=now;persist(c);boolean recent=inRecents(c,now);if(hideRecents&&recent)throw new IllegalStateException("recent task exclusion not observed; record retained");Log.i(TAG,"DIRECT_BACKGROUND task="+now.id+" mode="+now.mode+" raw="+now.rawMode+" scenario="+now.scenario+" recents="+recent+" toggle="+toggle);return "task="+now.id+" visible=false recents="+recent;}}else stable=0;Thread.sleep(100);
  }throw new IllegalStateException("direct background not stable; record retained");
 }
 static String run(Context c,String id)throws Exception{return run(c,id,"");}
 static String run(Context c,String id,String arg)throws Exception{
  if(!IDS.contains(id))throw new IllegalArgumentException("Unsupported window action: "+id);
  ready(c);recover(c);Log.i(TAG,"BEGIN action="+id);
  switch(id){
   case "RESTORE_BACKGROUND_APP":{
    if(hidden==null)throw new IllegalStateException("暂无由按键转入后台的应用记录");return restoreBackground(c,hidden);
   }
   case "TOGGLE_CURRENT_APP_BACKGROUND":{
    if(toggledBackground!=null)return restoreBackground(c,toggledBackground);
    return background(c,true,BackgroundSpec.exclude(arg));
   }
   case "BACKGROUND_CURRENT_APP":return background(c,false,BackgroundSpec.exclude(arg));
   case "TOGGLE_CURRENT_TASK_WINDOW":{
    Task t=current(c);if(t.mode==100){transaction(c,t,true,true);if(!await(c,t,1,true))throw new IllegalStateException("fullscreen not observed");}else enter(c,t);return "task="+t.id;
   }
   case "RESTORE_VISIBLE_SMALL_WINDOW":{
    Task t=small(c,true);if(t==null&&hidden!=null&&directBackground)return restoreBackground(c,hidden);if(t==null&&hidden!=null){Task now=byId(c,hidden.id);if(!hidden.same(now))throw new IllegalStateException("hidden task changed");t=now;}if(t==null)throw new IllegalStateException("no small window to restore");fresh(c,t,false);transaction(c,t,true,true);if(!await(c,t,1,true))throw new IllegalStateException("restore not observed");if(hidden!=null&&hidden.id==t.id){hidden=null;toggledBackground=null;persist(c);}return "task="+t.id;
   }
   case "HIDE_SMALL_WINDOW_BACKGROUND":{
    Task t=small(c,false);hide(c,t);return "task="+t.id;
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
