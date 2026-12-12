package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.os.*;
import android.view.KeyEvent;
import android.widget.Toast;
import android.util.Log;
import java.lang.reflect.*;
import java.util.*;
final class Actions {
 static final Handler handler=new Handler(Looper.getMainLooper());
 static final Map<String,Runnable> singles=new HashMap<>();
 static final Set<String> SUPPORTED=new HashSet<>(Arrays.asList("ORIGINAL","NONE","SHOW_RINGER","CYCLE_RINGER","MEDIA_PREVIOUS","MEDIA_NEXT","MEDIA_PLAY_PAUSE","TOGGLE_DND","CAMERA","FLASHLIGHT","RECORDING","COMMON_FUNCTION","XIAOBU_SHORTCUT","SCREENSHOT","LOCK_SCREEN","QUICK_SETTINGS","OPEN_APP","CUSTOM_ACTIVITY","CUSTOM_URL","SHELL_COMMAND","SHELL_SCRIPT"));
 static boolean torch;
 static Runnable rightHold;static long rightStarted=-1;static volatile boolean rightPressed,rightLongConsumed;static long rightSuppressUntil;
 static void rightPressure(Context c,int action,int repeat,long eventTime,boolean canceled){
  if(canceled||action==KeyEvent.ACTION_UP){
   if(rightLongConsumed)rightSuppressUntil=SystemClock.uptimeMillis()+500;rightPressed=false;if(rightHold!=null)handler.removeCallbacks(rightHold);rightHold=null;
   Log.i(Entry.TAG,"RIGHT_HOLD_END time="+eventTime);return;
  }
  if(action!=KeyEvent.ACTION_DOWN||repeat!=0||rightPressed)return;
  rightPressed=true;rightLongConsumed=false;rightStarted=eventTime;
  rightHold=()->{rightHold=null;if(!rightPressed||PressureMode.cameraActive)return;rightLongConsumed=true;rightSuppressUntil=SystemClock.uptimeMillis()+1200;
   Log.i(Entry.TAG,"RIGHT_HOLD_FIRE source=766 threshold=500 id="+read(c,"right.long","NONE"));execute(c,"right.long");};
  handler.postDelayed(rightHold,Math.max(0,500-(SystemClock.uptimeMillis()-eventTime)));
  Log.i(Entry.TAG,"RIGHT_HOLD_BEGIN source=766 time="+eventTime);
 }

 static final Map<String,Long> longDown=new HashMap<>(),longAt=new HashMap<>();
 // This is a ROM semantic long-press event (768/782), not a raw touch/key synthesis.
 static synchronized boolean acceptLong(String side,long down,long at,boolean canceled){
  if(canceled)return false;
  Long previous=longDown.get(side),time=longAt.get(side);
  if(previous!=null&&previous==down&&time!=null&&at-time<10000)return false;
  longDown.put(side,down);longAt.put(side,at);return true;
 }

