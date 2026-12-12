package dev.keylab.probe;
import android.app.*;import android.os.*;import android.content.*;import java.lang.reflect.*;
public class LaunchProbe extends Instrumentation {
 String side,mode;Bundle args;
 @Override public void onCreate(Bundle a){super.onCreate(a);args=a;side=a.getString("side","left");mode=a.getString("mode","route");start();}
 @Override public void onStart(){Bundle result=new Bundle();try{
  ClassLoader loader=getTargetContext().getClassLoader();
  if("model".equals(mode)){
   Class<?> model=loader.loadClass("dev.keylab.nativepages.ModelProbe");model.getDeclaredMethod("main",String[].class).invoke(null,(Object)new String[0]);result.putString("result","MODEL_PROBE_OK");finish(0,result);return;
  }
  if("mt".equals(mode)||"mt-script".equals(mode)){
   Class<?> spec=loader.loadClass("dev.keylab.nativepages.ShellSpec");Method parse=spec.getDeclaredMethod("parse",String.class,boolean.class);parse.setAccessible(true);
   String json="{\"keylabShell\":1,\"root\":true,\"receipt\":false,\"interpreter\":\"mt\",\"command\":\"printf 'MT_PROBE_OK\\n'; printf 'BASH=%s\\n' \\\"$BASH_VERSION\\\"; id -u\",\"timeout\":15}";
   boolean script="mt-script".equals(mode);
   if(script)json=new org.json.JSONObject(json).put("file","/data/local/tmp/keylab-mt044.sh").toString();
   Object obj=parse.invoke(null,json,script);
   Class<?> cls=loader.loadClass("dev.keylab.nativepages.ShellRunner$Run");Constructor<?> ctor=cls.getDeclaredConstructor(Context.class,spec,boolean.class);ctor.setAccessible(true);Object run=ctor.newInstance(getTargetContext(),obj,script);
   Method execute=cls.getDeclaredMethod("execute");execute.setAccessible(true);execute.invoke(run);Field text=cls.getDeclaredField("finalText");text.setAccessible(true);String report=(String)text.get(run);result.putString("receipt",report);finish(report.contains("exit=0")&&report.contains("MT_PROBE_OK")?0:2,result);return;
  }
  Activity a=startActivitySync(new Intent().setClassName("dev.keylab.nativepages","dev.keylab.nativepages.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
  Class<?> c=a.getClass();Method m=c.getDeclaredMethod("openPage",String.class);m.setAccessible(true);Field f=c.getDeclaredField("openingPage");f.setAccessible(true);
  runOnMainSync(()->{try{m.invoke(a,side);}catch(Exception e){throw new RuntimeException(e);}});
  long deadline=SystemClock.uptimeMillis()+65000;while(f.getBoolean(a)&&SystemClock.uptimeMillis()<deadline)SystemClock.sleep(100);
  SystemClock.sleep(1500);
  if("close".equals(mode)){
   Intent home=new Intent().setClassName("dev.keylab.nativepages","dev.keylab.nativepages.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);getTargetContext().startActivity(home);SystemClock.sleep(1500);
  }
  result.putString("result","HANDLER_COMPLETED mode="+mode+" side="+side+" uid="+android.os.Process.myUid()+" busy="+f.getBoolean(a));finish(f.getBoolean(a)?2:0,result);
 }catch(Throwable e){result.putString("error",android.util.Log.getStackTraceString(e));finish(1,result);}}
}
