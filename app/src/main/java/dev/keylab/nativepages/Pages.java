package dev.keylab.nativepages;
import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.util.Log;
import android.view.*;
import android.widget.*;
import java.util.*;
final class Pages {
 static final String MARK="keylab.native.pages.v1";
 static final String[] IDS={"ORIGINAL","NONE","SHOW_RINGER","CYCLE_RINGER","MEDIA_PREVIOUS","MEDIA_NEXT","MEDIA_PLAY_PAUSE","TOGGLE_DND","CAMERA","FLASHLIGHT","RECORDING","SCREENSHOT","LOCK_SCREEN","QUICK_SETTINGS","TOGGLE_CURRENT_TASK_WINDOW","BACKGROUND_CURRENT_APP","TOGGLE_CURRENT_APP_BACKGROUND","RESTORE_BACKGROUND_APP","HIDE_SMALL_WINDOW_BACKGROUND","SWAP_CURRENT_WITH_SMALL","RESTORE_VISIBLE_SMALL_WINDOW","COMMON_FUNCTION","XIAOBU_SHORTCUT","OPEN_APP","CUSTOM_ACTIVITY","CUSTOM_URL","SHELL_COMMAND","SHELL_SCRIPT"};
 static final String[] NAMES={"保留系统原操作","不执行操作","显示响铃 / 振动 / 静音状态","切换响铃 / 振动 / 静音","媒体切换上一首","媒体切换下一首","媒体暂停 / 播放","开启或关闭免打扰","打开相机","切换手电筒","开始 / 结束录音","系统截屏","锁屏","打开控制中心","切换当前任务小窗 / 全屏","当前应用转后台","当前应用后台 / 前台切换","恢复后台应用到前台","小窗移到后台","交换全屏和小窗","恢复可见小窗为全屏","常用功能","执行小布快捷指令","打开应用","自定义 Activity","自定义 Url Scheme","执行 Shell 指令","执行脚本文件（.sh）"};
 static final String[] COMMON={"微信付款码","微信扫一扫","支付宝付款码","支付宝收款码","支付宝扫一扫","一键闪记","小布记忆"};
 static final String[] GESTURES={"single","double","long"};
 static final String[] LABELS={"单次按压","两次按压","长按"};
 static int dp(Context c,int n){return (int)(c.getResources().getDisplayMetrics().density*n+.5f);}
 static TextView text(Context c,String t,int size,int color){TextView v=new TextView(c);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;}
 static final Set<Activity> mounted=Collections.newSetFromMap(new WeakHashMap<>());
 static void mount(Activity a,String side)throws Exception {
  HostPages.mount(a);Actions.appContext=a.getApplicationContext();if("com.oplus.gesture".equals(Application.getProcessName()))PressureMode.start(a);WindowActions.install(a);migrateRemovedActions(a);migrateCustomOnly(a);
  if(a.getIntent().getBooleanExtra("dev.keylab.TEST_RINGER",false)){a.getIntent().removeExtra("dev.keylab.TEST_RINGER");Actions.handler.post(()->{try{Context c=Actions.context(new Object());Actions.dispatch(c,"diagnostic","SHOW_RINGER","");}catch(Exception e){Log.e(Entry.TAG,"DIAGNOSTIC_FAILED",e);}});}
  String pageTitle=side.equals("right")?"快启键":"快捷键";
  // Preserve ROM title; route identity is determined by actual page content.
  Log.i(Entry.TAG,"PAGE_ROUTE side="+side+" activity="+a.getClass().getName()+" title="+pageTitle);
  if(side.equals("left")){a.setTitle("快捷键");View toolbar=findToolbar(a.findViewById(android.R.id.content));if(toolbar!=null)Entry.call(toolbar,"setTitle","快捷键");}
  if(a.getIntent().getBooleanExtra("dev.keylab.PREVIEW_SHELL",false)){
   a.getIntent().removeExtra("dev.keylab.PREVIEW_SHELL");a.getWindow().getDecorView().post(()->ShellEditor.show(a,a.getSharedPreferences("keylab_native_pages",0),"right.long",false,()->{}));
  }
  if(mounted.contains(a))return;
  if(a.getClass().getName().contains("sprucekey")){
   boolean found=false;
   for(Object screen:findScreens(a)){
    if(side.equals("left")&&compat(screen,"P0","N",MARK)==null)compat(screen,"S0","P");
    addPreferences(a,screen,side);found=true;
   }

   if(!found){a.getWindow().getDecorView().postDelayed(()->{try{mount(a,side);}catch(Throwable e){Log.e(Entry.TAG,"preference retry",e);}},300);return;}
  }else{
   throw new IllegalStateException("Expected native preference host");

  }
  mounted.add(a);Log.i(Entry.TAG,"NATIVE_PAGE_OK side="+side);
 }
 static void migrateRemovedActions(Activity a){
  SharedPreferences p=a.getSharedPreferences("keylab_native_pages",0);
  for(String side:new String[]{"left","right"})for(String g:GESTURES){
   String key=side+"."+g,raw=null;
   try{raw=android.provider.Settings.System.getString(a.getContentResolver(),"keylab_native_"+key);}catch(Throwable ignored){}
   if(raw==null)raw=p.getString(key,"ORIGINAL");
   if(!"NATIVE_MINIMIZE_SMALL_WINDOW".equals(raw))continue;
   p.edit().putString(key,"NONE").putString(key+".arg","").commit();
   try{android.provider.Settings.System.putString(a.getContentResolver(),"keylab_native_"+key,"NONE");android.provider.Settings.System.putString(a.getContentResolver(),"keylab_native_"+key+".arg","");}catch(Throwable e){Log.e(Entry.TAG,"REMOVED_ACTION_SYNC "+key,e);}
   Log.i(Entry.TAG,"REMOVED_ACTION_MIGRATED "+key+"=NONE");
  }
 }
 static void migrateCustomOnly(Activity a){
  SharedPreferences p=a.getSharedPreferences("keylab_native_pages",0);
  for(String side:new String[]{"left","right"})for(String g:GESTURES){
   String key=side+"."+g;String value=Actions.read(a,key,"ORIGINAL");
   if(!value.equals(p.getString(key,"ORIGINAL")))p.edit().putString(key,value).commit();
   String arg=Actions.read(a,key+".arg",p.getString(key+".arg",""));p.edit().putString(key+".arg",arg).commit();
   try{android.provider.Settings.System.putString(a.getContentResolver(),"keylab_native_"+key,value);}catch(Throwable e){Log.e(Entry.TAG,"CUSTOM_ONLY_SYNC "+key,e);}
  }
 }
 static View findToolbar(View v){if(v.getClass().getName().contains("Toolbar"))return v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View r=findToolbar(g.getChildAt(i));if(r!=null)return r;}}return null;}
 static void addPreferences(Activity a,Object screen,String side)throws Exception{
  ClassLoader cl=a.getClassLoader();Class<?> base=cl.loadClass("androidx.preference.Preference");
  // Native ROM method names are verified against the installed APK.
  if(compat(screen,"P0","N",MARK)!=null)return;
  Object cat=cl.loadClass("com.coui.appcompat.preference.COUIPreferenceCategory").getConstructor(Context.class,android.util.AttributeSet.class).newInstance(a,null);
  compat(cat,"v0","D",MARK);compat(cat,"G0","H","自定义按压操作");setOrder(cat,-10000);compat(screen,"O0","M",cat);
  SharedPreferences prefs=a.getSharedPreferences("keylab_native_pages",0);
  for(int i=0;i<3;i++){
   String key=side+"."+GESTURES[i],label=LABELS[i];
   Object pref=cl.loadClass("com.coui.appcompat.preference.COUIJumpPreference").getConstructor(Context.class).newInstance(a);
   compat(pref,"v0","D",MARK+key);compat(pref,"G0","H",label);compat(pref,"D0","F",summary(prefs,key));
   Class<?> listener;try{listener=cl.loadClass("androidx.preference.Preference$e");}catch(ClassNotFoundException ex){listener=cl.loadClass("l1.m");}
   Object proxy=java.lang.reflect.Proxy.newProxyInstance(cl,new Class[]{listener},(o,m,args)->{
    if(m.getDeclaringClass()==Object.class){if(m.getName().equals("hashCode"))return System.identityHashCode(o);if(m.getName().equals("equals"))return o==args[0];return "KeyLabPreferenceClick";}
    choose(a,prefs,key,label,()->{try{compat(pref,"D0","F",summary(prefs,key));}catch(Exception e){Log.e(Entry.TAG,"summary",e);}});return true;
   });
   try{Entry.call(pref,"z0",proxy);}catch(NoSuchMethodException ex){java.lang.reflect.Field field=base.getDeclaredField("f");field.setAccessible(true);field.set(pref,proxy);}
   compat(cat,"O0","M",pref);
  }
 }
 static Object compat(Object object,String oldName,String currentName,Object...args)throws Exception{try{return Entry.call(object,oldName,args);}catch(NoSuchMethodException e){return Entry.call(object,currentName,args);}}
 static void setOrder(Object object,int order)throws Exception{try{Entry.call(object,"A0",order);}catch(NoSuchMethodException e){Class<?> base=object.getClass().getClassLoader().loadClass("androidx.preference.Preference");java.lang.reflect.Field field=base.getDeclaredField("g");field.setAccessible(true);field.setInt(object,order);}}
 static List<Object> findScreens(Object root){List<Object> screens=new ArrayList<>();walk(root,Collections.newSetFromMap(new IdentityHashMap<>()),screens,0);return screens;}
 static void walk(Object object,Set<Object> seen,List<Object> screens,int depth){
  if(object==null||depth>8||seen.size()>1800||!seen.add(object))return;
  if(object.getClass().getName().equals("androidx.preference.PreferenceScreen")){screens.add(object);return;}
  if(object instanceof Iterable){for(Object item:(Iterable<?>)object)walk(item,seen,screens,depth+1);return;}
  if(object instanceof android.view.View||object instanceof Class||object instanceof String)return;
  for(Class<?> c=object.getClass();c!=null;c=c.getSuperclass()){
   if(c.getName().startsWith("android.")||c.getName().startsWith("java."))continue;
   for(java.lang.reflect.Field field:c.getDeclaredFields())if(!java.lang.reflect.Modifier.isStatic(field.getModifiers())&&!field.getType().isPrimitive())try{field.setAccessible(true);Object value=field.get(object);if(value instanceof Context&&value!=object)continue;walk(value,seen,screens,depth+1);}catch(Throwable ignored){}
  }
 }
 static AlertDialog.Builder builder(Activity a){
  try{return (AlertDialog.Builder)a.getClassLoader().loadClass("com.coui.appcompat.dialog.COUIAlertDialogBuilder").getConstructor(Context.class).newInstance(a);}catch(Throwable e){return new AlertDialog.Builder(a);}
 }
 static void nativeChoices(Activity a,String title,String[] items,int checked,DialogInterface.OnClickListener listener){
  try{
   Object builder=a.getClassLoader().loadClass("com.coui.appcompat.panel.COUIListBottomSheetDialog$Builder").getConstructor(Context.class).newInstance(a);
   Entry.call(builder,"setTitle",title);Entry.call(builder,"setSingleChoiceItems",(Object)items,checked,listener);
   Object dialog=Entry.call(builder,"createDialog");Entry.call(dialog,"show");
  }catch(Throwable e){Log.w(Entry.TAG,"native sheet fallback",e);builder(a).setTitle(title).setSingleChoiceItems(items,checked,listener).setNegativeButton("取消",null).show();}
 }
 static void showPanel(Activity a,String side){
  SharedPreferences prefs=a.getSharedPreferences("keylab_native_pages",0);
  String[] rows=new String[3];for(int i=0;i<3;i++)rows[i]=LABELS[i]+" · "+summary(prefs,side+"."+GESTURES[i]);
  nativeChoices(a,(side.equals("right")?"快启键":"快捷键")+" · 按压操作",rows,-1,(d,i)->{d.dismiss();choose(a,prefs,side+"."+GESTURES[i],LABELS[i],()->showPanel(a,side));});
 }
 static String summary(SharedPreferences p,String key){String id=Actions.normalize(key,p.getString(key,"ORIGINAL"));String name=id;for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id)){name=NAMES[i];break;}String arg=p.getString(key+".arg","");if(BackgroundSpec.configurable(id))arg=BackgroundSpec.exclude(arg)?"直接转后台 · 隐藏最近任务卡片":"直接转后台 · 保留最近任务卡片";if(id.equals("SHELL_COMMAND")||id.equals("SHELL_SCRIPT"))arg=ShellSpec.parse(arg,id.equals("SHELL_SCRIPT")).summary(id.equals("SHELL_SCRIPT"));return name+(Actions.supported(id)?"":"（待适配，拦截系统动作）")+(arg.isEmpty()?"":"\n"+arg);}
 static void save(Activity a,SharedPreferences p,String key,String id,String arg,Runnable refresh){id=Actions.normalize(key,id);if(p.edit().putString(key,id).putString(key+".arg",arg).commit()){boolean synced=false;try{synced=android.provider.Settings.System.putString(a.getContentResolver(),"keylab_native_"+key,id)&&android.provider.Settings.System.putString(a.getContentResolver(),"keylab_native_"+key+".arg",arg);}catch(Throwable e){Log.e(Entry.TAG,"CONFIG_SYNC_FAILED",e);}refresh.run();Toast.makeText(a,synced?"已保存并同步按键服务":"已保存；按键服务同步失败，请检查日志",Toast.LENGTH_SHORT).show();Log.i(Entry.TAG,"SAVE_OK "+key+"="+id);}else Toast.makeText(a,"保存失败，请重试",Toast.LENGTH_LONG).show();}
 static void choose(Activity a,SharedPreferences p,String key,String label,Runnable view){
  String current=Actions.normalize(key,p.getString(key,"ORIGINAL"));List<Integer> indexes=new ArrayList<>();List<String> names=new ArrayList<>();int checked=0;
  for(int i=0;i<IDS.length;i++){if(Actions.customOnly(key)&&IDS[i].equals("ORIGINAL"))continue;if(IDS[i].equals(current))checked=names.size();indexes.add(i);names.add(NAMES[i]);}
  nativeChoices(a,label+" · 选择操作",names.toArray(new String[0]),checked,(d,selected)->{
   int n=indexes.get(selected);d.dismiss();String id=IDS[n];if(!Actions.supported(id)){Toast.makeText(a,"此动作尚待适配，原配置保持不变",Toast.LENGTH_LONG).show();return;}
   if(BackgroundSpec.configurable(id)){BackgroundSpec.show(a,p,key,id,view);return;}
   if(id.equals("OPEN_APP")){AppPicker.show(a,(pkg,name)->save(a,p,key,id,pkg,view));return;}
   if(id.equals("SHELL_COMMAND")||id.equals("SHELL_SCRIPT")){ShellEditor.show(a,p,key,id.equals("SHELL_SCRIPT"),view);return;}
   if(id.equals("COMMON_FUNCTION")){builder(a).setTitle("常用功能").setItems(COMMON,(dd,i)->save(a,p,key,id,COMMON[i],view)).setNegativeButton("取消",null).show();return;}
   if(id.equals("CUSTOM_ACTIVITY")||id.equals("CUSTOM_URL")||id.equals("SHELL_COMMAND")||id.equals("XIAOBU_SHORTCUT")){
    EditText input=new EditText(a);input.setSingleLine(false);input.setMinLines(2);input.setText(p.getString(key,"ORIGINAL").equals(id)?p.getString(key+".arg",""):"");input.setHint(id.equals("CUSTOM_ACTIVITY")?"包名/完整 Activity 类名":id.equals("CUSTOM_URL")?"scheme://…":id.equals("SHELL_COMMAND")?"Shell 指令":"小布快捷指令 tag（非名称、非 Intent URI）");
    AlertDialog dialog=builder(a).setTitle(NAMES[n]).setView(input).setMessage("保存后立即生效；Shell 指令以手势服务权限执行。").setPositiveButton("保存",null).setNegativeButton("取消",null).create();dialog.setOnShowListener(dd->dialog.getButton(-1).setOnClickListener(v->{String arg=input.getText().toString().trim();if(arg.isEmpty()){input.setError("请输入操作参数");return;}save(a,p,key,id,arg,view);dialog.dismiss();}));dialog.show();return;
   }
   save(a,p,key,id,"",view);
  });
 }
}
