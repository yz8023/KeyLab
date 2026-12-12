package dev.keylab.nativepages;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
import io.github.libxposed.service.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView state;
 TextView rootState;
 Button restart;
 volatile boolean restarting;
 static XposedService service;
 static final List<String> REQUIRED=Arrays.asList("com.oplus.gesture","com.android.settings");
 @Override public void onCreate(Bundle b){super.onCreate(b);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(48,100,48,48);ScrollView scroll=new ScrollView(this);scroll.addView(root);setContentView(scroll);
  TextView title=new TextView(this);title.setText("按键自定义 · 原生设置页");title.setTextSize(24);root.addView(title);
  state=new TextView(this);state.setTextSize(16);state.setPadding(0,32,0,32);root.addView(state);
  add(root,"申请 / 检查作用域",()->request());
  add(root,"快捷键（左侧键）",()->startActivity(Entry.pageIntent("left")));
  add(root,"快启键（右侧键）",()->startActivity(Entry.pageIntent("right")));
  restart=new Button(this);restart.setText("一键重启作用域（Root）");root.addView(restart);
  rootState=new TextView(this);rootState.setText("仅重启手势服务和系统设置；首次使用将请求 Root 授权。");root.addView(rootState);
  restart.setOnClickListener(v->restartScope());
  TextView note=new TextView(this);note.setPadding(0,32,0,0);note.setText("0.3.10 · DexKit 适配 · 原生列表与自定义手势\n在原系统 Activity 内配置单次按压、两次按压、长按。选择后即时保存并刷新摘要。\n\n已接入系统按键观察者。支持媒体、响铃、相机、手电筒、系统录音、常用功能、小布快捷指令及四项接口直调小窗动作。小窗操作仅调用系统接口，无模拟滑动、点击或按键注入；迷你收起因状态验证不稳定已移除。操作在后台串行执行并核对任务状态；多个小窗按任务前后顺序选择最靠前的可见小窗。左侧双击以连续两次单击事件识别，窗口320ms。\n\n作用域仅需：手势服务、系统设置；首次启用后重新打开对应应用。");root.addView(note);
  XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener(){
   public void onServiceBind(XposedService s){service=s;runOnUiThread(()->request());}
   public void onServiceDied(XposedService s){service=null;runOnUiThread(()->refresh("框架连接已断开"));}
  });refresh("");if(service!=null)request();
 }
 void restartScope(){
  if(restarting)return;restarting=true;restart.setEnabled(false);rootState.setText("正在申请 Root 并重启作用域…");
  new Thread(()->{
   String result;java.lang.Process process=null;
   try{
    // Fixed allowlist only. Never restart android/system_server or reboot the device.
    String command="id; if [ \"$(id -u)\" != 0 ]; then exit 77; fi; " +
      "am force-stop --user 0 com.oplus.gesture; a=$?; am force-stop --user 0 com.android.settings; b=$?; " +
      "for name in com.oplus.gesture com.oplus.gesture.ui com.android.settings com.android.settings:background; do for pid in $(pidof \"$name\"); do kill -9 \"$pid\"; done; done; " +
      "if [ $a -ne 0 ] || [ $b -ne 0 ]; then echo RESTART_FAILED:$a:$b; exit 78; fi; " +
      "am start --user 0 -a android.settings.SETTINGS; s=$?; " +
      "if [ $s -ne 0 ]; then echo SETTINGS_RELAUNCH_FAILED:$s; exit 80; fi; " +
      "am start --user 0 -n com.oplus.gesture/.sprucekey.SpruceSettingsActivity; c=$?; " +
      "if [ $c -ne 0 ]; then echo RELAUNCH_FAILED:$c; exit 79; fi; echo SCOPE_RESTART_OK";
    process=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
    final java.lang.Process running=process;StringBuilder output=new StringBuilder();
    Thread reader=new Thread(()->{try(java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(running.getInputStream()))){String line;while((line=r.readLine())!=null){synchronized(output){if(output.length()<12000)output.append(line).append('\n');}}}catch(Exception ignored){}},"scope-root-output");reader.start();
    if(!process.waitFor(60,java.util.concurrent.TimeUnit.SECONDS)){process.destroyForcibly();result="Root 授权或执行超时，请检查 Root 管理器后重试。";}
    else {reader.join(2000);int code=process.exitValue();String out; synchronized(output){out=output.toString();}result=(code==0&&out.contains("SCOPE_RESTART_OK")?"作用域进程已重启，已打开快启键设置页。":"重启未完成，退出码 "+code)+"\n"+out;}
   }catch(Exception e){result="Root 执行结果："+e;}
   finally{if(process!=null)process.destroy();}
   final String message=result;runOnUiThread(()->{restarting=false;restart.setEnabled(true);rootState.setText(message);});
  },"keylab-restart-scope").start();
 }
 void add(LinearLayout r,String t,Runnable action){Button v=new Button(this);v.setText(t);r.addView(v);v.setOnClickListener(w->action.run());}
 void open(String c){Intent i=new Intent();i.setComponent(new ComponentName("com.oplus.gesture","com.oplus.gesture"+c));i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);i.putExtra(":settings:oplus_from_main_page",true);i.putExtra("settings_from","0");i.putExtra(":settings:source_metrics",0);try{startActivity(i);}catch(Exception e){refresh(e.toString());}}
 void refresh(String detail){String s="框架：等待模块启用 / 服务连接";try{if(service!=null)s="框架："+service.getFrameworkName()+" API "+service.getApiVersion()+"\n作用域："+service.getScope();}catch(Exception e){s=e.toString();}state.setText(s+"\n"+detail);}
 void request(){if(service==null){refresh("在 LSPosed 启用本模块后重新打开，应用会自动申请缺失作用域。");return;}try{List<String> missing=new ArrayList<>(REQUIRED);missing.removeAll(service.getScope());if(missing.isEmpty()){refresh("所需作用域已齐全");return;}refresh("正在申请："+missing);service.requestScope(missing,new XposedService.OnScopeEventListener(){public void onScopeRequestApproved(List<String> a){runOnUiThread(()->refresh("申请已处理："+a));}public void onScopeRequestFailed(String s){runOnUiThread(()->refresh("作用域申请结果："+s));}});}catch(Exception e){refresh(e.toString());}}
}
