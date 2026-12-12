package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.os.*;
import java.util.*;
/** Reports a live hook, not cached activation flags or manager installation. */
final class RuntimeStatus {
 static final String ACTION="dev.keylab.nativepages.RUNTIME_STATUS.v1";
 static final String VERSION="0.4.4";
 static boolean installed;
 static synchronized void install(Application app){
  if(installed)return;installed=true;
  BroadcastReceiver receiver=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
   if(!ACTION.equals(i.getAction())||!isOrderedBroadcast())return;
   String nonce=i.getStringExtra("nonce");if(nonce==null||nonce.length()>80)return;
   Bundle b=new Bundle();b.putString("nonce",nonce);b.putString("version",VERSION);b.putString("package",app.getPackageName());b.putString("process",Application.getProcessName());b.putInt("pid",android.os.Process.myPid());
   setResult(Activity.RESULT_OK,"LIVE_HOOK",b);
  }};
  if(Build.VERSION.SDK_INT>=33)app.registerReceiver(receiver,new IntentFilter(ACTION),Context.RECEIVER_EXPORTED);
  else app.registerReceiver(receiver,new IntentFilter(ACTION));
  android.util.Log.i("KeyLabStatus","RUNTIME_READY package="+app.getPackageName()+" pid="+android.os.Process.myPid()+" version="+VERSION);
 }
 interface Callback{void result(String pkg,String text,boolean live);}
 static void query(Context c,String pkg,Callback callback){
  String nonce=UUID.randomUUID().toString();
  Intent i=new Intent(ACTION).setPackage(pkg).putExtra("nonce",nonce).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
  c.sendOrderedBroadcast(i,null,new BroadcastReceiver(){public void onReceive(Context context,Intent intent){
   Bundle b=getResultExtras(false);
   boolean live=getResultCode()==Activity.RESULT_OK&&b!=null&&nonce.equals(b.getString("nonce"))&&pkg.equals(b.getString("package"))&&b.getInt("pid",0)>0;
   String text=live?"已加载 · v"+b.getString("version")+" · PID "+b.getInt("pid"):"未收到运行时回执（进程未运行或模块未加载）";
   if(live&&!VERSION.equals(b.getString("version")))text+=" · 请重启作用域更新";
   callback.result(pkg,text,live);
  }},new Handler(Looper.getMainLooper()),Activity.RESULT_CANCELED,null,null);
 }
}
