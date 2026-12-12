package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
final class ShellRunner {
 static final ExecutorService jobs=Executors.newSingleThreadExecutor();
 static final AtomicBoolean busy=new AtomicBoolean();
 static final int LIMIT=65536;
 static final class Capture implements Runnable{
  final InputStream stream;final StringBuilder text=new StringBuilder();boolean truncated;
  Capture(InputStream s){stream=s;}
  public void run(){try{Reader r=new InputStreamReader(stream,StandardCharsets.UTF_8);char[] buf=new char[2048];int n;while((n=r.read(buf))!=-1){synchronized(this){int room=LIMIT-text.length();if(room>0)text.append(buf,0,Math.min(room,n));if(n>room)truncated=true;}}}catch(IOException e){synchronized(this){if(text.length()<LIMIT)text.append("\n[stream] ").append(e.getMessage());}}}
  synchronized String snapshot(){return text.toString()+(truncated?"\n[输出已截断，最多64K字符]":"");}
 }
 static final class Run{
  final Context context;final ShellSpec spec;final boolean script;final File pidFile;
  volatile java.lang.Process process;volatile boolean stopped,done;volatile String finalText="";Capture stdout,stderr;long started;
  Run(Context c,ShellSpec s,boolean f){context=c;spec=s;script=f;pidFile=new File(c.getCacheDir(),"keylab-shell-"+java.util.UUID.randomUUID()+".pid");}
  String report(){if(done)return finalText;return "正在执行 · "+(spec.root?"Root":"当前进程 UID="+android.os.Process.myUid())+"\n解释器："+spec.interpreter+"\n工作目录："+spec.cwd+"\n超时："+spec.timeout+" 秒\n\nstdout\n"+(stdout==null?"":stdout.snapshot())+"\n\nstderr\n"+(stderr==null?"":stderr.snapshot());}
  void stop(){if(done)return;stopped=true;new Thread(()->terminate(),"KeyLabShellStop").start();}
  void terminate(){try{if(pidFile.isFile()){
    String pid=new String(java.nio.file.Files.readAllBytes(pidFile.toPath()),StandardCharsets.UTF_8).trim();
    if(pid.matches("[1-9][0-9]{1,8}")){
     String kill="kill -KILL -"+pid;java.lang.Process killer=(spec.root?new ProcessBuilder("su","-c",kill):new ProcessBuilder("/system/bin/sh","-c",kill)).start();killer.waitFor(2,TimeUnit.SECONDS);killer.destroy();
    }
   }}catch(Exception ignored){}java.lang.Process p=process;if(p!=null){p.destroy();p.destroyForcibly();}}
  void execute(){started=SystemClock.elapsedRealtime();int exit=-1;boolean timeout=false;String error="";
   try{
    String payload=spec.launch(script);String supervised="umask 022; echo $$ > "+ShellSpec.quote(pidFile.getAbsolutePath())+"; exec /system/bin/timeout -s KILL "+spec.timeout+" /system/bin/sh -c "+ShellSpec.quote(payload);
    String launch="exec /system/bin/setsid /system/bin/sh -c "+ShellSpec.quote(supervised);
    ProcessBuilder builder=spec.root?new ProcessBuilder("su","-c",launch):new ProcessBuilder("/system/bin/sh","-c",launch);
    builder.environment().put("PATH","/system/bin:/system/xbin:/vendor/bin");process=builder.start();process.getOutputStream().close();
    stdout=new Capture(process.getInputStream());stderr=new Capture(process.getErrorStream());Thread out=new Thread(stdout,"KeyLabStdout"),err=new Thread(stderr,"KeyLabStderr");out.start();err.start();
    if(stopped)terminate();
    if(!process.waitFor(spec.timeout+4L,TimeUnit.SECONDS)){timeout=true;terminate();process.waitFor(2,TimeUnit.SECONDS);}try{exit=process.exitValue();}catch(IllegalThreadStateException ignored){}
    out.join(1200);err.join(1200);if(out.isAlive())process.getInputStream().close();if(err.isAlive())process.getErrorStream().close();
    timeout|=!stopped&&(exit==124||exit==137)&&(SystemClock.elapsedRealtime()-started>=spec.timeout*1000L);
   }catch(Exception e){error=e.getClass().getSimpleName()+": "+e.getMessage();terminate();}
   finally{
    String state=stopped?"已停止":timeout?"执行超时":exit==0&&error.isEmpty()?"执行成功":"执行失败";
    finalText=state+" · exit="+exit+" · "+(SystemClock.elapsedRealtime()-started)+" ms\n身份："+(spec.root?"Root（由 su 请求）":"UID "+android.os.Process.myUid())+"\n解释器："+spec.interpreter+"\n工作目录："+spec.cwd+"\n"+(script?"脚本："+spec.file:"命令："+spec.command)+"\n"+error+"\n\nstdout\n"+(stdout==null?"":stdout.snapshot())+"\n\nstderr\n"+(stderr==null?"":stderr.snapshot());done=true;busy.set(false);pidFile.delete();
    try{context.getSharedPreferences("keylab_shell_receipt",0).edit().putString("last",finalText).apply();}catch(Exception e){android.util.Log.w(Entry.TAG,"SHELL_RECEIPT_STORE",e);}
    android.util.Log.i(Entry.TAG,"SHELL_RESULT exit="+exit+" timeout="+timeout+" stopped="+stopped);
    final int resultExit=exit;if(!spec.receipt)Actions.handler.post(()->Toast.makeText(context,state+" · exit="+resultExit,Toast.LENGTH_LONG).show());
   }
  }
 }
 static void submit(Context c,String arg,boolean script){
  if(!busy.compareAndSet(false,true)){Toast.makeText(c,"已有 Shell 正在执行，请等待或停止",0).show();return;}
  ShellSpec spec=ShellSpec.parse(arg,script);Run run=new Run(c.getApplicationContext(),spec,script);
  if(spec.receipt)Actions.handler.post(()->receipt(c,run));jobs.execute(run::execute);
 }
 static void receipt(Context c,Run run){
  NativeDialogs builder=NativeDialogs.builder(c);Context ui=builder.context;
  TextView output=new TextView(ui);output.setTextColor(ShellEditor.ink(ui));output.setTypeface(Typeface.MONOSPACE);output.setTextSize(12);output.setTextIsSelectable(true);output.setPadding(Pages.dp(c,18),Pages.dp(c,12),Pages.dp(c,18),Pages.dp(c,12));
  ScrollView scroll=new ScrollView(ui);scroll.addView(output);LinearLayout frame=new LinearLayout(ui);frame.setOrientation(1);frame.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(Pages.dp(c,440),(int)(c.getResources().getDisplayMetrics().heightPixels*.55))));
  Dialog dialog=builder.setTitle("Shell 执行回执").setView(frame).setPositiveButton("关闭",null).setNeutralButton("复制",null).setNegativeButton("停止",null).create();
  try{if(!(c instanceof Activity))dialog.getWindow().setType(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY);dialog.show();}
  catch(Exception e){Toast.makeText(c,"回执弹窗显示失败，可在 Shell 配置中查看上次回执",1).show();android.util.Log.e(Entry.TAG,"SHELL_RECEIPT_WINDOW",e);return;}
  Handler h=new Handler(Looper.getMainLooper());Runnable update=new Runnable(){public void run(){if(!dialog.isShowing())return;output.setText(run.report());NativeDialogs.button(dialog,-2).setEnabled(!run.done);if(!run.done)h.postDelayed(this,250);}};h.post(update);
  NativeDialogs.button(dialog,-3).setOnClickListener(v->((ClipboardManager)c.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Shell receipt",run.report())));
  NativeDialogs.button(dialog,-2).setOnClickListener(v->{run.stop();NativeDialogs.button(dialog,-2).setEnabled(false);});dialog.setOnDismissListener(d->h.removeCallbacksAndMessages(null));
 }
 static void last(Activity a){NativeDialogs builder=NativeDialogs.builder(a);Context ui=builder.context;String text=a.getSharedPreferences("keylab_shell_receipt",0).getString("last","暂无执行回执");TextView v=new TextView(ui);v.setTextColor(ShellEditor.ink(ui));v.setText(text);v.setTextSize(12);v.setTypeface(Typeface.MONOSPACE);v.setTextIsSelectable(true);v.setPadding(28,20,28,20);ScrollView s=new ScrollView(ui);s.addView(v);builder.setTitle("上次 Shell 回执").setView(s).setPositiveButton("关闭",null).setNeutralButton("复制",(d,w)->((ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Shell receipt",text))).show();}
}