 static boolean supported(String id){return SUPPORTED.contains(id)||WindowActions.IDS.contains(id);}
 static volatile Context appContext;
 static Context context(Object observer)throws Exception{
  if(appContext!=null)return appContext;
  Set<Object> seen=Collections.newSetFromMap(new IdentityHashMap<>());
  Context found=findContext(observer,seen,0);
  if(found==null){Class<?> activityThread=Class.forName("android.app.ActivityThread");found=(Context)activityThread.getMethod("currentApplication").invoke(null);}
  if(found==null)throw new IllegalStateException("application context not ready");
  appContext=found.getApplicationContext()!=null?found.getApplicationContext():found;return appContext;
 }
 static Context findContext(Object object,Set<Object> seen,int depth){
  if(object instanceof Context)return (Context)object;
  if(object==null||depth>2||!seen.add(object))return null;
  for(Class<?> t=object.getClass();t!=null&&t!=Object.class;t=t.getSuperclass())for(Field f:t.getDeclaredFields()){
   if(Modifier.isStatic(f.getModifiers())||f.getType().isPrimitive())continue;
   try{f.setAccessible(true);Object value=f.get(object);if(value instanceof Context)return (Context)value;
    if(value!=null&&value.getClass().getClassLoader()==object.getClass().getClassLoader()){Context found=findContext(value,seen,depth+1);if(found!=null)return found;}
   }catch(Throwable ignored){}
  }return null;
 }
 static boolean customOnly(String key){return key.endsWith(".double")||key.endsWith(".long");}
 static String normalize(String key,String value){return "NATIVE_MINIMIZE_SMALL_WINDOW".equals(value)||customOnly(key)&&"ORIGINAL".equals(value)?"NONE":value;}
 static String read(Context c,String key,String fallback){
  String value=null;
  try{value=android.provider.Settings.System.getString(c.getContentResolver(),"keylab_native_"+key);}catch(Throwable ignored){}
  if(value==null)value=c.getSharedPreferences("keylab_native_pages",0).getString(key,fallback);
  return normalize(key,value);
 }
 static boolean intercept(Context c,KeyEvent e,Runnable original){
  int code=e.getKeyCode();String side,g;
  if(code>=765&&code<=783)Log.i(Entry.TAG,"RAW_KEY code="+code+" action="+e.getAction()+" repeat="+e.getRepeatCount()+" down="+e.getDownTime()+" time="+e.getEventTime());
  if(code>=765&&code<=773&&PressureMode.cameraActive)return false;
  if(code==766){
   int action=e.getAction(),repeat=e.getRepeatCount();long time=e.getEventTime();boolean canceled=e.isCanceled();
   handler.post(()->rightPressure(c,action,repeat,time,canceled));
   // Observe the physical pressure edge; leave native camera/pressure handling intact.
   return false;
  }
  if(code==767||code==768){long time=e.getEventTime();
   if(rightLongConsumed&&(rightPressed||SystemClock.uptimeMillis()<rightSuppressUntil)){Log.i(Entry.TAG,"RIGHT_HOLD_SUPPRESS_FOLLOWUP code="+code);return true;}
  }
  if(code==783&&!read(c,"left.long","ORIGINAL").equals("ORIGINAL")){Log.i(Entry.TAG,"SYSTEM_SUPPRESSED followup=783");return true;}
  if(code==773&&!read(c,"right.double","ORIGINAL").equals("ORIGINAL")){Log.i(Entry.TAG,"SYSTEM_SUPPRESSED followup=773");return true;}
  switch(code){case 767:side="right";g="single";break;case 768:side="right";g="long";break;case 769:side="right";g="double";break;case 781:side="left";g="single";break;case 782:side="left";g="long";break;default:return false;}
  android.content.SharedPreferences p=c.getSharedPreferences("keylab_native_pages",0);
  String key=side+"."+g,id=read(c,key,"ORIGINAL");
  String doubleId=read(c,"left.double","ORIGINAL");boolean synthesizeDouble=side.equals("left")&&!doubleId.equals("ORIGINAL");
  boolean own=!id.equals("ORIGINAL")||synthesizeDouble&&g.equals("single");
  if(!own)return false;
  if(g.equals("long")){
   boolean accept=acceptLong(side,e.getDownTime(),e.getEventTime(),e.isCanceled());
   Log.i(Entry.TAG,"LONG_EVENT key="+key+" action="+e.getAction()+" repeat="+e.getRepeatCount()+" accepted="+accept+" downTime="+e.getDownTime());
   if(!accept)return true;
  }else if(e.getAction()!=KeyEvent.ACTION_DOWN||e.getRepeatCount()!=0)return true;
  Log.i(Entry.TAG,"CUSTOM_OVERRIDE key="+key+" id="+id+" native=false code="+code);
  handler.post(()->{
  if(synthesizeDouble&&g.equals("single")){
   Runnable pending=singles.remove(side);
   if(pending!=null){handler.removeCallbacks(pending);execute(c,"left.double");}
   else{Runnable run=()->{singles.remove(side);if(id.equals("ORIGINAL"))original.run();else execute(c,key);};singles.put(side,run);handler.postDelayed(run,320);}return;
  }
  if(g.equals("long")){Runnable pending=singles.remove(side);if(pending!=null)handler.removeCallbacks(pending);}
  execute(c,key);});return true;
 }
 static void execute(Context c,String key){handler.post(()->{
  android.content.SharedPreferences p=c.getSharedPreferences("keylab_native_pages",0);String id=read(c,key,"ORIGINAL"),arg=read(c,key+".arg","");
  dispatch(c,key,id,arg);
 });}
 static void dispatch(Context c,String key,String id,String arg){
  if(WindowActions.IDS.contains(id)){WindowActions.submit(c,id,arg);return;}
  try{
   AudioManager audio=c.getSystemService(AudioManager.class);Intent intent=null;
   switch(id){
    case "NONE":break;
    case "SHOW_RINGER":int mode=audio.getRingerMode();Log.i(Entry.TAG,"RINGER_MODE_READ "+mode);Toast.makeText(c,new String[]{"静音","振动","响铃"}[mode],0).show();break;
    case "CYCLE_RINGER":audio.setRingerMode((audio.getRingerMode()+1)%3);break;
    case "MEDIA_PREVIOUS":case "MEDIA_NEXT":case "MEDIA_PLAY_PAUSE":
     java.util.List<android.media.session.MediaController> sessions=c.getSystemService(android.media.session.MediaSessionManager.class).getActiveSessions(null);
     android.media.session.MediaController chosen=null;
     for(android.media.session.MediaController session:sessions){android.media.session.PlaybackState state=session.getPlaybackState();if(state==null)continue;if(chosen==null)chosen=session;if(state.getState()==android.media.session.PlaybackState.STATE_PLAYING){chosen=session;break;}}
     if(chosen==null)throw new IllegalStateException("No active media session");
     android.media.session.MediaController.TransportControls controls=chosen.getTransportControls();
     if(id.equals("MEDIA_PREVIOUS"))controls.skipToPrevious();else if(id.equals("MEDIA_NEXT"))controls.skipToNext();else if(chosen.getPlaybackState()!=null&&chosen.getPlaybackState().getState()==android.media.session.PlaybackState.STATE_PLAYING)controls.pause();else controls.play();break;
    case "TOGGLE_DND":NotificationManager nm=c.getSystemService(NotificationManager.class);nm.setInterruptionFilter(nm.getCurrentInterruptionFilter()==NotificationManager.INTERRUPTION_FILTER_ALL?NotificationManager.INTERRUPTION_FILTER_PRIORITY:NotificationManager.INTERRUPTION_FILTER_ALL);break;
    case "CAMERA":intent=new Intent("android.media.action.STILL_IMAGE_CAMERA");break;
    case "RECORDING":
     intent=DirectActions.recordingIntent(c);break;
    case "COMMON_FUNCTION":intent=DirectActions.common(c,arg);break;
    case "XIAOBU_SHORTCUT":DirectActions.shortcut(c,arg);break;
    case "OPEN_APP":intent=c.getPackageManager().getLaunchIntentForPackage(arg);if(intent==null)throw new IllegalStateException("应用启动入口已移除或停用");break;
    case "CUSTOM_ACTIVITY":ComponentName component=ComponentName.unflattenFromString(arg);if(component==null)throw new IllegalArgumentException("需要 包名/Activity");intent=new Intent().setComponent(component);break;
    case "CUSTOM_URL":intent=Intent.parseUri(arg,Intent.URI_INTENT_SCHEME);break;
    case "QUICK_SETTINGS":Object sb=c.getSystemService("statusbar");Entry.call(sb,"expandSettingsPanel",(Object)null);break;
    case "LOCK_SCREEN":Entry.call(c.getSystemService(PowerManager.class),"goToSleep",SystemClock.uptimeMillis());break;
    case "FLASHLIGHT":CameraManager cm=c.getSystemService(CameraManager.class);String camera=null;for(String cam:cm.getCameraIdList()){Boolean flash=cm.getCameraCharacteristics(cam).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);if(Boolean.TRUE.equals(flash)){camera=cam;break;}}if(camera==null)throw new IllegalStateException("No flash camera");cm.setTorchMode(camera,!torch);torch=!torch;break;
    case "SCREENSHOT":Class<?> helper=Class.forName("com.android.internal.util.ScreenshotHelper");Object h=helper.getConstructor(Context.class).newInstance(c);boolean sent=false;for(Method m:helper.getDeclaredMethods())if(m.getName().equals("takeScreenshot")&&m.getParameterCount()==3&&m.getParameterTypes()[0]==int.class){m.setAccessible(true);m.invoke(h,1,handler,(java.util.function.Consumer<android.net.Uri>)(uri)->Log.i(Entry.TAG,"SCREENSHOT_RESULT "+uri));sent=true;break;}if(!sent)throw new NoSuchMethodException("ScreenshotHelper.takeScreenshot");break;
    case "SHELL_COMMAND":case "SHELL_SCRIPT":ShellRunner.submit(c,arg,id.equals("SHELL_SCRIPT"));return;
    default:throw new IllegalArgumentException("Action not adapted: "+id);
   }
   if(intent!=null)c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
   Log.i(Entry.TAG,"ACTION_DISPATCH_OK "+key+"="+id);
  }catch(Throwable e){Log.e(Entry.TAG,"ACTION_FAILED_NO_NATIVE_FALLBACK "+key+"="+id,e);Toast.makeText(c,"操作失败："+e.getClass().getSimpleName(),1).show();}
 }
}
