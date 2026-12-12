package dev.keylab.nativepages;
import android.app.*;
import android.os.*;
import android.content.*;
import android.widget.*;
import io.github.libxposed.service.*;
import java.util.*;
public class MainActivity extends Activity {
 TextView state;
 ImageView statusIcon;
 final Map<String,String> runtimeLines=new LinkedHashMap<>();
 final Set<String> liveHosts=new HashSet<>();
 int statusGeneration;
 String statusDetail="";
 TextView rootState;
 Button restart;
 volatile boolean restarting;
 static XposedService service;
 static final List<String> REQUIRED=Arrays.asList("com.oplus.gesture","com.android.settings");
 @Override public void onCreate(Bundle b){super.onCreate(b);
  boolean dark=(getResources().getConfiguration().uiMode&48)==32;ink=dark?0xffeff3fb:0xff1c2740;surface=dark?0xff1c2433:0xffffffff;muted=dark?0xffa5b1c7:0xff7d879a;accent=dark?0xffadc1ff:0xff4767d5;
  getWindow().setStatusBarColor(dark?0xff101827:0xfff4f6fc);getWindow().setNavigationBarColor(dark?0xff101827:0xfff4f6fc);
  if(!dark)getWindow().getDecorView().setSystemUiVisibility(android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(22),dp(24),dp(22),dp(28));
  root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars());v.setPadding(dp(22),bars.top+dp(20),dp(22),bars.bottom+dp(20));return insets;});ScrollView scroll=new ScrollView(this);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);scroll.setFillViewport(true);scroll.setBackgroundColor(dark?0xff101827:0xfff4f6fc);scroll.addView(root);setContentView(scroll);
  LinearLayout header=new LinearLayout(this);header.setGravity(android.view.Gravity.CENTER_VERTICAL);ImageView logo=icon("logo",0xffffffff,30);logo.setPadding(dp(12),dp(12),dp(12),dp(12));logo.setBackground(shape(0xff536edb,18));header.addView(logo,new LinearLayout.LayoutParams(dp(56),dp(56)));LinearLayout heading=new LinearLayout(this);heading.setOrientation(1);heading.setPadding(dp(14),0,0,0);TextView title=label("按键自定义",25);title.setTypeface(null,1);heading.addView(title);TextView sub=label("KEYLAB  /  原生按键扩展",11);sub.setTextColor(muted);heading.addView(sub);header.addView(heading);root.addView(header);
  LinearLayout status=card(root,"模块状态");LinearLayout statusRow=new LinearLayout(this);statusRow.setGravity(16);statusIcon=icon("shield-check",muted,26);statusRow.addView(statusIcon,new LinearLayout.LayoutParams(dp(28),dp(28)));state=label("正在检测模块运行状态…",13);state.setTextColor(muted);LinearLayout.LayoutParams stateLp=new LinearLayout.LayoutParams(0,-2,1);stateLp.leftMargin=dp(12);statusRow.addView(state,stateLp);status.addView(statusRow);pill(status,"重新检测 / 检查作用域",()->request());
  section(root,"按键控制","原生按键设置 · 首页快捷打开需 Root");LinearLayout keyRow=new LinearLayout(this);root.addView(keyRow);tile(keyRow,"key-left","快捷键","左侧按键",0xff4767d5,()->openPage("left"));tile(keyRow,"key-right","快启键","右侧压力键",0xff258b88,()->openPage("right"));
  LinearLayout backup=card(root,"配置与备份");row(backup,"upload","导出配置","保存六项按压操作与参数",()->transfer(false));row(backup,"download","导入配置","校验文件后确认覆盖",()->transfer(true));transferState=label("JSON 配置 · 需 Root · 脚本文件另行备份",11);transferState.setTextColor(muted);backup.addView(transferState);
  LinearLayout maintenance=card(root,"模块维护");restart=new Button(this);styleButton(restart);restart.setText("重启作用域");restart.setCompoundDrawablesWithIntrinsicBounds(new SvgIcon(this,"refresh",0xffffffff,20),null,null,null);restart.setCompoundDrawablePadding(dp(10));maintenance.addView(restart);rootState=label("仅重启手势服务与系统设置",12);rootState.setTextColor(muted);maintenance.addView(rootState);restart.setOnClickListener(v->restartScope());
  TextView footer=label("KEYLAB  ·  0.4.4\n直接后台 · 可选隐藏最近任务",11);footer.setTextColor(muted);footer.setGravity(17);footer.setPadding(0,dp(24),0,dp(12));root.addView(footer);
  XposedServiceHelper.registerListener(new XposedServiceHelper.OnServiceListener(){
   public void onServiceBind(XposedService s){service=s;runOnUiThread(()->request());}
   public void onServiceDied(XposedService s){if(service==s)service=null;runOnUiThread(()->request());}
  });refresh("");
 }
 int ink,surface,muted,accent;TextView transferState;boolean transferBusy;String pendingImport;
 int dp(int n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
 TextView label(String text,int size){TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(ink);t.setPadding(0,dp(6),0,dp(6));return t;}
 android.graphics.drawable.GradientDrawable shape(int color,int radius){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 void ripple(android.view.View v,int color,int radius){v.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x224767d5),shape(color,radius),null));}
 void section(LinearLayout root,String title,String description){TextView t=label(title,17);t.setTypeface(null,1);t.setPadding(dp(2),dp(24),0,0);root.addView(t);TextView sub=label(description,12);sub.setTextColor(muted);sub.setPadding(dp(2),dp(6),0,dp(12));root.addView(sub);}
 LinearLayout card(LinearLayout root,String title){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(18),dp(14),dp(18),dp(14));c.setBackground(shape(surface,22));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(18);root.addView(c,lp);TextView h=label(title,16);h.setTypeface(null,1);c.addView(h);return c;}
 ImageView icon(String name,int color,int size){ImageView v=new ImageView(this);v.setImageDrawable(new SvgIcon(this,name,color,size));v.setImportantForAccessibility(android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO);return v;}
 void pill(LinearLayout r,String text,Runnable action){LinearLayout line=new LinearLayout(this);line.setGravity(17);line.setPadding(dp(14),dp(5),dp(12),dp(5));ripple(line,surface==0xffffffff?0xffedf1ff:0xff293750,20);TextView t=label(text,13);t.setTextColor(accent);line.addView(t);ImageView arrow=icon("chevron-right",accent,17);LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(17),dp(17));ap.leftMargin=dp(8);line.addView(arrow,ap);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.topMargin=dp(12);r.addView(line,lp);line.setContentDescription(text);line.setOnClickListener(v->action.run());}
 void tile(LinearLayout r,String symbol,String title,String detail,int color,Runnable action){LinearLayout c=new LinearLayout(this);c.setOrientation(1);c.setPadding(dp(18),dp(18),dp(16),dp(16));ripple(c,surface,22);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(156),1);if(r.getChildCount()==0)lp.rightMargin=dp(7);else lp.leftMargin=dp(7);r.addView(c,lp);ImageView key=icon(symbol,color,25);key.setPadding(dp(7),dp(7),dp(7),dp(7));key.setBackground(shape(surface==0xffffffff?0xffedf1fa:0xff2b364b,12));c.addView(key,new LinearLayout.LayoutParams(dp(40),dp(40)));TextView name=label(title,18);name.setTypeface(null,1);name.setPadding(0,dp(12),0,dp(4));c.addView(name);LinearLayout info=new LinearLayout(this);info.setGravity(16);TextView sub=label(detail,12);sub.setTextColor(muted);info.addView(sub,new LinearLayout.LayoutParams(0,-2,1));info.addView(icon("arrow-up-right",color,18),new LinearLayout.LayoutParams(dp(18),dp(18)));c.addView(info);c.setContentDescription(title+"，"+detail);c.setOnClickListener(v->action.run());}
 void row(LinearLayout r,String iconName,String title,String sub,Runnable action){LinearLayout line=new LinearLayout(this);line.setGravity(16);line.setPadding(dp(4),dp(12),dp(4),dp(12));ripple(line,surface,12);ImageView mark=icon(iconName,accent,25);mark.setPadding(dp(5),dp(10),dp(5),dp(10));line.addView(mark,new LinearLayout.LayoutParams(dp(36),dp(48)));LinearLayout texts=new LinearLayout(this);texts.setOrientation(1);texts.setPadding(dp(12),0,0,0);TextView name=label(title,15);name.setPadding(0,0,0,dp(3));texts.addView(name);TextView desc=label(sub,11);desc.setTextColor(muted);desc.setPadding(0,0,0,0);texts.addView(desc);line.addView(texts,new LinearLayout.LayoutParams(0,-2,1));line.addView(icon("chevron-right",muted,22),new LinearLayout.LayoutParams(dp(22),dp(22)));r.addView(line);line.setContentDescription(title+"，"+sub);line.setOnClickListener(v->action.run());}
 volatile boolean openingPage;
 void openPage(String side){
  if(openingPage)return;if(!"left".equals(side)&&!"right".equals(side))return;
  openingPage=true;Toast.makeText(this,"正在通过 Root 打开按键设置…",Toast.LENGTH_SHORT).show();
  new Thread(()->{String error=null;java.lang.Process process=null;
   try{
    int user=android.os.Process.myUid()/100000;
    String command="echo KEYLAB_ROOT_UID=$(id -u); [ \"$(id -u)\" = 0 ] || exit 77; am start -W --user "+user+" --display 0 --activity-multiple-task --activity-exclude-from-recents -n com.oplus.gesture/.sprucekey.SpruceSettingsActivity --ez dev.keylab.FROM_MODULE true --es dev.keylab.PAGE_SIDE "+side+" --ez :settings:oplus_from_main_page true --es settings_from 0";
    process=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();
    final java.lang.Process running=process;StringBuilder out=new StringBuilder();
    Thread reader=new Thread(()->{try(java.io.BufferedReader in=new java.io.BufferedReader(new java.io.InputStreamReader(running.getInputStream()))){String line;while((line=in.readLine())!=null){synchronized(out){if(out.length()<8000)out.append(line).append('\n');}}}catch(Exception ignored){}},"keylab-open-output");reader.start();
    if(!process.waitFor(60,java.util.concurrent.TimeUnit.SECONDS)){process.destroyForcibly();throw new Exception("Root 授权或页面启动超时，请检查 Root 管理器");}
    reader.join(2000);String output;synchronized(out){output=out.toString();}
    if(process.exitValue()!=0||output.contains("Error:")||output.contains("Exception")||output.contains("Permission Denial")||output.contains("Failure")||!output.contains("KEYLAB_ROOT_UID=0")||!output.contains("Status: ok"))throw new Exception("Root 页面启动未完成\n"+output);
    android.util.Log.i("KeyLabLauncher","PAGE_LAUNCH_OK side="+side+" callerUid="+android.os.Process.myUid()+" user="+user+"\n"+output);
   }catch(Exception e){error=e.getMessage();android.util.Log.e("KeyLabLauncher","PAGE_LAUNCH_FAILED side="+side,e);}finally{if(process!=null)process.destroy();}
   final String message=error;runOnUiThread(()->{openingPage=false;if(message!=null)new AlertDialog.Builder(this).setTitle("打开按键设置").setMessage(message+"\n\n首页快捷入口需要向模块本体授予 Root；也可从系统设置中的按键入口进入。").setPositiveButton("确定",null).show();});
  },"keylab-open-page").start();
 }
 void transfer(boolean importing){if(transferBusy)return;Intent i=new Intent(importing?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(importing?"*/*":"application/json");if(!importing)i.putExtra(Intent.EXTRA_TITLE,"KeyLab-config.json");try{startActivityForResult(i,importing?901:902);}catch(Exception e){transferState.setText("文件选择器："+e.getMessage());}}
 String rootConfig(String op,java.io.File f)throws Exception{
  String command="CLASSPATH="+ShellSpec.quote(getApplicationInfo().sourceDir)+" app_process /system/bin dev.keylab.nativepages.ConfigTransfer "+op+" "+ShellSpec.quote(f.getAbsolutePath());
  java.lang.Process p=new ProcessBuilder("su","-c",command).redirectErrorStream(true).start();StringBuilder output=new StringBuilder();Thread reader=new Thread(()->{try(java.io.BufferedReader r=new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()))){String line;while((line=r.readLine())!=null)if(output.length()<4000)output.append(line).append('\n');}catch(Exception ignored){}});reader.start();
  if(!p.waitFor(60,java.util.concurrent.TimeUnit.SECONDS)){p.destroyForcibly();throw new Exception("Root 操作超时");}reader.join(2000);if(p.exitValue()!=0||!output.toString().contains("CONFIG_"+op.toUpperCase()+"_OK"))throw new Exception("配置操作未完成，请检查 Root 授权或文件格式");return output.toString();
 }
 void performTransfer(Runnable work){if(transferBusy)return;transferBusy=true;transferState.setText("正在处理…");new Thread(()->{try{work.run();}finally{runOnUiThread(()->transferBusy=false);}},"keylab-config").start();}
 void importConfirmed(String text){performTransfer(()->{java.io.File f=new java.io.File(getCacheDir(),"transfer-private.json");try{ConfigTransfer.write(f,text);rootConfig("import",f);runOnUiThread(()->{transferState.setText("六项配置已导入；重新打开按键设置页刷新显示。");pendingImport=null;});}catch(Exception e){runOnUiThread(()->transferState.setText("导入结果："+e.getMessage()));}finally{f.delete();}});}
 @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if((request!=901&&request!=902)||result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();
  performTransfer(()->{java.io.File f=new java.io.File(getCacheDir(),"transfer-private.json");try{
   if(request==902){rootConfig("export",f);String text=ConfigTransfer.read(new java.io.FileInputStream(f));ConfigTransfer.validate(text);try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new Exception("目标文件未打开");out.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));}runOnUiThread(()->transferState.setText("配置已导出（包含 Shell 命令和参数，请妥善保存）"));}
   else{String text=ConfigTransfer.read(getContentResolver().openInputStream(uri));ConfigTransfer.validate(text);runOnUiThread(()->{pendingImport=text;new AlertDialog.Builder(this).setTitle("导入配置").setMessage("将覆盖左右按键共六项操作及参数。导入不会执行其中的 Shell 命令，脚本文件需自行恢复。是否继续？").setNegativeButton("取消",(d,w)->pendingImport=null).setPositiveButton("导入",(d,w)->importConfirmed(text)).show();});}
  }catch(Exception e){runOnUiThread(()->transferState.setText("配置操作："+e.getMessage()));}finally{f.delete();}});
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
 void styleButton(Button b){b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xffffffff);b.setTypeface(null,1);b.setElevation(0);b.setStateListAnimator(null);b.setBackgroundTintList(null);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(dp(16),0,dp(16),0);ripple(b,0xff536edb,16);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));lp.topMargin=dp(10);b.setLayoutParams(lp);}
 void add(LinearLayout r,String t,Runnable action){Button v=new Button(this);styleButton(v);v.setText(t);r.addView(v);v.setOnClickListener(w->action.run());}
 @Override protected void onResume(){super.onResume();request();}
 @Override protected void onDestroy(){statusGeneration++;super.onDestroy();}
 void refresh(String detail){
  statusDetail=detail;StringBuilder text=new StringBuilder();
  text.append(liveHosts.isEmpty()?"模块运行时检测":"模块已加载 · "+liveHosts.size()+"/2 作用域在线");
  for(String pkg:REQUIRED)text.append("\n").append(pkg.equals("com.oplus.gesture")?"手势服务：":"系统设置：").append(runtimeLines.getOrDefault(pkg,"检测中…"));
  try{if(service!=null){List<String> scopes=service.getScope();text.append("\n管理服务：").append(service.getFrameworkName()).append(" · API ").append(service.getApiVersion());List<String> missing=new ArrayList<>(REQUIRED);missing.removeAll(scopes);text.append("\n作用域配置：").append(missing.isEmpty()?"已齐全":"缺少 "+missing);}
   else text.append("\n管理服务：未连接（与模块运行状态分开检测）");
  }catch(Exception e){text.append("\n管理服务读取失败：").append(e.getMessage());}
  if(!detail.isEmpty())text.append("\n").append(detail);state.setText(text.toString());
  if(statusIcon!=null)statusIcon.setImageDrawable(new SvgIcon(this,liveHosts.isEmpty()?"shield-check":"circle-check",liveHosts.size()==2?0xff258b88:liveHosts.isEmpty()?muted:0xffbe8736,26));
  android.util.Log.i("KeyLabStatus","STATUS_UI "+text.toString().replace('\n','|'));
 }
 void request(){
  final int generation=++statusGeneration;runtimeLines.clear();liveHosts.clear();refresh("");
  for(String pkg:REQUIRED){try{RuntimeStatus.query(this,pkg,(host,text,live)->{if(generation!=statusGeneration||isDestroyed())return;runtimeLines.put(host,text);if(live)liveHosts.add(host);else liveHosts.remove(host);refresh(statusDetail);});}
   catch(Exception e){runtimeLines.put(pkg,"检测失败："+e.getMessage());}}
  new Handler(Looper.getMainLooper()).postDelayed(()->{if(generation!=statusGeneration||isDestroyed())return;for(String pkg:REQUIRED)if(!runtimeLines.containsKey(pkg))runtimeLines.put(pkg,"检测超时，请在打开对应设置页后重试");refresh(statusDetail);},3000);
  if(service==null)return;
  try{List<String> missing=new ArrayList<>(REQUIRED);missing.removeAll(service.getScope());if(missing.isEmpty())return;refresh("正在申请缺失作用域："+missing);service.requestScope(missing,new XposedService.OnScopeEventListener(){public void onScopeRequestApproved(List<String> a){runOnUiThread(()->{if(!isDestroyed())refresh("作用域申请已处理，请重启作用域使其生效");});}public void onScopeRequestFailed(String error){runOnUiThread(()->{if(!isDestroyed())refresh("作用域申请结果："+error);});}});}catch(Exception e){refresh("管理服务："+e.getMessage());}
 }
}
