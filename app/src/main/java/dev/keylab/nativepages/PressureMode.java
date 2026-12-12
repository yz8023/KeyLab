package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import java.util.concurrent.*;
final class PressureMode {
 static final String NODE="/proc/cs_press/camera_key_mode";
 static final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor(r->new Thread(r,"KeyLabPressure"));
 static boolean started,owns;static volatile boolean cameraActive;static String baseline;static long lastError;
 static synchronized void start(Context context){
  if(started)return;started=true;Context c=context.getApplicationContext();
  worker.scheduleWithFixedDelay(()->tick(c),0,700,TimeUnit.MILLISECONDS);
 }
 static Object manager;
 static Object manager()throws Exception{if(manager==null)manager=Class.forName("com.oplus.shoulderpressure.OplusShoulderPressureManager").getConstructor().newInstance();return manager;}
 static String read()throws Exception{Object value=WindowActions.call(manager(),"readShoulderPressureNodeFileByDevice",0,140);if(value==null)throw new IOException("pressure mode empty");return value.toString().trim();}
 static void write(String value)throws Exception{
  Object ack=WindowActions.call(manager(),"writeShoulderPressureNodeFileByDevice",0,140,value);
  if(!Boolean.TRUE.equals(ack))throw new IOException("pressure mode write rejected");
  for(int n=0;n<6;n++){if(value.equals(read()))return;Thread.sleep(70);}throw new IOException("pressure mode readback mismatch ack="+ack);
 }
 static void tick(Context c){try{
  String mode=read();if(!"0".equals(mode)&&!"1".equals(mode))return;
  boolean camera=false;for(WindowActions.Task t:WindowActions.tasks(c))if(t.visible&&(t.pkg.equals("com.oplus.camera")||t.pkg.toLowerCase().contains("camera"))){camera=true;break;}
  cameraActive=camera;
  String action=Actions.read(c,"right.long","NONE");boolean enabled=!"NONE".equals(action)&&!"ORIGINAL".equals(action);
  boolean active=enabled&&!camera&&c.getSystemService(PowerManager.class).isInteractive()&&!c.getSystemService(KeyguardManager.class).isKeyguardLocked();
  if(active){if(!owns){baseline=c.getSharedPreferences("keylab_pressure_runtime",0).getString("baseline",mode);c.getSharedPreferences("keylab_pressure_runtime",0).edit().putString("baseline",baseline).commit();owns=true;}if(!"1".equals(mode)){write("1");Log.i(Entry.TAG,"PRESSURE_MODE active=1 baseline="+baseline);}}
  else if(owns){if("1".equals(mode)&&baseline!=null&&!baseline.equals(mode)){write(baseline);Log.i(Entry.TAG,"PRESSURE_MODE restored="+baseline+" camera="+camera);}c.getSharedPreferences("keylab_pressure_runtime",0).edit().remove("baseline").commit();owns=false;baseline=null;}
 }catch(Throwable e){long now=SystemClock.uptimeMillis();if(now-lastError>30000){lastError=now;Log.e(Entry.TAG,"PRESSURE_MODE_FAILED",e);}}}
}
